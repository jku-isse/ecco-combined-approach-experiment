package mistake;

import anon.ecco.experiment.mistake.strategy.*;
import anon.ecco.experiment.mistake.MistakeCreator;
import anon.ecco.experiment.mistake.MistakeException;
import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.logic.LogicUtils;
import at.jku.isse.ecco.logic.FormulaFactoryProvider;
import at.jku.isse.ecco.repository.Repository;
import mistake.stubs.FeatureTraceStub;
import org.junit.jupiter.api.Test;
import org.logicng.formulas.Formula;
import org.mockito.Mock;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;


public class MistakeCreatorTest {

    String FAULTY_CONDITION = "FAULTY";
    String CORRECT_CONDITION = "CORRECT";
    String DIFFERENT_CORRECT_CONDITION = "DIFFERENT_CORRECT";

    @Mock
    Repository.Op repositoryMock;

    MistakeStrategy mistakeStrategyStub = new MistakeStrategy() {
        @Override
        protected String createNewMistake(FeatureTrace trace) {
            trace.setProactiveCondition(FAULTY_CONDITION);
            return FAULTY_CONDITION;
        }
    };

    @Test
    public void originalConditionsAreRestored(){
        FeatureTrace firstTrace = new FeatureTraceStub(CORRECT_CONDITION);
        FeatureTrace secondTrace = new FeatureTraceStub(CORRECT_CONDITION);
        Collection<FeatureTrace> traceCollection = new ArrayList<>(2);
        traceCollection.add(firstTrace);
        traceCollection.add(secondTrace);

        MistakeCreator mistakeCreator = new MistakeCreator(mistakeStrategyStub);
        mistakeCreator.createMistakePercentage(repositoryMock, traceCollection, 100);
        mistakeCreator.restoreOriginalConditions();

        assertEquals(2, traceCollection.stream().filter(trace -> trace.getProactiveCondition().text().equals(CORRECT_CONDITION)).toList().size());
    }

    @Test
    public void originalConditionsAreRestoredForSameMistakesAndDifferentOriginalConditions(){
        FeatureTrace firstTrace = new FeatureTraceStub(CORRECT_CONDITION);
        FeatureTrace secondTrace = new FeatureTraceStub(DIFFERENT_CORRECT_CONDITION);
        Collection<FeatureTrace> traceCollection = new ArrayList<>(2);
        traceCollection.add(firstTrace);
        traceCollection.add(secondTrace);

        MistakeCreator mistakeCreator = new MistakeCreator(mistakeStrategyStub);
        mistakeCreator.createMistakePercentage(repositoryMock, traceCollection, 100);
        mistakeCreator.restoreOriginalConditions();

        assertEquals(CORRECT_CONDITION, firstTrace.getProactiveCondition().text());
        assertEquals(DIFFERENT_CORRECT_CONDITION, secondTrace.getProactiveCondition().text());
    }

    @Test
    public void formulaSyntaxTest(){
        Formula simpleFormula = LogicUtils.parseString("A");
        System.out.println(simpleFormula.toString());

        Formula conjunction = LogicUtils.parseString("A & B");
        System.out.println(conjunction.toString());

        Formula disjunction = LogicUtils.parseString("A | B");
        System.out.println(disjunction.toString());

        Formula negation = LogicUtils.parseString("~A");
        System.out.println(negation.toString());

        Formula tautology = LogicUtils.parseString("$true");
        System.out.println(tautology.toString());
    }

    @Test
    public void formulaConjunctionTest(){
        Formula disjunction = LogicUtils.parseString("A | B");
        Formula simpleFormula = LogicUtils.parseString("C");
        Formula conjunction = FormulaFactoryProvider.getFormulaFactory().and(disjunction, simpleFormula);
        System.out.println(conjunction);
    }


    @Test
    public void swappedConditionSwapsCondition(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A | B");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        Repository.Op repo = mockRepository(traceCollection);

        SwappedCondition swappedCondition = new SwappedCondition();
        swappedCondition.init(repo);

        swappedCondition.createMistake(trace1);
        assertNotEquals("A & B", trace1.getProactiveCondition().text());
    }

    @Test
    public void swappedConditionCantSwapIfAllConditionsAreTheSame(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        Repository.Op repo = mockRepository(traceCollection);

        SwappedCondition swappedCondition = new SwappedCondition();
        swappedCondition.init(repo);

        assertThrows(RuntimeException.class, () -> swappedCondition.createMistake(trace1));
    }

    @Test
    public void swappedConditionThrowsExceptionWhenTryingToCreateMistakeWithoutInit(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        SwappedCondition swappedCondition = new SwappedCondition();
        assertThrows(RuntimeException.class, () -> swappedCondition.createMistake(trace1));
    }


    @Test
    public void erroneousConjunctionCreatesBiggerConjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        String[] features = {"A", "B", "C"};
        ErroneousConjunction erroneousConjunction = new ErroneousConjunction(List.of(features));
        erroneousConjunction.init(null);
        erroneousConjunction.createMistake(trace1);
        assertEquals("A & B & C", trace1.getProactiveCondition().text());
    }

    @Test
    public void erroneousConjunctionCreatesConjunctionFromDisjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A | B");
        String[] features = {"A", "B", "C"};
        ErroneousConjunction erroneousConjunction = new ErroneousConjunction(List.of(features));
        erroneousConjunction.init(null);
        erroneousConjunction.createMistake(trace1);
        assertEquals("(A | B) & C", trace1.getProactiveCondition().text());
    }

    @Test
    public void erroneousConjunctionWorksWithoutInit(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("~A");
        String[] features = {"A", "B"};
        ErroneousConjunction erroneousConjunction = new ErroneousConjunction(List.of(features));
        erroneousConjunction.createMistake(trace1);
        assertEquals("~A & B", trace1.getProactiveCondition().text());
    }

    @Test
    public void erroneousConjunctionThrowsExceptionIfThereAreNotEnoughFeatures(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A | B");
        String[] features = {"A", "B"};
        ErroneousConjunction erroneousConjunction = new ErroneousConjunction(List.of(features));
        erroneousConjunction.init(null);
        assertThrows(RuntimeException.class, () -> erroneousConjunction.createMistake(trace1));
    }

    @Test
    public void swappedFeatureSwapsFeature(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        String[] features = {"A", "B"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        swappedFeature.init(null);
        swappedFeature.createMistake(trace1);
        assertEquals("B", trace1.getProactiveCondition().text());
    }

    @Test
    public void swappedFeatureSwapsFeatureInNegation(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("~A");
        String[] features = {"A", "B"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        swappedFeature.init(null);
        swappedFeature.createMistake(trace1);
        assertEquals("~B", trace1.getProactiveCondition().text());
    }

    @Test
    public void swappedFeatureWorksWithoutInit(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        String[] features = {"A", "B", "C"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        swappedFeature.createMistake(trace1);
        assertTrue(trace1.getProactiveCondition().text().equals("C & B") || trace1.getProactiveCondition().text().equals("A & C"));
    }

    @Test
    public void swappedFeatureThrowsExceptionIfThereAreNoOtherFeatures(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        String[] features = {"A", "B"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        assertThrows(RuntimeException.class, () -> swappedFeature.createMistake(trace1));
    }

    @Test
    public void swappedFeatureThrowsExceptionIfThereAreNoFeaturesInTheCondition(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("$true");
        String[] features = {"A", "B"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        assertThrows(RuntimeException.class, () -> swappedFeature.createMistake(trace1));
    }

    @Test
    public void swappedOperatorSwapsConjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        SwappedOperator swappedOperator = new SwappedOperator();
        swappedOperator.init(null);
        swappedOperator.createMistake(trace1);
        assertEquals("A | B", trace1.getProactiveCondition().text());
    }

    @Test
    public void swappedOperatorSwapsDisjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A | B");
        SwappedOperator swappedOperator = new SwappedOperator();
        swappedOperator.init(null);
        swappedOperator.createMistake(trace1);
        assertEquals("A & B", trace1.getProactiveCondition().text());
    }

    @Test
    public void swappedOperatorWorksWithoutInit(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A | B | C");
        SwappedOperator swappedOperator = new SwappedOperator();
        swappedOperator.createMistake(trace1);
        assertEquals("A & B | C", trace1.getProactiveCondition().text());
    }

    @Test
    public void swappedOperatorThrowsExceptionWhenThereAreNoOperators(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("~A");
        SwappedOperator swappedOperator = new SwappedOperator();
        assertThrows(RuntimeException.class, () -> swappedOperator.createMistake(trace1));
    }

    @Test
    public void missingConjunctionRemovesConjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        MissingConjunction missingConjunction = new MissingConjunction();
        missingConjunction.init(null);
        missingConjunction.createMistake(trace1);
        assertTrue(trace1.getProactiveCondition().text().equals("A & $true") || trace1.getProactiveCondition().text().equals("$true & B"));
    }

    @Test
    public void missingConjunctionWorksWithoutInit(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B");
        MissingConjunction missingConjunction = new MissingConjunction();
        missingConjunction.createMistake(trace1);
        assertTrue(trace1.getProactiveCondition().text().equals("A & $true") || trace1.getProactiveCondition().text().equals("$true & B"));
    }

    @Test
    public void missingConjunctionThrowsExceptionForNegation(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & ~B");
        MissingConjunction missingConjunction = new MissingConjunction();
        missingConjunction.init(null);
        assertThrows(RuntimeException.class, () -> missingConjunction.createMistake(trace1));
    }

    @Test
    public void missingConjunctionThrowsExceptionForDisjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A & B | C");
        MissingConjunction missingConjunction = new MissingConjunction();
        missingConjunction.init(null);
        assertThrows(RuntimeException.class, () -> missingConjunction.createMistake(trace1));
    }

    @Test
    public void missingConjunctionThrowsExceptionForMissingConjunction(){
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A | C");
        MissingConjunction missingConjunction = new MissingConjunction();
        missingConjunction.init(null);
        assertThrows(RuntimeException.class, () -> missingConjunction.createMistake(trace1));
    }

    @Test
    public void mistakeCreatorCreatesCorrectPercentage() {
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace4 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace5 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        traceCollection.add(trace4);
        traceCollection.add(trace5);
        Repository.Op repo = mockRepository(traceCollection);
        String[] features = {"A", "B"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        MistakeCreator mistakeCreator = new MistakeCreator(swappedFeature);
        mistakeCreator.createMistakePercentage(repo, repo.getFeatureTraces(), 40);

        Collection<String> conditions = repo.getFeatureTraces().stream().map(trace -> trace.getProactiveCondition().text()).toList();
        int unchanged = (int) conditions.stream().filter(s -> s.equals("A")).count();
        int changed = (int) conditions.stream().filter(s -> s.equals("B")).count();
        assertEquals(3, unchanged);
        assertEquals(2, changed);
    }

    @Test
    public void mistakeCreatorRoundsDown() {
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace4 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace5 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        traceCollection.add(trace4);
        traceCollection.add(trace5);
        Repository.Op repo = mockRepository(traceCollection);
        String[] features = {"A", "B"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        MistakeCreator mistakeCreator = new MistakeCreator(swappedFeature);
        mistakeCreator.createMistakePercentage(repo, repo.getFeatureTraces(), 70);

        Collection<String> conditions = repo.getFeatureTraces().stream().map(trace -> trace.getProactiveCondition().text()).toList();
        int unchanged = (int) conditions.stream().filter(s -> s.equals("A")).count();
        int changed = (int) conditions.stream().filter(s -> s.equals("B")).count();
        assertEquals(2, unchanged);
        assertEquals(3, changed);
    }

    @Test
    public void mistakeCreatorThrowsExceptionIfPercentageIsNotPossible() {
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace4 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace5 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        traceCollection.add(trace4);
        traceCollection.add(trace5);
        Repository.Op repo = mockRepository(traceCollection);
        String[] features = {"A"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        MistakeCreator mistakeCreator = new MistakeCreator(swappedFeature);
        assertThrows(MistakeException.class, () -> mistakeCreator.createMistakePercentage(repo, repo.getFeatureTraces(), 20));
    }

    @Test
    public void mistakeCreatorThrowsExceptionIfPercentageSmallerZero() {
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace4 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace5 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        traceCollection.add(trace4);
        traceCollection.add(trace5);
        Repository.Op repo = mockRepository(traceCollection);
        String[] features = {"A"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        MistakeCreator mistakeCreator = new MistakeCreator(swappedFeature);
        assertThrows(RuntimeException.class, () -> mistakeCreator.createMistakePercentage(repo, repo.getFeatureTraces(), -20));
    }

    @Test
    public void mistakeCreatorThrowsExceptionIfPercentageBiggerHundred() {
        mistake.MistakeCreatorTest.MockFeatureTrace trace1 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace2 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace3 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace4 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        mistake.MistakeCreatorTest.MockFeatureTrace trace5 = new mistake.MistakeCreatorTest.MockFeatureTrace("A");
        Collection<FeatureTrace> traceCollection = new LinkedList<>();
        traceCollection.add(trace1);
        traceCollection.add(trace2);
        traceCollection.add(trace3);
        traceCollection.add(trace4);
        traceCollection.add(trace5);
        Repository.Op repo = mockRepository(traceCollection);
        String[] features = {"A"};
        SwappedFeature swappedFeature = new SwappedFeature(List.of(features));
        MistakeCreator mistakeCreator = new MistakeCreator(swappedFeature);
        assertThrows(RuntimeException.class, () -> mistakeCreator.createMistakePercentage(repo, repo.getFeatureTraces(), 150));
    }

    static class MockFeatureTrace extends FeatureTraceStub {
        public MockFeatureTrace(String proactiveCondition){
            super(proactiveCondition);
        }
    }

    private static Repository.Op mockRepository(Collection<FeatureTrace> traces){
        Repository.Op repository = mock(Repository.Op.class);
        doReturn(traces).when(repository).getFeatureTraces();
        return repository;
    }
}
