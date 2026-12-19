package anon.ecco.experiment.result.persister;

import anon.ecco.experiment.config.ExperimentIterationConfiguration;
import anon.ecco.experiment.result.Result;


public interface ResultPersister {
    void persist(Result result, ExperimentIterationConfiguration config, boolean boosting);

    /** The number of repetitions that are already stored for the given configuration. */
    int completedRepetitions(ExperimentIterationConfiguration config);

    /** Runs the given action, whose results are stored completely or not at all. */
    default void persistTogether(Runnable action) {
        action.run();
    }
}
