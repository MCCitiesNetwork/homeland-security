package net.democracycraft.homelandSecurity.internal.util.minimessage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class MiniMessageUtil {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    /**
     * Parses a text using MiniMessage. If parsing fails, returns a plain text {@link Component} with the same content.
     * If the input is null, returns an empty component.
     * @param text source string, possibly containing MiniMessage tags
     * @return parsed component or plain text component on error, or empty component if null
     */
    public static Component parseOrPlain(@Nullable String text) {
        if (text == null) {
            return Component.empty();
        }
        try {
            return MINI_MESSAGE.deserialize(text);
        } catch (Throwable parseError) {
            return Component.text(text);
        }
    }

    /**
     * Applies placeholders of the form %key% using a simple Map replacement, then parses with MiniMessage.
     * Falls back to plain text when MiniMessage parsing fails.
     * If the template is null, returns an empty component.
     * <p>
     * Values are substituted verbatim and therefore MAY carry MiniMessage markup: the plugin
     * itself feeds markup through placeholders (tool names, severity badges like
     * {@code <red>[NON-LETHAL]</red>}), and escaping them here would render the tags literally.
     * Values that originate from players (free-text dialog inputs) must be passed through
     * {@link #escape(String)} by the caller before they reach a placeholder map.
     *
     * @param template template string that may contain placeholders like %player%
     * @param placeholders map of placeholder keys to values; may be null or empty
     * @return parsed component or plain text component on error, or empty component if template is null
     */
    public static Component parseOrPlain(@Nullable String template, @Nullable Map<String, String> placeholders) {
        if (template == null) {
            return Component.empty();
        }
        String resolved = template;
        if (placeholders != null && !placeholders.isEmpty()) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String keyToken = entry.getKey();
                String valueText = entry.getValue() == null ? "" : entry.getValue();
                resolved = resolved.replace(keyToken, valueText);
            }
        }
        return parseOrPlain(resolved);
    }

    /**
     * Neutralizes MiniMessage markup in a value, so player-supplied text renders literally instead
     * of being parsed as tags. Apply at the point untrusted text is captured (dialog inputs,
     * command arguments), never to values the plugin builds itself.
     *
     * @param value the untrusted text, may be null
     * @return the value with its tags escaped, or an empty string when null
     */
    public static @NotNull String escape(@Nullable String value) {
        return value == null ? "" : MINI_MESSAGE.escapeTags(value);
    }

}
