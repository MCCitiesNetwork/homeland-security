package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.Map;

/**
 * Configuration for the record investigation entry screen: the stop between a record's case list
 * and the case itself, showing what the record can say about one investigation before the viewer
 * decides to open it.
 * <p>
 * Available placeholders: {@code %player_name%}, {@code %title%}, {@code %reference%},
 * {@code %status%} (styled label), {@code %status_color%} (bare colour tag),
 * {@code %created_at%}, {@code %clue_count%}, plus everything the investigation itself binds.
 */
public class RecordInvestigationEntryMenuConfig implements DialogConfig {

    private final String menuTitleMiniMessage;

    private final String entryDetailMiniMessage;

    private final int entryDetailWidth;

    private final String openInvestigationButtonMiniMessage;

    private final int openInvestigationButtonWidth;

    private final String backButtonMiniMessage;

    private final int backButtonWidth;

    protected final Map<String, String> placeholders;

    public RecordInvestigationEntryMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String entryDetailMiniMessage, @Range(from = 1, to = 1024) int entryDetailWidth,
            @NotNull String openInvestigationButtonMiniMessage, @Range(from = 1, to = 1024) int openInvestigationButtonWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.entryDetailMiniMessage = entryDetailMiniMessage;
        this.entryDetailWidth = entryDetailWidth;
        this.openInvestigationButtonMiniMessage = openInvestigationButtonMiniMessage;
        this.openInvestigationButtonWidth = openInvestigationButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.placeholders = placeholders;
    }

    public RecordInvestigationEntryMenuConfig(
            @NotNull RecordInvestigationEntryMenuSettings settings,
            @NotNull Map<String, String> placeholders
    ) {
        this(
                settings.menuTitleMiniMessage(),
                settings.entryDetailMiniMessage(),
                settings.entryDetailWidth(),
                settings.openInvestigationButtonMiniMessage(),
                settings.openInvestigationButtonWidth(),
                settings.backButtonMiniMessage(),
                settings.backButtonWidth(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    /** The detail body rendered from a template pre-composed with the styled status inlays. */
    public @NotNull Component getEntryDetail(@NotNull String composedTemplate) {
        return MiniMessageUtil.parseOrPlain(composedTemplate, placeholders);
    }

    public @Range(from = 1, to = 1024) int getEntryDetailWidth() {
        return entryDetailWidth;
    }

    public @NotNull Component getOpenInvestigationButton() {
        return MiniMessageUtil.parseOrPlain(openInvestigationButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getOpenInvestigationButtonWidth() {
        return openInvestigationButtonWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }

    public String getEntryDetailMiniMessage() { return entryDetailMiniMessage; }
}
