package mistake.stubs;

import at.jku.isse.ecco.feature.Configuration;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.featuretrace.evaluation.EvaluationStrategy;
import at.jku.isse.ecco.logic.LogicCondition;
import at.jku.isse.ecco.tree.Node;
import at.jku.isse.ecco.util.Location;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;


/** A trace with a proactive condition that belongs to its own line of code. */
public class FeatureTraceStub implements FeatureTrace{

    private static int lines = 0;

    private final Node node = mock(Node.class);
    private LogicCondition proactiveCondition;

    public FeatureTraceStub(String proactiveCondition){
        this.proactiveCondition = LogicCondition.of(proactiveCondition);
        Location location = mock(Location.class);
        when(location.getStartLine()).thenReturn(++lines);
        when(this.node.<Location>getProperty("Location")).thenReturn(Optional.of(location));
    }

    public String getProactiveConditionText() { return this.proactiveCondition.text(); }

    @Override
    public boolean holds(Configuration configuration, EvaluationStrategy evaluationStrategy) { return false; }

    @Override
    public Node getNode() { return this.node; }

    @Override
    public void setNode(Node node) {}

    @Override
    public boolean containsProactiveCondition() { return this.proactiveCondition != null; }

    @Override
    public void setRetroactiveCondition(LogicCondition retroactiveCondition) {}

    @Override
    public void setProactiveCondition(String proactiveCondition) { this.proactiveCondition = LogicCondition.of(proactiveCondition); }

    @Override
    public void setProactiveCondition(LogicCondition proactiveCondition) { this.proactiveCondition = proactiveCondition; }

    @Override
    public void addProactiveCondition(LogicCondition proactiveCondition) {
        this.proactiveCondition = LogicCondition.or(this.proactiveCondition, proactiveCondition);
    }

    @Override
    public void removeProactiveCondition() { this.proactiveCondition = null; }

    @Override
    public void addRetroactiveCondition(LogicCondition retroactiveCondition) {}

    @Override
    public void buildProactiveConditionConjunction(String newCondition) {
        this.proactiveCondition = LogicCondition.and(this.proactiveCondition, LogicCondition.of(newCondition));
    }

    @Override
    public LogicCondition getProactiveCondition() { return this.proactiveCondition; }

    @Override
    public LogicCondition getRetroactiveCondition() { return null; }

    @Override
    public void fuseFeatureTrace(FeatureTrace featureTrace) {}

    @Override
    public LogicCondition getOverallCondition(EvaluationStrategy evaluationStrategy) { return null; }
}
