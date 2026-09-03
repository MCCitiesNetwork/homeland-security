package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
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
@Configurable(name = "GeneratedRecordInvestigationEntryMenuConfig")
public class RecordInvestigationEntryMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "The MiniMessage title of the entry screen. Placeholders: %title%, %player_name%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "entry-detail-minimessage", comment = "The full entry: what the record says about this case. Placeholders: %title%, %reference%, %status%, %status_color%, %created_at%, %clue_count%")
    private final String entryDetailMiniMessage;

    @ConfigValue(fieldName = "entry-detail-width", comment = "Width of the entry detail in pixels")
    private final int entryDetailWidth;

    @ConfigValue(fieldName = "open-investigation-button-minimessage", comment = "Button that opens the investigation itself. Only shown to a detective of the case or the override permission.")
    private final String openInvestigationButtonMiniMessage;

    @ConfigValue(fieldName = "open-investigation-button-width", comment = "Width of the open investigation button in pixels")
    private final int openInvestigationButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to the record case list)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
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
            @NotNull GeneratedRecordInvestigationEntryMenuConfig config,
            @NotNull Map<String, String> placeholders
    ) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getEntryDetailMiniMessage(),
                config.getEntryDetailWidth(),
                config.getOpenInvestigationButtonMiniMessage(),
                config.getOpenInvestigationButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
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
