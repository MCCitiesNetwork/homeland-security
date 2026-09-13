package net.democracycraft.homelandSecurity.internal.data.config.game;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * One config for every help screen - the plain command help and the admin one render through the
 * same four templates, so the look is decided once, not per command. What varies per command
 * (name, description, permission) arrives through placeholders; the descriptions themselves live
 * in code as components, injected into the parsed line rather than concatenated as text so their
 * own styling survives.
 */
@ConfigSerializable
public record HelpConfig(
        @Setting("header-minimessage") String headerMiniMessage,
        @Setting("line-minimessage") String lineMiniMessage,
        @Setting("footer-minimessage") String footerMiniMessage,
        @Setting("no-commands-minimessage") String noCommandsMiniMessage
) {

    public @Nullable Component getHeader(@NotNull Map<String, String> placeholders) {
        return parseOrNull(headerMiniMessage, placeholders);
    }

    public @Nullable Component getFooter(@NotNull Map<String, String> placeholders) {
        return parseOrNull(footerMiniMessage, placeholders);
    }

    public @Nullable Component getNoCommands(@NotNull Map<String, String> placeholders) {
        return parseOrNull(noCommandsMiniMessage, placeholders);
    }

    /**
     * Renders one help line, or null when the template is blank and the caller should use its
     * plain default. String placeholders substitute before parsing; the name and description are
     * components and replace their markers inside the parsed line, keeping their own styling.
     */
    public @Nullable Component getLine(
            @NotNull Map<String, String> placeholders,
            @NotNull Component name,
            @NotNull Component description
    ) {
        Component parsed = parseOrNull(lineMiniMessage, placeholders);
        if (parsed == null) {
            return null;
        }
        return parsed
                .replaceText(TextReplacementConfig.builder().matchLiteral("%name%").replacement(name).build())
                .replaceText(TextReplacementConfig.builder().matchLiteral("%description%").replacement(description).build());
    }

    private static @Nullable Component parseOrNull(@Nullable String raw, @NotNull Map<String, String> placeholders) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(raw, placeholders);
    }
}
