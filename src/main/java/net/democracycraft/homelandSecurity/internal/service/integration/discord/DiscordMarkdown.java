package net.democracycraft.homelandSecurity.internal.service.integration.discord;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps player-written text from becoming Discord formatting.
 * <p>
 * The Discord counterpart of the unparsed-tag rule in {@code MiniMessageUtil}: a template is
 * operator-authored and may use formatting, but a name or a jail reason is typed by a player, and
 * {@code [click here](https://...)} in a reason would otherwise render as a link in the embed.
 */
public final class DiscordMarkdown {

    /** Every character Discord's markdown gives a meaning to. A backslash before any of them renders it plainly. */
    private static final String SPECIAL = "\\*_~`|>#[]()";

    private DiscordMarkdown() {
    }

    public static @NotNull String escape(@Nullable String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder escaped = new StringBuilder(text.length() + 8);
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            if (SPECIAL.indexOf(character) >= 0) {
                escaped.append('\\');
            }
            escaped.append(character);
        }
        return escaped.toString();
    }
}
