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
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.AttackListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.WeaponAttackMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

@Dialog
public class WeaponAttackMenu extends HomelandSecurityMenu<WeaponAttackMenuConfig> {

    private final HomelandSecurity plugin;
    private final MurderInvestigation investigation;
    private final FightDto fight;
    private final WeaponAttackDto attack;
    private final InvestigationManager investigationManager;
    private final String victimName;
    private final int sourcePage;

    public WeaponAttackMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull FightDto fight,
            @NotNull WeaponAttackDto attack,
            @NotNull WeaponAttackMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            int sourcePage) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.fight = fight;
        this.attack = attack;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.sourcePage = sourcePage;
    }

    @DialogBody(id = "attacker_info", order = 1)
    public PlainMessageDialogBody getAttackerInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getAttackerInfo(), config.getAttackerInfoWidth());
    }

    @DialogBody(id = "victim_info", order = 2)
    public PlainMessageDialogBody getVictimInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getVictimInfo(), config.getVictimInfoWidth());
    }

    @DialogBody(id = "damage_info", order = 3)
    public PlainMessageDialogBody getDamageInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getDamageInfo(), config.getDamageInfoWidth());
    }

    @DialogBody(id = "time_info", order = 4)
    public PlainMessageDialogBody getTimeInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getTimeInfo(), config.getTimeInfoWidth());
    }

    @DialogBody(id = "location_info", order = 5)
    public PlainMessageDialogBody getLocationInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getLocationInfo(), config.getLocationInfoWidth());
    }

    // Weapon display section

    @DialogBody(id = "weapon_label", order = 6)
    public PlainMessageDialogBody getWeaponLabelBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getWeaponLabel(), config.getWeaponLabelWidth());
    }

    /**
     * Shows the actual item if available (Just like ItemClueScannerMenu)
     */
    @DialogBody(id = "weapon_item_display", order = 7)
    public @Nullable ItemDialogBody getWeaponItemDisplay() {
        ItemStack weaponStack = attack.getItemStack();
        
        if (weaponStack.getType() == Material.AIR) {
            return null;
        }

        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .item(weaponStack)
                .height(config.getWeaponItemHeight())
                .width(config.getWeaponItemWidth())
                .showDecorations(true)
                .showTooltip(true)
                .build();
    }

    /**
     * Shows the "No Weapon" message if the item is missing
     */
    @DialogBody(id = "no_weapon_message", order = 7)
    public @Nullable PlainMessageDialogBody getNoWeaponMessageBody() {
        ItemStack weaponStack = attack.getItemStack();

        if (weaponStack.getType() != Material.AIR) {
            return null; // Don't show text if we have an item
        }

        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getNoWeaponMessage(), config.getWeaponLabelWidth()); // Reuse width or add new config
    }

    // --- NAVIGATION ---

    @DialogButton(id = "back", order = 10)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        // Reconstruct the placeholders for the list menu. The page size must come from the same
        // config the list was built with, or back lands on a page slicing different attacks.
        int itemsPerPage = plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig().getItemsPerPage();
        int totalPages = Math.max(1, (int) Math.ceil((double) fight.getAttacks().size() / itemsPerPage));
        
        Map<String, String> placeholders = fight.getPlaceholders(sourcePage,totalPages);
        
        AttackListMenuConfig listConfig = new AttackListMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig(),
                placeholders
        );

        AttackListMenu listMenu = new AttackListMenu(
                plugin,
                investigation,
                fight,
                listConfig,
                investigationManager,
                victimName,
                sourcePage,
                itemsPerPage
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(listMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

}