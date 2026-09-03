package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Range;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration of the audit entry menu: the list an officer opens off a jail or wanted entry to
 * see the cases it answers for, and their attacks, with a button that rotates between the two.
 * <p>
 * Adding an audit filter means adding a mode-button label and a row template here, next to the
 * ones below - the menu itself needs no change.
 */
@Configurable(name = "GeneratedAuditEntryMenuConfig")
public class AuditEntryMenuConfig implements DialogConfig {

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Title of the audit menu. Placeholders: %source%")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "mode-investigation-label-minimessage", comment = "Mode-toggle button while showing related investigations. Click rotates to the next mode.")
    private final String modeInvestigationLabelMiniMessage;

    @ConfigValue(fieldName = "mode-attack-label-minimessage", comment = "Mode-toggle button while showing the attacks of the related investigations.")
    private final String modeAttackLabelMiniMessage;

    @ConfigValue(fieldName = "mode-custom-label-minimessage", comment = "Mode-toggle button while showing the custom wanted charges (manual /wanted create and admin entries).")
    private final String modeCustomLabelMiniMessage;

    @ConfigValue(fieldName = "investigation-row-minimessage", comment = "One investigation row, its name tinted with the status colour. Placeholders: %status_color%, %status% (styled), %title%, %reference% (literal)")
    private final String investigationRowMiniMessage;

    @ConfigValue(fieldName = "attack-row-minimessage", comment = "One attack row; a click opens the attack's detail. Placeholders: %title% (its case), %damage%, %attack_type%")
    private final String attackRowMiniMessage;

    @ConfigValue(fieldName = "custom-row-minimessage", comment = "One custom wanted charge row; a click opens the charge. Placeholders: %reason%, %points%, %date%")
    private final String customRowMiniMessage;

    @ConfigValue(fieldName = "row-width", comment = "Width of a result row in pixels")
    private final int rowWidth;

    @ConfigValue(fieldName = "no-results-minimessage", comment = "Shown when the current mode has nothing to list")
    private final String noResultsMiniMessage;

    @ConfigValue(fieldName = "empty-notice-minimessage", comment = "Shown at the top when the entry answers for nothing at all - for a jailing, a direct staff jailing with no wanted charges behind it.")
    private final String emptyNoticeMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Page information. Placeholders: %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "page-info-width", comment = "Width of the page info text in pixels")
    private final int pageInfoWidth;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "mode-button-width", comment = "Width of the mode toggle button in pixels")
    private final int modeButtonWidth;

    @ConfigValue(fieldName = "page-button-width", comment = "Width of a page button in pixels")
    private final int pageButtonWidth;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button (returns to the entry it was opened from)")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "back-button-width", comment = "Width of the back button in pixels")
    private final int backButtonWidth;

    @ConfigValue(fieldName = "items-per-page", comment = "Result rows shown per page")
    private final int itemsPerPage;

    protected final Map<String, String> placeholders;

    public AuditEntryMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String modeInvestigationLabelMiniMessage,
            @NotNull String modeAttackLabelMiniMessage,
            @NotNull String modeCustomLabelMiniMessage,
            @NotNull String investigationRowMiniMessage,
            @NotNull String attackRowMiniMessage,
            @NotNull String customRowMiniMessage,
            @Range(from = 1, to = 1024) int rowWidth,
            @NotNull String noResultsMiniMessage,
            @NotNull String emptyNoticeMiniMessage,
            @NotNull String pageInfoMiniMessage, @Range(from = 1, to = 1024) int pageInfoWidth,
            @NotNull String previousPageButtonMiniMessage,
            @NotNull String nextPageButtonMiniMessage,
            @Range(from = 1, to = 1024) int modeButtonWidth,
            @Range(from = 1, to = 1024) int pageButtonWidth,
            @NotNull String backButtonMiniMessage, @Range(from = 1, to = 1024) int backButtonWidth,
            int itemsPerPage,
            @NotNull Map<String, String> placeholders
    ) {
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.modeInvestigationLabelMiniMessage = modeInvestigationLabelMiniMessage;
        this.modeAttackLabelMiniMessage = modeAttackLabelMiniMessage;
        this.modeCustomLabelMiniMessage = modeCustomLabelMiniMessage;
        this.investigationRowMiniMessage = investigationRowMiniMessage;
        this.attackRowMiniMessage = attackRowMiniMessage;
        this.customRowMiniMessage = customRowMiniMessage;
        this.rowWidth = rowWidth;
        this.noResultsMiniMessage = noResultsMiniMessage;
        this.emptyNoticeMiniMessage = emptyNoticeMiniMessage;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.pageInfoWidth = pageInfoWidth;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.modeButtonWidth = modeButtonWidth;
        this.pageButtonWidth = pageButtonWidth;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.backButtonWidth = backButtonWidth;
        this.itemsPerPage = itemsPerPage;
        this.placeholders = placeholders;
    }

    public AuditEntryMenuConfig(@NotNull GeneratedAuditEntryMenuConfig config, @NotNull Map<String, String> placeholders) {
        this(
                config.getMenuTitleMiniMessage(),
                config.getModeInvestigationLabelMiniMessage(),
                config.getModeAttackLabelMiniMessage(),
                config.getModeCustomLabelMiniMessage(),
                config.getInvestigationRowMiniMessage(),
                config.getAttackRowMiniMessage(),
                config.getCustomRowMiniMessage(),
                config.getRowWidth(),
                config.getNoResultsMiniMessage(),
                config.getEmptyNoticeMiniMessage(),
                config.getPageInfoMiniMessage(),
                config.getPageInfoWidth(),
                config.getPreviousPageButtonMiniMessage(),
                config.getNextPageButtonMiniMessage(),
                config.getModeButtonWidth(),
                config.getPageButtonWidth(),
                config.getBackButtonMiniMessage(),
                config.getBackButtonWidth(),
                config.getItemsPerPage(),
                placeholders
        );
    }

    @Override
    public @NotNull Component title() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage, placeholders);
    }

    public @NotNull Component getModeInvestigationLabel() {
        return MiniMessageUtil.parseOrPlain(modeInvestigationLabelMiniMessage, placeholders);
    }

    public @NotNull Component getModeAttackLabel() {
        return MiniMessageUtil.parseOrPlain(modeAttackLabelMiniMessage, placeholders);
    }

    public @NotNull Component getModeCustomLabel() {
        return MiniMessageUtil.parseOrPlain(modeCustomLabelMiniMessage, placeholders);
    }

    public @NotNull String getInvestigationRowMiniMessage() {
        return investigationRowMiniMessage;
    }

    /** One custom wanted charge row, its reason and worth bound as literal values. */
    public @NotNull Component getCustomRow(@NotNull WantedLevelHistoryEntryDto charge) {
        Map<String, String> values = new HashMap<>();
        values.put("%reason%", charge.reason() != null && !charge.reason().isBlank()
                ? charge.reason() : "No reason recorded");
        values.put("%points%", String.valueOf(charge.newWantedLevel() - charge.previousWantedLevel()));
        values.put("%date%", DisplayValues.since(charge.changedAtEpochMs()));
        return MiniMessageUtil.parseOrPlain(customRowMiniMessage, values);
    }

    /** One attack row, its case name and the attack's facts bound as literal values. */
    public @NotNull Component getAttackRow(@NotNull AttackDto attack, @NotNull MurderInvestigation investigation) {
        Map<String, String> values = new HashMap<>();
        values.put("%title%", InvestigationTitles.display(investigation.getTitle()));
        values.put("%damage%", String.format("%.1f", attack.getDamage()));
        values.put("%attack_type%", attack.getClass().getSimpleName());
        return MiniMessageUtil.parseOrPlain(attackRowMiniMessage, values);
    }

    public @Range(from = 1, to = 1024) int getRowWidth() {
        return rowWidth;
    }

    public @NotNull Component getNoResults() {
        return MiniMessageUtil.parseOrPlain(noResultsMiniMessage, placeholders);
    }

    public @NotNull Component getEmptyNotice() {
        return MiniMessageUtil.parseOrPlain(emptyNoticeMiniMessage, placeholders);
    }

    public @NotNull Component getPageInfo() {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getPageInfoWidth() {
        return pageInfoWidth;
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage, placeholders);
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getModeButtonWidth() {
        return modeButtonWidth;
    }

    public @Range(from = 1, to = 1024) int getPageButtonWidth() {
        return pageButtonWidth;
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage, placeholders);
    }

    public @Range(from = 1, to = 1024) int getBackButtonWidth() {
        return backButtonWidth;
    }

    public int getItemsPerPage() {
        return Math.max(1, itemsPerPage);
    }

    public String getMenuTitleMiniMessage() { return menuTitleMiniMessage; }
    public String getModeInvestigationLabelMiniMessage() { return modeInvestigationLabelMiniMessage; }
    public String getModeAttackLabelMiniMessage() { return modeAttackLabelMiniMessage; }
    public String getModeCustomLabelMiniMessage() { return modeCustomLabelMiniMessage; }
    public String getAttackRowMiniMessage() { return attackRowMiniMessage; }
    public String getCustomRowMiniMessage() { return customRowMiniMessage; }
    public String getNoResultsMiniMessage() { return noResultsMiniMessage; }
    public String getEmptyNoticeMiniMessage() { return emptyNoticeMiniMessage; }
    public String getPageInfoMiniMessage() { return pageInfoMiniMessage; }
    public String getPreviousPageButtonMiniMessage() { return previousPageButtonMiniMessage; }
    public String getNextPageButtonMiniMessage() { return nextPageButtonMiniMessage; }
    public String getBackButtonMiniMessage() { return backButtonMiniMessage; }
}
