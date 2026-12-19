package anon.ecco.experiment.utils;

import at.jku.isse.ecco.featuretrace.FeatureTrace;
import at.jku.isse.ecco.util.Location;
import java.util.*;

/** Orders traces pseudo-randomly by the source line they belong to. */
public class TraceKeys {
    public static List<FeatureTrace> ranked(Collection<FeatureTrace> traces, String purpose) {
        Map<FeatureTrace, Long> ranks = new IdentityHashMap<>();
        Map<FeatureTrace, String> keys = new IdentityHashMap<>();
        for (FeatureTrace trace : traces) {
            Optional<Location> location = trace.getNode().getProperty("Location");
            Location l = location.orElseThrow();
            String key = l.getConfigurationString() + "|" + l.getFilePath() + "|" + l.getStartLine() + "-" + l.getEndLine() + "|" + trace.getNode().getArtifact();
            keys.put(trace, key);
            ranks.put(trace, Seeds.rank(purpose, key));
        }
        List<FeatureTrace> result = new ArrayList<>(traces);
        result.sort(Comparator.<FeatureTrace, Long>comparing(ranks::get).thenComparing(keys::get));
        return result;
    }
}
