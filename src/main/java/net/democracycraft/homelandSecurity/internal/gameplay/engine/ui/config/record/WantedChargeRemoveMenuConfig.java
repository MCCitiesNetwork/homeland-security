package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration for the confirmation shown before one wanted charge is removed.
 * <p>
 * Screen-wide placeholders: {@code %player_name%}, {@code %reason%} (what the charge was filed for),
 * {@code %points%} and {@code %sentence%} (what removing it takes off). The removed reply also
 * resolves {@code %wanted_level%}. A blank chat template falls back to plain text at the call site.
 */
public class WantedChargeRemoveMenuConfig implements DialogConfig {

    private static final int DEFAULT_WIDTH = 200;
    private static final int DEFAULT_MAX_LENGTH = 128;

    private final String menuTitleMiniMessage;

    private final String infoTextMiniMessage;

    private final int infoTextWidth;

    private final String reasonInputLabelMiniMessage;

    private final int reasonInputWidth;

    private final int reasonInputMaxLength;

    private final String confirmButtonMiniMessage;

    private final int confirmButtonWidth;

    private final String cancelButtonMiniMessage;

    private final int cancelButtonWidth;

    private final String removedMiniMessage;

    private final String notOutstandingMiniMessage;

    private final String missingReasonMiniMessage;

    private final @NotNull Map<String, String> placeholders;

    public WantedChargeRemoveMenuConfig(
            @NotNull WantedChargeRemoveMenuSettings settings,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = settings.menuTitleMiniMessage();
        this.infoTextMiniMessage = settings.infoTextMiniMessage();
        this.infoTextWidth = settings.infoTextWidth();
        this.reasonInputLabelMiniMessage = settings.reasonInputLabelMiniMessage();
        this.reasonInputWidth = settings.reasonInputWidth();
        this.reasonInputMaxLength = settings.reasonInputMaxLength();
        this.confirmButtonMiniMessage = settings.confirmButtonMiniMessage();
        this.confirmButtonWidth = settings.confirmButtonWidth();
        this.cancelButtonMiniMessage = settings.cancelButtonMiniMessage();
        this.cancelButtonWidth = settings.cancelButtonWidth();
        this.removedMiniMessage = settings.removedMiniMessage();
        this.notOutstandingMiniMessage = settings.notOutstandingMiniMessage();
        this.missingReasonMiniMessage = settings.missingReasonMiniMessage();
        this.placeholders = Map.copyOf(placeholders);
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getInfoText() {
        return MiniMessageUtil.parseOrPlain(infoTextMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getInfoTextWidth() {
        return clampWidth(infoTextWidth);
    }

    public @NotNull Component getReasonInputLabel() {
        return MiniMessageUtil.parseOrPlain(reasonInputLabelMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getReasonInputWidth() {
        return clampWidth(reasonInputWidth);
    }

    public int getReasonInputMaxLength() {
        return reasonInputMaxLength > 0 ? reasonInputMaxLength : DEFAULT_MAX_LENGTH;
    }

    public @NotNull Component getConfirmButton() {
        return MiniMessageUtil.parseOrPlain(confirmButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getConfirmButtonWidth() {
        return clampWidth(confirmButtonWidth);
    }

    public @NotNull Component getCancelButton() {
        return MiniMessageUtil.parseOrPlain(cancelButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getCancelButtonWidth() {
        return clampWidth(cancelButtonWidth);
    }

    public @Nullable Component getRemovedMessage(@NotNull Map<String, String> extraPlaceholders) {
        return parseOrNull(removedMiniMessage, extraPlaceholders);
    }

    public @Nullable Component getNotOutstandingMessage() {
        return parseOrNull(notOutstandingMiniMessage, Map.of());
    }

    public @Nullable Component getMissingReasonMessage() {
        return parseOrNull(missingReasonMiniMessage, Map.of());
    }

    /**
     * Parses a chat template, treating a blank one as disabled so the call site can fall back to
     * plain text instead of answering with an empty line.
     */
    private @Nullable Component parseOrNull(@Nullable String template, @NotNull Map<String, String> extraPlaceholders) {
        if (template == null || template.isBlank()) {
            return null;
        }

        Map<String, String> merged = new HashMap<>(placeholders);
        merged.putAll(extraPlaceholders);
        return MiniMessageUtil.parseOrPlain(template, merged);
    }

    private static @Range(from = 1, to = 1024) int clampWidth(int width) {
        return width >= 1 && width <= 1024 ? width : DEFAULT_WIDTH;
    }
}
