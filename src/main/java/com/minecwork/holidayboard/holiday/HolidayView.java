package com.minecwork.holidayboard.holiday;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * The holiday that is closest to "now", together with the numbers a placeholder needs.
 *
 * @param spec     the holiday definition
 * @param date     first day of that holiday occurrence
 * @param daysLeft days until it starts, 0 when it is today, negative while it already runs
 * @param inRange  true when today lies inside the holiday
 * @param dayIndex 1-based day inside a multi-day holiday, 0 when it does not run today
 * @param daysPast days since the holiday ended, 0 unless it is over
 */
public record HolidayView(HolidaySpec spec,
                          LocalDate date,
                          long daysLeft,
                          boolean inRange,
                          int dayIndex,
                          long daysPast) {

    public String name() {
        return spec.displayName();
    }

    /** e.g. {@code 今天}, {@code 还有12天}, {@code 已开始3天}, {@code 已过去5天}. */
    public String countdown(String todayText, String upcomingFormat, String ongoingFormat, String pastFormat) {
        if (inRange && dayIndex <= 1) {
            return todayText;
        }
        if (inRange) {
            return fill(ongoingFormat, dayIndex);
        }
        if (daysLeft > 0) {
            return fill(upcomingFormat, daysLeft);
        }
        if (daysPast > 0) {
            return fill(pastFormat, daysPast);
        }
        return todayText;
    }

    /** Whether the given day lies inside this holiday occurrence. */
    public boolean covers(LocalDate day) {
        long offset = ChronoUnit.DAYS.between(date, day);
        return offset >= 0 && offset < spec.getDurationDays();
    }

    /** 1-based day inside the holiday, 1 when {@code day} is its first day. */
    public int dayIndexOn(LocalDate day) {
        long offset = ChronoUnit.DAYS.between(date, day);
        return offset >= 0 && offset < spec.getDurationDays() ? (int) offset + 1 : 0;
    }

    /** {@code days} filled into a message template; supports {@code %s} and {@code %d}. */
    public static String fill(String template, long days) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        String value = String.valueOf(days);
        return template.replace("%s", value).replace("%d", value);
    }
}
