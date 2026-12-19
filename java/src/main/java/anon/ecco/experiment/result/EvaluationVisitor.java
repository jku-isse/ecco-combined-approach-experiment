package anon.ecco.experiment.result;

import at.jku.isse.ecco.logic.LogicUtils;
import at.jku.isse.ecco.featuretrace.evaluation.EvaluationStrategy;
import at.jku.isse.ecco.tree.Node;
import at.jku.isse.ecco.util.Location;
import org.logicng.datastructures.Assignment;
import org.logicng.formulas.Formula;
import anon.ecco.experiment.utils.vevos.GroundTruth;

import java.util.Collection;
import java.util.LinkedList;
import java.util.Optional;


public class EvaluationVisitor implements Node.Op.NodeVisitor {

    private final Collection<Assignment> assignments;
    private final EvaluationStrategy evaluationStrategy;
    private final GroundTruth groundTruth;
    // confusion counts by (traced condition, ground truth): many lines share both
    private final java.util.Map<String, int[]> counts;
    private final Result total = new Result();

    public EvaluationVisitor(Collection<Assignment> assignments,
                             GroundTruth groundTruth,
                             EvaluationStrategy evaluationStrategy,
                             java.util.Map<String, int[]> counts) {
        this.counts = counts;
        this.assignments = assignments;
        this.evaluationStrategy = evaluationStrategy;
        this.groundTruth = groundTruth;
    }

    @Override
    public void visit(Node.Op node) {
        Optional<Location> optionalLocation = node.getProperty("Location");
        // ignore nodes without line numbers (like plugin-node, directories etc.)
        if (optionalLocation.isEmpty()){ return; }
        // ECCO records empty lines; they carry no information and are not evaluated
        if (String.valueOf(node.getArtifact()).isBlank()){ return; }
        Location location = optionalLocation.get();
        Formula groundTruth = this.getGroundTruth(location);

        // ignore "BASE"-ground-truths
        if (groundTruth.toString().equals("$true")){ return; }

        String resultConditionString = node.getFeatureTrace().getOverallCondition(this.evaluationStrategy).text();
        int[] count = this.counts.computeIfAbsent(resultConditionString + "\n" + groundTruth, k -> {
            Result single = new Result();
            single.updateResult(LogicUtils.parseString(resultConditionString), groundTruth, this.assignments);
            return new int[]{single.getTp(), single.getFp(), single.getTn(), single.getFn()};
        });
        this.total.add(count);
    }

    private Formula getGroundTruth(Location location){
        return this.groundTruth.getCondition(location);
    }

    public Result getTotal(){
        this.total.computeMetrics();
        return this.total;
    }
}
