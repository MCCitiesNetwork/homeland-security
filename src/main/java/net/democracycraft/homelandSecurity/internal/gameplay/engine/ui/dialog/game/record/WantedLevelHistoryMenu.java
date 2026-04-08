package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedLevelHistoryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu that displays a paginated list of wanted level history entries.
 * Shows when a criminal was captured and at what wanted level.
 */
@Dialog
public class WantedLevelHistoryMenu extends HomelandSecurityMenu<WantedLevelHistoryMenuConfig> {

    private final CriminalRecord criminalRecord;
    private final String playerName;
    private final List<WantedLevelHistoryEntryDto> history;
    private final int currentPage;
    private final int itemsPerPage;

    public WantedLevelHistoryMenu(
            @NotNull CriminalRecord criminalRecord,
            @NotNull WantedLevelHistoryMenuConfig config,
            @NotNull String playerName,
            int currentPage,
            int itemsPerPage
    ) {
        super(config);
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
        this.history = new ArrayList<>(criminalRecord.getWantedLevelHistory());
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    public WantedLevelHistoryMenu(
            @NotNull CriminalRecord criminalRecord,
            @NotNull WantedLevelHistoryMenuConfig config,
            @NotNull String playerName
    ) {
        this(criminalRecord, config, playerName, 0, 5);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) history.size() / itemsPerPage));
    }

    private List<WantedLevelHistoryEntryDto> getCurrentPageEntries() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, history.size());
        if (start >= history.size()) {
            return List.of();
        }
        return history.subList(start, end);
    }

    @DialogBody(id = "player_name", order = 1)
    public PlainMessageDialogBody getPlayerNameBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getPlayerName(), config.getPlayerNameWidth()
        );
    }

    @DialogBody(id = "page_info", order = 2)
    public PlainMessageDialogBody getPageInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getPageInfo(), config.getPageInfoWidth()
        );
    }

    @DialogButton(id = "previous_page", order = 1)
    public ActionButton.Builder getPreviousPageButton() {
        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage > 0) {
            Map<String, String> placeholders = createPlaceholders(currentPage - 1);
            WantedLevelHistoryMenuConfig newConfig = new WantedLevelHistoryMenuConfig(
                    config.getMenuTitleMiniMessage(), config.getMenuTitleWidth(),
                    config.getPlayerNameMiniMessage(), config.getPlayerNameWidth(),
                    config.getNoHistoryMessageMiniMessage(),
                    config.getHistoryEntryMiniMessage(), config.getHistoryEntryWidth(),
                    config.getPageInfoMiniMessage(), config.getPageInfoWidth(),
                    config.getPreviousPageButtonMiniMessage(), config.getPreviousPageButtonWidth(),
                    config.getNextPageButtonMiniMessage(), config.getNextPageButtonWidth(),
                    config.getBackButtonMiniMessage(), config.getBackButtonWidth(),
                    placeholders
            );

            WantedLevelHistoryMenu previousPageMenu = new WantedLevelHistoryMenu(
                    criminalRecord, newConfig, playerName, currentPage - 1, itemsPerPage
            );

            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(previousPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the first page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "next_page", order = 2)
    public ActionButton.Builder getNextPageButton() {
        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage < getTotalPages() - 1) {
            Map<String, String> placeholders = createPlaceholders(currentPage + 1);
            WantedLevelHistoryMenuConfig newConfig = new WantedLevelHistoryMenuConfig(
                    config.getMenuTitleMiniMessage(), config.getMenuTitleWidth(),
                    config.getPlayerNameMiniMessage(), config.getPlayerNameWidth(),
                    config.getNoHistoryMessageMiniMessage(),
                    config.getHistoryEntryMiniMessage(), config.getHistoryEntryWidth(),
                    config.getPageInfoMiniMessage(), config.getPageInfoWidth(),
                    config.getPreviousPageButtonMiniMessage(), config.getPreviousPageButtonWidth(),
                    config.getNextPageButtonMiniMessage(), config.getNextPageButtonWidth(),
                    config.getBackButtonMiniMessage(), config.getBackButtonWidth(),
                    placeholders
            );

            WantedLevelHistoryMenu nextPageMenu = new WantedLevelHistoryMenu(
                    criminalRecord, newConfig, playerName, currentPage + 1, itemsPerPage
            );

            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(nextPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the last page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "history_entries", order = 3)
    public List<ActionButton> getHistoryEntryButtons() {
        List<WantedLevelHistoryEntryDto> pageEntries = getCurrentPageEntries();

        if (pageEntries.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoHistoryMessage())
                            .width(config.getHistoryEntryWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm");

        for (WantedLevelHistoryEntryDto entry : pageEntries) {
            String date = dateFormat.format(new Date(entry.capturedAtEpochMs()));
            String officerName = Bukkit.getOfflinePlayer(entry.capturedByUniqueIdentifier()).getName();
            if (officerName == null) {
                officerName = entry.capturedByUniqueIdentifier().toString().substring(0, 8);
            }

            Component buttonLabel = Component.text()
                    .append(Component.text("Level " + entry.wantedLevelAtCapture(), NamedTextColor.YELLOW))
                    .append(Component.text(" - Captured on " + date + " by " + officerName, NamedTextColor.GRAY))
                    .build();

            buttons.add(
                    ActionButton.builder(buttonLabel)
                            .width(config.getHistoryEntryWidth())
                            .build()
            );
        }

        return buttons;
    }

    @DialogButton(id = "back", order = 4)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%created_at%", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(criminalRecord.getCreatedAtEpochMs())));
        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
        placeholders.put("%involved_count%", String.valueOf(criminalRecord.getInvolvedInvestigations().size()));

        CriminalRecordMenuConfig recordConfig = new CriminalRecordMenuConfig(HomelandSecurityApi.getInstance().getCriminalRecordMenuConfig(), placeholders);

        CriminalRecordMenu recordMenu = new CriminalRecordMenu(criminalRecord, recordConfig, playerName);
        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(recordMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    private Map<String, String> createPlaceholders(int page) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%current_page%", String.valueOf(page + 1));
        placeholders.put("%total_pages%", String.valueOf(getTotalPages()));
        return placeholders;
    }

    public @NotNull CriminalRecord getCriminalRecord() { return criminalRecord; }
    public @NotNull String getPlayerName() { return playerName; }
}
