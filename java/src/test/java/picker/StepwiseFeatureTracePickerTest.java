package picker;

import anon.ecco.experiment.picker.featuretracepicker.StepwiseFeatureTracePicker;
import anon.ecco.experiment.utils.Seeds;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import mistake.stubs.FeatureTraceStub;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class StepwiseFeatureTracePickerTest {

    private static List<FeatureTrace> traces(){
        List<FeatureTrace> traces = new ArrayList<>();
        for (int i = 0; i < 200; i++){ traces.add(new FeatureTraceStub("A")); }
        return traces;
    }

    @Test
    public void largerPercentageContainsTheTracesOfSmallerOnes(){
        List<FeatureTrace> source = traces();
        StepwiseFeatureTracePicker picker = new StepwiseFeatureTracePicker();
        List<FeatureTrace> previous = List.of();
        for (int percentage : new int[]{0, 5, 10, 15, 20, 25}){
            List<FeatureTrace> picked = picker.pickPercentage(source, percentage);
            assertEquals(source.size() * percentage / 100, picked.size());
            for (FeatureTrace trace : previous){ assertTrue(picked.stream().anyMatch(p -> p == trace)); }
            previous = picked;
        }
    }

    @Test
    public void sameSeedPicksTheSameTraces(){
        List<FeatureTrace> source = traces();
        StepwiseFeatureTracePicker picker = new StepwiseFeatureTracePicker();
        Seeds.setRepetition("first");
        List<FeatureTrace> first = new ArrayList<>(picker.pickPercentage(source, 25));
        Seeds.setRepetition("second");
        List<FeatureTrace> second = new ArrayList<>(picker.pickPercentage(source, 25));
        Seeds.setRepetition("first");
        assertEquals(System.identityHashCode(first.getFirst()), System.identityHashCode(picker.pickPercentage(source, 25).getFirst()));
        assertNotEquals(first.stream().map(System::identityHashCode).toList(), second.stream().map(System::identityHashCode).toList());
    }
}
