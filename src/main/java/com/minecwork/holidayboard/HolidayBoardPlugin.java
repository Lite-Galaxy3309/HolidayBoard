package com.minecwork.holidayboard;

import com.minecwork.holidayboard.board.BoardManager;
import com.minecwork.holidayboard.board.BoardStorage;
import com.minecwork.holidayboard.command.BoardCommand;
import com.minecwork.holidayboard.config.Settings;
import com.minecwork.holidayboard.holiday.LunarCalendar;
import com.minecwork.holidayboard.monitor.TpsTracker;
import com.minecwork.holidayboard.render.PlaceholderService;
import com.minecwork.holidayboard.skin.SkinApplier;
import com.minecwork.holidayboard.skin.SkinCache;
import com.minecwork.holidayboard.skin.SkinExecutor;
import com.minecwork.holidayboard.skin.SkinListener;
import com.minecwork.holidayboard.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalDate;

/**
 * HolidayBoard - a toggleable in game scoreboard showing server TPS, the viewer's ping, the
 * real world clock, the lunisolar year and the countdown to the nearest holiday.
 */
public final class HolidayBoardPlugin extends JavaPlugin implements Listener {

    /** Lets a player see the board at all. */
    public static final String PERMISSION_SEE = "holidayboard.see";
    /** Lets a player toggle their own board. */
    public static final String PERMISSION_USE = "holidayboard.use";
    /** Lets an admin control the global switch, reload and inspect the plugin. */
    public static final String PERMISSION_ADMIN = "holidayboard.admin";
    /** Bypasses the per line permissions. */
    public static final String PERMISSION_LINES = "holidayboard.lines";

    private Settings settings;
    private BoardStorage storage;
    private PlaceholderService placeholders;
    private BoardManager boardManager;
    private TpsTracker tpsTracker;
    private SkinCache skinCache;
    private SkinApplier skinApplier;
    private SkinListener skinListener;
    private BukkitTask tpsTask;
    private long startedAt;

    /** The running instance, for the few places that need to schedule work of their own. */
    private static HolidayBoardPlugin instance;

    /** The running plugin, or null before enable and after disable. */
    public static HolidayBoardPlugin get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        startedAt = System.currentTimeMillis();

        // The jar resource is only a marker stub; the real file is generated from code so that
        // an update always brings every new option along.
        saveDefaultConfig();
        com.minecwork.holidayboard.config.DefaultConfig.ensure(getDataFolder(), getLogger());
        reloadConfig();

        settings = new Settings(this);
        placeholders = new PlaceholderService(settings);
        storage = new BoardStorage(getDataFolder(), getLogger(), settings.defaultOn());
        boardManager = new BoardManager(this, storage, placeholders);

        startTpsTracker();
        startSkins();
        boardManager.start();
        Bukkit.getPluginManager().registerEvents(this, this);

        PluginCommand command = getCommand("holidayboard");
        if (command != null) {
            BoardCommand executor = new BoardCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().warning("Command 'holidayboard' is missing from plugin.yml!");
        }

        logHolidaySummary();
        getLogger().info("HolidayBoard enabled. Board is globally "
                + (storage.isGloballyEnabled() ? "ON" : "OFF") + ", TPS window "
                + settings.tpsWindowSeconds() + "s, skins "
                + (skinApplier != null && skinApplier.enabled() ? "ON" : "OFF") + ".");
    }

    @Override
    public void onDisable() {
        if (tpsTask != null) {
            tpsTask.cancel();
            tpsTask = null;
        }
        if (boardManager != null) {
            boardManager.shutdown();
        }
        if (storage != null) {
            storage.save();
        }
        if (skinCache != null) {
            skinCache.save();
        }
        SkinExecutor.shutdown();
        instance = null;
        getLogger().info("HolidayBoard disabled.");
    }

    /** Reloads config.yml and restarts the timers. */
    public void reloadEverything() {
        reloadConfig();
        settings = new Settings(this);
        placeholders.rebuildFormatters();
        startTpsTracker();
        startSkins();
        boardManager.stop();
        boardManager.shutdownAll();
        boardManager.start();
        storage.save();
        logHolidaySummary();
    }

    /**
     * Builds the skin resolver and its join listener.
     *
     * <p>The cache is loaded from disk rather than rebuilt, so a restarted server re-applies known
     * textures without touching the network.
     */
    private void startSkins() {
        if (skinListener != null) {
            org.bukkit.event.HandlerList.unregisterAll(skinListener);
        }
        if (skinCache == null) {
            skinCache = new SkinCache(getDataFolder(), getLogger(), settings.skinCacheDays());
        }
        skinApplier = new SkinApplier(skinCache, getLogger(), settings.skinEnabled(),
                settings.skinOnlyOfflineMode(), settings.skinPreferMojang(), settings.skinUseMcHeads(),
                settings.skinTimeoutMillis(), settings.debugSkins());
        skinListener = new SkinListener(this);
        Bukkit.getPluginManager().registerEvents(skinListener, this);
        if (skinApplier.enabled()) {
            getLogger().info("Skin lookup enabled (providers: " + String.join(", ", skinApplier.providers())
                    + "; server online-mode=" + Bukkit.getOnlineMode() + ").");
            // Cover everyone already online, which matters right after a reload.
            for (org.bukkit.entity.Player online : Bukkit.getOnlinePlayers()) {
                skinListener.start(online);
            }
        }
    }

    /**
     * Samples the live TPS once a second and averages it over the configured window.
     *
     * <p>Running on the main thread once per second is deliberate: this is the same cadence the
     * scoreboard refreshes at, so a sample costs one array write and never blocks anything.
     */
    private void startTpsTracker() {
        if (tpsTask != null) {
            tpsTask.cancel();
        }
        tpsTracker = new TpsTracker(settings.tpsWindowSeconds());
        placeholders.setTpsTracker(tpsTracker);
        tpsTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            double[] values = Bukkit.getTPS();
            double live = values != null && values.length > 0 && Double.isFinite(values[0]) ? values[0] : 20.0D;
            tpsTracker.sample(live, System.currentTimeMillis());
        }, 20L, 20L);
    }

    private void logHolidaySummary() {
        LocalDate today = LocalDate.now(settings.zoneId());
        LunarCalendar.Lunar lunar = LunarCalendar.fromSolar(today);
        com.minecwork.holidayboard.holiday.HolidayView nearest =
                placeholders.nearestHoliday(today);
        getLogger().info("Today is " + today + " (" + Text.strip(
                lunar == null ? "农历超出范围" : "农历" + lunar.zodiacYear() + "年" + lunar.monthDay()) + ").");
        if (nearest == null) {
            getLogger().info("No holiday could be computed from the current configuration.");
        } else {
            getLogger().info("Nearest holiday: " + Text.strip(placeholders.holidayText(nearest))
                    + " (first day " + nearest.date() + ").");
        }
    }

    // ------------------------------------------------------------------ listeners

    /** Gives a joining player their board once the connection is fully established. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        // One tick later: the client is not ready for scoreboard packets before that.
        Bukkit.getScheduler().runTask(this, () -> boardManager.repaint(event.getPlayer()));
    }

    /** Saves the preference of a leaving player and drops the cached board. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        storage.save();
        if (skinCache != null) {
            skinCache.save();
        }
    }

    // ------------------------------------------------------------------ accessors

    public Settings settings() {
        return settings;
    }

    public BoardStorage storage() {
        return storage;
    }

    public PlaceholderService placeholders() {
        return placeholders;
    }

    public BoardManager boardManager() {
        return boardManager;
    }

    /** The skin resolver, or null before enable. */
    public SkinApplier skinApplier() {
        return skinApplier;
    }

    /** The skin cache, or null before enable. */
    public SkinCache skinCache() {
        return skinCache;
    }

    /** The join listener that drives skin application. */
    public SkinListener skinListener() {
        return skinListener;
    }

    public long uptimeMillis() {
        return System.currentTimeMillis() - startedAt;
    }
}
