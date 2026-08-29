package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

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
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationSuspectListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.SuspectDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * What the investigation has on one suspect, opened from their row in the suspect list.
 * <p>
 * Read-only, and everything it shows arrives pre-bound as config placeholders: the suspect's attacks
 * are summarised by the list before this menu is built, so nothing here has to resolve a name or walk
 * the fight while a screen is on display. Back returns to the page of the list it was opened from,
 * rather than the first one - a detective checking the fourth suspect of page three should not be
 * dropped at the top of the list.
 */
@Dialog
public class SuspectDetailMenu extends HomelandSecurityMenu<SuspectDetailMenuConfig> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull InvestigationManager investigationManager;
    private final @NotNull String victimName;
    private final @NotNull UUID suspectUniqueIdentifier;
    private final int listPage;
    private final int listItemsPerPage;

    public SuspectDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            @NotNull UUID suspectUniqueIdentifier,
            int listPage,
            int listItemsPerPage,
            @NotNull SuspectDetailMenuConfig config
    ) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.suspectUniqueIdentifier = suspectUniqueIdentifier;
        this.listPage = listPage;
        this.listItemsPerPage = listItemsPerPage;
    }

    /**
     * The suspect's head, so a detective recognises who they are looking at without reading a name.
     */
    @DialogBody(id = "suspect_head", order = 1)
    public ItemDialogBody getSuspectHead() {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setPlayerProfile(Bukkit.createProfile(suspectUniqueIdentifier));
            }
        });

        return io.papermc.paper.registry.data.dialog.body.DialogBody.item(head)
                .width(32)
                .height(32)
                .showTooltip(false)
                .build();
    }

    @DialogBody(id = "suspect_detail", order = 2)
    public PlainMessageDialogBody getSuspectDetailBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getSuspectDetail(), config.getSuspectDetailWidth()
        );
    }

    @DialogButton(id = "back", order = 1)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        InvestigationSuspectListMenuConfig listConfig = new InvestigationSuspectListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getInvestigationSuspectListMenuConfig(),
                investigation.getPlaceholders()
        );

        MurderInvestigationSuspectListMenu listMenu = new MurderInvestigationSuspectListMenu(
                plugin,
                investigation,
                listConfig,
                investigationManager,
                victimName,
                listPage,
                listItemsPerPage
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
