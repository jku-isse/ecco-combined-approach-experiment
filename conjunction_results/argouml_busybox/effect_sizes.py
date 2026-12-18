"""Effect sizes for the error-free conjunction runs, computed as in python/src/significance/effect_sizes.py.

Holm correction is applied within each comparison (18 tests: 2 systems x 3 numbers of variants x 3 metrics).
Usage: python effect_sizes.py
"""
import sys
from pathlib import Path

import pandas as pd

FOLDER = Path(__file__).resolve().parent
sys.path.insert(0, str(FOLDER.parents[1] / 'python' / 'src'))
from significance import effect_sizes as es

# (trace percentage, boost) of baseline and treatment
COMPARISONS = {
    'traces: 5% boosted vs. 0%': ((0, 0), (5, 1)),
    'traces without boosting: 5% vs. 0%': ((0, 0), (5, 0)),
    'boosting: 5% boosted vs. 5% not boosted': ((5, 0), (5, 1)),
    'more traces: 25% vs. 5%, both boosted': ((5, 1), (25, 1)),
}

scenarios = es.load_scenarios(FOLDER / 'database')
systems = sorted({(key[0], key[1]) for key in scenarios})
rows = []
for name, (baseline, treatment) in COMPARISONS.items():
    for system, variants in systems:
        before, after = (scenarios[(system, variants, es.NO_MISTAKE, 0, *c)] for c in (baseline, treatment))
        for metric in es.METRIC_NAMES:
            rows.append({'comparison': name, 'dataset': system, 'variants': variants, 'metric': metric,
                         'median_baseline': before[metric].median(), 'median_treatment': after[metric].median(),
                         **es.effect(es.paired_differences(after, before, metric))})
results = pd.DataFrame(rows)
results['p_holm'] = results.groupby('comparison')['p'].transform(es.holm)
results.to_csv(FOLDER / 'effect_sizes.csv', index=False)
