# Conjunction runs for ArgoUML and BusyBox

Error-free runs in which ECCO joins the modules of an association with "and" instead of "or".

- **Scope:** 3, 5 and 7 variants; 0, 5, 10, 15, 20 and 25% correct traces; with and without boosting; 30 repetitions each (2,160 rows). Runs with errors are not included.
- `database/results.db`: results, same schema as the other result databases
- `effect_sizes.csv`: paired effect sizes, created by `effect_sizes.py` (values are fractions, not percentage points)
- `ecco_patch/`: the changed class and the patch against ECCO commit `c6d28527`

## How the results were produced
The patched `Condition` class was put on the classpath before `ecco-base-0.1.9.jar`. The experiment code was unchanged. In `experiment.properties`, only the dataset, the number of variants, the repetitions, the ground-truth path and `mistakePercentages=0` were set.

## Limitations
- **Not confirmed as identical to the runs in `../database/results.db`.** The ECCO version used there is not in this repository. Do not combine the two data sets until the change has been compared.
- **One excluded sample:** ECCO ran out of memory while committing the third variant of a BusyBox sample with 5 variants, with a 6 GB and again with a 20 GB heap. It was replaced by a newly drawn sample. The three variants are in `excluded_sample/`, committed in the order 0, 1, 3.
- **BusyBox with 5 variants:** 19 repetitions come from one run with a 6 GB heap, and 11 from separate runs with an 8 GB heap. All other runs used 6 GB.
- **Traces are drawn anew** for every trace percentage, so the 10% set does not contain the 5% set.
