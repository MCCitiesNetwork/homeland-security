package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationSuspectListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Menu that displays a paginated list of suspects for a murder investigation.
 * Maintains the resolved victim name to properly navigate back to MurderInvestigationDetailMenu.
 */
@Dialog
public class MurderInvestigationSuspectListMenu extends InvestigationMenu<MurderInvestigation, InvestigationSuspectListMenuConfig> {

    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final String victimName;
    private final List<? extends Perpetrator> suspects;
    private final int currentPage;
    private final int itemsPerPage;

    public MurderInvestigationSuspectListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationSuspectListMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            int currentPage,
            int itemsPerPage) {
        super(investigation, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.suspects = new ArrayList<>(investigation.getPerpetrators());
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) suspects.size() / itemsPerPage));
    }

    private List<? extends Perpetrator> getCurrentPageSuspects() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, suspects.size());
        if (start >= suspects.size()) {
            return List.of();
        }
        return suspects.subList(start, end);
    }

    @DialogBody(id = "suspect_list_info", order = 4)
    public PlainMessageDialogBody getSuspectListInfo() {
        String info = "Page " + (currentPage + 1) + " of " + getTotalPages() + " | Total suspects: " + suspects.size();
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(Component.text(info));
    }

    @DialogBody(id = "suspect_head_display", order = 5)
    public ItemDialogBody getSuspectHeadDisplay() {
        List<? extends Perpetrator> pageSuspects = getCurrentPageSuspects();
        if (pageSuspects.isEmpty()) {
            return null;
        }

        Perpetrator firstSuspect = pageSuspects.getFirst();
        UUID suspectUuid = firstSuspect.getUniqueIdentifier();

        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                PlayerProfile profile = Bukkit.createProfile(suspectUuid);
                skullMeta.setPlayerProfile(profile);
            }
        });

        return io.papermc.paper.registry.data.dialog.body.DialogBody.item(head)
                .width(config.getSuspectHeadDisplayWidth())
                .height(config.getSuspectHeadDisplayHeight())
                .showTooltip(true)
                .build();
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
            MurderInvestigationSuspectListMenu previousPageMenu = new MurderInvestigationSuspectListMenu(
                    plugin,
                    investigation,
                    config,
                    investigationManager,
                    victimName,
                    currentPage - 1,
                    itemsPerPage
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
            MurderInvestigationSuspectListMenu nextPageMenu = new MurderInvestigationSuspectListMenu(
                    plugin,
                    investigation,
                    config,
                    investigationManager,
                    victimName,
                    currentPage + 1,
                    itemsPerPage
            );
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(nextPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the last page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "back", order = 4)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        Map<String, String> placeholders = MurderInvestigationMenu.createPlaceholders(investigation, victimName);
        MurderInvestigationMenuConfig detailConfig = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );
        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                detailConfig,
                investigationManager,
                victimName
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
