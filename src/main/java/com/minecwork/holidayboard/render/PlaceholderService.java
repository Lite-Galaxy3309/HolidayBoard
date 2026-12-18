package com.minecwork.holidayboard.render;

import com.minecwork.holidayboard.config.Settings;
import com.minecwork.holidayboard.holiday.HolidaySpec;
import com.minecwork.holidayboard.holiday.HolidayView;
import com.minecwork.holidayboard.holiday.LunarCalendar;
import com.minecwork.holidayboard.monitor.TpsTracker;
import com.minecwork.holidayboard.util.Text;
import com.minecwork.holidayboard.util.TimeUtil;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Turns the live server state into the values a {@link Template} can ask for.
 *
 * <p>Every value is registered here and nowhere else, so adding a placeholder is a one line
 * change. Values that are not enabled in the config resolve to an empty string rather than
 * disappearing, which keeps a line layout from jumping around when an admin disables one.
 */
public final class PlaceholderService {

    /**
     * Every placeholder name this service registers. Kept as one list so
     * {@code /holidayboard placeholders} and {@link #forPlayer(Player)} cannot drift apart.
     */
    private static final List<String> KEYS = List.of(
            "tps", "tps_raw", "tps_1m", "tps_5m", "tps_15m", "tps_color", "tps_samples", "tps_window",
            "online", "max_players", "world", "world_name", "player", "display_name", "server_time",
            "ping", "ping_raw", "ping_color",
            "time", "time_short", "date", "weekday", "timezone",
            "year", "lunar_year", "lunar_zodiac", "lunar_year_number", "lunar_month_day", "lunar_full",
            "holiday_name", "holiday_icon", "holiday_bare_name", "holiday_countdown", "holiday_days",
            "holiday_date", "holiday_text", "holiday", "holiday_number",
            "board_status", "prefix", "newline", "blank");

    private final Settings settings;
    private TpsTracker tpsTracker;
    private volatile HolidayView nearest;
    private volatile LocalDate nearestComputedFor;
    private volatile DateTimeFormatter timeFormatter;
    private volatile DateTimeFormatter dateFormatter;

    public PlaceholderService(Settings settings) {
        this.settings = settings;
        rebuildFormatters();
    }

    /** Called on reload: the admin may have changed the zone, formats or the holiday list. */
    public void rebuildFormatters() {
        this.timeFormatter = DateTimeFormatter.ofPattern(settings.timeFormat());
        this.dateFormatter = DateTimeFormatter.ofPattern(settings.dateFormat());
        this.nearest = null;
        this.nearestComputedFor = null;
    }

    /** The rolling average behind {@code %tps%}, installed once the plugin has built it. */
    public void setTpsTracker(TpsTracker tracker) {
        this.tpsTracker = tracker;
    }

    /** The holiday closest to today, recomputed at most once per day. */
    public HolidayView nearestHoliday(LocalDate today) {
        HolidayView cached = nearest;
        if (cached != null && today.equals(nearestComputedFor)) {
            return cached;
        }
        HolidayView computed = new com.minecwork.holidayboard.holiday.HolidayEngine()
                .findNearest(settings.holidays(), today, settings.holidayLookbackDays());
        nearest = computed;
        nearestComputedFor = today;
        return computed;
    }

    /** Drops the cached holiday, used when the day rolls over at midnight. */
    public void invalidateHoliday() {
        nearest = null;
        nearestComputedFor = null;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(settings.zoneId());
    }

    /** Names of every supported placeholder, for the help command. */
    public List<String> keys() {
        return KEYS;
    }

    /**
     * Registers every supported placeholder against the per-repaint context.
     *
     * @param player the viewer, whose ping and permissions are used
     */
    public Placeholders forPlayer(Player player) {
        Placeholders.Context context = new Placeholders.Context(player);
        LocalDateTime now = context.shared("now", this::now);
        LocalDate today = context.shared("today", now::toLocalDate);
        LocalDate realToday = context.shared("realToday", LocalDate::now);

        Placeholders p = new Placeholders(context);

        // ---- server ------------------------------------------------------
        // %tps% is a rolling average over a short window, so it reacts to lag within seconds
        // instead of the minute Paper's own one minute figure needs.
        p.set("tps", () -> context.shared("tps", this::windowedTpsText));
        p.set("tps_raw", () -> String.format(Locale.ROOT, "%.4f", windowedTps()));
        p.set("tps_1m", () -> formatTps(tpsAt(0)));
        p.set("tps_5m", () -> formatTps(tpsAt(1)));
        p.set("tps_15m", () -> formatTps(tpsAt(2)));
        p.set("tps_color", () -> settings.showTps()
                ? colorFor(windowedTps(), settings.tpsColorThresholds(), settings.tpsColors()) : "");
        p.set("tps_samples", () -> tpsTracker == null ? "0"
                : String.valueOf(tpsTracker.sampleCount(System.currentTimeMillis())));
        p.set("tps_window", () -> tpsTracker == null ? "0"
                : String.valueOf(tpsTracker.windowSeconds()));
        p.set("online", () -> context.shared("online", () -> String.valueOf(Bukkit.getOnlinePlayers().size())));
        p.set("max_players", () -> String.valueOf(Bukkit.getMaxPlayers()));
        p.set("world", () -> player.getWorld().getName());
        p.set("world_name", () -> player.getWorld().getName());
        p.set("player", player::getName);
        p.set("display_name", () -> player.getDisplayName() == null ? player.getName() : Text.strip(player.getDisplayName()));
        p.set("server_time", () -> TimeUtil.clock(now, settings.showSeconds()));

        // ---- 玩家延迟 ------------------------------------------------------
        p.set("ping", () -> settings.showPing() ? formatPing(pingOf(player)) : "");
        p.set("ping_raw", () -> String.valueOf(pingOf(player)));
        p.set("ping_color", () -> settings.showPing() ? colorFor(pingOf(player), settings.pingColorThresholds(), settings.pingColors()) : "");

        // ---- 现实时间 ------------------------------------------------------
        p.set("time", () -> settings.showRealTime() ? timeFormatter.format(now) : "");
        p.set("time_short", () -> settings.showRealTime()
                ? timeFormatter.format(now) : "");
        p.set("date", () -> settings.showRealDate() ? dateFormatter.format(now) : "");
        p.set("weekday", () -> TimeUtil.weekday(now));
        p.set("timezone", settings.zoneId()::getId);

        // ---- 年份 ----------------------------------------------------------
        p.set("year", () -> String.valueOf(now.getYear()));
        p.set("lunar_year", this::lunarYearText);
        p.set("lunar_zodiac", this::lunarZodiacText);
        p.set("lunar_year_number", this::lunarYearNumberText);
        p.set("lunar_month_day", this::lunarMonthDayText);
        p.set("lunar_full", this::lunarFullText);

        // ---- 节假日 --------------------------------------------------------
        HolidayView view = settings.holidayShowNearest() ? nearestHoliday(realToday) : null;
        p.set("holiday_name", () -> view == null ? "" : view.name());
        p.set("holiday_icon", () -> view == null ? "" : view.spec().getIcon());
        p.set("holiday_bare_name", () -> view == null ? "" : view.spec().getName());
        p.set("holiday_countdown", () -> view == null ? "" : HolidayView.fill(
                view.inRange() && view.dayIndex() <= 1 ? settings.message("countdown-today", "&a就是今天!")
                        : view.inRange() ? settings.message("countdown-ongoing", "&e已开始&f%s&e天")
                        : view.daysLeft() > 0 ? settings.message("countdown-upcoming", "&f还有&a%s&f天")
                        : settings.message("countdown-past", "&7已过去&f%s&7天"),
                view.inRange() ? view.dayIndex() : view.daysLeft() > 0 ? view.daysLeft() : view.daysPast()));
        p.set("holiday_days", () -> view == null ? "" : String.valueOf(view.daysLeft()));
        p.set("holiday_date", () -> view == null ? "" : TimeUtil.isoDate(view.date()));
        p.set("holiday_text", () -> view == null ? settings.message("holiday-none", "&7暂无节假日") : this.holidayText(view));
        p.set("holiday", () -> view == null ? "" : view.name());
        p.set("holiday_number", () -> view == null ? ""
                : view.inRange() ? String.valueOf(view.dayIndex())
                : view.daysLeft() > 0 ? String.valueOf(view.daysLeft())
                : String.valueOf(view.daysPast()));

        // ---- 状态 ----------------------------------------------------------
        p.set("board_status", () -> settings.message("status-on", "&a已开启"));
        p.set("prefix", settings.message("prefix", "&6[HolidayBoard]&r "));
        p.set("newline", "\n");
        p.set("blank", "");
        return p;
    }

    /** The nearest holiday with its message applied, used for lines and the tab footer. */
    public String holidayText(HolidayView view) {
        if (view == null) {
            return settings.message("holiday-none", "&7暂无节假日");
        }
        HolidaySpec spec = view.spec();
        String custom = countdownText(view);
        String template = spec.getTextFormat();
        if (template != null && !template.isBlank()) {
            return template.replace("%name%", view.name())
                    .replace("%holiday%", view.name())
                    .replace("%icon%", spec.getIcon())
                    .replace("%countdown%", custom)
                    .replace("%days%", String.valueOf(view.inRange() ? view.dayIndex() : Math.abs(view.daysLeft())))
                    .replace("%date%", TimeUtil.isoDate(view.date()));
        }
        return view.name() + " " + custom;
    }

    /** The {@code 还有N天} style text for one holiday, honouring its own message overrides. */
    private String countdownText(HolidayView view) {
        HolidaySpec spec = view.spec();
        String today = firstNonBlank(spec.getTextToday(), settings.message("countdown-today", "&a就是今天!"));
        String upcoming = firstNonBlank(spec.getTextUpcoming(), settings.message("countdown-upcoming", "&f还有&a%s&f天"));
        String ongoing = firstNonBlank(spec.getTextOngoing(), settings.message("countdown-ongoing", "&e已开始&f%s&e天"));
        String past = firstNonBlank(spec.getTextPast(), settings.message("countdown-past", "&7已过去&f%s&7天"));
        return view.countdown(today, upcoming, ongoing, past);
    }

    /** Every holiday with its resolved date, for {@code /holidayboard holidays}. */
    public List<String> holidaySummary(LocalDate today) {
        List<String> out = new ArrayList<>();
        com.minecwork.holidayboard.holiday.HolidayEngine engine = new com.minecwork.holidayboard.holiday.HolidayEngine();
        for (HolidaySpec spec : settings.holidays()) {
            if (!spec.isEnabled()) {
                continue;
            }
            LocalDate date = null;
            for (int year = today.getYear() - 1; year <= today.getYear() + 1 && date == null; year++) {
                LocalDate candidate = engine.resolve(spec, year);
                if (candidate != null && !candidate.isBefore(today)) {
                    date = candidate;
                }
            }
            if (date == null) {
                out.add(spec.getId() + " (" + spec.getName() + ") -> " + settings.message("holiday-unknown", "&7无法计算"));
            } else {
                long days = today.until(date, java.time.temporal.ChronoUnit.DAYS);
                out.add(spec.getId() + " (" + spec.getName() + ") -> " + date + " (" + days + "天)");
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private double[] tpsArray() {
        return Bukkit.getTPS();
    }

    /** TPS for one of the three windows, 0 when the server reports nothing usable. */
    private double tpsAt(int window) {
        double[] values = tpsArray();
        if (values == null || values.length <= window) {
            return 20.0D;
        }
        double value = values[window];
        return Double.isFinite(value) ? value : 20.0D;
    }

    /**
     * The rolling average this plugin maintains itself.
     *
     * <p>Falls back to Paper's one minute figure during the first seconds after a start, before
     * the tracker holds any samples.
     */
    private double windowedTps() {
        TpsTracker tracker = tpsTracker;
        if (tracker == null) {
            return tpsAt(0);
        }
        return tracker.average(System.currentTimeMillis(), tpsAt(0));
    }

    private String windowedTpsText() {
        return formatTps(windowedTps());
    }

    private String formatTps(double value) {
        String format = settings.tpsFormat();
        try {
            return String.format(Locale.ROOT, format, value);
        } catch (RuntimeException ex) {
            return String.format(Locale.ROOT, "%.1f", value);
        }
    }

    private String formatPing(int ping) {
        String format = settings.pingFormat();
        try {
            return String.format(Locale.ROOT, format, ping);
        } catch (RuntimeException ex) {
            return ping + "ms";
        }
    }

    /** Ping in milliseconds, clamped to a sane range so a missing sample reads as 0. */
    public int pingOf(Player player) {
        try {
            return Math.max(0, player.getPing());
        } catch (RuntimeException ex) {
            return 0;
        }
    }

    /**
     * Picks a colour from two parallel lists: {@code colors[i]} applies while the value is
     * below {@code thresholds[i]}, and the last colour is the fallback for high values.
     */
    private static String colorFor(double value, List<String> thresholds, List<String> colors) {
        if (colors.isEmpty()) {
            return "";
        }
        for (int i = 0; i < thresholds.size() && i < colors.size(); i++) {
            double limit = parse(thresholds.get(i), Double.MAX_VALUE);
            if (value < limit) {
                return colors.get(i);
            }
        }
        return colors.get(colors.size() - 1);
    }

    private static double parse(String raw, double fallback) {
        try {
            return Double.parseDouble(raw.trim());
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private String lunarYearNumberText() {
        LocalDate today = LocalDate.now(settings.zoneId());
        LunarCalendar.Lunar lunar = LunarCalendar.fromSolar(today);
        if (lunar == null) {
            return String.valueOf(today.getYear());
        }
        return String.valueOf(lunar.getYear());
    }

    private String lunarZodiacText() {
        LocalDate today = LocalDate.now(settings.zoneId());
        LunarCalendar.Lunar lunar = LunarCalendar.fromSolar(today);
        return lunar == null ? "" : lunar.zodiacYear();
    }

    private String lunarYearText() {
        if (!settings.showYear()) {
            return "";
        }
        LocalDate today = LocalDate.now(settings.zoneId());
        LunarCalendar.Lunar lunar = LunarCalendar.fromSolar(today);
        if (lunar == null) {
            return String.valueOf(today.getYear());
        }
        return today.getYear() + "年 " + lunar.zodiacYear() + "年";
    }

    private String lunarMonthDayText() {
        LocalDate today = LocalDate.now(settings.zoneId());
        LunarCalendar.Lunar lunar = LunarCalendar.fromSolar(today);
        return lunar == null ? "" : lunar.monthDay();
    }

    private String lunarFullText() {
        LocalDate today = LocalDate.now(settings.zoneId());
        LunarCalendar.Lunar lunar = LunarCalendar.fromSolar(today);
        if (lunar == null) {
            return String.valueOf(today.getYear());
        }
        return "农历" + lunar.zodiacYear() + "年 " + lunar.monthDay();
    }

    private static String firstNonBlank(String first, String fallback) {
        return first == null || first.isBlank() ? fallback : first;
    }
}
