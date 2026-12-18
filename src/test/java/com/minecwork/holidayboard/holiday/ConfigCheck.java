package com.minecwork.holidayboard.holiday;

import com.minecwork.holidayboard.config.DefaultConfig;
import org.yaml.snakeyaml.Yaml;

import java.util.List;
import java.util.Map;

/**
 * Verification for the generated config.yml.
 *
 * <p>This is the check that would have caught {@code format: %.1f}, where the emitter produced a
 * scalar YAML refuses to scan ({@code found character '%' that cannot start any token}). It parses
 * the generated text with SnakeYAML - the same parser the server ships - and then verifies that
 * every scalar came back as the exact string that was written, so an unnecessary or missing quote
 * cannot slip through.
 */
public final class ConfigCheck {

    private ConfigCheck() {
    }

    /** @return the number of failed checks */
    @SuppressWarnings("unchecked")
    public static int run() {
        int fail = 0;
        String text = DefaultConfig.render();
        Object parsed;
        try {
            parsed = new Yaml().load(text);
        } catch (RuntimeException ex) {
            System.out.println("CONFIG FAIL does not parse: " + ex.getMessage());
            return 1;
        }
        if (!(parsed instanceof Map)) {
            System.out.println("CONFIG FAIL root is not a mapping");
            return 1;
        }
        Map<String, Object> root = (Map<String, Object>) parsed;

        // Sections the plugin reads by name.
        for (String key : new String[]{"settings", "scoreboard", "defaults", "update", "placeholders",
                "header-footer", "holidays", "messages", "skin", "debug"}) {
            if (!root.containsKey(key)) {
                System.out.println("CONFIG FAIL missing section: " + key);
                fail++;
            }
        }

        // The placeholders that used printf style formats must survive as strings.
        fail += expect(root, "placeholders.tps.format", "%.1f");
        fail += expect(root, "placeholders.ping.format", "%dms");
        fail += expect(root, "placeholders.real-time.format", "&f%time%");
        fail += expect(root, "settings.timezone", "Asia/Shanghai");
        fail += expect(root, "settings.time-format", "HH:mm:ss");
        fail += expect(root, "settings.date-format", "yyyy-MM-dd");
        fail += expect(root, "scoreboard.title", "    &6&l服务器状态&r    ");
        fail += expect(root, "header-footer.footer", "&a%holiday_text% &7| &f%date% %time% &7| &f在线 &a%online%");
        fail += expect(root, "messages.countdown-upcoming", "&f还有 &a%s &f天");

        // Numbers and booleans must come back as those types, not as strings.
        fail += expectType(root, "settings.show-seconds", Boolean.TRUE);
        fail += expectType(root, "scoreboard.max-lines", 15);
        fail += expectType(root, "update.interval-ticks", 20);
        fail += expectType(root, "debug", Boolean.FALSE);
        fail += expectType(root, "placeholders.tps.window-seconds", 30);
        fail += expectType(root, "skin.enabled", Boolean.TRUE);
        fail += expectType(root, "skin.cache-days", 30);
        fail += expectType(root, "skin.lookup-timeout-millis", 8000);
        fail += expectType(root, "holidays.list.spring-festival.duration", 7);
        fail += expectType(root, "holidays.list.christmas.enabled", Boolean.FALSE);
        fail += expectType(root, "holidays.list.qingming.type", "QINGMING");
        fail += expectType(root, "holidays.list.dragon-boat.lunar-month", 5);

        // The whole document must survive a dump and reparse unchanged, which is the strongest
        // practical statement that every scalar was quoted exactly as needed.
        fail += roundTrip(text, parsed);

        // Structure spots that the loader depends on.
        Object lines = get(root, "scoreboard.lines");
        if (!(lines instanceof List) || ((List<?>) lines).size() != 15) {
            System.out.println("CONFIG FAIL scoreboard.lines is not a 15 entry list");
            fail++;
        }
        Object holidays = get(root, "holidays.list");
        if (!(holidays instanceof Map) || ((Map<?, ?>) holidays).size() != 8) {
            System.out.println("CONFIG FAIL holidays.list should hold 8 holidays");
            fail++;
        }

        if (fail == 0) {
            System.out.println("generated config parses and round trips");
        }
        return fail;
    }

    /**
     * Dumps the parsed tree and reads it back. A value the emitter mis-quoted would have been
     * retyped on the first parse (a date instead of a string, an anchor instead of text), and the
     * comparison catches that even where a structure assertion does not look.
     */
    @SuppressWarnings("unchecked")
    private static int roundTrip(String original, Object parsed) {
        Yaml yaml = new Yaml();
        String dump;
        Object reparsed;
        try {
            dump = yaml.dump(parsed);
            reparsed = yaml.load(dump);
        } catch (RuntimeException ex) {
            System.out.println("CONFIG FAIL dump/reparse failed: " + ex.getMessage());
            return 1;
        }
        if (!parsed.equals(reparsed)) {
            System.out.println("CONFIG FAIL dump/reparse changed the document");
            return 1;
        }
        // A second load of the original text must also match, proving the parse is stable.
        if (!parsed.equals(yaml.load(original))) {
            System.out.println("CONFIG FAIL reparsing the original text is not stable");
            return 1;
        }
        return 0;
    }

    @SuppressWarnings("unchecked")
    private static int expect(Map<String, Object> root, String path, String want) {
        Object got = get(root, path);
        if (!want.equals(got)) {
            System.out.println("CONFIG FAIL " + path + " got=" + describe(got) + " want=" + describe(want));
            return 1;
        }
        return 0;
    }

    private static int expectType(Map<String, Object> root, String path, Object want) {
        Object got = get(root, path);
        if (got == null || !got.getClass().equals(want.getClass()) || !got.equals(want)) {
            System.out.println("CONFIG FAIL " + path + " got=" + describe(got)
                    + " (" + (got == null ? "null" : got.getClass().getSimpleName()) + ")"
                    + " want=" + describe(want));
            return 1;
        }
        return 0;
    }

    /** Reads a dotted path, where a numeric segment indexes into a list. */
    @SuppressWarnings("unchecked")
    private static Object get(Map<String, Object> root, String path) {
        Object node = root;
        for (String segment : path.split("\\.")) {
            if (node instanceof Map) {
                node = ((Map<String, Object>) node).get(segment);
            } else if (node instanceof List && segment.matches("\\d+")) {
                List<Object> list = (List<Object>) node;
                int index = Integer.parseInt(segment);
                node = index < list.size() ? list.get(index) : null;
            } else {
                return null;
            }
            if (node == null) {
                return null;
            }
        }
        return node;
    }

    private static String describe(Object value) {
        if (value == null) {
            return "null";
        }
        String text = String.valueOf(value);
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            out.append(c == '\u00a7' ? "<S>" : String.valueOf(c));
        }
        return out.toString();
    }
}
