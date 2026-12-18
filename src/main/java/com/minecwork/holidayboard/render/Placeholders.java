package com.minecwork.holidayboard.render;

import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The value bag a {@link Template} is rendered against.
 *
 * <p>Values are produced lazily on first use and then cached for the duration of one repaint,
 * so a line that never mentions {@code %ping%} never pays for reading it.
 */
public final class Placeholders {

    /** Holds the per-repaint values. */
    public static final class Context {
        private final Player player;
        private final Map<String, Object> shared = new HashMap<>();
        private final Map<String, String> resolved = new HashMap<>();

        public Context(Player player) {
            this.player = player;
        }

        public Player player() {
            return player;
        }

        /** Per-repaint cache shared by every line, used for expensive lookups. */
        @SuppressWarnings("unchecked")
        public <T> T shared(String key, Supplier<T> supplier) {
            return (T) shared.computeIfAbsent(key, ignored -> supplier.get());
        }
    }

    private final Context context;
    private final Map<String, Supplier<String>> suppliers = new HashMap<>();

    public Placeholders(Context context) {
        this.context = context;
    }

    public Context context() {
        return context;
    }

    /** Registers a value; a registered key always wins over the fallback lookup. */
    public Placeholders set(String key, Supplier<String> supplier) {
        suppliers.put(key.toLowerCase(java.util.Locale.ROOT), supplier);
        return this;
    }

    public Placeholders set(String key, String value) {
        return set(key, () -> value);
    }

    /** Resolves a placeholder, or null when it is unknown. */
    public String get(String key) {
        String cached = context.resolved.get(key);
        if (cached != null) {
            return cached;
        }
        Supplier<String> supplier = suppliers.get(key);
        if (supplier == null) {
            return null;
        }
        String value = supplier.get();
        if (value == null) {
            value = "";
        }
        context.resolved.put(key, value);
        return value;
    }

    /** Every registered key, for {@code /holidayboard placeholders}. */
    public java.util.Set<String> keys() {
        return java.util.Collections.unmodifiableSet(suppliers.keySet());
    }
}
