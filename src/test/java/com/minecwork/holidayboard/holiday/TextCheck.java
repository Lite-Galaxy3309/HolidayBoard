package com.minecwork.holidayboard.holiday;

import com.minecwork.holidayboard.util.Text;
import org.bukkit.ChatColor;

/**
 * Verification for the colour pipeline. This is the check that would have caught the
 * "Legacy formatting codes have been detected in a MiniMessage string" server error, where a
 * string produced by {@link Text#color(String)} was handed back to MiniMessage.
 *
 * <p>Only {@link Text#color(String)} and {@link Text#strip(String)} are exercised here, because
 * those two need no Adventure runtime beyond the legacy serializer that ships with Bukkit.
 */
public final class TextCheck {

    private static final char SECTION = '\u00a7';

    private TextCheck() {
    }

    /** @return the number of failed checks */
    public static int run() {
        int fail = 0;

        // Classic codes must match the plain Bukkit translation exactly.
        fail += expectLegacy("&6&lHolidayBoard");
        fail += expectLegacy("&7| &fTPS &a20.0 &7| &f2026年");
        fail += expectLegacy("plain text");
        fail += expectLegacy("\u00a7aalready legacy");

        // Hex is preserved in the vanilla form, so the sidebar renders a real hex colour instead
        // of the nearest of the sixteen legacy colours. It is deliberately NOT collapsed into
        // &#RRGGBB: Text.color() returns the section-sign form for every notation.
        String hex1 = SECTION + "x" + SECTION + "1" + SECTION + "2" + SECTION + "a"
                + SECTION + "b" + SECTION + "3" + SECTION + "4hi";
        fail += expect("&#12AB34hi", hex1, "hash hex");
        fail += expect("&x&1&2&A&B&3&4hi", hex1, "spigot hex");
        fail += expect("<#12AB34>hi", hex1, "minimessage hex");

        // MiniMessage tags must survive the round trip.
        fail += expect("<red>hi", SECTION + "chi", "minimessage colour");
        fail += expect("<bold>&ahi", SECTION + "l" + SECTION + "ahi", "tag plus classic");
        fail += expect("<gold>&lTab", SECTION + "6" + SECTION + "lTab", "tag next to classic");

        // MiniMessage's named gold is exactly #ffaa00, which Adventure normalises to the name.
        fail += expect("<#FFAA00>hi", SECTION + "6hi", "hex equal to a named colour");

        // An unknown tag is literal text, not a crash.
        if (!Text.color("<notatag>x").equals("<notatag>x")) {
            System.out.println("TEXT FAIL unknown tag -> " + describe(Text.color("<notatag>x")));
            fail++;
        }

        // The classic path must produce exactly the codes it was given, nothing extra.
        String coloured = Text.color("&7| &fTPS &a%tps%");
        if (!coloured.equals(SECTION + "7| " + SECTION + "fTPS " + SECTION + "a%tps%")) {
            System.out.println("TEXT FAIL layout -> " + describe(coloured));
            fail++;
        }

        // Stripping must give back the visible text only.
        String stripped = Text.strip("<yellow>距离春节还有 <green>3 <yellow>天");
        if (!stripped.equals("距离春节还有 3 天")) {
            System.out.println("TEXT FAIL strip -> " + describe(stripped));
            fail++;
        }

        if (fail == 0) {
            System.out.println("colour pipeline ok");
        }
        return fail;
    }

    /** Compares against the plain Bukkit translation, which classic codes must match exactly. */
    private static int expectLegacy(String input) {
        String got = Text.color(input);
        String want = ChatColor.translateAlternateColorCodes('&', input);
        if (!got.equals(want)) {
            System.out.println("TEXT FAIL [legacy " + describe(input) + "] got=" + describe(got)
                    + " want=" + describe(want));
            return 1;
        }
        return 0;
    }

    private static int expect(String input, String want, String label) {
        String got = Text.color(input);
        if (!got.equals(want)) {
            System.out.println("TEXT FAIL [" + label + "] got=" + describe(got) + " want=" + describe(want));
            return 1;
        }
        return 0;
    }

    private static String describe(String value) {
        StringBuilder out = new StringBuilder();
        for (char c : value.toCharArray()) {
            if (c == SECTION) {
                out.append("<S>");
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
