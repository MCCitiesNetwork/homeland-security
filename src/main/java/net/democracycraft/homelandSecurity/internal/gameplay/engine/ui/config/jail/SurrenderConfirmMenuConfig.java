package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the surrender dialog and every message the surrender flow can answer with.
 * <p>
 * Placeholders available to all templates:
 * <ul>
 *   <li>{@code %player_name%} - the player turning themselves in</li>
 *   <li>{@code %jail_name%} - the jail they will be booked into</li>
 *   <li>{@code %wanted_level%} - what they are wanted at</li>
 *   <li>{@code %wanted_reasons%} - every reason filed since their last jailing</li>
 *   <li>{@code %sentence%} - the sentence a surrender files, rendered</li>
 *   <li>{@code %arrest_sentence%} - the sentence an arrest would have filed, rendered</li>
 * </ul>
 * Chat templates left empty are skipped, the same convention the notification configs use.
 */
public class SurrenderConfirmMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;

    private final String menuTitleMiniMessage;

    private final String infoLineMiniMessage;

    private final String chargesLineMiniMessage;

    private final String sentenceLineMiniMessage;

    private final String comparisonLineMiniMessage;

    private final String destinationLineMiniMessage;

    private final int bodyWidth;

    private final String confirmButtonMiniMessage;

    private final int confirmButtonWidth;

    private final String cancelButtonMiniMessage;

    private final int cancelButtonWidth;

    private final String surrenderedMiniMessage;

    private final @NotNull Map<String, String> placeholders;

    public SurrenderConfirmMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String infoLineMiniMessage,
            @NotNull String chargesLineMiniMessage,
            @NotNull String sentenceLineMiniMessage,
            @NotNull String comparisonLineMiniMessage,
            @NotNull String destinationLineMiniMessage,
            int bodyWidth,
            @NotNull String confirmButtonMiniMessage,
            int confirmButtonWidth,
            @NotNull String cancelButtonMiniMessage,
            int cancelButtonWidth,
            @NotNull String surrenderedMiniMessage,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.infoLineMiniMessage = infoLineMiniMessage;
        this.chargesLineMiniMessage = chargesLineMiniMessage;
        this.sentenceLineMiniMessage = sentenceLineMiniMessage;
        this.comparisonLineMiniMessage = comparisonLineMiniMessage;
        this.destinationLineMiniMessage = destinationLineMiniMessage;
        this.bodyWidth = bodyWidth;
        this.confirmButtonMiniMessage = confirmButtonMiniMessage;
        this.confirmButtonWidth = confirmButtonWidth;
        this.cancelButtonMiniMessage = cancelButtonMiniMessage;
        this.cancelButtonWidth = cancelButtonWidth;
        this.surrenderedMiniMessage = surrenderedMiniMessage;
        this.placeholders = Map.copyOf(placeholders);
    }

    /**
     * Adapter constructor pre-binding the placeholders for one screen.
     */
    public SurrenderConfirmMenuConfig(
            @NotNull SurrenderConfirmMenuSettings settings,
            @NotNull Map<String, String> placeholders
    ) {
        this(
                settings.menuTitleMiniMessage(),
                settings.infoLineMiniMessage(),
                settings.chargesLineMiniMessage(),
                settings.sentenceLineMiniMessage(),
                settings.comparisonLineMiniMessage(),
                settings.destinationLineMiniMessage(),
                settings.bodyWidth(),
                settings.confirmButtonMiniMessage(),
                settings.confirmButtonWidth(),
                settings.cancelButtonMiniMessage(),
                settings.cancelButtonWidth(),
                settings.surrenderedMiniMessage(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getInfoLine() {
        return MiniMessageUtil.parseOrPlain(infoLineMiniMessage, placeholders);
    }

    public @NotNull Component getChargesLine() {
        return MiniMessageUtil.parseOrPlain(chargesLineMiniMessage, placeholders);
    }

    public @NotNull Component getSentenceLine() {
        return MiniMessageUtil.parseOrPlain(sentenceLineMiniMessage, placeholders);
    }

    /**
     * The line contrasting a surrender with an arrest, or null when it is not configured. The
     * caller decides whether the contrast is true before showing it.
     */
    public @Nullable Component getComparisonLine() {
        return parseOrNull(comparisonLineMiniMessage);
    }

    public @NotNull Component getDestinationLine() {
        return MiniMessageUtil.parseOrPlain(destinationLineMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBodyWidth() {
        return bodyWidth >= 1 && bodyWidth <= 1024 ? bodyWidth : DEFAULT_WIDTH;
    }

    public @NotNull Component getConfirmButton() {
        return MiniMessageUtil.parseOrPlain(confirmButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getConfirmButtonWidth() {
        return confirmButtonWidth >= 1 && confirmButtonWidth <= 1024 ? confirmButtonWidth : DEFAULT_WIDTH;
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCancelButtonWidth() {
        return cancelButtonWidth >= 1 && cancelButtonWidth <= 1024 ? cancelButtonWidth : DEFAULT_WIDTH;
    }

    public @Nullable Component getSurrenderedMessage() {
        return parseOrNull(surrenderedMiniMessage);
    }

    /**
     * Parses a chat template, treating a blank one as disabled so callers can fall back to a plain
     * default instead of answering with an empty line.
     */
    private @Nullable Component parseOrNull(@Nullable String template) {
        if (template == null || template.isBlank()) {
            return null;
        }
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }
}
