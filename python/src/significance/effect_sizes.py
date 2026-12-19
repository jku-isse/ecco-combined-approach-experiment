"""Effect sizes and multiplicity-corrected tests for proactive feature traces.

Compares paired repetitions (same committed variants) and reports, per scenario,
  * the Hodges-Lehmann estimate of the paired difference with a 95% confidence interval,
  * the matched-pairs rank-biserial correlation (1: all differences positive, -1: all negative),
  * two-sided Wilcoxon signed-rank p-values, raw and Holm-adjusted.

Three comparisons are made, each with its own Holm family of 324 tests:
  * traces: 5% traces with boosting vs. 0% traces
  * boosting: 5% traces with boosting vs. 5% traces without boosting
  * more_traces: 10%, 15%, 20%, and 25% vs. 5% error-free traces, all with boosting
The first two cover systems x numbers of variants x metrics x error conditions (no error, and
every error type at 25%), the third systems x numbers of variants x metrics x trace percentages.

Usage: python effect_sizes.py [--databases DIR_OR_FILE] [--output DIR]
"""
import argparse
import sqlite3
import sys
from pathlib import Path

import numpy as np
import pandas as pd
from scipy import stats

parent_dir = str(Path(__file__).resolve().parent.parent)
if parent_dir not in sys.path:
    sys.path.append(parent_dir)

import config.config as config
import utils.utils as utils

REPOSITORY = Path(__file__).resolve().parents[3]
REPETITIONS = 30
FT_PERCENTAGE = 5
REPORTED_MISTAKE_PERCENTAGE = 25
NO_MISTAKE = 'NoMistake'
ALPHA = 0.05
BOOTSTRAP_SAMPLES = 20000
CONDITIONS = [NO_MISTAKE] + config.MISTAKE_TYPES
CONDITION_NAMES = {
    NO_MISTAKE: 'No errors',
    'SwappedCondition': 'Swapped feature traces',
    'ErroneousConjunction': 'Surplus conjunctions',
    'SwappedFeature': 'Swapped feature',
}
METRIC_NAMES = {'f1': 'F1', 'precision': 'Precision', 'recall': 'Recall'}


def load_scenarios(path: Path):
    files = sorted(path.glob('*.db')) if path.is_dir() else [path]
    if not files or not all(file.is_file() for file in files):
        raise FileNotFoundError(f'no result database found at {path}')
    query = (f"SELECT dataset, numberOfCommittedVariants, mistakeType, mistakePercentage, "
             f"featureTracePercentage, boost, repetition, committedVariantConfigurations, {', '.join(config.METRICS)} "
             f"FROM results WHERE featureTracePercentage IN ({', '.join(map(str, config.TRACE_PERCENTAGES))})")
    frames = []
    for file in files:
        connection = sqlite3.connect(f'{file.resolve().as_uri()}?mode=ro', uri=True)
        try:
            frames.append(pd.read_sql(query, connection))
        finally:
            connection.close()
    keys = ['dataset', 'numberOfCommittedVariants', 'mistakeType', 'mistakePercentage',
            'featureTracePercentage', 'boost']
    return {key: group.set_index(['repetition', 'committedVariantConfigurations']).sort_index()
            for key, group in pd.concat(frames).groupby(keys)}


def paired_differences(treatment, baseline, metric):
    for group in (treatment, baseline):
        if len(group) != REPETITIONS or not group.index.is_unique:
            raise ValueError(f'expected {REPETITIONS} unique repetitions, got {len(group)}')
    if not treatment.index.equals(baseline.index):
        raise ValueError('repetitions cannot be paired: committed configurations differ')
    return treatment[metric].to_numpy() - baseline[metric].to_numpy()


def critical_rank(n):
    """Largest k with P(W+ <= k) <= ALPHA / 2 under the exact signed-rank distribution."""
    counts = np.zeros(n * (n + 1) // 2 + 1)
    counts[0] = 1
    for rank in range(1, n + 1):
        counts[rank:] = counts[rank:] + counts[:-rank]
    return int(np.searchsorted(np.cumsum(counts) / 2.0 ** n, ALPHA / 2, side='right')) - 1


def hodges_lehmann(differences):
    """Median of the Walsh averages, with the CI obtained by inverting the signed-rank test."""
    rows, columns = np.triu_indices(len(differences))
    walsh = np.sort((differences[rows] + differences[columns]) / 2)
    k = critical_rank(len(differences))
    return np.median(walsh), walsh[k], walsh[-k - 1]


def rank_biserial(differences):
    nonzero = differences[differences != 0]
    if len(nonzero) == 0:
        return 0.0
    ranks = stats.rankdata(np.abs(nonzero))
    return float((ranks * np.sign(nonzero)).sum() / ranks.sum())


def effect(differences):
    estimate, low, high = hodges_lehmann(differences)
    # the test is undefined without any difference, which is no evidence of an effect
    p = stats.wilcoxon(differences).pvalue if np.any(differences != 0) else 1.0
    return {
        'hl_difference': estimate, 'ci_low': low, 'ci_high': high,
        'mean_difference': differences.mean(), 'worst_difference': differences.min(),
        'improved': int((differences > 0).sum()), 'worsened': int((differences < 0).sum()),
        'rank_biserial': rank_biserial(differences), 'p': p,
    }


def holm(p_values):
    p_values = np.asarray(p_values, dtype=float)
    order = np.argsort(p_values)
    adjusted = np.empty(len(p_values))
    factors = len(p_values) - np.arange(len(p_values))
    adjusted[order] = np.minimum(1, np.maximum.accumulate(factors * p_values[order]))
    return adjusted


def compare(scenarios, comparison, conditions):
    rows = []
    for dataset in config.SYSTEMS:
        for variants in config.VARIANT_NUMBERS:
            for mistake_type, percentage in conditions:
                treatment = scenarios[(dataset, variants, mistake_type, percentage, FT_PERCENTAGE, 1)]
                if comparison == 'traces':
                    baseline = scenarios[(dataset, variants, NO_MISTAKE, 0, 0, 0)]
                else:
                    baseline = scenarios[(dataset, variants, mistake_type, percentage, FT_PERCENTAGE, 0)]
                for metric in config.METRICS:
                    rows.append({
                        'comparison': comparison, 'dataset': utils.pretty_dataset_name(dataset),
                        'metric': metric, 'number_of_variants': variants, 'mistake_type': mistake_type,
                        'mistake_percentage': percentage,
                        **effect(paired_differences(treatment, baseline, metric))})
    return pd.DataFrame(rows)


def compare_more_traces(scenarios):
    rows = []
    for dataset in config.SYSTEMS:
        for variants in config.VARIANT_NUMBERS:
            baseline = scenarios[(dataset, variants, NO_MISTAKE, 0, FT_PERCENTAGE, 1)]
            for percentage in config.TRACE_PERCENTAGES:
                if percentage <= FT_PERCENTAGE:
                    continue
                treatment = scenarios[(dataset, variants, NO_MISTAKE, 0, percentage, 1)]
                for metric in config.METRICS:
                    rows.append({
                        'comparison': 'more_traces', 'dataset': utils.pretty_dataset_name(dataset),
                        'metric': metric, 'number_of_variants': variants, 'ft_percentage': percentage,
                        **effect(paired_differences(treatment, baseline, metric))})
    return pd.DataFrame(rows)


def summarize(results, keys):
    rows = []
    for key, group in results.groupby(keys, sort=False):
        row = dict(zip(keys, key))
        row['scenarios'] = len(group)
        if 'p_holm' in group:
            significant = group['p_holm'] < ALPHA
            row['increased_holm'] = int((significant & (group['rank_biserial'] > 0)).sum())
            row['decreased_holm'] = int((significant & (group['rank_biserial'] < 0)).sum())
        row.update({
            'hl_median': group['hl_difference'].median(), 'hl_min': group['hl_difference'].min(),
            'hl_max': group['hl_difference'].max(), 'worst_difference': group['worst_difference'].min(),
            'rank_biserial_median': group['rank_biserial'].median()})
        rows.append(row)
    return pd.DataFrame(rows)


def system_level(results):
    """Treats the subject system as the unit: bootstraps the per-system mean differences."""
    generator = np.random.default_rng(1)
    rows = []
    for (mistake_type, metric), group in results.groupby(['mistake_type', 'metric'], sort=False):
        means = group.groupby('dataset')['mean_difference'].mean().to_numpy()
        samples = generator.choice(means, (BOOTSTRAP_SAMPLES, len(means))).mean(axis=1)
        low, high = np.quantile(samples, [ALPHA / 2, 1 - ALPHA / 2])
        rows.append({'mistake_type': mistake_type, 'metric': metric, 'systems': len(means),
                     'mean_difference': means.mean(), 'ci_low': low, 'ci_high': high,
                     'min_system': means.min(), 'max_system': means.max()})
    return pd.DataFrame(rows)


def points(value):
    """Formats a score difference in percentage points."""
    text = f'{100 * value:.1f}'
    return '0.0' if text == '-0.0' else text.replace('-', '$-$')


def write_detail_table(results, metric, path):
    """One row per scenario; needs the LaTeX package booktabs."""
    lines = [r'\begin{tabular}{ll' + 'rr' * len(CONDITIONS) + '}', r'\toprule',
             ' & & ' + ' & '.join(rf'\multicolumn{{2}}{{c}}{{{CONDITION_NAMES[c]}}}' for c in CONDITIONS) + r' \\',
             r'System & \#V' + r' & $\Delta$ [95\% CI] & $r$' * len(CONDITIONS) + r' \\', r'\midrule']
    cells = results[results['metric'] == metric].set_index(['dataset', 'number_of_variants', 'mistake_type'])
    for dataset in config.SYSTEMS:
        name = utils.pretty_dataset_name(dataset)
        for variants in config.VARIANT_NUMBERS:
            line = [name if variants == config.VARIANT_NUMBERS[0] else '', str(variants)]
            for condition in CONDITIONS:
                cell = cells.loc[(name, variants, condition)]
                star = '$^{*}$' if cell['p_holm'] < ALPHA else ''
                line.append(f"{points(cell['hl_difference'])}{star} "
                            f"[{points(cell['ci_low'])}, {points(cell['ci_high'])}]")
                line.append(f"{cell['rank_biserial']:.2f}".replace('-', '$-$'))
            lines.append(' & '.join(line) + r' \\')
    lines += [r'\bottomrule', r'\end{tabular}']
    path.write_text('\n'.join(lines) + '\n', encoding='utf-8')


def write_summary_table(summary, path):
    lines = [r'\begin{tabular}{llrrrrr}', r'\toprule',
             r'Condition & Metric & Increased & Decreased & Median $\Delta$ & Range of $\Delta$ & Median $r$ \\',
             r'\midrule']
    for _, row in summary.iterrows():
        lines.append(' & '.join([
            CONDITION_NAMES[row['mistake_type']], METRIC_NAMES[row['metric']],
            f"{row['increased_holm']}/{row['scenarios']}", f"{row['decreased_holm']}/{row['scenarios']}",
            points(row['hl_median']), f"[{points(row['hl_min'])}, {points(row['hl_max'])}]",
            f"{row['rank_biserial_median']:.2f}".replace('-', '$-$')]) + r' \\')
    lines += [r'\bottomrule', r'\end{tabular}']
    path.write_text('\n'.join(lines) + '\n', encoding='utf-8')


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--databases', type=Path, default=REPOSITORY / 'results' / 'databases')
    parser.add_argument('--output', type=Path, default=REPOSITORY / 'results' / 'significance' / 'effect_sizes')
    arguments = parser.parse_args()
    scenarios = load_scenarios(arguments.databases)
    arguments.output.mkdir(parents=True, exist_ok=True)

    reported = [(c, 0 if c == NO_MISTAKE else REPORTED_MISTAKE_PERCENTAGE) for c in CONDITIONS]
    for comparison in ('traces', 'boosting'):
        results = compare(scenarios, comparison, reported)
        results['p_holm'] = holm(results['p'])
        summary = summarize(results, ['mistake_type', 'metric'])
        results.to_csv(arguments.output / f'{comparison}.csv', index=False)
        summary.to_csv(arguments.output / f'{comparison}_summary.csv', index=False)
        write_summary_table(summary, arguments.output / f'{comparison}_summary.tex')
        if comparison == 'traces':
            system_level(results).to_csv(arguments.output / 'traces_system_level.csv', index=False)
            for metric in config.METRICS:
                write_detail_table(results, metric, arguments.output / f'traces_{metric}.tex')
        print(f'{comparison}: {len(results)} tests')
        print(summary.round(4).to_string(index=False))

    more_traces = compare_more_traces(scenarios)
    more_traces['p_holm'] = holm(more_traces['p'])
    summary = summarize(more_traces, ['ft_percentage', 'metric'])
    more_traces.to_csv(arguments.output / 'more_traces.csv', index=False)
    summary.to_csv(arguments.output / 'more_traces_summary.csv', index=False)
    print(f'more_traces: {len(more_traces)} tests')
    print(summary.round(4).to_string(index=False))

    # descriptive only: effect sizes for increasing shares of erroneous traces, without tests
    grid = [(c, p) for c in config.MISTAKE_TYPES for p in config.MISTAKE_PERCENTAGES]
    rates = compare(scenarios, 'traces', grid).drop(columns='p')
    summarize(rates, ['mistake_type', 'mistake_percentage', 'metric']).to_csv(
        arguments.output / 'traces_error_rates_summary.csv', index=False)


if __name__ == '__main__':
    main()
