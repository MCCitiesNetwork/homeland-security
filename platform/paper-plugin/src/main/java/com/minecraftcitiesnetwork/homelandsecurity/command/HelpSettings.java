package com.minecraftcitiesnetwork.homelandsecurity.command;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Optional;

/**
 * One config for every help screen - the plain command help and the admin one render through the
 * same four templates, so the look is decided once, not per command. What varies per command
 * (name, description, permission) arrives through placeholders; the descriptions themselves live
 * in code as components, injected into the parsed line rather than concatenated as text so their
 * own styling survives.
 */
@ConfigSerializable
public record HelpSettings(
        @Setting("header-minimessage") @Required @NotNull String headerMiniMessage,
        @Setting("line-minimessage") @Required @NotNull String lineMiniMessage,
        @Setting("footer-minimessage") @Required @NotNull String footerMiniMessage,
        @Setting("no-commands-minimessage") @Required @NotNull String noCommandsMiniMessage
) {

    /** Every template blank, so every surface draws its plain built-in default. */
    public static final @NotNull HelpSettings BLANK = new HelpSettings("", "", "", "");

    public @NotNull Optional<Component> getHeader(@NotNull Map<String, String> placeholders) {
        return parse(headerMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getFooter(@NotNull Map<String, String> placeholders) {
        return parse(footerMiniMessage, placeholders);
    }

    public @NotNull Optional<Component> getNoCommands(@NotNull Map<String, String> placeholders) {
        return parse(noCommandsMiniMessage, placeholders);
    }

    /**
     * Renders one help line, empty when the template is blank and the caller should use its
     * plain default. String placeholders substitute before parsing; the name and description are
     * components and replace their markers inside the parsed line, keeping their own styling.
     */
    public @NotNull Optional<Component> getLine(
            @NotNull Map<String, String> placeholders,
            @NotNull Component name,
            @NotNull Component description
    ) {
        return parse(lineMiniMessage, placeholders).map(parsed -> parsed
                .replaceText(TextReplacementConfig.builder().matchLiteral("%name%").replacement(name).build())
                .replaceText(TextReplacementConfig.builder().matchLiteral("%description%").replacement(description).build()));
    }

    private static @NotNull Optional<Component> parse(@NotNull String raw, @NotNull Map<String, String> placeholders) {
        if (raw.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(MiniMessageUtil.parseOrPlain(raw, placeholders));
    }
}
