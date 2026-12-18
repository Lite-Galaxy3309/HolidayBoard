package com.minecwork.holidayboard.holiday;

import java.time.LocalDate;

/** Throwaway check of the packed lunar table against known dates. Not shipped. */
public final class LunarCheck {

    public static void main(String[] args) {
        int fail = 0;
        // Known Chinese new year dates.
        int[][] newYears = {
                {2020, 1, 25}, {2021, 2, 12}, {2022, 2, 1}, {2023, 1, 22}, {2024, 2, 10},
                {2025, 1, 29}, {2026, 2, 17}, {2027, 2, 6}, {2028, 1, 26}, {2029, 2, 13},
                {2030, 2, 3}, {2031, 1, 23}, {2032, 2, 11}, {2033, 1, 31}, {2034, 2, 19},
                {2035, 2, 8}, {2019, 2, 5}, {2018, 2, 16}, {2017, 1, 28}, {2016, 2, 8},
                {2015, 2, 19}, {2014, 1, 31}, {2013, 2, 10}, {2012, 1, 23}, {2011, 2, 3},
                {2010, 2, 14}, {2009, 1, 26}, {2008, 2, 7}, {2007, 2, 18}, {2006, 1, 29},
                {2005, 2, 9}, {2004, 1, 22}, {2003, 2, 1}, {2002, 2, 12}, {2001, 1, 24},
                {2000, 2, 5}, {1999, 2, 16}, {1998, 1, 28}, {1997, 2, 7}, {1996, 2, 19},
                {1995, 1, 31}, {1994, 2, 10}, {1993, 1, 23}, {1992, 2, 4}, {1991, 2, 15},
                {1990, 1, 27}, {1989, 2, 6}, {1988, 2, 17}, {1987, 1, 29}, {1986, 2, 9},
                {1985, 2, 20}, {1984, 2, 2}, {1983, 2, 13}, {1982, 1, 25}, {1981, 2, 5},
                {1980, 2, 16}, {1979, 1, 28}, {1978, 2, 7}, {1977, 2, 18}, {1976, 1, 31},
                {1975, 2, 11}, {1974, 1, 23}, {1973, 2, 3}, {1972, 2, 15}, {1971, 1, 27},
                {1970, 2, 6}, {1969, 2, 17}, {1968, 1, 30}, {1967, 2, 9}, {1966, 1, 21},
                {1965, 2, 2}, {1964, 2, 13}, {1963, 1, 25}, {1962, 2, 5}, {1961, 2, 15},
                {1960, 1, 28}, {1959, 2, 8}, {1958, 2, 18}, {1957, 1, 31}, {1956, 2, 12},
                {1955, 1, 24}, {1954, 2, 3}, {1953, 2, 14}, {1952, 1, 27}, {1951, 2, 6},
                {1950, 2, 17}, {1949, 1, 29}, {1948, 2, 10}, {1947, 1, 22}, {1946, 2, 2},
                {1945, 2, 13}, {1944, 1, 25}, {1943, 2, 5}, {1942, 2, 15}, {1941, 1, 27},
                {1940, 2, 8}, {1939, 2, 19}, {1938, 1, 31}, {1937, 2, 11}, {1936, 1, 24},
                {1935, 2, 4}, {1934, 2, 14}, {1933, 1, 26}, {1932, 2, 6}, {1931, 2, 17},
                {1930, 1, 30}, {1929, 2, 10}, {1928, 1, 23}, {1927, 2, 2}, {1926, 2, 13},
                {1925, 1, 24}, {1924, 2, 5}, {1923, 2, 16}, {1922, 1, 28}, {1921, 2, 8},
                {1920, 2, 20}, {1919, 2, 1}, {1918, 2, 11}, {1917, 1, 23}, {1916, 2, 3},
                {1915, 2, 14}, {1914, 1, 26}, {1913, 2, 6}, {1912, 2, 18}, {1911, 1, 30},
                {1910, 2, 10}, {1909, 1, 22}, {1908, 2, 2}, {1907, 2, 13}, {1906, 1, 25},
                {1905, 2, 4}, {1904, 2, 16}, {1903, 1, 29}, {1902, 2, 8}, {1901, 2, 19}
        };
        for (int[] e : newYears) {
            LocalDate got;
            try {
                got = LunarCalendar.newYearDay(e[0]);
            } catch (RuntimeException ex) {
                System.out.println("NEWYEAR EX " + e[0] + " -> " + ex);
                fail++;
                continue;
            }
            LocalDate want = LocalDate.of(e[0], e[1], e[2]);
            if (got == null || !got.equals(want)) {
                System.out.println("NEWYEAR FAIL " + e[0] + " got=" + got + " want=" + want);
                fail++;
            }
        }

        // Known holiday dates (lunar Spring Festival / Mid-Autumn / Dragon Boat).
        Object[][] known = {
                {2026, 2, 17, "春节"}, {2026, 9, 25, "中秋"}, {2026, 6, 19, "端午"},
                {2025, 1, 29, "春节"}, {2025, 10, 6, "中秋"}, {2025, 5, 31, "端午"},
                {2024, 2, 10, "春节"}, {2024, 9, 17, "中秋"}, {2024, 6, 10, "端午"},
                {2023, 1, 22, "春节"}, {2023, 9, 29, "中秋"}, {2023, 6, 22, "端午"},
                {2022, 9, 10, "中秋"}, {2021, 9, 21, "中秋"}, {2020, 10, 1, "中秋"},
                {2033, 9, 8, "中秋"}
        };
        HolidayEngine engine = new HolidayEngine();
        for (Object[] k : known) {
            int year = (Integer) k[0];
            LocalDate want = LocalDate.of(year, (Integer) k[1], (Integer) k[2]);
            String kind = (String) k[3];
            HolidaySpec spec = new HolidaySpec("t");
            if (kind.equals("春节")) {
                spec.setKind(HolidaySpec.Kind.LUNAR).setLunarMonth(1).setLunarDay(1);
            } else if (kind.equals("中秋")) {
                spec.setKind(HolidaySpec.Kind.LUNAR).setLunarMonth(8).setLunarDay(15);
            } else {
                spec.setKind(HolidaySpec.Kind.LUNAR).setLunarMonth(5).setLunarDay(5);
            }
            LocalDate got = engine.resolve(spec, year - 1);
            if (got == null || got.getYear() != year) {
                got = engine.resolve(spec, year);
            }
            if (got == null || !got.equals(want)) {
                System.out.println("HOLIDAY FAIL " + year + " " + kind + " got=" + got + " want=" + want);
                fail++;
            }
        }

        // Round trip: solar -> lunar -> solar over a long range.
        for (LocalDate d = LocalDate.of(2020, 1, 1); d.isBefore(LocalDate.of(2031, 1, 1)); d = d.plusDays(1)) {
            LunarCalendar.Lunar l = LunarCalendar.fromSolar(d);
            if (l == null) {
                System.out.println("ROUNDTRIP null lunar " + d);
                fail++;
                break;
            }
            LocalDate back = LunarCalendar.toSolar(l.getYear(), l.getMonth(), l.getDay(), l.isLeap());
            if (!d.equals(back)) {
                System.out.println("ROUNDTRIP FAIL " + d + " -> " + l + " -> " + back);
                fail++;
                if (fail > 5) {
                    break;
                }
            }
        }

        // Spot checks of the calendar itself.
        check(LunarCalendar.fromSolar(LocalDate.of(2026, 2, 17)), 2026, 1, 1, false);
        check(LunarCalendar.fromSolar(LocalDate.of(2026, 1, 1)), 2025, 11, 13, false);

        System.out.println("qingming 2024=" + HolidayEngine.qingming(2024) + " 2025=" + HolidayEngine.qingming(2025)
                + " 2026=" + HolidayEngine.qingming(2026) + " 2027=" + HolidayEngine.qingming(2027));
        fail += TextCheck.run();
        fail += ConfigCheck.run();
        fail += MonitorCheck.run();
        fail += SkinCheck.run();
        System.out.println(fail == 0 ? "ALL LUNAR CHECKS PASSED" : ("FAILURES: " + fail));
    }

    private static void check(LunarCalendar.Lunar l, int y, int m, int d, boolean leap) {
        if (l == null || l.getYear() != y || l.getMonth() != m || l.getDay() != d || l.isLeap() != leap) {
            System.out.println("SPOT FAIL want " + y + "-" + (leap ? "leap" : "") + m + "-" + d + " got " + l);
        }
    }
}
