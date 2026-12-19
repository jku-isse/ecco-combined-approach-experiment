package anon.ecco.experiment.mistake.strategy;

import at.jku.isse.ecco.logic.LogicCondition;
import anon.ecco.experiment.utils.Seeds;
import anon.ecco.experiment.utils.Conditions;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.repository.Repository;

import java.util.HashMap;
import java.util.Map;



public abstract class MistakeStrategy {

    private final Map<String, String> mistakeMap = new HashMap<>();


    public void createMistake(FeatureTrace trace){
        String correctCondition = Conditions.text(trace.getProactiveCondition());
        if (correctCondition == null){
            throw new RuntimeException("Mistake cannot be added to nonexistent proactive trace.");
        }
        String faultyCondition = this.mistakeMap.get(correctCondition);
        if (faultyCondition != null){
            trace.setProactiveCondition(LogicCondition.of(faultyCondition));
        } else {
            Seeds.select(this.getClass().getSimpleName(), correctCondition);
            faultyCondition = this.createNewMistake(trace);
            this.mistakeMap.put(correctCondition, faultyCondition);
        }
    }

    protected abstract String createNewMistake(FeatureTrace trace);

    public void init(Repository.Op repository){

    }
}
