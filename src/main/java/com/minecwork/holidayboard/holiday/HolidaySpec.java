package com.minecwork.holidayboard.holiday;

/**
 * One configurable holiday entry.
 *
 * <p>Either a fixed solar date ({@code lunar = false}, {@code month} + {@code day}) or a
 * Chinese calendar date ({@code lunar = true}, {@code lunarMonth} + {@code lunarDay}), or a
 * computed solar term such as Qingming.
 */
public final class HolidaySpec {

    /** How the date of a holiday is obtained. */
    public enum Kind {
        /** Fixed Gregorian month/day, e.g. National Day = 10-01. */
        SOLAR,
        /** Chinese calendar month/day, e.g. Spring Festival = lunar 1-1. */
        LUNAR,
        /** Computed 24 solar term (only Qingming is used by default). */
        QINGMING
    }

    private final String id;
    private String name;
    private boolean enabled = true;
    private Kind kind = Kind.SOLAR;
    private int month = 1;
    private int day = 1;
    private int lunarMonth = 1;
    private int lunarDay = 1;
    private boolean lunarLeap;
    private int durationDays = 1;
    private String icon = "";

    private String textFormat;
    private String textToday;
    private String textUpcoming;
    private String textOngoing;
    private String textPast;

    public HolidaySpec(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name == null ? id : name;
    }

    public HolidaySpec setName(String name) {
        this.name = name;
        return this;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public HolidaySpec setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    public Kind getKind() {
        return kind;
    }

    public HolidaySpec setKind(Kind kind) {
        this.kind = kind;
        return this;
    }

    public int getMonth() {
        return month;
    }

    public HolidaySpec setMonth(int month) {
        this.month = month;
        return this;
    }

    public int getDay() {
        return day;
    }

    public HolidaySpec setDay(int day) {
        this.day = day;
        return this;
    }

    public int getLunarMonth() {
        return lunarMonth;
    }

    public HolidaySpec setLunarMonth(int lunarMonth) {
        this.lunarMonth = lunarMonth;
        return this;
    }

    public int getLunarDay() {
        return lunarDay;
    }

    public HolidaySpec setLunarDay(int lunarDay) {
        this.lunarDay = lunarDay;
        return this;
    }

    public boolean isLunarLeap() {
        return lunarLeap;
    }

    public HolidaySpec setLunarLeap(boolean lunarLeap) {
        this.lunarLeap = lunarLeap;
        return this;
    }

    /** How many days the holiday lasts, counted from its first day. */
    public int getDurationDays() {
        return Math.max(1, durationDays);
    }

    public HolidaySpec setDurationDays(int durationDays) {
        this.durationDays = durationDays;
        return this;
    }

    /** Optional decoration placed in front of the name, e.g. 🎉. */
    public String getIcon() {
        return icon == null ? "" : icon;
    }

    public HolidaySpec setIcon(String icon) {
        this.icon = icon;
        return this;
    }

    public String getTextFormat() {
        return textFormat;
    }

    public HolidaySpec setTextFormat(String textFormat) {
        this.textFormat = textFormat;
        return this;
    }

    public String getTextToday() {
        return textToday;
    }

    public HolidaySpec setTextToday(String textToday) {
        this.textToday = textToday;
        return this;
    }

    public String getTextUpcoming() {
        return textUpcoming;
    }

    public HolidaySpec setTextUpcoming(String textUpcoming) {
        this.textUpcoming = textUpcoming;
        return this;
    }

    public String getTextOngoing() {
        return textOngoing;
    }

    public HolidaySpec setTextOngoing(String textOngoing) {
        this.textOngoing = textOngoing;
        return this;
    }

    public String getTextPast() {
        return textPast;
    }

    public HolidaySpec setTextPast(String textPast) {
        this.textPast = textPast;
        return this;
    }

    /** Full name including the icon, e.g. {@code 🎉 春节}. */
    public String displayName() {
        String i = getIcon();
        return i.isEmpty() ? getName() : i + " " + getName();
    }

    @Override
    public String toString() {
        return "HolidaySpec{" + id + " " + getName() + " " + kind + "}";
    }
}
