package com.minecwork.holidayboard.holiday;

import com.minecwork.holidayboard.board.SidebarText;
import com.minecwork.holidayboard.monitor.TpsTracker;

/**
 * Verification for the rolling TPS average and the sidebar entry markers.
 *
 * <p>The sidebar checks exist because the client renders only sixteen characters of a scoreboard
 * entry name and drops the rest of the row with it, which is what truncated {@code 2026-10-07} to
 * {@code 2026-10-} in game. The fix is to carry the text in a team prefix instead, so these checks
 * assert that full length text survives and that entry markers stay short and distinct.
 */
public final class MonitorCheck {

    private MonitorCheck() {
    }

    /** @return the number of failed checks */
    public static int run() {
        int fail = 0;
        fail += tpsWindow();
        fail += tpsWraps();
        fail += sidebarEntries();
        if (fail == 0) {
            System.out.println("tps window and sidebar markers ok");
        }
        return fail;
    }

    private static int tpsWindow() {
        int fail = 0;
        TpsTracker tracker = new TpsTracker(30);
        long now = 1_000_000L;

        // Nothing sampled yet: the caller's fallback is used.
        if (tracker.average(now, 19.5D) != 19.5D) {
            System.out.println("TPS FAIL empty tracker ignored the fallback");
            fail++;
        }
        // Thirty samples of 20 make a 30 second average of exactly 20.
        for (int i = 0; i < 30; i++) {
            tracker.sample(20.0D, now + i * 1000L);
        }
        double full = tracker.average(now + 29_000L, 0.0D);
        if (Math.abs(full - 20.0D) > 1e-9) {
            System.out.println("TPS FAIL average of a steady 20 was " + full);
            fail++;
        }

        // A drop is reflected within the window, weighted by how many samples it covers.
        for (int i = 0; i < 10; i++) {
            tracker.sample(10.0D, now + 30_000L + i * 1000L);
        }
        double mixed = tracker.average(now + 39_000L, 0.0D);
        double expected = (20.0D * 20 + 10.0D * 10) / 30.0D;
        if (Math.abs(mixed - expected) > 1e-9) {
            System.out.println("TPS FAIL mixed average was " + mixed + " want " + expected);
            fail++;
        }

        // Samples older than the window must fall out of the average.
        double later = tracker.average(now + 39_000L + 31_000L, 20.0D);
        if (Math.abs(later - 20.0D) > 1e-9) {
            System.out.println("TPS FAIL stale samples still counted: " + later);
            fail++;
        }
        return fail;
    }

    private static int tpsWraps() {
        int fail = 0;
        TpsTracker tracker = new TpsTracker(5);
        long now = 2_000_000L;
        // Fill and overflow the ring, so every slot is overwritten at least once.
        for (int i = 0; i < 25; i++) {
            tracker.sample(i < 20 ? 5.0D : 15.0D, now + i * 1000L);
        }
        int samples = tracker.sampleCount(now + 24_000L);
        if (samples != 5) {
            System.out.println("TPS FAIL window should hold 5 samples, held " + samples);
            fail++;
        }
        double recent = tracker.average(now + 24_000L, 0.0D);
        if (Math.abs(recent - 15.0D) > 1e-9) {
            System.out.println("TPS FAIL after wrap average was " + recent + " want 15.0");
            fail++;
        }
        // Values outside the legal range are clamped rather than poisoning the average.
        TpsTracker clamp = new TpsTracker(2);
        clamp.sample(Double.NaN, now);
        clamp.sample(999.0D, now + 1000L);
        double clamped = clamp.average(now + 1000L, 0.0D);
        if (Math.abs(clamped - 20.0D) > 1e-9) {
            System.out.println("TPS FAIL clamping gave " + clamped);
            fail++;
        }
        return fail;
    }

    private static int sidebarEntries() {
        int fail = 0;
        // The marker must stay short and must not grow with the line number: it rides in the same
        // sixteen character entry name field the client truncates. A sidebar holds at most 15 rows.
        int longest = 0;
        for (int i = 0; i < 15; i++) {
            String marker = marker(i);
            longest = Math.max(longest, marker.length());
            if (!marker.startsWith("\u00a7r")) {
                System.out.println("SIDEBAR FAIL marker " + i + " does not start with a reset code");
                fail++;
            }
        }
        if (longest > 4) {
            System.out.println("SIDEBAR FAIL longest marker is " + longest + " chars");
            fail++;
        }
        // Markers must differ, or two rows collapse into one.
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 15; i++) {
            if (!seen.add(marker(i))) {
                System.out.println("SIDEBAR FAIL duplicate marker at line " + i);
                fail++;
            }
        }
        // The first line is the shortest possible marker, which is also the most common case.
        if (!marker(0).equals("\u00a7r_")) {
            System.out.println("SIDEBAR FAIL marker 0 is " + describe(marker(0)));
            fail++;
        }
        // A realistic long line must survive whole, which is the entire point of the change.
        String date = "\u00a77┃ \u00a7f2026-10-07 \u00a77星期三";
        if (!clean(date).equals(date)) {
            System.out.println("SIDEBAR FAIL date line was altered: " + clean(date));
            fail++;
        }
        String flag = "\u00a77┃ \u00a7f\uD83C\uDDE8\uD83C\uDDF3 \u00a7f国庆节 \u00a7e假期中 第 \u00a7f7 \u00a7e天";
        if (!clean(flag).equals(flag)) {
            System.out.println("SIDEBAR FAIL holiday line was altered");
            fail++;
        }
        // Only genuinely oversized text is trimmed, and never into a dangling section sign.
        String oversized = "\u00a7f" + "x".repeat(80);
        String trimmed = clean(oversized);
        if (trimmed.length() != 60 || trimmed.endsWith("\u00a7")) {
            System.out.println("SIDEBAR FAIL oversized trim gave length " + trimmed.length());
            fail++;
        }
        return fail;
    }

    // SidebarText is a plain helper class, so it is called directly.
    private static String marker(int index) {
        return SidebarText.entryMarker(index);
    }

    private static String clean(String text) {
        return SidebarText.cleanPrefix(text);
    }

    private static String describe(String value) {
        StringBuilder out = new StringBuilder();
        for (char c : value.toCharArray()) {
            out.append(c == SidebarText.SECTION ? "<S>" : String.valueOf(c));
        }
        return out.toString();
    }
}
