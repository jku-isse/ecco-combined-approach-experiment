package anon.ecco.experiment.mistake;

import at.jku.isse.ecco.logic.LogicCondition;
import anon.ecco.experiment.utils.TraceKeys;
import anon.ecco.experiment.utils.Conditions;
import anon.ecco.experiment.mistake.strategy.MistakeStrategy;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.repository.Repository;

import java.util.*;

public class MistakeCreator {

    private final MistakeStrategy mistakeStrategy;

    private Map<FeatureTrace, String> originalConditions;

    public MistakeCreator(MistakeStrategy mistakeStrategy) {
        this.mistakeStrategy = mistakeStrategy;
    }

    public void createMistakePercentage(Repository.Op repository,
                                        Collection<FeatureTrace> featureTraces,
                                        int percentage){
        // return the number of mistakes that are missing to reach the given percentage
        int mistakesCreated = 0;
        this.originalConditions = new IdentityHashMap<>();
        this.mistakeStrategy.init(repository);
        if (percentage < 0 || percentage > 100){
            throw new RuntimeException(String.format("Percentage of feature traces is invalid (%d).", percentage));
        }
        int noOfMistakes = (featureTraces.size() * percentage) / 100;
        // a higher percentage contains the wrong traces of every lower one
        List<FeatureTrace> featureTraceList = TraceKeys.ranked(featureTraces, "mistake");
        Iterator<FeatureTrace> iterator = featureTraceList.stream().iterator();
        int attempts = noOfMistakes;

        for (int i = 1; i <= attempts; i++){
            if (!iterator.hasNext()){
                throw new MistakeException(String.format("Failed to create enough mistakes. Missing %d",
                        noOfMistakes - mistakesCreated));
            }
            FeatureTrace trace = iterator.next();
            String originalCondition = Conditions.text(trace.getProactiveCondition());
            if (!this.attemptMistake(trace)){
                attempts++;
            } else {
                this.originalConditions.put(trace, originalCondition);
                mistakesCreated++;
            }
        }
    }

    public void restoreOriginalConditions(){
        for (FeatureTrace trace : this.originalConditions.keySet()){
            String originalCondition = this.originalConditions.get(trace);
            trace.setProactiveCondition(LogicCondition.of(originalCondition));
        }
    }

    private boolean attemptMistake(FeatureTrace trace){
        try{
            this.mistakeStrategy.createMistake(trace);
            return true;
        } catch (Exception e){
            return false;
        }
    }

    public Collection<FeatureTrace> getFaultyTraces(){
        return this.originalConditions.keySet();
    }
}
