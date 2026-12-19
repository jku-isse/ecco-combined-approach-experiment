package anon.ecco.experiment.utils;

import at.jku.isse.ecco.logic.LogicCondition;

public class Conditions {
    /** The text of a condition, or null if there is none. */
    public static String text(LogicCondition condition) {
        return condition == null ? null : condition.text();
    }
}
