package anon.ecco.experiment;

import anon.ecco.experiment.config.ExperimentConfigurationIterator;
import anon.ecco.experiment.config.ExperimentIterationConfiguration;
import anon.ecco.experiment.exception.ExperimentException;
import anon.ecco.experiment.result.persister.ResultDatabasePersister;
import anon.ecco.experiment.result.persister.ResultPersister;
import anon.ecco.experiment.runner.ExperimentRunner;
import anon.ecco.experiment.runner.ExperimentRunnerInterface;
import anon.ecco.experiment.runner.ConditionStrategies.Heuristic;
import anon.ecco.experiment.sample.VevosFeatureSampler;
import anon.ecco.experiment.utils.Seeds;
import anon.ecco.experiment.committer.EccoVariantCommitterInterface;
import anon.ecco.experiment.committer.EccoVariantCommitter;
import anon.ecco.experiment.utils.resource.ResourceException;
import anon.ecco.experiment.utils.resource.ResourceUtils;
import org.variantsync.vevos.simulation.io.Resources.ResourceIOException;
import org.tinylog.Logger;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;


public class Experiment {

    private static final int MAX_SAMPLES = 20;

    private final boolean sample;
    private final Map<Heuristic, ResultPersister> persisters;

    public Experiment(boolean sample, ResultPersister resultPersister){
        this(sample, Map.of(Heuristic.DISJUNCTION, resultPersister));
    }

    public Experiment(boolean sample, Map<Heuristic, ResultPersister> persisters){
        this.sample = sample;
        this.persisters = persisters;
    }

    public static void main(String[] args) throws ResourceIOException, IOException, URISyntaxException, ResourceException {
        String configPath = args.length > 0 ? args[0] : ResourceUtils.getResourceFolderPathAsString("configuration/experiment.properties");
        Path variantBasePath = ResourceUtils.getResourceFolderPath("sample");
        ExperimentConfigurationIterator experimentConfig = new ExperimentConfigurationIterator(configPath, variantBasePath);

        // one database per heuristic
        String databasePath = ResourceUtils.getResourceFolderPathAsString("database");
        Map<Heuristic, ResultPersister> persisters = new EnumMap<>(Heuristic.class);
        for (Heuristic heuristic : experimentConfig.getHeuristics()){
            String databaseName = heuristic == Heuristic.DISJUNCTION ? "results.db" : "results_conjunction.db";
            persisters.put(heuristic, new ResultDatabasePersister(databasePath, databaseName));
        }
        new Experiment(true, persisters).runExperiment(experimentConfig);
    }

    public void runExperiment(ExperimentConfigurationIterator configIterator){
        Logger.info("Running Experiment...\n");
        int numberOfRepetitions = configIterator.getNumberOfRepetitions();
        while(configIterator.hasNext()){
            List<ExperimentIterationConfiguration> configBatch = configIterator.getNextConfigurationBatch();
            for (int i = 1; i <= numberOfRepetitions; i++) {
                this.performRepetition(configBatch, i);
            }
        }
    }

    private void performRepetition(List<ExperimentIterationConfiguration> configBatch, int repetition){
        Map<Heuristic, ResultPersister> necessary = this.heuristicsWithout(configBatch, repetition);
        ExperimentIterationConfiguration firstConfig = configBatch.getFirst();
        if (necessary.isEmpty()){
            Logger.info(String.format("Repetition %d not necessary, as its results already exist:\n%s", repetition, firstConfig));
            return;
        }
        configBatch.forEach(config -> config.setRepetition(repetition));
        for (int attempt = 0; attempt < MAX_SAMPLES; attempt++){
            // all random decisions of a repetition follow from this key
            Seeds.setRepetition(firstConfig.getDataset() + "|" + firstConfig.getInputConfiguration().getNumberOfVariants()
                    + "|" + repetition + "|" + attempt);
            try {
                this.processConfigBatch(configBatch, necessary);
                return;
            } catch (ExperimentException e){
                // try new sample if mistakes are not possible to introduce after many tries
                Logger.info("Sampling new variants: " + e.getMessage());
            }
        }
        throw new RuntimeException(String.format("No usable sample after %d attempts.", MAX_SAMPLES));
    }

    private Map<Heuristic, ResultPersister> heuristicsWithout(List<ExperimentIterationConfiguration> configBatch, int repetition){
        Map<Heuristic, ResultPersister> necessary = new EnumMap<>(Heuristic.class);
        this.persisters.forEach((heuristic, persister) -> {
            if (configBatch.stream().anyMatch(config -> persister.completedRepetitions(config) < repetition)){
                necessary.put(heuristic, persister);
            }
        });
        return necessary;
    }

    private void processConfigBatch(List<ExperimentIterationConfiguration> configBatch, Map<Heuristic, ResultPersister> persisters) {
        VevosFeatureSampler sampler = new VevosFeatureSampler();
        EccoVariantCommitterInterface committer = null;
        ExperimentIterationConfiguration firstConfig = configBatch.getFirst();
        try {
            if (this.sample) {
                sampler.sample(firstConfig);
            }
            this.pickBatchVariants(configBatch);
            committer = new EccoVariantCommitter(firstConfig);
            committer.commit();
            ExperimentRunnerInterface runner = new ExperimentRunner(committer.getRepository(), persisters);
            runner.performExperimentBatch(configBatch);
        } catch (ExperimentException e) {
            throw new ExperimentException(e);
        }  catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            if (committer != null) {
                committer.cleanUp();
            }
            if (this.sample) {
                sampler.cleanUp();
            }
        }
    }

    private void pickBatchVariants(List<ExperimentIterationConfiguration> configBatch){
        ExperimentIterationConfiguration firstConfig = configBatch.getFirst();
        firstConfig.pickVariants();
        configBatch.forEach(config -> config.setVariantPick(firstConfig.getVariantPick()));
    }
}
