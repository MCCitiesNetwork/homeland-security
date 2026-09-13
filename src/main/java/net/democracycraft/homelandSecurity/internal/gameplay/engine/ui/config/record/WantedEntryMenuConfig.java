package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the wanted level entry detail menu: the full data of a single wanted level
 * change, opened from a row of the wanted level history menu.
 * <p>
 * Available placeholders (pre-bound per entry):
 * <ul>
 *   <li>{@code %player_name%} - The name of the criminal player</li>
 *   <li>{@code %wanted_level%} - The wanted level after the change</li>
 *   <li>{@code %previous_wanted_level%} - The wanted level before the change</li>
 *   <li>{@code %points%} - The wanted points the change added</li>
 *   <li>{@code %sentence%} - The jail time the charge adds to a sentence</li>
 *   <li>{@code %date%} - When the change happened</li>
 *   <li>{@code %officer%} - Who caused the change (resolved username or system identifier)</li>
 *   <li>{@code %reason%} - The recorded reason</li>
 *   <li>{@code %investigation%} - The linked investigation title or identifier, N/A when none</li>
 *   <li>{@code %metadata%} - The note recorded with the change, already labelled (for example
 *       {@code Victim: Steve}), N/A when the entry has none</li>
 * </ul>
 */
public class WantedEntryMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final String entryDetailMiniMessage;

    private final int entryDetailWidth;

    private final String auditButtonMiniMessage;

    private final int auditButtonWidth;

    private final String removeButtonMiniMessage;

    private final int removeButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public WantedEntryMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String entryDetailMiniMessage, @Range(from = 1, to = 1024) int entryDetailWidth,
            @NotNull String auditButtonMiniMessage, @Range(from = 1, to = 1024) int auditButtonWidth,
            @NotNull String removeButtonMiniMessage, @Range(from = 1, to = 1024) int removeButtonWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.entryDetailMiniMessage = entryDetailMiniMessage;
        this.entryDetailWidth = entryDetailWidth;
        this.auditButtonMiniMessage = auditButtonMiniMessage;
        this.auditButtonWidth = auditButtonWidth;
        this.removeButtonMiniMessage = removeButtonMiniMessage;
        this.removeButtonWidth = removeButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
    }

    public WantedEntryMenuConfig(@NotNull WantedEntryMenuSettings settings, @NotNull Map<String, String> placeholders) {
        this(
                settings.menuTitleMiniMessage(),
                settings.entryDetailMiniMessage(),
                settings.entryDetailWidth(),
                settings.auditButtonMiniMessage(),
                settings.auditButtonWidth(),
                settings.removeButtonMiniMessage(),
                settings.removeButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getEntryDetail() {
        return MiniMessageUtil.parseOrPlain(entryDetailMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getEntryDetailWidth() {
        return entryDetailWidth;
    }

    public @NotNull Component getAuditButton() {
        return MiniMessageUtil.parseOrPlain(auditButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getAuditButtonWidth() {
        return auditButtonWidth;
    }

    public @NotNull Component getRemoveButton() {
        return MiniMessageUtil.parseOrPlain(removeButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getRemoveButtonWidth() {
        return removeButtonWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }
}
