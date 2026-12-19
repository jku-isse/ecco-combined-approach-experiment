package anon.ecco.experiment.picker.featuretracepicker;

import anon.ecco.experiment.picker.FeatureTraceMemoryListPicker;
import anon.ecco.experiment.utils.TraceKeys;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import java.util.*;

/** Picks traces randomly but step by step: a larger percentage contains the traces of every smaller one. */
public class StepwiseFeatureTracePicker implements FeatureTraceMemoryListPicker {
    private List<FeatureTrace> source;
    @Override
    public List<FeatureTrace> pickPercentage(Collection<FeatureTrace> source, int percentage) {
        return this.pickNumber(source, (source.size() * percentage) / 100);
    }
    @Override
    public List<FeatureTrace> pickNumber(Collection<FeatureTrace> source, int numberOfPicks) {
        this.source = new ArrayList<>(source);
        return TraceKeys.ranked(source, "trace").subList(0, numberOfPicks);
    }
    @Override
    public List<FeatureTrace> getSource() { return this.source; }
}
