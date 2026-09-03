package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.record.PlayerRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.InvestigationScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.RecordInvestigationEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The stop between a record's case list and the case itself: what the record can say about one
 * investigation - its state, when it opened, how much it holds - with the door into the full case
 * screen behind it.
 * <p>
 * The door only exists for a viewer the case would let in anyway: one of its detectives, or the
 * override permission - the same rule the case board applies. For everyone else the entry is the
 * whole story and the button simply is not there.
 */
@Dialog
public class RecordInvestigationEntryMenu extends HomelandSecurityMenu<RecordInvestigationEntryMenuConfig>
        implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull Investigation<?, ?> investigation;
    private final @NotNull RecordInvestigationListMenu.RecordType recordType;
    private final @NotNull PlayerRecord record;
    private final @NotNull String playerName;
    private final @NotNull Collection<Investigation<?, ?>> investigations;
    private final int returnPage;
    private final int itemsPerPage;

    public RecordInvestigationEntryMenu(
            @NotNull RecordInvestigationEntryMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull Investigation<?, ?> investigation,
            @NotNull RecordInvestigationListMenu.RecordType recordType,
            @NotNull PlayerRecord record,
            @NotNull String playerName,
            @NotNull Collection<Investigation<?, ?>> investigations,
            int returnPage,
            int itemsPerPage
    ) {
        super(config);
        this.plugin = plugin;
        this.viewer = viewer;
        this.investigation = investigation;
        this.recordType = recordType;
        this.record = record;
        this.playerName = playerName;
        this.investigations = investigations;
        this.returnPage = returnPage;
        this.itemsPerPage = itemsPerPage;
    }

    /** The literal placeholder set the entry templates render from. */
    public static @NotNull Map<String, String> entryPlaceholders(
            @NotNull Investigation<?, ?> investigation,
            @NotNull String playerName
    ) {
        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        placeholders.putAll(InvestigationRows.values(investigation));
        placeholders.put("%player_name%", playerName);
        placeholders.put("%clue_count%", String.valueOf(investigation.getClues().size()));
        return placeholders;
    }

    @DialogBody(id = "entry_detail", order = 1)
    public PlainMessageDialogBody getEntryDetail() {
        // The styled inlays compose into the template before parsing, so the status colour
        // applies; everything else arrives through the bound placeholder map.
        String composed = MiniMessageUtil.composeTemplate(
                config.getEntryDetailMiniMessage(), InvestigationRows.styled(investigation));
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getEntryDetail(composed), config.getEntryDetailWidth());
    }

    /**
     * The door into the case, shown only to a viewer the case would admit: one of its detectives,
     * or the override permission - the return-null-to-hide contract for actions that do not apply.
     */
    @DialogButton(id = "open_investigation", order = 1)
    public @Nullable ActionButton.Builder getOpenInvestigationButton() {
        if (!canOpenInvestigation(viewer)) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getOpenInvestigationButton())
                .width(config.getOpenInvestigationButtonWidth());
    }

    @DialogButtonHandler(buttonId = "open_investigation")
    public void handleOpenInvestigation(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // Re-checked on click: the button was built when the dialog was.
        if (!canOpenInvestigation(player)) return;

        // Pushed onto the trail this entry opened on, so the case's Back returns to this entry.
        InvestigationScreens.open(player, plugin, investigation, false);
    }

    private boolean canOpenInvestigation(@NotNull Player player) {
        return investigation.isDetective(player.getUniqueId())
                || HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(player);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new RecordInvestigationEntryMenu(
                new RecordInvestigationEntryMenuConfig(
                        plugin.getRecordInvestigationEntryMenuConfig(),
                        entryPlaceholders(investigation, playerName)),
                plugin, viewer, investigation, recordType, record, playerName,
                investigations, returnPage, itemsPerPage);
    }

    @DialogButton(id = "back", order = 2)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // The record case list lives in the record flow, not the trail; leave the trail and
        // rebuild it on the page this entry was opened from.
        MenuNavigator.forget(player);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%current_page%", String.valueOf(returnPage + 1));
        placeholders.put("%investigation_count%", String.valueOf(investigations.size()));
        placeholders.put("%total_pages%", String.valueOf(
                Math.max(1, (int) Math.ceil((double) investigations.size() / itemsPerPage))));

        RecordInvestigationListMenu listMenu = new RecordInvestigationListMenu(
                plugin, record, recordType,
                new RecordInvestigationListMenuConfig(plugin.getRecordInvestigationListMenuConfig(), placeholders),
                playerName, List.copyOf(investigations), returnPage, itemsPerPage);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
