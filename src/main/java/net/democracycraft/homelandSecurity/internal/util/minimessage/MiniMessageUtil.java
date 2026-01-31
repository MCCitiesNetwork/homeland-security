package net.democracycraft.homelandSecurity.internal.util.minimessage;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class MiniMessageUtil {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    /**
     * Parses a text using MiniMessage. If parsing fails, returns a plain text {@link Component} with the same content.
     * @param text source string, possibly containing MiniMessage tags
     * @return parsed component or plain text component on error
     */
    public static Component parseOrPlain(@NotNull String text) {
        try {
            return MINI_MESSAGE.deserialize(text);
        } catch (Throwable parseError) {
            return Component.text(text);
        }
    }

    /**
     * Applies placeholders of the form %key% using a simple Map replacement, then parses with MiniMessage.
     * Falls back to plain text when MiniMessage parsing fails.
     * @param template template string that may contain placeholders like %player%
     * @param placeholders map of placeholder keys to values; may be null
     * @return parsed component or plain text component on error
     */
    public static Component parseOrPlain(@NotNull String template, @NotNull Map<String, String> placeholders) {
        String resolved = template;
        if (!placeholders.isEmpty()) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String keyToken = entry.getKey();
                String valueText = entry.getValue() == null ? "" : entry.getValue();
                resolved = resolved.replace(keyToken, valueText);
            }
        }
        return parseOrPlain(resolved);
    }

}
