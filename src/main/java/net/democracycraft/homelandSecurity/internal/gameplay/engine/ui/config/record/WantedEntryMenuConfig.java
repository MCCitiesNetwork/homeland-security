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
 *   <li>{@code %investigation%} - The linked case's title, or the unknown-case text when it is no
 *       longer on file</li>
 *   <li>{@code %case_reference%} - The linked case's reference, N/A when none</li>
 *   <li>{@code %status%} - Whether the charge is outstanding, or how it was served, removed or
 *       cleared: a configured fragment, composed in before parsing</li>
 *   <li>{@code %when%}, {@code %by%}, {@code %why%} - What the status line fills in</li>
 *   <li>{@code %metadata%} - The note recorded with the change, already labelled (for example
 *       {@code Victim: Steve}), N/A when the entry has none</li>
 * </ul>
 */
public class WantedEntryMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final String entryDetailCaseMiniMessage;

    private final String entryDetailNoCaseMiniMessage;

    private final int entryDetailWidth;

    private final String auditButtonMiniMessage;

    private final int auditButtonWidth;

    private final String removeButtonMiniMessage;

    private final int removeButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    /** Configured MiniMessage composed into the body before it is parsed: the status line. */
    private final Map<String, String> fragments;

    public WantedEntryMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String entryDetailCaseMiniMessage, @NotNull String entryDetailNoCaseMiniMessage,
            @Range(from = 1, to = 1024) int entryDetailWidth,
            @NotNull String auditButtonMiniMessage, @Range(from = 1, to = 1024) int auditButtonWidth,
            @NotNull String removeButtonMiniMessage, @Range(from = 1, to = 1024) int removeButtonWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.entryDetailCaseMiniMessage = entryDetailCaseMiniMessage;
        this.entryDetailNoCaseMiniMessage = entryDetailNoCaseMiniMessage;
        this.entryDetailWidth = entryDetailWidth;
        this.auditButtonMiniMessage = auditButtonMiniMessage;
        this.auditButtonWidth = auditButtonWidth;
        this.removeButtonMiniMessage = removeButtonMiniMessage;
        this.removeButtonWidth = removeButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
        this.fragments = fragments;
    }

    public WantedEntryMenuConfig(
            @NotNull WantedEntryMenuSettings settings,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments) {
        this(
                settings.menuTitleMiniMessage(),
                settings.entryDetailCaseMiniMessage(),
                settings.entryDetailNoCaseMiniMessage(),
                settings.entryDetailWidth(),
                settings.auditButtonMiniMessage(),
                settings.auditButtonWidth(),
                settings.removeButtonMiniMessage(),
                settings.removeButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders,
                fragments
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    /**
     * The body, in the form for a charge that came from a case or the form for one filed by hand.
     *
     * @param fromCase whether the charge names a case
     */
    public @NotNull Component getEntryDetail(boolean fromCase) {
        String template = fromCase ? entryDetailCaseMiniMessage : entryDetailNoCaseMiniMessage;
        return MiniMessageUtil.parseOrPlain(MiniMessageUtil.composeTemplate(template, fragments), placeholders);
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
