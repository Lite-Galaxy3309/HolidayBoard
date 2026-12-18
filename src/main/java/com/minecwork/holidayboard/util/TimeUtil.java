package com.minecwork.holidayboard.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Small time helpers shared by the placeholders. */
public final class TimeUtil {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter CLOCK_NO_SECONDS = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_CN = DateTimeFormatter.ofPattern("yyyy年MM月dd日");
    private static final String[] WEEKDAYS_CN = {"一", "二", "三", "四", "五", "六", "日"};

    private TimeUtil() {
    }

    /** Server clock in the configured time zone. */
    public static String clock(LocalDateTime now, boolean seconds) {
        return (seconds ? CLOCK : CLOCK_NO_SECONDS).format(now);
    }

    public static String date(LocalDateTime now, boolean chinese) {
        return (chinese ? DATE_CN : DATE).format(now);
    }

    /** 星期几, where Monday is 星期一. */
    public static String weekday(LocalDateTime now) {
        return "星期" + WEEKDAYS_CN[now.getDayOfWeek().getValue() - 1];
    }

    public static String weekday(LocalDate date) {
        return "星期" + WEEKDAYS_CN[date.getDayOfWeek().getValue() - 1];
    }

    /** Formats a millisecond duration as {@code 1天2小时3分}. */
    public static String duration(long millis) {
        long seconds = Math.max(0, millis / 1000L);
        long days = seconds / 86400L;
        long hours = seconds % 86400L / 3600L;
        long minutes = seconds % 3600L / 60L;
        long secs = seconds % 60L;
        StringBuilder sb = new StringBuilder();
        if (days > 0) {
            sb.append(days).append('天');
        }
        if (hours > 0) {
            sb.append(hours).append('小').append("时");
        }
        if (minutes > 0) {
            sb.append(minutes).append('分');
        }
        if (secs > 0 || sb.length() == 0) {
            sb.append(secs).append('秒');
        }
        return sb.toString();
    }

    /** Uptime of this process, for {@code /holidayboard info}. */
    public static String uptime(long millis) {
        return duration(millis);
    }

    /** Lower case name of a day, for {@code %holiday_date%} style placeholders. */
    public static String isoDate(LocalDate date) {
        return DATE.format(date);
    }

    public static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}
