package com.minecwork.holidayboard.render;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A configured line or message with {@code %placeholder%} slots.
 *
 * <p>Resolution is intentionally cheap: templates are parsed once at load time into literal
 * and placeholder chunks, so a repaint only walks a tiny array.
 */
public final class Template {

    private static final Pattern PLACEHOLDER = Pattern.compile("%([a-zA-Z0-9_]+)%");

    private final String raw;
    private final String[] literals;
    private final String[] keys;

    private Template(String raw, String[] literals, String[] keys) {
        this.raw = raw;
        this.literals = literals;
        this.keys = keys;
    }

    /** Parses {@code raw} into a reusable template. */
    public static Template of(String raw) {
        String source = raw == null ? "" : raw;
        Matcher matcher = PLACEHOLDER.matcher(source);
        StringBuilder literal = new StringBuilder();
        java.util.List<String> literals = new java.util.ArrayList<>();
        java.util.List<String> keys = new java.util.ArrayList<>();
        int last = 0;
        while (matcher.find()) {
            literal.setLength(0);
            literal.append(source, last, matcher.start());
            literals.add(literal.toString());
            keys.add(matcher.group(1).toLowerCase(java.util.Locale.ROOT));
            last = matcher.end();
        }
        literals.add(source.substring(last));
        return new Template(source, literals.toArray(new String[0]), keys.toArray(new String[0]));
    }

    public String raw() {
        return raw;
    }

    /** Replaces every known placeholder; unknown ones are left untouched for easy spotting. */
    public String render(Placeholders values) {
        StringBuilder out = new StringBuilder(raw.length() + 32);
        for (int i = 0; i < keys.length; i++) {
            out.append(literals[i]);
            String key = keys[i];
            String value = values.get(key);
            out.append(value != null ? value : "%" + key + "%");
        }
        out.append(literals[literals.length - 1]);
        return out.toString();
    }

    /** True when the template contains at least one placeholder. */
    public boolean isDynamic() {
        return keys.length > 0;
    }

    @Override
    public String toString() {
        return raw;
    }
}
