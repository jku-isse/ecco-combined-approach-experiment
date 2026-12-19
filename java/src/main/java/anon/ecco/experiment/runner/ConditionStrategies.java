package anon.ecco.experiment.runner;

import at.jku.isse.ecco.core.Association;
import at.jku.isse.ecco.feature.*;
import at.jku.isse.ecco.featuretrace.ProactiveTraceCheck;
import at.jku.isse.ecco.logic.LogicCondition;
import at.jku.isse.ecco.maintree.building.MainTreeBuildingStrategy;
import at.jku.isse.ecco.module.Condition;
import at.jku.isse.ecco.module.ModuleRevision;
import at.jku.isse.ecco.tree.Node;
import java.util.*;

/** Retroactive conditions as disjunction or conjunction of modules, and main trees built with them. */
public class ConditionStrategies {
    public enum Heuristic { DISJUNCTION, CONJUNCTION }

    public static Map<String, LogicCondition> conditions(Collection<? extends Association> associations, Heuristic heuristic) {
        Map<String, LogicCondition> result = new HashMap<>();
        for (Association association : associations) {
            Condition condition = association.computeCondition();
            result.put(association.getId(), heuristic == Heuristic.DISJUNCTION
                    ? condition.toLogicCondition() : LogicCondition.of(conjunction(condition)));
        }
        return result;
    }

    /** All modules must hold; a module holds if one of its revisions does. */
    static String conjunction(Condition condition) {
        SortedSet<String> terms = new TreeSet<>();
        for (Collection<ModuleRevision> revisions : condition.getModules().values()) {
            if (revisions.isEmpty()) return "$false";
            SortedSet<String> alternatives = new TreeSet<>();
            SortedSet<String> literals = new TreeSet<>();
            boolean always = false;
            for (ModuleRevision revision : revisions) {
                literals = new TreeSet<>();
                for (FeatureRevision feature : revision.getPos()) literals.add(feature.getLogicLiteralRepresentation());
                for (Feature feature : revision.getNeg()) literals.add("~" + FeatureLiterals.featureVariable(feature));
                always |= literals.isEmpty();
                alternatives.add("(" + String.join(" & ", literals) + ")");
            }
            if (always) continue;
            // a module with one revision is a conjunction itself
            if (revisions.size() == 1) terms.addAll(literals);
            else terms.add("(" + String.join(" | ", alternatives) + ")");
        }
        return terms.isEmpty() ? "$true" : String.join(" & ", terms);
    }

    /**
     * Builds with the given conditions and without ECCO's check of proactive traces against the commit
     * history: the check would remove wrong traces before boosting, whose effect is what is studied here.
     */
    public static MainTreeBuildingStrategy unchecked(MainTreeBuildingStrategy strategy, Map<String, LogicCondition> conditions) {
        return new MainTreeBuildingStrategy() {
            @Override
            public Node.Op buildMainTree(Collection<Association.Op> associations) {
                return strategy.buildMainTree(associations, null, conditions);
            }
            @Override
            public Node.Op buildMainTree(Collection<Association.Op> associations, ProactiveTraceCheck traceCheck) {
                return this.buildMainTree(associations);
            }
        };
    }
}
