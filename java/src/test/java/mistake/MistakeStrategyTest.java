package mistake;

import anon.ecco.experiment.mistake.strategy.MistakeStrategy;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.logic.LogicCondition;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

public class MistakeStrategyTest {

    @Test
    public void mistakeStrategyRemembersMistakes(){
        FeatureTrace firstTrace = mock(FeatureTrace.class);
        when(firstTrace.getProactiveCondition()).thenReturn(LogicCondition.of("sameCondition"));
        FeatureTrace secondTrace = mock(FeatureTrace.class);
        when(secondTrace.getProactiveCondition()).thenReturn(LogicCondition.of("sameCondition"));

        MistakeStrategy mistakeStrategyStub = new MistakeStrategy() {
            private int mistakesCreated = 0;
            @Override
            protected String createNewMistake(FeatureTrace trace) {
                String result;
                if (mistakesCreated == 0) {
                    result = "FirstFaultyCondition";
                } else {
                    result = "FurtherFaultyCondition";
                }
                this.mistakesCreated++;
                return result;
            }
        };

        mistakeStrategyStub.createMistake(firstTrace);
        mistakeStrategyStub.createMistake(secondTrace);

        verify(secondTrace).setProactiveCondition(LogicCondition.of("FirstFaultyCondition"));
    }
}
