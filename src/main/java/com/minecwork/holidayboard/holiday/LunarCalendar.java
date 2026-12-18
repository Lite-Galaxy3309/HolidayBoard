package com.minecwork.holidayboard.holiday;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Lunisolar (Chinese calendar) conversion for 1900-2100.
 *
 * <p>Each lunar year is packed into one {@code int}, the well known "lunar info" layout:
 *
 * <pre>
 *   bits 0..3   leap month of that lunar year (0 = none, 1..12 = the repeated month)
 *   bits 4..15  month 1..12, one bit each: 1 = 30 day month, 0 = 29 day month
 *   bits 16..   lunar new year's day (1..30) - not carried here, see below
 * </pre>
 *
 * <p>The table starts at 1900. Instead of storing the new year's day per year, this class
 * derives it by adding up the month lengths from the epoch {@code 1900-01-31}, which is the
 * lunar new year of 1900. That keeps the table free of the high nibble entirely and makes a
 * typo in that nibble impossible. The derivation is checked against the known new year dates
 * 1901-2099 by {@code LunarCheck}.
 */
public final class LunarCalendar {

    /** Lunar new year of 1900, the epoch every conversion counts from. */
    private static final LocalDate EPOCH = LocalDate.of(1900, 1, 31);
    /** Packed lunar year data, index 0 = 1900, index 200 = 2100. */
    private static final int[] LUNAR_INFO = {
            0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
            0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
            0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
            0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
            0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
            0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
            0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
            0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
            0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
            0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x05ac0, 0x0ab60, 0x096d5, 0x092e0,
            0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
            0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
            0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
            0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
            0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
            0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
            0x092e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
            0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
            0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
            0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
            0x0d520
    };

    private static final String[] HEAVENLY_STEMS = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    private static final String[] EARTHLY_BRANCHES = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    private static final String[] ZODIAC = {"鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪"};
    private static final String[] MONTH_NAMES = {"正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊"};
    private static final String[] DAY_TENS = {"初", "十", "廿", "卅"};
    private static final String[] DAY_UNITS = {"十", "一", "二", "三", "四", "五", "六", "七", "八", "九"};

    private LunarCalendar() {
    }

    /** A date on the Chinese calendar: lunar year, month (1..12) and day (1..30). */
    public static final class Lunar {
        private final int year;
        private final int month;
        private final int day;
        private final boolean leap;

        Lunar(int year, int month, int day, boolean leap) {
            this.year = year;
            this.month = month;
            this.day = day;
            this.leap = leap;
        }

        public int getYear() {
            return year;
        }

        /** Lunar month 1..12, where 1 is 正月. */
        public int getMonth() {
            return month;
        }

        public int getDay() {
            return day;
        }

        /** True when the date falls into the leap (repeated) month. */
        public boolean isLeap() {
            return leap;
        }

        /** e.g. {@code 丙午 (马)}. */
        public String zodiacYear() {
            return LunarCalendar.zodiacYear(year);
        }

        /** e.g. {@code 正月初一}. */
        public String monthDay() {
            return (leap ? "闰" : "") + MONTH_NAMES[month - 1] + "月" + dayName(day);
        }

        @Override
        public String toString() {
            return "Lunar{" + year + "-" + (leap ? "leap-" : "") + month + "-" + day + " " + zodiacYear() + "}";
        }
    }

    /** True when lunar data exists for the given Gregorian year. */
    public static boolean isSupported(int solarYear) {
        return solarYear >= 1900 && solarYear <= 2100;
    }

    /** e.g. {@code 丙午 (马)}. */
    public static String zodiacYear(int lunarYear) {
        int stem = Math.floorMod(lunarYear - 4, 10);
        int branch = Math.floorMod(lunarYear - 4, 12);
        return HEAVENLY_STEMS[stem] + EARTHLY_BRANCHES[branch] + " (" + ZODIAC[branch] + ")";
    }

    /** Converts a Gregorian date into its Chinese calendar date, or null when out of range. */
    public static Lunar fromSolar(LocalDate solar) {
        if (solar == null || !isSupported(solar.getYear())) {
            return null;
        }
        int lunarYear = solar.getYear();
        int offset = (int) ChronoUnit.DAYS.between(newYearDay(lunarYear), solar);
        if (offset < 0) {
            // Before this Gregorian year's lunar new year, so the date still belongs to
            // the previous lunar year: move the whole previous year in front of it.
            offset += yearDays(lunarYear - 1 - 1900);
            lunarYear--;
        }
        int index = lunarYear - 1900;
        int leap = leapMonth(index);
        for (int month = 1; month <= 12; month++) {
            int len = monthDays(index, month);
            if (offset < len) {
                return new Lunar(lunarYear, month, offset + 1, false);
            }
            offset -= len;
            if (leap == month) {
                int leapLen = leapMonthDays(index);
                if (offset < leapLen) {
                    return new Lunar(lunarYear, month, offset + 1, true);
                }
                offset -= leapLen;
            }
        }
        // Unreachable for a consistent table; fall back to the last day of the year.
        return new Lunar(lunarYear, 12, monthDays(index, 12), false);
    }

    /**
     * Converts a Chinese calendar date into the matching Gregorian date, or null when the
     * combination does not exist in that year (for example a leap month the year does not have).
     *
     * @param lunarYear lunar year, e.g. 2026
     * @param month     lunar month 1..12
     * @param day       lunar day 1..30
     * @param leap      whether the leap copy of {@code month} is meant
     */
    public static LocalDate toSolar(int lunarYear, int month, int day, boolean leap) {
        if (lunarYear < 1900 || lunarYear > 2100 || month < 1 || month > 12 || day < 1 || day > 30) {
            return null;
        }
        int index = lunarYear - 1900;
        int leapMonth = leapMonth(index);
        if (leap && leapMonth != month) {
            return null;
        }
        int length = leap ? leapMonthDays(index) : monthDays(index, month);
        if (day > length) {
            return null;
        }
        int offset = 0;
        for (int m = 1; m < month; m++) {
            offset += monthDays(index, m);
        }
        if (leapMonth > 0 && leapMonth < month) {
            offset += leapMonthDays(index);
        }
        if (leap) {
            // The leap month follows the regular month of the same number.
            offset += monthDays(index, month) + day - 1;
        } else {
            offset += day - 1;
        }
        LocalDate newYear = newYearDay(lunarYear);
        return newYear == null ? null : newYear.plusDays(offset);
    }

    /** Gregorian date of the lunar new year (正月初一) of {@code lunarYear}. */
    public static LocalDate newYearDay(int lunarYear) {
        if (lunarYear < 1900 || lunarYear > 2100) {
            return null;
        }
        int index = lunarYear - 1900;
        int offset = 0;
        for (int i = 0; i < index; i++) {
            offset += yearDays(i);
        }
        return EPOCH.plusDays(offset);
    }

    /** Labelled date of the lunar new year, e.g. {@code 2026-02-17}. */
    public static String newYearText(int lunarYear) {
        LocalDate date = newYearDay(lunarYear);
        return date == null ? "未知" : date.toString();
    }

    /** Total days in the given lunar year, leap month included. */
    private static int yearDays(int index) {
        int total = 0;
        for (int m = 1; m <= 12; m++) {
            total += monthDays(index, m);
        }
        return total + leapMonthDays(index);
    }

    /** Leap month of the given lunar year, 0 when there is none. */
    public static int leapMonthOf(int lunarYear) {
        return lunarYear < 1900 || lunarYear > 2100 ? 0 : leapMonth(lunarYear - 1900);
    }

    private static int leapMonth(int index) {
        return LUNAR_INFO[index] & 0xf;
    }

    /**
     * Number of days of the leap month, 0 when the year has none.
     *
     * <p>The leap month carries its own length flag in bit 16, so it cannot reuse the flag
     * of the month it repeats.
     */
    private static int leapMonthDays(int index) {
        if (leapMonth(index) == 0) {
            return 0;
        }
        return ((LUNAR_INFO[index] >> 16) & 0x1) == 1 ? 30 : 29;
    }

    private static int monthDays(int index, int month) {
        if (month < 1 || month > 12) {
            return 0;
        }
        return ((LUNAR_INFO[index] >> (16 - month)) & 0x1) == 1 ? 30 : 29;
    }

    /** Chinese day name, e.g. 1 -&gt; 初一, 20 -&gt; 二十. */
    public static String dayName(int day) {
        if (day < 1 || day > 31) {
            return String.valueOf(day);
        }
        if (day == 10) {
            return "初十";
        }
        if (day == 20) {
            return "二十";
        }
        if (day == 30) {
            return "三十";
        }
        return DAY_TENS[day / 10] + DAY_UNITS[day % 10];
    }
}
