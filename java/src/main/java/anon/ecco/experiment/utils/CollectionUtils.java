package anon.ecco.experiment.utils;

import java.util.*;

public class CollectionUtils {
    public static <E> E getRandom(Collection<E> e) {
        List<E> candidates = new ArrayList<>(e);
        candidates.sort(Comparator.comparing(Object::toString));
        return candidates.get(Seeds.current().nextInt(candidates.size()));
    }

    // https://stackoverflow.com/questions/1670862/obtaining-a-powerset-of-a-set-in-java
    public static <T> Set<Set<T>> powerSet(Set<T> originalSet) {
        Set<Set<T>> sets = new HashSet<>();
        if (originalSet.isEmpty()) {
            sets.add(new HashSet<>());
            return sets;
        }
        List<T> list = new ArrayList<>(originalSet);
        T head = list.get(0);
        Set<T> rest = new HashSet<>(list.subList(1, list.size()));
        for (Set<T> set : powerSet(rest)) {
            Set<T> newSet = new HashSet<>();
            newSet.add(head);
            newSet.addAll(set);
            sets.add(newSet);
            sets.add(set);
        }
        return sets;
    }
}
