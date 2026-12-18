package com.minecwork.holidayboard.config;

import com.minecwork.holidayboard.holiday.HolidaySpec;
import com.minecwork.holidayboard.render.Template;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Typed view over config.yml, rebuilt on every reload. */
public final class Settings {

    /** One sidebar line: a template plus an optional permission filter. */
    public static final class Line {
        private final Template template;
        private final String permission;

        Line(Template template, String permission) {
            this.template = template;
            this.permission = permission;
        }

        public Template template() {
            return template;
        }

        /** Empty when everybody may see this line. */
        public String permission() {
            return permission;
        }
    }

    private final JavaPlugin plugin;
    private final boolean useMiniMessage;
    private final ZoneId zoneId;
    private final String timeFormat;
    private final boolean showSeconds;
    private final String dateFormat;

    private final List<Line> lines;
    private final String title;
    private final boolean playerSpecificTitle;
    private final int maxLines;

    private final boolean defaultOn;
    private final boolean defaultOnForNewPlayers;
    private final boolean rememberToggle;

    private final long updateIntervalTicks;
    private final long headerUpdateIntervalTicks;
    private final long pingCacheMillis;
    private final int refreshDistance;

    private final boolean showTps;
    private final String tpsFormat;
    private final List<String> tpsColorThresholds;
    private final List<String> tpsColors;
    private final int tpsWindowSeconds;

    private final boolean showPing;
    private final String pingFormat;
    private final List<String> pingColorThresholds;
    private final List<String> pingColors;

    private final boolean showRealTime;
    private final String realTimeFormat;

    private final boolean showRealDate;

    private final boolean showYear;

    private final List<HolidaySpec> holidays;
    private final boolean holidayShowNearest;
    private final long holidayCountdownDayTicks;
    private final int holidayLookbackDays;

    private final String header;
    private final String footer;
    private final boolean headerFooterEnabled;

    private final List<String> messages;

    private final boolean skinEnabled;
    private final boolean skinOnlyOfflineMode;
    private final boolean skinPreferMojang;
    private final boolean skinUseMcHeads;
    private final int skinCacheDays;
    private final long skinTimeoutMillis;
    private final boolean skinDebug;

    private final boolean debug;

    public Settings(JavaPlugin plugin) {
        this.plugin = plugin;
        FileConfiguration c = plugin.getConfig();

        this.useMiniMessage = c.getBoolean("settings.use-minimessage", true);
        this.zoneId = readZone(c.getString("settings.timezone", "Asia/Shanghai"));
        this.timeFormat = c.getString("settings.time-format", "HH:mm:ss");
        this.showSeconds = c.getBoolean("settings.show-seconds", true);
        this.dateFormat = c.getString("settings.date-format", "yyyy-MM-dd");

        this.title = c.getString("scoreboard.title", "    &6&l服务器状态&r    ");
        this.playerSpecificTitle = c.getBoolean("scoreboard.player-specific-title", false);
        this.maxLines = Math.max(1, Math.min(15, c.getInt("scoreboard.max-lines", 15)));
        this.lines = readLines(c);

        this.defaultOn = c.getBoolean("defaults.enabled", true);
        this.defaultOnForNewPlayers = c.getBoolean("defaults.enabled-for-new-players", true);
        this.rememberToggle = c.getBoolean("defaults.remember-toggle", true);

        this.updateIntervalTicks = Math.max(1, c.getLong("update.interval-ticks", 20L));
        this.headerUpdateIntervalTicks = Math.max(1, c.getLong("update.header-footer-interval-ticks", 40L));
        this.pingCacheMillis = Math.max(0L, c.getLong("update.ping-cache-millis", 1000L));
        this.refreshDistance = Math.max(1, c.getInt("update.refresh-distance", 48));

        String base = "placeholders.";
        this.showTps = c.getBoolean(base + "tps.enabled", true);
        this.tpsFormat = c.getString(base + "tps.format", "&f%.1f");
        this.tpsColorThresholds = c.getStringList(base + "tps.color-thresholds");
        this.tpsColors = c.getStringList(base + "tps.colors");
        this.tpsWindowSeconds = Math.max(1, Math.min(600, c.getInt(base + "tps.window-seconds", 30)));

        this.showPing = c.getBoolean(base + "ping.enabled", true);
        this.pingFormat = c.getString(base + "ping.format", "&f%dms");
        this.pingColorThresholds = c.getStringList(base + "ping.color-thresholds");
        this.pingColors = c.getStringList(base + "ping.colors");

        this.showRealTime = c.getBoolean(base + "real-time.enabled", true);
        this.realTimeFormat = c.getString(base + "real-time.format", "&f%time%");

        this.showRealDate = c.getBoolean(base + "real-date.enabled", true);

        this.showYear = c.getBoolean(base + "year.enabled", true);

        this.holidays = readHolidays(c);
        this.holidayShowNearest = c.getBoolean(base + "holiday.show-nearest", true);
        this.holidayCountdownDayTicks = Math.max(1L, c.getLong(base + "holiday.countdown-refresh-ticks", 6000L));
        this.holidayLookbackDays = Math.max(0, c.getInt(base + "holiday.lookback-days", 7));

        this.headerFooterEnabled = c.getBoolean("header-footer.enabled", true);
        this.header = c.getString("header-footer.header", "&6&lHolidayBoard &7| &fTPS &a%tps% &7| &f延迟 &a%ping% &7| &f%year%");
        this.footer = c.getString("header-footer.footer", "&a%holiday_text%");

        this.messages = c.getStringList("messages");

        String skin = "skin.";
        this.skinEnabled = c.getBoolean(skin + "enabled", true);
        this.skinOnlyOfflineMode = c.getBoolean(skin + "only-offline-mode", true);
        this.skinPreferMojang = c.getBoolean(skin + "prefer-mojang", true);
        this.skinUseMcHeads = c.getBoolean(skin + "use-mcheads-fallback", true);
        this.skinCacheDays = Math.max(0, c.getInt(skin + "cache-days", 30));
        this.skinTimeoutMillis = Math.max(1000L, c.getLong(skin + "lookup-timeout-millis", 8000L));
        this.skinDebug = c.getBoolean(skin + "debug", false);

        this.debug = c.getBoolean("debug", false);
    }

    private List<Line> readLines(FileConfiguration c) {
        List<Line> result = new ArrayList<>();
        for (Map<?, ?> raw : c.getMapList("scoreboard.lines")) {
            Object text = raw.get("text");
            if (text == null) {
                continue;
            }
            Object permission = raw.get("permission");
            result.add(new Line(Template.of(String.valueOf(text)),
                    permission == null ? "" : String.valueOf(permission).trim()));
        }
        return Collections.unmodifiableList(result);
    }

    private static List<HolidaySpec> readHolidays(FileConfiguration c) {
        List<HolidaySpec> result = new ArrayList<>();
        ConfigurationSection root = c.getConfigurationSection("holidays.list");
        if (root == null) {
            return result;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            HolidaySpec spec = new HolidaySpec(id)
                    .setEnabled(s.getBoolean("enabled", true))
                    .setName(s.getString("name", id))
                    .setIcon(s.getString("icon", ""))
                    .setDurationDays(s.getInt("duration", 1))
                    .setTextFormat(s.getString("text-format"))
                    .setTextToday(s.getString("text-today"))
                    .setTextUpcoming(s.getString("text-upcoming"))
                    .setTextOngoing(s.getString("text-ongoing"))
                    .setTextPast(s.getString("text-past"));
            String type = s.getString("type", "SOLAR").toUpperCase(Locale.ROOT);
            switch (type) {
                case "LUNAR" -> spec.setKind(HolidaySpec.Kind.LUNAR)
                        .setLunarMonth(s.getInt("lunar-month", 1))
                        .setLunarDay(s.getInt("lunar-day", 1))
                        .setLunarLeap(s.getBoolean("lunar-leap", false));
                case "QINGMING" -> spec.setKind(HolidaySpec.Kind.QINGMING);
                default -> spec.setKind(HolidaySpec.Kind.SOLAR)
                        .setMonth(s.getInt("month", 1))
                        .setDay(s.getInt("day", 1));
            }
            result.add(spec);
        }
        return Collections.unmodifiableList(result);
    }

    private static ZoneId readZone(String name) {
        try {
            return name == null || name.isBlank() ? ZoneId.systemDefault() : ZoneId.of(name);
        } catch (RuntimeException ex) {
            return ZoneId.systemDefault();
        }
    }

    /** Looks a message up by key, falling back to {@code fallback}. */
    public String message(String key, String fallback) {
        for (String entry : messages) {
            int split = entry.indexOf(':');
            if (split > 0 && entry.substring(0, split).trim().equalsIgnoreCase(key)) {
                return entry.substring(split + 1).trim();
            }
        }
        return fallback;
    }

    /** The configured line set, already filtered to the ones that may be shown at all. */
    public List<Line> lines() {
        return lines;
    }

    /** Holidays keyed by id, in config order. */
    public Map<String, HolidaySpec> holidaysById() {
        Map<String, HolidaySpec> map = new LinkedHashMap<>();
        for (HolidaySpec spec : holidays) {
            map.put(spec.getId(), spec);
        }
        return map;
    }

    public List<HolidaySpec> holidays() {
        return holidays;
    }

    public JavaPlugin plugin() {
        return plugin;
    }

    public boolean useMiniMessage() {
        return useMiniMessage;
    }

    public ZoneId zoneId() {
        return zoneId;
    }

    public String timeFormat() {
        return timeFormat;
    }

    public boolean showSeconds() {
        return showSeconds;
    }

    public String dateFormat() {
        return dateFormat;
    }

    public String title() {
        return title;
    }

    public boolean playerSpecificTitle() {
        return playerSpecificTitle;
    }

    public int maxLines() {
        return maxLines;
    }

    public boolean defaultOn() {
        return defaultOn;
    }

    public boolean defaultOnForNewPlayers() {
        return defaultOnForNewPlayers;
    }

    public boolean rememberToggle() {
        return rememberToggle;
    }

    public long updateIntervalTicks() {
        return updateIntervalTicks;
    }

    public long headerUpdateIntervalTicks() {
        return headerUpdateIntervalTicks;
    }

    public long pingCacheMillis() {
        return pingCacheMillis;
    }

    public int refreshDistance() {
        return refreshDistance;
    }

    public boolean showTps() {
        return showTps;
    }

    public String tpsFormat() {
        return tpsFormat;
    }

    public List<String> tpsColorThresholds() {
        return tpsColorThresholds;
    }

    public List<String> tpsColors() {
        return tpsColors;
    }

    /** How many seconds of history {@code %tps%} averages over. */
    public int tpsWindowSeconds() {
        return tpsWindowSeconds;
    }

    public boolean showPing() {
        return showPing;
    }

    public String pingFormat() {
        return pingFormat;
    }

    public List<String> pingColorThresholds() {
        return pingColorThresholds;
    }

    public List<String> pingColors() {
        return pingColors;
    }

    public boolean showRealTime() {
        return showRealTime;
    }

    public String realTimeFormat() {
        return realTimeFormat;
    }

    public boolean showRealDate() {
        return showRealDate;
    }

    public boolean showYear() {
        return showYear;
    }

    public boolean holidayShowNearest() {
        return holidayShowNearest;
    }

    public long holidayCountdownDayTicks() {
        return holidayCountdownDayTicks;
    }

    public int holidayLookbackDays() {
        return holidayLookbackDays;
    }

    public boolean headerFooterEnabled() {
        return headerFooterEnabled;
    }

    public String header() {
        return header;
    }

    public String footer() {
        return footer;
    }

    public boolean debug() {
        return debug;
    }

    // ------------------------------------------------------------------ skins

    /** Whether the plugin resolves real skins for offline mode players. */
    public boolean skinEnabled() {
        return skinEnabled;
    }

    /** When true, a server running in online mode is left alone because skins already arrive. */
    public boolean skinOnlyOfflineMode() {
        return skinOnlyOfflineMode;
    }

    public boolean skinPreferMojang() {
        return skinPreferMojang;
    }

    public boolean skinUseMcHeads() {
        return skinUseMcHeads;
    }

    /** How long a cached texture is trusted, in days. Zero caches forever. */
    public int skinCacheDays() {
        return skinCacheDays;
    }

    public long skinTimeoutMillis() {
        return skinTimeoutMillis;
    }

    public boolean debugSkins() {
        return skinDebug || debug;
    }
}
