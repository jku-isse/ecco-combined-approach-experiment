"""Summarizes why more correct proactive traces can reduce the trace quality.

Reads the output of the Java class ContradictionAnalysis, checks it against the result databases, and reports how often
precision or F1 score decrease when adding another 5% of traces, and whether contradicting traces are the cause.

Usage: python contradictions.py [TSV_FILE ...]
"""
import sqlite3
import sys
from pathlib import Path

import pandas as pd

REPOSITORY = Path(__file__).resolve().parents[3]
KEY = ['dataset', 'variants', 'repetition', 'percentage']
# *_contradicting: if newly contradicting associations had kept their previous result; *_propagated: likewise for newly propagated ones
COLUMNS = KEY + ['propagated', 'contradicting', 'tp', 'fp', 'tn', 'fn',
                 'tp_contradicting', 'fp_contradicting', 'tp_propagated', 'fp_propagated']
QUERY = """SELECT dataset, numberOfCommittedVariants AS variants, repetition, featureTracePercentage AS percentage,
           tp AS db_tp, fp AS db_fp, tn AS db_tn, fn AS db_fn FROM results WHERE boost = 1 AND mistakeType = 'NoMistake'"""
EPSILON = 1e-9


def load(files):
    data = pd.concat(pd.read_csv(file, sep='\t', names=COLUMNS) for file in files)
    if data.duplicated(KEY).any():
        raise ValueError('duplicate rows')
    return data.sort_values(KEY)


def check(data):
    """The sum over all associations must equal the published results."""
    databases = []
    for file in sorted((REPOSITORY / 'results' / 'databases').glob('*.db')):
        with sqlite3.connect(file) as connection:
            databases.append(pd.read_sql(QUERY, connection))
    merged = data.merge(pd.concat(databases), on=KEY, how='left')
    differing = sum((merged[c] != merged['db_' + c]) for c in ('tp', 'fp', 'tn', 'fn')) > 0
    if differing.any():
        raise ValueError(f'{differing.sum()} rows differ from the result databases')
    print(f'{len(merged)} rows ({merged.groupby(KEY[:3]).ngroups} repetitions) equal the result databases')


def scores(data, suffix=''):
    tp, fp = data['tp' + suffix], data['fp' + suffix]
    return 100 * tp / (tp + fp), 200 * tp / (tp + fp + data.tp + data.fn)


def main():
    data = load(sys.argv[1:] or [REPOSITORY / 'results' / 'contradictions' / 'contradictions.tsv'])
    check(data)
    with_contradiction = 100 * (data.contradicting > 0).groupby(data.percentage).mean()
    print('repetitions with contradicting traces (%):', with_contradiction.round(1).to_dict())
    share = 100 * data.contradicting.groupby(data.percentage).sum() / (data.contradicting + data.propagated).groupby(data.percentage).sum()
    print('associations with traces that contradict each other (%):', share.round(1).to_dict())
    for suffix in ('', '_contradicting', '_propagated'):
        data['precision' + suffix], data['f1' + suffix] = scores(data, suffix)
    for metric in ('precision', 'f1'):
        data['previous'] = data.groupby(KEY[:3])[metric].shift()
        steps = data[data.percentage >= 10]
        losses = steps[steps[metric] < steps.previous - EPSILON]
        loss = losses.previous - losses[metric]
        print(f'\n{metric}: {len(losses)} of {len(steps)} steps ({100 * len(losses) / len(steps):.1f}%) reduce it, '
              f'on average by {loss.mean():.1f} and at most by {loss.max():.1f} percentage points')
        print('  by number of variants (%):',
              (100 * losses.groupby('variants').size() / steps.groupby('variants').size()).round(1).to_dict())
        for cause in ('contradicting', 'propagated'):
            kept = losses[f'{metric}_{cause}']
            print(f'  without newly {cause} associations: no loss in {100 * (kept >= losses.previous - EPSILON).mean():.1f}% '
                  f'of these steps, {100 * (kept - losses[metric]).sum() / loss.sum():.1f}% of the summed loss avoided')
        print(f'  mean change per step: {(steps[metric] - steps.previous).mean():+.2f} percentage points, '
              f'without newly contradicting associations {(steps[metric + "_contradicting"] - steps.previous).mean():+.2f}')


if __name__ == '__main__':
    main()
