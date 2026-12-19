package anon.ecco.experiment.runner;

import at.jku.isse.ecco.logic.LogicCondition;
import anon.ecco.experiment.utils.Conditions;
import java.util.*;

import anon.ecco.experiment.mistake.MistakeCreator;
import anon.ecco.experiment.mistake.MistakeException;
import anon.ecco.experiment.picker.ListPicker;
import anon.ecco.experiment.picker.MemoryListPicker;
import anon.ecco.experiment.utils.tracecollector.FeatureTraceCollector;
import anon.ecco.experiment.utils.vevos.GroundTruth;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.repository.Repository;
import at.jku.isse.ecco.storage.ser.featuretrace.SerFeatureTrace;
import at.jku.isse.ecco.tree.Node;

import java.util.*;

public class RepositoryPreparator {

    private final MistakeCreator mistakeCreator;
    private final ListPicker<FeatureTrace> listPicker;
    private Collection<FeatureTrace> allProactiveTraces;
    private int evaluableCount;
    private int keptCount;

    public int getEvaluableCount() { return this.evaluableCount; }

    public int getKeptCount() { return this.keptCount; }

    private Collection<FeatureTrace> nonEvaluableProactiveTraces;

    public RepositoryPreparator(MistakeCreator mistakeCreator,
                                MemoryListPicker<FeatureTrace> listPicker){
        this.mistakeCreator = mistakeCreator;
        this.listPicker = listPicker;
    }

    public void prepareRepository(Repository.Op repository,
                                  int featureTracePercentage,
                                  int mistakePercentage,
                                  GroundTruth groundTruth) throws MistakeException {
        FeatureTraceCollector collector = new FeatureTraceCollector(repository, groundTruth);
        this.allProactiveTraces = collector.getFeatureTraces();
        Collection<FeatureTrace> evaluableProactiveTraces = collector.getEvaluableTraces();
        this.nonEvaluableProactiveTraces = collector.getNonEvaluableTraces();
        Collection<FeatureTrace> keptProactiveTraces = this.keepFeatureTracePercentage(evaluableProactiveTraces, featureTracePercentage);
        this.evaluableCount = evaluableProactiveTraces.size();
        this.keptCount = (int) evaluableProactiveTraces.stream().filter(t -> ((Node.Op) t.getNode()).getFeatureTrace() == t).count();
        try {
            this.mistakeCreator.createMistakePercentage(repository, keptProactiveTraces, mistakePercentage);
        } catch (MistakeException e){
            this.undoPreparation();
            throw new MistakeException(e);
        }
        this.removeNonEvaluableTraces();
    }

    public void undoPreparation(){
        this.mistakeCreator.restoreOriginalConditions();
        this.restoreFeatureTraces(this.allProactiveTraces);
    }

    private Collection<FeatureTrace> keepFeatureTracePercentage(Collection<FeatureTrace> allProactiveTraces, int percentage) {
        if (percentage < 0 || percentage > 100){
            throw new RuntimeException(String.format("Percentage of feature traces is invalid (%d).", percentage));
        }
        List<FeatureTrace> remainingTraces = this.listPicker.pickPercentage(allProactiveTraces, percentage);
        // by identity: equal traces of different lines are different traces
        Set<FeatureTrace> remaining = Collections.newSetFromMap(new IdentityHashMap<>());
        remaining.addAll(remainingTraces);
        List<FeatureTrace> tracesToBeRemoved = allProactiveTraces.stream().filter(t -> !remaining.contains(t)).toList();
        tracesToBeRemoved.forEach(this::removeTrace);
        return remainingTraces;
    }

    private void removeNonEvaluableTraces(){
        this.nonEvaluableProactiveTraces.forEach(this::removeTrace);
    }

    private void removeTrace(FeatureTrace trace){
        FeatureTrace newTrace = new SerFeatureTrace(trace.getNode());
        newTrace.setRetroactiveCondition(LogicCondition.of(Conditions.text(trace.getRetroactiveCondition())));
        Node.Op node = (Node.Op) trace.getNode();
        node.setFeatureTrace(newTrace);
    }

    private void restoreFeatureTraces(Collection<FeatureTrace> traces){
        for (FeatureTrace featureTrace: traces){
            Node.Op node = (Node.Op) featureTrace.getNode();
            node.setFeatureTrace(featureTrace);
        }
    }
}
