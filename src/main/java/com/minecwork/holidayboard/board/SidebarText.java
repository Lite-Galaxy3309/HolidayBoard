package com.minecwork.holidayboard.board;

/**
 * The two pieces of sidebar formatting that are worth testing on their own, kept out of the
 * scoreboard plumbing so they can be checked without a running server.
 *
 * <p>Why this exists: a sidebar row is a scoreboard <em>entry</em> plus a team <em>prefix</em>.
 * The client draws only the prefix, but it renders at most sixteen characters of an entry name and
 * discards the rest of the row with it. Putting the visible text in the entry name is therefore
 * what turns {@code 2026-10-07} into {@code 2026-10-} and {@code 🇨🇳 国庆节} into {@code CN 国}.
 * The text belongs in the prefix, and the entry is reduced to a short invisible marker.
 */
public final class SidebarText {

    /** Section sign, the character the client reads formatting from. */
    public static final char SECTION = '\u00a7';

    /**
     * Longest text handed to a team prefix.
     *
     * <p>The client accepts considerably more, but a prefix is a bounded field and a config typo
     * should degrade to a trimmed line rather than to a client side parse failure.
     */
    public static final int MAX_PREFIX_CHARS = 60;

    /**
     * Distinct single character delimiters, one per line.
     *
     * <p>Everything after the leading reset code is invisible, because the client renders the team
     * prefix instead of the entry. The entries still have to differ: two rows sharing an entry
     * would collapse into one.
     */
    private static final char[] DELIMITERS = {'_', '\u02cd', '\u02cc', '\u02c9', '\u02ca'};

    private SidebarText() {
    }

    /**
     * The invisible marker a row is attached to, unique per line index.
     *
     * <p>The index is written in base five over {@link #DELIMITERS}. Lines 0-4 need one digit and
     * lines 5-14 need two, so the marker is two to four characters including the reset code, and
     * it never reaches the sixteen character entry limit no matter how full the sidebar is. A
     * marker that simply grew with the line number would walk straight back into that limit.
     *
     * @param index line position, 0 based, at most 24
     */
    public static String entryMarker(int index) {
        int value = Math.max(0, index);
        StringBuilder digits = new StringBuilder(2);
        do {
            digits.append(DELIMITERS[value % DELIMITERS.length]);
            value /= DELIMITERS.length;
        } while (value > 0);
        return new StringBuilder(3).append(SECTION).append('r').append(digits.reverse()).toString();
    }

    /**
     * Trims a rendered line to the prefix budget, without ever leaving a dangling section sign.
     *
     * <p>Note that this is a {@value #MAX_PREFIX_CHARS} character budget, not the sixteen
     * characters an entry name is limited to - that limit is the bug this class exists to avoid.
     */
    public static String cleanPrefix(String text) {
        if (text == null) {
            return "";
        }
        String out = text.length() <= MAX_PREFIX_CHARS ? text : text.substring(0, MAX_PREFIX_CHARS);
        while (out.endsWith(String.valueOf(SECTION))) {
            out = out.substring(0, out.length() - 1);
        }
        return out;
    }
}
