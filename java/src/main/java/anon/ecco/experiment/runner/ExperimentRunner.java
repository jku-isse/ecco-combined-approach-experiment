package anon.ecco.experiment.runner;

import anon.ecco.experiment.config.Boosting;
import anon.ecco.experiment.config.ExperimentIterationConfiguration;
import anon.ecco.experiment.exception.ExperimentException;
import anon.ecco.experiment.mistake.MistakeCreator;
import anon.ecco.experiment.mistake.MistakeException;
import anon.ecco.experiment.result.AssignmentPowerset;
import anon.ecco.experiment.result.EvaluationVisitor;
import anon.ecco.experiment.result.Result;
import anon.ecco.experiment.result.persister.ResultPersister;
import anon.ecco.experiment.runner.ConditionStrategies.Heuristic;
import anon.ecco.experiment.utils.LiteralCleanUpVisitor;
import anon.ecco.experiment.utils.Seeds;
import anon.ecco.experiment.utils.vevos.GroundTruth;
import at.jku.isse.ecco.feature.Feature;
import at.jku.isse.ecco.logic.LogicCondition;
import at.jku.isse.ecco.maintree.building.MainTreeBuildingStrategy;
import at.jku.isse.ecco.repository.Repository;
import at.jku.isse.ecco.storage.ser.maintree.SerAssociationMerger;
import at.jku.isse.ecco.storage.ser.maintree.SerBoostedAssociationMerger;
import org.logicng.datastructures.Assignment;
import org.tinylog.Logger;

import java.util.*;


public class ExperimentRunner implements ExperimentRunnerInterface {

    private static final int MAX_TRIES = 10;

    private record Outcome(Heuristic heuristic, Result result, ExperimentIterationConfiguration config, boolean boost) {}

    private final Repository.Op repository;
    private final Map<Heuristic, ResultPersister> persisters;
    private final Map<Heuristic, Map<String, LogicCondition>> conditions = new EnumMap<>(Heuristic.class);

    public ExperimentRunner(Repository.Op repository, ResultPersister persister){
        this(repository, Map.of(Heuristic.DISJUNCTION, persister));
    }

    public ExperimentRunner(Repository.Op repository, Map<Heuristic, ResultPersister> persisters){
        this.repository = repository;
        this.persisters = new EnumMap<>(persisters);
        for (Heuristic heuristic : this.persisters.keySet()){
            this.conditions.put(heuristic, ConditionStrategies.conditions(repository.getAssociations(), heuristic));
        }
    }

    @Override
    public void performExperimentIteration(ExperimentIterationConfiguration config){
        this.performExperimentBatch(List.of(config));
    }

    @Override
    public void performExperimentBatch(List<ExperimentIterationConfiguration> configs){
        for (int traceTry = 0; traceTry < MAX_TRIES; traceTry++){
            Seeds.setTraceTry(traceTry);
            try {
                this.persist(this.evaluate(configs));
                return;
            } catch (MistakeException e){
                Logger.info(String.format("Picking other traces after %d tries: %s", traceTry + 1, e.getMessage()));
            }
        }
        throw new ExperimentException(String.format("Introducing mistakes failed after %d tries.", MAX_TRIES));
    }

    private void persist(List<Outcome> outcomes){
        this.persisters.forEach((heuristic, persister) -> persister.persistTogether(() -> outcomes.stream()
                .filter(outcome -> outcome.heuristic() == heuristic)
                .forEach(outcome -> persister.persist(outcome.result(), outcome.config(), outcome.boost()))));
    }

    private List<Outcome> evaluate(List<ExperimentIterationConfiguration> configs){
        ExperimentIterationConfiguration first = configs.getFirst();
        List<String> features = first.getVevosConfiguration().gatherSampledFeatures();
        GroundTruth groundTruth = new GroundTruth(first.getVevosConfiguration().getVariantsBaseDir());
        Collection<Assignment> assignments = AssignmentPowerset.getAssignmentPowerset(features);
        LiteralCleanUpVisitor literalCleanUp = new LiteralCleanUpVisitor(this.literalNames(first));
        Map<String, int[]> counts = new HashMap<>();
        List<Outcome> outcomes = new ArrayList<>();

        for (ExperimentIterationConfiguration config : configs){
            Logger.info("Running Experiment Iteration:\n" + config);
            MistakeCreator mistakeCreator = new MistakeCreator(config.getInputConfiguration().getMistakeStrategy(features));
            RepositoryPreparator preparator = new RepositoryPreparator(mistakeCreator, config.getEvaluationConfiguration().getListPicker());
            this.repository.setMaintreeBuildingStrategy(this.buildingStrategy(this.conditions.keySet().iterator().next(), false));
            preparator.prepareRepository(this.repository, config.getInputConfiguration().getFeatureTracePercentage(),
                    config.getInputConfiguration().getMistakePercentage(), groundTruth);

            for (Heuristic heuristic : this.conditions.keySet()){
                for (boolean boost : boostings(config.getEvaluationConfiguration().getBoosting())){
                    this.repository.setMaintreeBuildingStrategy(this.buildingStrategy(heuristic, boost));
                    this.repository.buildMainTree();
                    this.repository.getMainTree().traverse(literalCleanUp);
                    EvaluationVisitor visitor = new EvaluationVisitor(assignments, groundTruth, config.getEvaluationConfiguration().getEvaluationStrategy(), counts);
                    this.repository.getMainTree().traverse(visitor);
                    outcomes.add(new Outcome(heuristic, visitor.getTotal(), config, boost));
                }
            }
            preparator.undoPreparation();
        }
        return outcomes;
    }

    private MainTreeBuildingStrategy buildingStrategy(Heuristic heuristic, boolean boost){
        MainTreeBuildingStrategy strategy = boost ? new SerBoostedAssociationMerger() : new SerAssociationMerger();
        return ConditionStrategies.unchecked(strategy, this.conditions.get(heuristic));
    }

    private static List<Boolean> boostings(Boosting boosting){
        return switch (boosting) {
            case DISABLED -> List.of(false);
            case ENABLED -> List.of(true);
            case BOTH -> List.of(false, true);
        };
    }

    private Map<String, String> literalNames(ExperimentIterationConfiguration config){
        // necessary for when there are features in the ground-truth without revision-ID
        Map<String, String> literalNames = new TreeMap<>();
        for (String groundTruthName : config.getVevosConfiguration().gatherSampledFeaturesIncludingBase()){
            Collection<Feature> features = this.repository.getFeaturesByName(groundTruthName);
            if (!features.isEmpty()){
                literalNames.put(groundTruthName, features.iterator().next().getLatestRevision().getLogicLiteralRepresentation());
            }
        }
        return literalNames;
    }
}
