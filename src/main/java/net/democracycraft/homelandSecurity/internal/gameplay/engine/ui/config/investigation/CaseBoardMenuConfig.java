package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * Text for the case board hub and each of its section screens.
 * <p>
 * Every label is a template so an operator can rename a section - "Unclaimed" may be "Dispatch" on
 * one server - without the sections themselves moving.
 */
@Configurable(name = "GeneratedCaseBoardMenuConfig")
public class CaseBoardMenuConfig implements DialogConfig {

    /** Set only on the copy a section screen uses; null means the hub's own title. */
    private final Component titleOverride;

    @ConfigValue(fieldName = "menu-title-minimessage", comment = "Hub title")
    private final String menuTitleMiniMessage;

    @ConfigValue(fieldName = "nothing-minimessage", comment = "Shown on the hub when every section is empty")
    private final String nothingMiniMessage;

    @ConfigValue(fieldName = "unclaimed-button-minimessage", comment = "Hub button into the cases nobody has claimed. Placeholders: %count%")
    private final String unclaimedButtonMiniMessage;

    @ConfigValue(fieldName = "yours-button-minimessage", comment = "Hub button into your own open cases. Placeholders: %count%")
    private final String yoursButtonMiniMessage;

    @ConfigValue(fieldName = "others-button-minimessage", comment = "Hub button into open cases other detectives hold. Requires homelandsecurity.investigation.active.all. Placeholders: %count%")
    private final String othersButtonMiniMessage;

    @ConfigValue(fieldName = "closed-button-minimessage", comment = "Hub button into finished cases. Seeing anyone else's requires homelandsecurity.investigation.closed.all. Placeholders: %count%")
    private final String closedButtonMiniMessage;

    @ConfigValue(fieldName = "unclaimed-title-minimessage", comment = "Title of the unclaimed screen (MiniMessage). Placeholders: %count%")
    private final String unclaimedTitleMiniMessage;

    @ConfigValue(fieldName = "yours-title-minimessage", comment = "Title of your-cases screen. Placeholders: %count%")
    private final String yoursTitleMiniMessage;

    @ConfigValue(fieldName = "others-title-minimessage", comment = "Title of the other-active screen. Placeholders: %count%")
    private final String othersTitleMiniMessage;

    @ConfigValue(fieldName = "closed-title-minimessage", comment = "Title of the closed screen. Placeholders: %count%")
    private final String closedTitleMiniMessage;

    @ConfigValue(fieldName = "unclaimed-entry-minimessage", comment = "A claimable case, its name tinted with the status colour (%status_color%). %age% is how long the case has been waiting, the only triage signal an unclaimed row can offer. Placeholders: %reference%, %title%, %status%, %status_color%, %age%")
    private final String unclaimedEntryMiniMessage;

    @ConfigValue(fieldName = "yours-entry-minimessage", comment = "One of your cases, its name tinted with the status colour. %progress% is your earned progress over what solving needs, so the list distinguishes a case that is nearly closed from one you have not started. Placeholders: %reference%, %title%, %status%, %status_color%, %progress%")
    private final String yoursEntryMiniMessage;

    @ConfigValue(fieldName = "others-entry-minimessage", comment = "Someone else's open case, its name tinted with the status colour. Not clickable: it says a case is covered, not what is in it. Placeholders: %reference%, %title%, %status%, %status_color%, %detectives%")
    private final String othersEntryMiniMessage;

    @ConfigValue(fieldName = "closed-entry-minimessage", comment = "A finished case, its name tinted with the status colour. Placeholders: %reference%, %title%, %status%, %status_color%")
    private final String closedEntryMiniMessage;

    @ConfigValue(fieldName = "previous-page-button-minimessage", comment = "Text for the previous page button")
    private final String previousPageButtonMiniMessage;

    @ConfigValue(fieldName = "next-page-button-minimessage", comment = "Text for the next page button")
    private final String nextPageButtonMiniMessage;

    @ConfigValue(fieldName = "page-info-minimessage", comment = "Page information. Placeholders: %current_page%, %total_pages%")
    private final String pageInfoMiniMessage;

    @ConfigValue(fieldName = "back-button-minimessage", comment = "Text for the back button on a section screen")
    private final String backButtonMiniMessage;

    @ConfigValue(fieldName = "close-button-minimessage", comment = "Text for the close button on the hub")
    private final String closeButtonMiniMessage;
    @ConfigValue(fieldName = "section-button-width", comment = "Width of a hub button in pixels")
    private final int sectionButtonWidth;

    @ConfigValue(fieldName = "entry-width", comment = "Width of a case row in pixels")
    private final int entryWidth;

    @ConfigValue(fieldName = "entries-per-page", comment = "Cases shown per page in a section screen")
    private final int entriesPerPage;

    @ConfigValue(fieldName = "page-button-width", comment = "Width of a page button in pixels")
    private final int pageButtonWidth;

    @ConfigValue(fieldName = "close-button-width", comment = "Width of the back and close buttons in pixels")
    private final int closeButtonWidth;

    public CaseBoardMenuConfig(
            @NotNull String menuTitleMiniMessage,
            @NotNull String nothingMiniMessage,
            @NotNull String unclaimedButtonMiniMessage,
            @NotNull String yoursButtonMiniMessage,
            @NotNull String othersButtonMiniMessage,
            @NotNull String closedButtonMiniMessage,
            @NotNull String unclaimedTitleMiniMessage,
            @NotNull String yoursTitleMiniMessage,
            @NotNull String othersTitleMiniMessage,
            @NotNull String closedTitleMiniMessage,
            @NotNull String unclaimedEntryMiniMessage,
            @NotNull String yoursEntryMiniMessage,
            @NotNull String othersEntryMiniMessage,
            @NotNull String closedEntryMiniMessage,
            @NotNull String previousPageButtonMiniMessage,
            @NotNull String nextPageButtonMiniMessage,
            @NotNull String pageInfoMiniMessage,
            @NotNull String backButtonMiniMessage,
            @NotNull String closeButtonMiniMessage,
            int sectionButtonWidth,
            int entryWidth,
            int entriesPerPage,
            int pageButtonWidth,
            int closeButtonWidth
    ) {
        this.titleOverride = null;
        this.menuTitleMiniMessage = menuTitleMiniMessage;
        this.nothingMiniMessage = nothingMiniMessage;
        this.unclaimedButtonMiniMessage = unclaimedButtonMiniMessage;
        this.yoursButtonMiniMessage = yoursButtonMiniMessage;
        this.othersButtonMiniMessage = othersButtonMiniMessage;
        this.closedButtonMiniMessage = closedButtonMiniMessage;
        this.unclaimedTitleMiniMessage = unclaimedTitleMiniMessage;
        this.yoursTitleMiniMessage = yoursTitleMiniMessage;
        this.othersTitleMiniMessage = othersTitleMiniMessage;
        this.closedTitleMiniMessage = closedTitleMiniMessage;
        this.unclaimedEntryMiniMessage = unclaimedEntryMiniMessage;
        this.yoursEntryMiniMessage = yoursEntryMiniMessage;
        this.othersEntryMiniMessage = othersEntryMiniMessage;
        this.closedEntryMiniMessage = closedEntryMiniMessage;
        this.previousPageButtonMiniMessage = previousPageButtonMiniMessage;
        this.nextPageButtonMiniMessage = nextPageButtonMiniMessage;
        this.pageInfoMiniMessage = pageInfoMiniMessage;
        this.backButtonMiniMessage = backButtonMiniMessage;
        this.closeButtonMiniMessage = closeButtonMiniMessage;
        this.sectionButtonWidth = sectionButtonWidth;
        this.entryWidth = entryWidth;
        this.entriesPerPage = entriesPerPage;
        this.pageButtonWidth = pageButtonWidth;
        this.closeButtonWidth = closeButtonWidth;
    }

    public CaseBoardMenuConfig(@NotNull GeneratedCaseBoardMenuConfig generated) {
        this(
                generated.getMenuTitleMiniMessage(),
                generated.getNothingMiniMessage(),
                generated.getUnclaimedButtonMiniMessage(),
                generated.getYoursButtonMiniMessage(),
                generated.getOthersButtonMiniMessage(),
                generated.getClosedButtonMiniMessage(),
                generated.getUnclaimedTitleMiniMessage(),
                generated.getYoursTitleMiniMessage(),
                generated.getOthersTitleMiniMessage(),
                generated.getClosedTitleMiniMessage(),
                generated.getUnclaimedEntryMiniMessage(),
                generated.getYoursEntryMiniMessage(),
                generated.getOthersEntryMiniMessage(),
                generated.getClosedEntryMiniMessage(),
                generated.getPreviousPageButtonMiniMessage(),
                generated.getNextPageButtonMiniMessage(),
                generated.getPageInfoMiniMessage(),
                generated.getBackButtonMiniMessage(),
                generated.getCloseButtonMiniMessage(),
                generated.getSectionButtonWidth(),
                generated.getEntryWidth(),
                generated.getEntriesPerPage(),
                generated.getPageButtonWidth(),
                generated.getCloseButtonWidth()
        );
    }

    /**
     * The same text, titled for one section's screen.
     * <p>
     * A dialog takes its title from its config and nowhere else, so a screen that is the board in
     * every respect but its heading needs a config that differs in exactly that.
     */
    private CaseBoardMenuConfig(@NotNull CaseBoardMenuConfig source, @NotNull Component title) {
        this.menuTitleMiniMessage = source.menuTitleMiniMessage;
        this.nothingMiniMessage = source.nothingMiniMessage;
        this.unclaimedButtonMiniMessage = source.unclaimedButtonMiniMessage;
        this.yoursButtonMiniMessage = source.yoursButtonMiniMessage;
        this.othersButtonMiniMessage = source.othersButtonMiniMessage;
        this.closedButtonMiniMessage = source.closedButtonMiniMessage;
        this.unclaimedTitleMiniMessage = source.unclaimedTitleMiniMessage;
        this.yoursTitleMiniMessage = source.yoursTitleMiniMessage;
        this.othersTitleMiniMessage = source.othersTitleMiniMessage;
        this.closedTitleMiniMessage = source.closedTitleMiniMessage;
        this.unclaimedEntryMiniMessage = source.unclaimedEntryMiniMessage;
        this.yoursEntryMiniMessage = source.yoursEntryMiniMessage;
        this.othersEntryMiniMessage = source.othersEntryMiniMessage;
        this.closedEntryMiniMessage = source.closedEntryMiniMessage;
        this.previousPageButtonMiniMessage = source.previousPageButtonMiniMessage;
        this.nextPageButtonMiniMessage = source.nextPageButtonMiniMessage;
        this.pageInfoMiniMessage = source.pageInfoMiniMessage;
        this.backButtonMiniMessage = source.backButtonMiniMessage;
        this.closeButtonMiniMessage = source.closeButtonMiniMessage;
        this.sectionButtonWidth = source.sectionButtonWidth;
        this.entryWidth = source.entryWidth;
        this.entriesPerPage = source.entriesPerPage;
        this.pageButtonWidth = source.pageButtonWidth;
        this.closeButtonWidth = source.closeButtonWidth;
        this.titleOverride = title;
    }

    public @NotNull CaseBoardMenuConfig titled(@NotNull Component title) {
        return new CaseBoardMenuConfig(this, title);
    }

    @Override
    public @NotNull Component title() {
        return titleOverride != null ? titleOverride : MiniMessageUtil.parseOrPlain(menuTitleMiniMessage);
    }

    public @NotNull Component getMenuTitle() {
        return MiniMessageUtil.parseOrPlain(menuTitleMiniMessage);
    }

    public @NotNull Component getNothing() {
        return MiniMessageUtil.parseOrPlain(nothingMiniMessage);
    }

    public @NotNull Component getUnclaimedButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(unclaimedButtonMiniMessage, placeholders);
    }

    public @NotNull Component getYoursButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(yoursButtonMiniMessage, placeholders);
    }

    public @NotNull Component getOthersButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(othersButtonMiniMessage, placeholders);
    }

    public @NotNull Component getClosedButton(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(closedButtonMiniMessage, placeholders);
    }

    public @NotNull Component getUnclaimedTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(unclaimedTitleMiniMessage, placeholders);
    }

    public @NotNull Component getYoursTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(yoursTitleMiniMessage, placeholders);
    }

    public @NotNull Component getOthersTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(othersTitleMiniMessage, placeholders);
    }

    public @NotNull Component getClosedTitle(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(closedTitleMiniMessage, placeholders);
    }

    /**
     * @param styled configured fragments inlined before parsing - the status, which carries its
     *               own colour
     * @param values runtime values, bound as literal text
     */
    public @NotNull Component getUnclaimedEntry(
            @NotNull Map<String, String> styled, @NotNull Map<String, String> values) {
        return MiniMessageUtil.parseOrPlain(
                MiniMessageUtil.composeTemplate(unclaimedEntryMiniMessage, styled), values);
    }

    /**
     * @param styled configured fragments inlined before parsing - the status, which carries its
     *               own colour
     * @param values runtime values, bound as literal text
     */
    public @NotNull Component getYoursEntry(
            @NotNull Map<String, String> styled, @NotNull Map<String, String> values) {
        return MiniMessageUtil.parseOrPlain(
                MiniMessageUtil.composeTemplate(yoursEntryMiniMessage, styled), values);
    }

    /**
     * @param styled configured fragments inlined before parsing - the status, which carries its
     *               own colour
     * @param values runtime values, bound as literal text
     */
    public @NotNull Component getOthersEntry(
            @NotNull Map<String, String> styled, @NotNull Map<String, String> values) {
        return MiniMessageUtil.parseOrPlain(
                MiniMessageUtil.composeTemplate(othersEntryMiniMessage, styled), values);
    }

    /**
     * @param styled configured fragments inlined before parsing - the status, which carries its
     *               own colour
     * @param values runtime values, bound as literal text
     */
    public @NotNull Component getClosedEntry(
            @NotNull Map<String, String> styled, @NotNull Map<String, String> values) {
        return MiniMessageUtil.parseOrPlain(
                MiniMessageUtil.composeTemplate(closedEntryMiniMessage, styled), values);
    }

    public @NotNull Component getPreviousPageButton() {
        return MiniMessageUtil.parseOrPlain(previousPageButtonMiniMessage);
    }

    public @NotNull Component getNextPageButton() {
        return MiniMessageUtil.parseOrPlain(nextPageButtonMiniMessage);
    }

    public @NotNull Component getPageInfo(@NotNull Map<String, String> placeholders) {
        return MiniMessageUtil.parseOrPlain(pageInfoMiniMessage, placeholders);
    }

    public @NotNull Component getBackButton() {
        return MiniMessageUtil.parseOrPlain(backButtonMiniMessage);
    }

    public @NotNull Component getCloseButton() {
        return MiniMessageUtil.parseOrPlain(closeButtonMiniMessage);
    }

    public int getSectionButtonWidth() {
        return sectionButtonWidth > 0 ? sectionButtonWidth : 220;
    }

    public int getEntryWidth() {
        return entryWidth > 0 ? entryWidth : 320;
    }

    public int getEntriesPerPage() {
        return entriesPerPage > 0 ? entriesPerPage : 7;
    }

    public int getPageButtonWidth() {
        return pageButtonWidth > 0 ? pageButtonWidth : 90;
    }

    public int getCloseButtonWidth() {
        return closeButtonWidth > 0 ? closeButtonWidth : 100;
    }

}
