package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.WeaponAttackMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


@Dialog
public class WeaponAttackMenu extends HomelandSecurityMenu<WeaponAttackMenuConfig> implements NavigableMenu {

    private final WeaponAttackDto attack;

    public WeaponAttackMenu(
            @NotNull WeaponAttackDto attack,
            @NotNull WeaponAttackMenuConfig config) {
        super(config);
        this.attack = attack;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WeaponAttackMenu(attack, config);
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

    /**
     * How the shot was fired: distance and facing. Only a projectile attack has them, so a swing
     * shows nothing here rather than a line of blanks.
     */
    @DialogBody(id = "shot_info", order = 6)
    public @Nullable PlainMessageDialogBody getShotInfoBody() {
        if (!(attack instanceof ProjectileAttackDto)) {
            return null;
        }
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getShotInfo(), config.getShotInfoWidth());
    }

    // Weapon display section

    @DialogBody(id = "weapon_label", order = 7)
    public PlainMessageDialogBody getWeaponLabelBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getWeaponLabel(), config.getWeaponLabelWidth());
    }

    /**
     * Shows the actual item if available (Just like ItemClueScannerMenu)
     */
    @DialogBody(id = "weapon_item_display", order = 8)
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
    @DialogBody(id = "no_weapon_message", order = 8)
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

        MenuNavigator.back(player);
    }

}