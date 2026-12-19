package anon.ecco.experiment.runner;

import anon.ecco.experiment.config.ExperimentIterationConfiguration;

import java.util.List;

public interface ExperimentRunnerInterface {
    void performExperimentIteration(ExperimentIterationConfiguration config);

    /** Evaluates all configurations with the same picked traces and persists the results only if all of them succeed. */
    void performExperimentBatch(List<ExperimentIterationConfiguration> configs);
}
