package com.minecwork.holidayboard.holiday;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Works out the Gregorian dates of the configured holidays and picks the closest one.
 *
 * <p>The scan is static: it only depends on the current date, so callers may cache the
 * result and rebuild it when the day changes.
 */
public final class HolidayEngine {

    /** Years scanned before the current one, so a holiday that just ended is still found. */
    private static final int SCAN_YEARS_BACK = 1;
    /** Years scanned after the current one, so a year without a given lunar date is skipped safely. */
    private static final int SCAN_YEARS_FORWARD = 3;

    /**
     * Finds the holiday closest to {@code today}. A holiday that started within
     * {@code lookbackDays} still counts, so an ongoing multi-day holiday wins over a
     * distant one.
     *
     * @return the closest holiday, or null when nothing could be computed
     */
    public HolidayView findNearest(List<HolidaySpec> specs, LocalDate today, int lookbackDays) {
        if (specs == null || specs.isEmpty() || today == null) {
            return null;
        }
        long lookback = Math.max(0, lookbackDays);
        LocalDate limit = today.plusYears(SCAN_YEARS_FORWARD);
        List<Candidate> candidates = new ArrayList<>();

        for (HolidaySpec spec : specs) {
            if (spec == null || !spec.isEnabled()) {
                continue;
            }
            // A Chinese calendar holiday belongs to its lunar year, which overlaps two
            // Gregorian years, so both readings are tried and the duplicates are harmless.
            for (int year = today.getYear() - SCAN_YEARS_BACK; year <= today.getYear() + 1; year++) {
                LocalDate start = resolve(spec, year);
                if (start == null || start.isAfter(limit)) {
                    continue;
                }
                LocalDate end = start.plusDays(spec.getDurationDays() - 1L);
                if (end.isBefore(today.minusDays(lookback))) {
                    continue;
                }
                long daysLeft = start.until(today, ChronoUnit.DAYS) * -1;
                if (daysLeft < -lookback) {
                    continue;
                }
                candidates.add(new Candidate(spec, start, end, daysLeft));
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparing(Candidate::sortDate));
        Candidate best = candidates.get(0);
        return new HolidayView(best.spec, best.start, best.daysLeft, best.covers(today),
                best.dayIndexOn(today), best.daysPast(today));
    }

    /**
     * Gregorian date on which {@code spec} starts in the given year.
     *
     * <p>For {@link HolidaySpec.Kind#SOLAR} and {@link HolidaySpec.Kind#QINGMING} the year is
     * the Gregorian year; for {@link HolidaySpec.Kind#LUNAR} it is the lunar year.
     */
    public LocalDate resolve(HolidaySpec spec, int year) {
        switch (spec.getKind()) {
            case SOLAR:
                int month = clamp(spec.getMonth(), 1, 12);
                int day = clamp(spec.getDay(), 1, YearMonth.of(year, month).lengthOfMonth());
                return LocalDate.of(year, month, day);
            case LUNAR:
                return LunarCalendar.toSolar(year, clamp(spec.getLunarMonth(), 1, 12),
                        clamp(spec.getLunarDay(), 1, 30), spec.isLunarLeap());
            case QINGMING:
                return qingming(year);
            default:
                return null;
        }
    }

    /**
     * Qingming falls on 4 or 5 April. The century based solar term formula
     * {@code day = floor(Y * 0.2422 + C) - floor(Y / 4)} with {@code C = 4.81} holds for
     * 2000-2099, plus the documented exception years.
     */
    public static LocalDate qingming(int year) {
        double c = 4.81;
        int day = (int) Math.floor(year % 100 * 0.2422 + c) - (int) Math.floor((year % 100) / 4.0);
        if (year == 2084) {
            day += 1;
        }
        if (day < 1) {
            day = 5;
        }
        return LocalDate.of(year, 4, day);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class Candidate {
        private final HolidaySpec spec;
        private final LocalDate start;
        private final LocalDate end;
        private final long daysLeft;

        Candidate(HolidaySpec spec, LocalDate start, LocalDate end, long daysLeft) {
            this.spec = spec;
            this.start = start;
            this.end = end;
            this.daysLeft = daysLeft;
        }

        LocalDate sortDate() {
            return start;
        }

        boolean covers(LocalDate today) {
            return !today.isBefore(start) && !today.isAfter(end);
        }

        int dayIndexOn(LocalDate today) {
            if (!covers(today)) {
                return 0;
            }
            return (int) start.until(today, ChronoUnit.DAYS) + 1;
        }

        long daysPast(LocalDate today) {
            return today.isAfter(end) ? end.until(today, ChronoUnit.DAYS) : 0;
        }
    }
}
