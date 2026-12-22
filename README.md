# Robustness of Proactive Traces Used in Retroactive Feature Tracing: Research Artifact


This repository provides the facilities to conduct an __extended replication study__ of [Greiner et al.](https://dl.acm.org/doi/10.1145/3646548.3672593). The original work examined the effects of proactive traces on the accuracy of a comparison-based feature location technique. 
They developed a _boosting algorithm_. This algorithm propagates proactive feature traces in sets of artifacts that are shared among variants whenever the proactive traces present in that set do not contradict each other.

Our replication study investigates the __effects and robustness__ of proactive feature traces in retroactive feature tracing. 
We integrate and reimplement the boosting algorithm in [ECCO](https://github.com/jku-isse/ecco). 
Then, we conduct an experiment where we add randomly selected proactive traces (given by our ground truth, see below) in steps of _5%_ to a given number of variants, up to _25%_. 
The setup and results for this experiment can be found in this repository.
We examine the resulting trace quality in form of _precision_, _recall_, and _F1 scores_ and whether the improvements are _statistically significant_. 

We extend the original study by examining the effect of errors in the provided proactive traces. 
We simulate three different developer mistakes that could occur in proactive traces and examine the effect of _25%_, _50%_, _75%_, and _100%_ of proactive traces containing errors.

ECCO derives the presence condition of an artifact from feature modules. We run all experiments with two heuristics for combining these modules: 
_disjunctions_ (the main results) and _conjunctions_ (as in the original study).

The experiment uses extraction results from the [VEVOS](https://github.com/VariantSync/VEVOS_Extraction) tool as ground truth. 
VEVOS uses the last commit of a subject systems to create the ground truth. The ground truth holds a presence condition for each line of code in the respective subject system.


## Contents
This repository contains the setup for running the experiment, plotting the results, the ground truth and key results. Specifically:

- [conjunction_results](conjunction_results) contains the results of running the experiment with conjunctions for all nine subject systems. It has the same structure as [results](results)
- [ground_truth](ground_truth) contains the ground truth state of the subject systems as sampled with VEVOS 
- [java](java) contains the gradle-based project which conducts the experiment
    - [experiment.properties](java/src/main/resources/configuration/experiment.properties) contains the properties with which the experiment is run
- [python](python) contains the scripts to analyze the results and to plot the graphs shown in the paper (and additional ones)
- [results](results) contains the results with disjunctions that we report in the paper and additional ones which are left from the paper for space reasons. Particularly,
    - [databases](results/databases) contains SQLite databases containing the results of the experiment. Each database contains results regarding one examined subject system.
    - [images](results/images) contains the plots created for all subject systems and for the results of the replicated study
    - [contradictions](results/contradictions) contains the analysis of why the trace quality can decrease when more correct proactive traces are added (see below)
    - [improvements.json](results/improvements/improvements.json) shows the absolute difference of how the median scores have improved between 0% and 5% added proactive traces. 
    - [significance](results/significance) contains results of performed significance tests.
        - [effect_sizes](results/significance/effect_sizes) contains paired effect sizes with 95% confidence intervals and two-sided, Holm-adjusted Wilcoxon tests (CSV files and LaTeX tables). Differences in the CSV files are on the 0-1 scale of the scores, in the LaTeX tables in percentage points. The other files in this folder hold the original one-sided, uncorrected tests, which cannot detect decreases (e.g., of recall).
    - [performance](results/performance) contains the commit times of ECCO with and without boosting. They were measured with an earlier version of ECCO than the other results.

## Experimental setup

- **ECCO:** branch `dev` of [ECCO](https://github.com/jku-isse/ecco), commit `d2f38c13af0e5c5ad76a8fb6f520b522a076abf2`, unchanged. The libraries are in [lib](java/src/main/resources/lib). 
  We switch off the check that rejects proactive traces contradicting the committed variants, as it would remove erroneous traces, and we ignore empty lines.
- **Step-by-step selection:** in each repetition, all scenarios use the same variants. A larger set of proactive traces contains all traces of the smaller ones, and a higher error rate contains all errors of the lower ones. Both heuristics use the same variants, traces and errors.
- **Trace percentage:** the percentage refers to the nodes of ECCO's artifact trees whose presence condition is not always true. Traces that are always true are not selected.
- **Reproducibility:** all random choices derive from fixed seeds (subject system, number of variants, repetition). Rerunning the experiment yields the same results.
- **Evaluation:** nodes with a provided proactive trace are part of the evaluation. Nodes that are present in every variant are excluded.

## Statistical analysis

To recompute the effect sizes and corrected tests from the provided databases (Python 3.10 or newer), run in the root directory of this repository:

```shell
pip install numpy pandas scipy
python python/src/significance/effect_sizes.py
```

Use `--databases` to analyze another database file or folder and `--output` to change the target folder. For the results with conjunctions, run:

```shell
python python/src/significance/effect_sizes.py --databases conjunction_results/databases --output conjunction_results/significance/effect_sizes
```

## Contradicting traces

If the proactive traces of an association contradict each other, the boosting algorithm cannot propagate them. Adding correct traces can therefore reduce the trace quality. 
[ContradictionAnalysis](java/src/main/java/anon/ecco/experiment/analysis/ContradictionAnalysis.java) repeats the error-free runs with disjunctions and boosting, and evaluates every association separately. 
The file [contradictions.tsv](results/contradictions/contradictions.tsv) has one row per repetition and trace percentage:

- the number of associations whose traces are propagated and whose traces contradict each other,
- TP, FP, TN, and FN over all associations, which equal the values in the result databases,
- TP and FP if the associations whose traces became contradicting in this step had kept their previous result,
- TP and FP if the associations whose traces are propagated for the first time in this step had kept their previous result.

To summarize the file, run `python python/src/summary/contradictions.py`. To repeat the analysis, run in the folder `java`:

```shell
./gradlew contradictionAnalysis --args="<properties file> <target file> 1 30"
```

## Replication

The experiment can be run with Docker (recommended) or directly with Java 21. Both use the settings in the [properties file](java/src/main/resources/configuration/experiment.properties), which reproduce the published results:

- all nine subject systems, with 3, 5, and 7 variants and 30 repetitions each,
- 0% to 25% proactive traces in steps of 5%, and 0%, 25%, 50%, 75%, and 100% erroneous traces for each of the three error types,
- both heuristics (`heuristics=DISJUNCTION,CONJUNCTION`),
- with and without boosting (`boosting=BOTH`): in each scenario, the variants are committed and the traces and errors are added once; the combined trace tree is then built and evaluated with and without boosting, so both use exactly the same variants and traces. The column `boost` in the result databases tells them apart.

All random choices derive from fixed seeds, so every run yields the same results.

To rerun the experiments, you need create a Docker Image using the Dockerfile in this repository.  
Run in the root directory of this repository:

```shell
docker build -t experiment .
```

### Persisting results 

A container that is based on the resulting docker image will rerun the experiments. 
During this rerun, the container collects all results in two SQLite databases (`results.db` for disjunctions, `results_conjunction.db` for conjunctions) and uses that data to plot resulting images (those for conjunctions are in the subfolder `conjunction`).
The complete experiment takes about 14 hours on a recent laptop and needs up to 5 GB of heap memory. Docker should therefore have at least 8 GB of memory available.
Without specifying docker volumes, the database and the resulting images will be deleted once the container is destroyed. 
To persist the database and resulting images, you need to configure two docker volumes when running the container:

* Result SQLite Database: 
    - Container Path: /home/user/java/build/resources/main/database
    - Host Path: e.g. C:\experiment_rerun\results\database
* Result Illustrations:
    - Container Path: /home/user/results/images
    - Host Path: e.g. C:\experiment_rerun\results\images

The container paths must not be changed.
The database and the resulting images will be saved at the specified host paths on the host machine.
Configure the host paths to point to existing locations on your machine.

To run the docker container with docker volumes configured, e.g. run the following:

```shell
docker run \
  -v ./repetition_results/database:/home/user/java/build/resources/main/database \
  -v ./repetition_results/images:/home/user/results/images \
  experiment
```

### Restarting containers

In case of unforeseen problems and failed experiment runs, just restart the container. 
The experiment continues after the last complete repetition of each subject system and number of variants.

### Running without Docker

The repositories of the subject systems are stored as ZIP files in [ground_truth/REPOS](ground_truth/REPOS). The Docker image unpacks them automatically. 
To run the experiment without Docker, unpack them first in the root directory of this repository:

```shell
for archive in ground_truth/REPOS/*.zip; do unzip -q "$archive" -d ground_truth/REPOS; done
```

Then, set `vevosGroundTruthDatasetPath` in the [properties file](java/src/main/resources/configuration/experiment.properties) to the absolute path of the `ground_truth` folder.

Run the experiment in the folder `java` with `./gradlew run`. To use another properties file, pass its absolute path: `./gradlew run --args="<properties file>"`.
The result databases are written to `java/build/resources/main/database`, and an interrupted run continues after the last complete repetition, as in the container.

To plot the results, pass the database and the target folder, as the default paths are those of the container. Run in the root directory of this repository:

```shell
pip install matplotlib numpy seaborn pandas scipy pillow
python python/src/plotting/result_plotting.py java/build/resources/main/database/results.db <target folder>
python python/src/plotting/result_plotting.py java/build/resources/main/database/results_conjunction.db <target folder>/conjunction
```

### Changing the experiment's setup

To change the experimental setup configurations, adapt the [properties file](java/src/main/resources/configuration/experiment.properties). For example:

- `datasets` selects the subject systems,
- `numbersOfVariants`, `numberOfRepetitions`, `featureTracePercentages`, and `mistakePercentages` select the scenarios,
- `heuristics` selects disjunctions, conjunctions, or both,
- `boosting` selects `ENABLED` (only with boosting), `DISABLED` (only without), or `BOTH`.

The Docker image contains the properties file, so rebuild the image after changing it.
Creating the resulting images will fail for a changed configuration, as the corresponding plots are tailored to the configurations used in the original experiment. Nevertheless, the container will create a database with resulting data for the changed configuration.
