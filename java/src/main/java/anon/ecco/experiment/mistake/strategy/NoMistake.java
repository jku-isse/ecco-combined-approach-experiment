package anon.ecco.experiment.mistake.strategy;

import anon.ecco.experiment.utils.Conditions;
import at.jku.isse.ecco.featuretrace.FeatureTrace;


public class NoMistake extends MistakeStrategy {
    @Override
    public String createNewMistake(FeatureTrace trace) {
        return Conditions.text(trace.getProactiveCondition());
    }

    @Override
    public String toString(){
        return "NoMistake";
    }
}
