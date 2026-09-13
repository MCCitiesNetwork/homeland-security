package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation;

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
public class CaseBoardMenuConfig implements DialogConfig {

    /** Set only on the copy a section screen uses; null means the hub's own title. */
    private final Component titleOverride;

    private final String menuTitleMiniMessage;

    private final String nothingMiniMessage;

    private final String unclaimedButtonMiniMessage;

    private final String yoursButtonMiniMessage;

    private final String othersButtonMiniMessage;

    private final String closedButtonMiniMessage;

    private final String unclaimedTitleMiniMessage;

    private final String yoursTitleMiniMessage;

    private final String othersTitleMiniMessage;

    private final String closedTitleMiniMessage;

    private final String unclaimedEntryMiniMessage;

    private final String yoursEntryMiniMessage;

    private final String othersEntryMiniMessage;

    private final String closedEntryMiniMessage;

    private final String previousPageButtonMiniMessage;

    private final String nextPageButtonMiniMessage;

    private final String pageInfoMiniMessage;

    private final String backButtonMiniMessage;

    private final String closeButtonMiniMessage;
    private final int sectionButtonWidth;

    private final int entryWidth;

    private final int entriesPerPage;

    private final int pageButtonWidth;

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

    public CaseBoardMenuConfig(@NotNull CaseBoardMenuSettings settings) {
        this(
                settings.menuTitleMiniMessage(),
                settings.nothingMiniMessage(),
                settings.unclaimedButtonMiniMessage(),
                settings.yoursButtonMiniMessage(),
                settings.othersButtonMiniMessage(),
                settings.closedButtonMiniMessage(),
                settings.unclaimedTitleMiniMessage(),
                settings.yoursTitleMiniMessage(),
                settings.othersTitleMiniMessage(),
                settings.closedTitleMiniMessage(),
                settings.unclaimedEntryMiniMessage(),
                settings.yoursEntryMiniMessage(),
                settings.othersEntryMiniMessage(),
                settings.closedEntryMiniMessage(),
                settings.previousPageButtonMiniMessage(),
                settings.nextPageButtonMiniMessage(),
                settings.pageInfoMiniMessage(),
                settings.backButtonMiniMessage(),
                settings.closeButtonMiniMessage(),
                settings.sectionButtonWidth(),
                settings.entryWidth(),
                settings.entriesPerPage(),
                settings.pageButtonWidth(),
                settings.closeButtonWidth()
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
