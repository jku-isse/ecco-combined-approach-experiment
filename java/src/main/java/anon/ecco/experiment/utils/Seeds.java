package anon.ecco.experiment.utils;

import java.util.Random;

/** Reproducible randomness: every random decision depends only on the repetition's seed and on what is decided. */
public class Seeds {
    private static long repetitionSeed = 0;
    private static long traceSeed = 0;
    private static Random current = new Random(0);

    /** Fixes the sampled variants and their order. */
    public static void setRepetition(String key) { repetitionSeed = hash(key, 17); traceSeed = repetitionSeed; }

    /** Fixes the picked traces and errors; another try picks others for the same variants. */
    public static void setTraceTry(int number) { traceSeed = hash("try" + number, repetitionSeed); }

    public static Random forVariants(String purpose) { return new Random(hash(purpose, repetitionSeed)); }

    /** Pseudo-random rank of an item; picking the lowest ranks makes larger selections contain the smaller ones. */
    public static long rank(String purpose, String item) { return hash(purpose + "|" + item, traceSeed); }

    public static void select(String purpose, String item) { current = new Random(rank(purpose, item)); }

    public static Random current() { return current; }

    private static long hash(String text, long seed) {
        long h = 1125899906842597L ^ mix(seed);
        for (int i = 0; i < text.length(); i++) h = 31 * h + text.charAt(i);
        return mix(h);
    }

    private static long mix(long h) {
        h ^= h >>> 33; h *= 0xff51afd7ed558ccdL; h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L; h ^= h >>> 33;
        return h;
    }
}
