package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedHelpConfig")
public class HelpConfig {

    @ConfigValue(fieldName = "header-minimessage", comment = "Shown once before the command list. Placeholders: %command% (the parent command, e.g. /hs or /hs admin). Leave empty for a plain default.")
    private final String headerMiniMessage;

    @ConfigValue(fieldName = "line-minimessage", comment = "One line per command the sender may use. Placeholders: %command% (the full command), %name% (the command display name), %description%, %permission%. Leave empty for a plain default.")
    private final String lineMiniMessage;

    @ConfigValue(fieldName = "footer-minimessage", comment = "Shown once after the command list. Placeholders: %command%. Leave empty for none.")
    private final String footerMiniMessage;

    @ConfigValue(fieldName = "no-commands-minimessage", comment = "Shown instead of the list when the sender may use none of the commands. Placeholders: %command%. Leave empty for a plain default.")
    private final String noCommandsMiniMessage;

    public HelpConfig(
            @Nullable String headerMiniMessage,
            @Nullable String lineMiniMessage,
            @Nullable String footerMiniMessage,
            @Nullable String noCommandsMiniMessage
    ) {
        this.headerMiniMessage = headerMiniMessage;
        this.lineMiniMessage = lineMiniMessage;
        this.footerMiniMessage = footerMiniMessage;
        this.noCommandsMiniMessage = noCommandsMiniMessage;
    }

    public HelpConfig(@NotNull GeneratedHelpConfig generated) {
        this(
                generated.getHeaderMiniMessage(),
                generated.getLineMiniMessage(),
                generated.getFooterMiniMessage(),
                generated.getNoCommandsMiniMessage()
        );
    }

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
