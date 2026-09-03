package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.gameplay.record.PlayerRecord;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;

/**
 * Menu that displays a paginated list of investigations for a record.
 * Works with both CriminalRecord and PoliceRecord.
 */
@Dialog
public class RecordInvestigationListMenu extends HomelandSecurityMenu<RecordInvestigationListMenuConfig> {

    public enum RecordType {
        CRIMINAL,
        POLICE
    }

    private final HomelandSecurity plugin;
    private final PlayerRecord record;
    private final RecordType recordType;
    private final String playerName;
    private final List<Investigation<?, ?>> investigations;
    private final int currentPage;
    private final int itemsPerPage;

    public RecordInvestigationListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull PlayerRecord record,
            @NotNull RecordType recordType,
            @NotNull RecordInvestigationListMenuConfig config,
            @NotNull String playerName,
            @NotNull Collection<Investigation<?, ?>> investigations,
            int currentPage,
            int itemsPerPage
    ) {
        super(config);
        this.plugin = plugin;
        this.record = record;
        this.recordType = recordType;
        this.playerName = playerName;
        this.investigations = new ArrayList<>(investigations);
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    public RecordInvestigationListMenu(
            @NotNull PlayerRecord record,
            @NotNull RecordType recordType,
            @NotNull RecordInvestigationListMenuConfig config,
            @NotNull String playerName,
            @NotNull Collection<Investigation<?, ?>> investigations,
            @NotNull HomelandSecurity plugin
    ) {
        this(plugin, record, recordType, config, playerName, investigations, 0, 5);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) investigations.size() / itemsPerPage));
    }

    private List<Investigation<?, ?>> getCurrentPageInvestigations() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, investigations.size());
        if (start >= investigations.size()) {
            return List.of();
        }
        return investigations.subList(start, end);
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
        if (currentPage <= 0) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage > 0) {
            navigateToPage(player, currentPage - 1);
        }
    }

    @DialogButton(id = "next_page", order = 2)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= getTotalPages() - 1) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage < getTotalPages() - 1) {
            navigateToPage(player, currentPage + 1);
        }
    }

    private void navigateToPage(@NotNull Player player, int page) {
        Map<String, String> placeholders = createPlaceholders(page);
        RecordInvestigationListMenuConfig newConfig = new RecordInvestigationListMenuConfig(
                plugin.getRecordInvestigationListMenuConfig(),
                placeholders
        );

        RecordInvestigationListMenu newMenu = new RecordInvestigationListMenu(
                plugin,
                record,
                recordType,
                newConfig,
                playerName,
                investigations,
                page,
                itemsPerPage
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(newMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    @DialogButton(id = "investigation_entries", order = 3)
    public List<ActionButton> getInvestigationEntryButtons() {
        List<Investigation<?, ?>> pageInvestigations = getCurrentPageInvestigations();

        if (pageInvestigations.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoInvestigationsMessage())
                            .width(config.getInvestigationEntryWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();

        for (Investigation<?, ?> investigation : pageInvestigations) {
            // The row is the case name tinted with its status colour - the state at a glance
            // without spending width on a status word - and the click opens the record's entry
            // screen for the case, where the door into the full investigation lives.
            Component buttonLabel = InvestigationRows.label(
                    config.getInvestigationEntryMiniMessage(), investigation);

            Investigation<?, ?> capturedInv = investigation;

            buttons.add(
                    ActionButton.builder(buttonLabel)
                            .width(config.getInvestigationEntryWidth())
                            .action(DialogAction.customClick((response, audience) -> {
                                if (audience instanceof Player player) {
                                    openEntry(player, capturedInv);
                                }
                            }, ClickCallback.Options.builder().build()))
                            .build()
            );
        }

        return buttons;
    }

    private void openEntry(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        RecordInvestigationEntryMenu entryMenu = new RecordInvestigationEntryMenu(
                new RecordInvestigationEntryMenuConfig(
                        plugin.getRecordInvestigationEntryMenuConfig(),
                        RecordInvestigationEntryMenu.entryPlaceholders(investigation, playerName)),
                plugin,
                player,
                investigation,
                recordType,
                record,
                playerName,
                investigations,
                currentPage,
                itemsPerPage
        );

        // Starts a fresh trail at the entry, so opening the case from it can push on and the case's
        // Back returns to the entry.
        MenuNavigator.openRoot(player, entryMenu);
    }

    @DialogButton(id = "back", order = 4)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        if (recordType == RecordType.CRIMINAL && record instanceof CriminalRecord criminalRecord) {
            openCriminalRecordMenu(player, criminalRecord, dateFormat);
        } else if (recordType == RecordType.POLICE && record instanceof PoliceRecord policeRecord) {
            openPoliceRecordMenu(player, policeRecord, dateFormat);
        }
    }

    private void openCriminalRecordMenu(
            @NotNull Player player,
            @NotNull CriminalRecord criminalRecord,
            @NotNull SimpleDateFormat dateFormat
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%created_at%", dateFormat.format(new Date(criminalRecord.getCreatedAtEpochMs())));
        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
        placeholders.put("%involved_count%", String.valueOf(criminalRecord.getInvolvedInvestigations().size()));

        CriminalRecordMenuConfig recordConfig = new CriminalRecordMenuConfig(
                plugin.getCriminalRecordMenuConfig(),
                placeholders
        );

        CriminalRecordMenu recordMenu = new CriminalRecordMenu(
                criminalRecord,
                recordConfig,
                playerName,
                plugin
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(recordMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    private void openPoliceRecordMenu(
            @NotNull Player player,
            @NotNull PoliceRecord policeRecord,
            @NotNull SimpleDateFormat dateFormat
    ) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%created_at%", dateFormat.format(new Date(policeRecord.getCreatedAtEpochMs())));
        placeholders.put("%completed_count%", String.valueOf(policeRecord.getCompletedInvestigations().size()));

        PoliceRecordMenuConfig recordConfig = new PoliceRecordMenuConfig(
                plugin.getPoliceRecordMenuConfig(),
                placeholders
        );

        PoliceRecordMenu recordMenu = new PoliceRecordMenu(
                policeRecord,
                recordConfig,
                playerName,
                plugin
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(recordMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    private @NotNull Map<String, String> createPlaceholders(int page) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%current_page%", String.valueOf(page + 1));
        placeholders.put("%total_pages%", String.valueOf(getTotalPages()));
        placeholders.put("%investigation_count%", String.valueOf(investigations.size()));
        return placeholders;
    }

    public @NotNull PlayerRecord getRecord() { return record; }
    public @NotNull RecordType getRecordType() { return recordType; }
    public @NotNull String getPlayerName() { return playerName; }
}
