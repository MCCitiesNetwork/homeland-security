package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.WeaponAttackMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * One attack: who hit whom, how hard, when and where, and with what.
 */
public class WeaponAttackMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull AttackerAttackDto attack;
    private final @NotNull Map<String, String> fragments;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<WeaponAttackMenuSettings> text;

    /**
     * @param attack       a weapon attack, or damage a hazard dealt after the attacker put the victim
     *                     in its way; anything else shows no weapon
     * @param placeholders the attack's values
     * @param fragments    the hit and lethality badges, inlined before parsing
     */
    public WeaponAttackMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull AttackerAttackDto attack,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments,
            @NotNull Player viewer) {
        this(plugin, attack, fragments, viewer, new ScreenText<>(
                plugin.getInvestigationMenuConfigProvider().getWeaponAttackMenuConfig(), placeholders));
    }

    private WeaponAttackMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull AttackerAttackDto attack,
            @NotNull Map<String, String> fragments,
            @NotNull Player viewer,
            @NotNull ScreenText<WeaponAttackMenuSettings> text) {
        this.plugin = plugin;
        this.attack = attack;
        this.fragments = fragments;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new WeaponAttackMenu(plugin, attack, fragments, viewer, text);
    }

    @Override
    public @NotNull Component subject() {
        return line(text.settings().titleSubject());
    }

    /**
     * A template with the plugin's own markup fragments inlined before it is parsed: the hit and
     * lethality badges, which carry their own colour. Bound as values their tags would be shown.
     */
    private @NotNull Component line(@NotNull String template) {
        return text.text(MiniMessageUtil.composeTemplate(template, fragments));
    }

    /**
     * The shot and hazard lines exclude each other, and so do the weapon item and the no-weapon
     * line: an attack shows at most one of each pair.
     */
    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        WeaponAttackMenuSettings settings = text.settings();
        DialogStyle current = plugin.getDialogStyle();
        ItemStack weapon = weaponStack();
        boolean hasWeapon = weapon.getType() != Material.AIR;
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, line(settings.titleArea()), subject()),
                status,
                Arrays.asList(
                        MenuDialogs.text(current, line(settings.attackerInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.victimInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.damageInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.timeInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.locationInfoMiniMessage())),
                        attack instanceof HazardAttackDto
                                ? MenuDialogs.text(current, line(settings.hazardInfoMiniMessage())) : null,
                        attack instanceof ProjectileAttackDto
                                ? MenuDialogs.text(current, line(settings.shotInfoMiniMessage())) : null,
                        MenuDialogs.text(current, line(settings.weaponLabelMiniMessage())),
                        hasWeapon ? null : MenuDialogs.text(current, line(settings.noWeaponMiniMessage())),
                        hasWeapon ? weaponDisplay(settings, weapon) : null),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, viewer));
    }

    private static @NotNull DialogBody weaponDisplay(@NotNull WeaponAttackMenuSettings settings, @NotNull ItemStack weapon) {
        return DialogBody.item(weapon)
                .height(settings.weaponItemHeight())
                .width(settings.weaponItemWidth())
                .showDecorations(true)
                .showTooltip(true)
                .build();
    }

    /**
     * The item this attack was made with. For a hazard that is what put the victim in its way, the
     * fishing rod or the wind charge, since the hazard itself is not an item.
     */
    private @NotNull ItemStack weaponStack() {
        return switch (attack) {
            case WeaponAttackDto weaponAttack -> weaponAttack.getItemStack();
            case HazardAttackDto hazardAttack -> hazardAttack.getCauseItemStack();
            default -> new ItemStack(Material.AIR);
        };
    }
}
