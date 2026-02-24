package net.democracycraft.homelandSecurity.internal.util.minimessage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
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

}
