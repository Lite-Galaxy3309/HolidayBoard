package com.minecwork.holidayboard.board;

import com.minecwork.holidayboard.config.Settings;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Persists who wants the board on and whether the board is enabled at all.
 *
 * <p>The file lives in the plugin data folder so it survives restarts and plugin upgrades.
 * Writes are best effort: a failed save is logged and never breaks a command.
 */
public final class BoardStorage {

    private final File file;
    private final Logger logger;
    private final Map<UUID, Boolean> playerStates = new HashMap<>();
    private boolean globallyEnabled;
    private boolean dirty;

    public BoardStorage(File dataFolder, Logger logger, boolean globallyEnabled) {
        this.logger = logger;
        this.globallyEnabled = globallyEnabled;
        this.file = new File(dataFolder, "state.yml");
        load();
    }

    private void load() {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        globallyEnabled = yaml.getBoolean("global-enabled", globallyEnabled);
        for (String key : yaml.getKeys(false)) {
            if ("global-enabled".equals(key)) {
                continue;
            }
            try {
                playerStates.put(UUID.fromString(key), yaml.getBoolean(key, true));
            } catch (IllegalArgumentException ignored) {
                // Not a UUID, so it is not something this plugin wrote.
            }
        }
        logger.info("Loaded " + playerStates.size() + " player preference(s), board globally "
                + (globallyEnabled ? "enabled" : "disabled") + ".");
    }

    /** Saves only when something changed, so the timer and status commands stay cheap. */
    public void save() {
        if (!dirty) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("global-enabled", globallyEnabled);
        for (Map.Entry<UUID, Boolean> entry : playerStates.entrySet()) {
            yaml.set(entry.getKey().toString(), entry.getValue());
        }
        try {
            if (!file.getParentFile().isDirectory()) {
                file.getParentFile().mkdirs();
            }
            yaml.save(file);
            dirty = false;
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Could not save " + file.getName() + ": " + ex.getMessage());
        }
    }

    /** True when the board is switched on for everybody. */
    public boolean isGloballyEnabled() {
        return globallyEnabled;
    }

    public void setGloballyEnabled(boolean enabled) {
        this.globallyEnabled = enabled;
        this.dirty = true;
    }

    /** The stored preference, or {@code fallback} when this player never chose. */
    public boolean isEnabledFor(UUID player, boolean fallback) {
        Boolean stored = playerStates.get(player);
        return stored == null ? fallback : stored;
    }

    public void setEnabledFor(UUID player, boolean enabled) {
        playerStates.put(player, enabled);
        this.dirty = true;
    }

    public void forget(UUID player) {
        if (playerStates.remove(player) != null) {
            this.dirty = true;
        }
    }

    public int storedCount() {
        return playerStates.size();
    }

    /** Every stored preference, for {@code /holidayboard status all}. */
    public Map<UUID, Boolean> snapshot() {
        return Collections.unmodifiableMap(playerStates);
    }

    /** Wipes all per player preferences, used by {@code /holidayboard reset}. */
    public void clearPlayers() {
        if (!playerStates.isEmpty()) {
            playerStates.clear();
            dirty = true;
        }
    }

    /** Renders the state as plain text for the status command. */
    public String describe() {
        long on = playerStates.values().stream().filter(Boolean::booleanValue).count();
        long off = playerStates.size() - on;
        return String.format(Locale.ROOT, "global=%s, saved=%d (on=%d, off=%d)",
                globallyEnabled ? "on" : "off", playerStates.size(), on, off);
    }
}
