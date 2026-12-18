package com.minecwork.holidayboard.skin;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * On disk cache of resolved skins, keyed by lower case player name.
 *
 * <p>A texture never changes unless the player changes their skin in game, so caching turns every
 * join after the first into a local file read. Servers that cannot reach the lookup providers at
 * all still get skins once one successful lookup has been made.
 */
public final class SkinCache {

    /** A cached texture and the moment it was stored. */
    public record Entry(SkinApplier.Skin skin, long storedAt) {
    }

    private final File file;
    private final Logger logger;
    private final Map<String, Entry> entries = new HashMap<>();
    private final long ttlMillis;
    private boolean dirty;

    public SkinCache(File dataFolder, Logger logger, long ttlDays) {
        this.file = new File(dataFolder, "skins.yml");
        this.logger = logger;
        this.ttlMillis = Math.max(0L, ttlDays) * 24L * 60L * 60L * 1000L;
        load();
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String name : yaml.getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection(name);
            if (section == null) {
                continue;
            }
            String value = section.getString("value");
            if (value == null || value.isBlank()) {
                continue;
            }
            entries.put(name.toLowerCase(Locale.ROOT),
                    new Entry(new SkinApplier.Skin(value, section.getString("signature", "")),
                            section.getLong("stored-at", 0L)));
        }
        logger.info("Loaded " + entries.size() + " cached skin(s).");
    }

    /** The cached skin for a name, or null when there is none or it has expired. */
    public Entry get(String name) {
        if (ttlMillis <= 0L) {
            return entries.get(name.toLowerCase(Locale.ROOT));
        }
        Entry entry = entries.get(name.toLowerCase(Locale.ROOT));
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() - entry.storedAt() > ttlMillis) {
            return null;
        }
        return entry;
    }

    /** Stores a resolved skin. A null or incomplete skin is ignored. */
    public void put(String name, SkinApplier.Skin skin) {
        if (skin == null || !skin.isComplete()) {
            return;
        }
        entries.put(name.toLowerCase(Locale.ROOT), new Entry(skin, System.currentTimeMillis()));
        dirty = true;
    }

    /** Forgets one name, used by {@code /holidayboard skin <player> refresh}. */
    public boolean forget(String name) {
        boolean removed = entries.remove(name.toLowerCase(Locale.ROOT)) != null;
        if (removed) {
            dirty = true;
        }
        return removed;
    }

    public void clear() {
        if (!entries.isEmpty()) {
            entries.clear();
            dirty = true;
        }
    }

    public int size() {
        return entries.size();
    }

    /** Writes the cache back, best effort. */
    public void save() {
        if (!dirty) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Entry> entry : entries.entrySet()) {
            // Expired entries are not worth keeping around.
            if (ttlMillis > 0L && now - entry.getValue().storedAt() > ttlMillis) {
                continue;
            }
            String base = entry.getKey();
            yaml.set(base + ".value", entry.getValue().skin().value());
            yaml.set(base + ".signature", entry.getValue().skin().signature());
            yaml.set(base + ".stored-at", entry.getValue().storedAt());
        }
        try {
            if (!file.getParentFile().isDirectory()) {
                file.getParentFile().mkdirs();
            }
            Files.writeString(file.toPath(), yaml.saveToString(), StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not save skins.yml: " + ex.getMessage());
        }
    }
}
