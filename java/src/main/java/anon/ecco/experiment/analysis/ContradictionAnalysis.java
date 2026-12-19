package anon.ecco.experiment.analysis;

import anon.ecco.experiment.committer.EccoVariantCommitter;
import anon.ecco.experiment.config.ExperimentConfigurationIterator;
import anon.ecco.experiment.config.ExperimentIterationConfiguration;
import anon.ecco.experiment.mistake.MistakeCreator;
import anon.ecco.experiment.mistake.strategy.NoMistake;
import anon.ecco.experiment.result.AssignmentPowerset;
import anon.ecco.experiment.result.EvaluationVisitor;
import anon.ecco.experiment.result.Result;
import anon.ecco.experiment.runner.ConditionStrategies;
import anon.ecco.experiment.runner.ConditionStrategies.Heuristic;
import anon.ecco.experiment.runner.RepositoryPreparator;
import anon.ecco.experiment.sample.VevosFeatureSampler;
import anon.ecco.experiment.utils.LiteralCleanUpVisitor;
import anon.ecco.experiment.utils.Seeds;
import anon.ecco.experiment.utils.resource.ResourceUtils;
import anon.ecco.experiment.utils.vevos.GroundTruth;
import at.jku.isse.ecco.core.Association;
import at.jku.isse.ecco.feature.Feature;
import at.jku.isse.ecco.logic.LogicCondition;
import at.jku.isse.ecco.maintree.building.BoostConditionVisitor;
import at.jku.isse.ecco.maintree.building.BoostVisitor;
import at.jku.isse.ecco.repository.Repository;
import at.jku.isse.ecco.tree.Node;
import at.jku.isse.ecco.tree.RetroactiveConditionSetterVisitor;
import org.logicng.datastructures.Assignment;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.*;

/**
 * Examines why the quality can drop when more correct traces are added (disjunctions, with boosting).
 * Uses the same variants and traces as the experiment, but evaluates every association separately.
 * <p>
 * Arguments: properties file, target file (tab-separated), first and last repetition.
 * Columns: dataset, variants, repetition, trace percentage, number of associations with propagated and with
 * contradicting traces, TP, FP, TN, FN, and compared with the previous percentage: TP and FP if the associations
 * whose traces became contradicting had kept their previous result, and TP and FP if the associations whose traces
 * were propagated for the first time had kept it.
 */
public class ContradictionAnalysis {

    private enum Status { NO_TRACES, PROPAGATED, CONTRADICTING }

    private record Part(Status status, Result result) {}

    public static void main(String[] args) throws Exception {
        Path samples = ResourceUtils.getResourceFolderPath("sample");
        ExperimentConfigurationIterator iterator = new ExperimentConfigurationIterator(args[0], samples);
        try (PrintWriter out = new PrintWriter(args[1])) {
            while (iterator.hasNext()){
                List<ExperimentIterationConfiguration> batch = iterator.getNextConfigurationBatch().stream()
                        .filter(config -> config.getInputConfiguration().getMistakePercentage() == 0).toList();
                for (int repetition = Integer.parseInt(args[2]); repetition <= Integer.parseInt(args[3]); repetition++){
                    analyze(batch, repetition, out);
                    out.flush();
                }
            }
        }
    }

    private static void analyze(List<ExperimentIterationConfiguration> batch, int repetition, PrintWriter out) throws Exception {
        ExperimentIterationConfiguration first = batch.getFirst();
        String scenario = first.getDataset() + "|" + first.getInputConfiguration().getNumberOfVariants() + "|" + repetition;
        Seeds.setRepetition(scenario + "|0");
        Seeds.setTraceTry(0);
        VevosFeatureSampler sampler = new VevosFeatureSampler();
        EccoVariantCommitter committer = null;
        try {
            sampler.sample(first);
            first.pickVariants();
            committer = new EccoVariantCommitter(first);
            committer.commit();
            Repository.Op repository = committer.getRepository();

            List<String> features = first.getVevosConfiguration().gatherSampledFeatures();
            GroundTruth groundTruth = new GroundTruth(first.getVevosConfiguration().getVariantsBaseDir());
            Collection<Assignment> assignments = AssignmentPowerset.getAssignmentPowerset(features);
            Map<String, LogicCondition> conditions = ConditionStrategies.conditions(repository.getAssociations(), Heuristic.DISJUNCTION);
            Map<String, String> names = new TreeMap<>();
            for (String name : first.getVevosConfiguration().gatherSampledFeaturesIncludingBase()){
                Collection<Feature> found = repository.getFeaturesByName(name);
                if (!found.isEmpty()){ names.put(name, found.iterator().next().getLatestRevision().getLogicLiteralRepresentation()); }
            }
            LiteralCleanUpVisitor cleanUp = new LiteralCleanUpVisitor(names);
            Map<String, int[]> counts = new HashMap<>();

            Map<String, Part> previous = null;
            for (ExperimentIterationConfiguration config : batch){
                RepositoryPreparator preparator = new RepositoryPreparator(new MistakeCreator(new NoMistake()), config.getEvaluationConfiguration().getListPicker());
                int percentage = config.getInputConfiguration().getFeatureTracePercentage();
                preparator.prepareRepository(repository, percentage, 0, groundTruth);
                Map<String, Part> parts = new LinkedHashMap<>();
                for (Association association : repository.getAssociations()){
                    Node.Op tree = ((Node.Op) association.getRootNode()).copyTree(true);
                    tree.traverse(new RetroactiveConditionSetterVisitor(conditions.get(association.getId())));
                    BoostConditionVisitor boost = new BoostConditionVisitor();
                    boolean[] traces = new boolean[1];
                    tree.traverse(boost);
                    tree.traverse((Node.Op node) -> traces[0] |= node.getFeatureTrace() != null && node.getFeatureTrace().containsProactiveCondition());
                    if (boost.isBoostPossible()){ tree.traverse(new BoostVisitor(boost.getBoostCondition())); }
                    tree.traverse(cleanUp);
                    EvaluationVisitor evaluation = new EvaluationVisitor(assignments, groundTruth, config.getEvaluationConfiguration().getEvaluationStrategy(), counts);
                    tree.traverse((Node.Op node) -> { if (node.isUnique()){ evaluation.visit(node); } });
                    Status status = boost.isBoostPossible() ? Status.PROPAGATED : traces[0] ? Status.CONTRADICTING : Status.NO_TRACES;
                    parts.put(association.getId(), new Part(status, evaluation.getTotal()));
                }
                preparator.undoPreparation();

                int[] total = new int[4], keptContradicting = new int[2], keptPropagated = new int[2];
                for (Map.Entry<String, Part> entry : parts.entrySet()){
                    Part part = entry.getValue();
                    Part before = previous == null ? part : previous.get(entry.getKey());
                    Result result = part.result();
                    total[0] += result.getTp(); total[1] += result.getFp(); total[2] += result.getTn(); total[3] += result.getFn();
                    Result ifNotContradicting = part.status() == Status.CONTRADICTING && before.status() != Status.CONTRADICTING ? before.result() : result;
                    Result ifNotPropagated = part.status() == Status.PROPAGATED && before.status() == Status.NO_TRACES ? before.result() : result;
                    keptContradicting[0] += ifNotContradicting.getTp(); keptContradicting[1] += ifNotContradicting.getFp();
                    keptPropagated[0] += ifNotPropagated.getTp(); keptPropagated[1] += ifNotPropagated.getFp();
                }
                out.println(String.join("\t", scenario.replace('|', '\t'), "" + percentage,
                        "" + parts.values().stream().filter(p -> p.status() == Status.PROPAGATED).count(),
                        "" + parts.values().stream().filter(p -> p.status() == Status.CONTRADICTING).count(),
                        "" + total[0], "" + total[1], "" + total[2], "" + total[3],
                        "" + keptContradicting[0], "" + keptContradicting[1], "" + keptPropagated[0], "" + keptPropagated[1]));
                previous = parts;
            }
        } finally {
            if (committer != null){ committer.cleanUp(); }
            sampler.cleanUp();
        }
    }
}
