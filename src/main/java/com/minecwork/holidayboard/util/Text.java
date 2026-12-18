package com.minecwork.holidayboard.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Colour handling for every string that reaches a player.
 *
 * <p>Three notations are accepted in the config, so an admin may paste whichever they like:
 *
 * <ul>
 *   <li>classic codes: {@code &a}, {@code &l}, {@code &r}</li>
 *   <li>hex codes: {@code &#12AB34} or {@code &x&1&2&A&B&3&4}</li>
 *   <li>MiniMessage tags: {@code <red>}, {@code <bold>}, {@code <#12AB34>}</li>
 * </ul>
 *
 * <p>The pipeline is strictly one way: MiniMessage only ever sees the raw config notation, and
 * the legacy section-sign form is only ever produced at the end. That ordering is what keeps
 * Adventure from rejecting its own output with
 * <em>"Legacy formatting codes have been detected in a MiniMessage string"</em>, which is exactly
 * what happens when a {@link #color(String)} result is handed back to
 * {@link #component(String)}.
 */
public final class Text {

    /** {@code &#RRGGBB} */
    private static final Pattern HEX_HASH = Pattern.compile("&#([0-9a-fA-F]{6})");
    /** {@code &x&R&R&G&G&B&B}, the notation the vanilla client copies around. */
    private static final Pattern HEX_SPIGOT = Pattern.compile("&x(&[0-9a-fA-F]){6}");
    /** Anything that looks like a MiniMessage tag. */
    private static final Pattern MINI_TAG = Pattern.compile("<[^<>]{1,64}>");
    /** The section sign the client reads formatting from. */
    private static final char SECTION = '\u00a7';

    /**
     * Legacy serializers configured for the notation the vanilla client actually renders.
     *
     * <p>Two settings matter and both are easy to get wrong:
     *
     * <ul>
     *   <li>{@code hexColors()} keeps hex colours instead of collapsing them to the nearest of
     *       the sixteen legacy colours.</li>
     *   <li>{@code useUnusualXRepeatedCharacterHexFormat()} emits {@code §x§1§2§a§b§3§4}. Without
     *       it Adventure writes {@code §#12ab34}, a form the client does not understand, so the
     *       colour silently disappears in game.</li>
     * </ul>
     */
    private static final LegacyComponentSerializer SECTION_SERIALIZER = LegacyComponentSerializer.builder()
            .character(SECTION).hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private static final LegacyComponentSerializer AMPERSAND_SERIALIZER = LegacyComponentSerializer.builder()
            .character('&').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private Text() {
    }

    /**
     * Renders a configured string to a legacy section-sign string.
     *
     * <p>This is the form the scoreboard, the tab list and plain messages all accept, and hex
     * colours keep the {@code §x§1§2§a§b§3§4} shape the client renders.
     */
    public static String color(String input) {
        return ChatColor.translateAlternateColorCodes('&', normalize(input));
    }

    /**
     * Renders a configured string as a component, for command feedback and the tab list.
     *
     * <p>Text that is already section-sign formatted is decoded directly rather than being sent
     * through MiniMessage, which would reject it.
     */
    public static Component component(String input) {
        String out = normalize(input);
        if (out.indexOf(SECTION) >= 0) {
            return SECTION_SERIALIZER.deserialize(out);
        }
        if (!MINI_TAG.matcher(out).find()) {
            return AMPERSAND_SERIALIZER.deserialize(out);
        }
        try {
            return MiniMessage.miniMessage().deserialize(out);
        } catch (RuntimeException ex) {
            return AMPERSAND_SERIALIZER.deserialize(out);
        }
    }

    /** Strips every colour code, used for console logging and debug output. */
    public static String strip(String input) {
        return input == null ? "" : ChatColor.stripColor(color(input));
    }

    /**
     * The single conversion step: MiniMessage first, on text guaranteed free of section signs,
     * then every remaining notation folded into the classic {@code &} form.
     */
    private static String normalize(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        // &#RRGGBB -> <#RRGGBB> so both the hex handling and MiniMessage agree on one form.
        String out = HEX_HASH.matcher(input).replaceAll("<#$1>");
        // &x&R&R&G&G&B&B -> &#RRGGBB, then the same MiniMessage hex form.
        Matcher spigot = HEX_SPIGOT.matcher(out);
        StringBuilder hex = new StringBuilder();
        while (spigot.find()) {
            String raw = spigot.group().replace("&", "").replace("x", "").replace("X", "");
            spigot.appendReplacement(hex, Matcher.quoteReplacement("&#" + raw));
        }
        spigot.appendTail(hex);
        out = HEX_HASH.matcher(hex.toString()).replaceAll("<#$1>");

        if (MINI_TAG.matcher(out).find()) {
            try {
                out = SECTION_SERIALIZER.serialize(MiniMessage.miniMessage().deserialize(out));
            } catch (RuntimeException ignored) {
                // Not MiniMessage after all; treat the whole string as classic codes.
            }
        }
        return legacyToAmpersand(out);
    }

    /** Rewrites {@code §x} pairs as {@code &x} so exactly one notation remains. */
    private static String legacyToAmpersand(String input) {
        if (input.indexOf(SECTION) < 0) {
            return input;
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == SECTION && i + 1 < input.length() && isFormatCode(input.charAt(i + 1))) {
                out.append('&').append(input.charAt(i + 1));
                i++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** True for the characters vanilla accepts behind a section sign. */
    private static boolean isFormatCode(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'k' && c <= 'o')
                || (c >= 'A' && c <= 'F') || (c >= 'K' && c <= 'O') || c == 'r' || c == 'R';
    }
}
