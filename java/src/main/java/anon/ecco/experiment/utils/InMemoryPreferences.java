package anon.ecco.experiment.utils;

import java.util.*;
import java.util.prefs.*;

/** Keeps preferences in memory: the experiment enables all ECCO adapters without touching the user's settings. */
public class InMemoryPreferences extends AbstractPreferences {
    private static final InMemoryPreferences ROOT = new InMemoryPreferences(null, "");
    private final Map<String, String> values = new HashMap<>();
    private final Map<String, InMemoryPreferences> children = new HashMap<>();
    private InMemoryPreferences(AbstractPreferences parent, String name) { super(parent, name); }
    public static class Factory implements PreferencesFactory {
        @Override public Preferences userRoot() { return ROOT; }
        @Override public Preferences systemRoot() { return ROOT; }
    }
    public static void install() {
        System.setProperty("java.util.prefs.PreferencesFactory", Factory.class.getName());
        Preferences.userRoot().node("/at/jku/isse/ecco/service").put("disabledAdapterPluginIds", "");
    }
    @Override protected void putSpi(String key, String value) { values.put(key, value); }
    @Override protected String getSpi(String key) { return values.get(key); }
    @Override protected void removeSpi(String key) { values.remove(key); }
    @Override protected void removeNodeSpi() { }
    @Override protected String[] keysSpi() { return values.keySet().toArray(new String[0]); }
    @Override protected String[] childrenNamesSpi() { return children.keySet().toArray(new String[0]); }
    @Override protected AbstractPreferences childSpi(String name) { return children.computeIfAbsent(name, n -> new InMemoryPreferences(this, n)); }
    @Override protected void syncSpi() { }
    @Override protected void flushSpi() { }
}
