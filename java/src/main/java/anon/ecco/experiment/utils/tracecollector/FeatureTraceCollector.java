package anon.ecco.experiment.utils.tracecollector;

import anon.ecco.experiment.utils.Conditions;
import at.jku.isse.ecco.core.Association;
import anon.ecco.experiment.utils.vevos.GroundTruth;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.repository.Repository;
import at.jku.isse.ecco.tree.Node;
import at.jku.isse.ecco.util.Location;
import org.logicng.formulas.Formula;

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

public class FeatureTraceCollector implements Node.Op.NodeVisitor {

    private final List<FeatureTrace> featureTraces = new LinkedList<>();
    private final List<FeatureTrace> evaluableTraces = new LinkedList<>();
    private final GroundTruth groundTruth;

    public FeatureTraceCollector(Repository.Op repository, GroundTruth groundTruth){
        this.groundTruth = groundTruth;
        this.collectAssociationTraces(repository);
    }

    @Override
    public void visit(Node.Op node) {
        if (this.nodeIsValid(node)) {
            this.featureTraces.add(node.getFeatureTrace());
        } else {
            return;
        }

        if (this.nodeIsEvaluable(node)){
            this.evaluableTraces.add(node.getFeatureTrace());
        }
    }

    private boolean nodeIsValid(Node.Op node){
        if (!node.isUnique()){ return false; }
        FeatureTrace featureTrace = node.getFeatureTrace();
        if (featureTrace == null) { return false; }
        if (!featureTrace.containsProactiveCondition()) {return false;}
        return true;
    }

    private boolean nodeIsEvaluable(Node.Op node){
        Optional<Location> optionalLocation = node.getProperty("Location");
        if (optionalLocation.isEmpty()){ return false; }
        if (String.valueOf(node.getArtifact()).isBlank()){ return false; }
        Location location = optionalLocation.get();
        Formula groundTruthFormula = this.groundTruth.getCondition(location);
        if (groundTruthFormula.toString().equals("$true")){ return false; }
        // A trace whose own condition is just true names no feature (ECCO joined the conditions of
        // identical lines, X and ~X), so there is nothing to pick or to make wrong.
        if ("$true".equals(Conditions.text(node.getFeatureTrace().getProactiveCondition()))){ return false; }
        return true;
    }

    private void collectAssociationTraces(Repository.Op repository){
        Collection<Association.Op> associations = (Collection<Association.Op>) repository.getAssociations();
        for (Association.Op association : associations){
            association.getRootNode().traverse(this);
        }
    }

    public List<FeatureTrace> getFeatureTraces(){
        return this.featureTraces;
    }

    public List<FeatureTrace> getEvaluableTraces(){
        return this.evaluableTraces;
    }

    public List<FeatureTrace> getNonEvaluableTraces(){
        java.util.Set<FeatureTrace> evaluable = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        evaluable.addAll(this.evaluableTraces);
        return this.featureTraces.stream().filter(trace -> !evaluable.contains(trace)).toList();
    }
}
