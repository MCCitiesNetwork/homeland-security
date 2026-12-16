package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.HazardAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * One attack: who hit whom, how hard, when and where, and with what.
 */
public class WeaponAttackMenu implements NavigableMenu {

    private final @NotNull InvestigationHost plugin;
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
            @NotNull InvestigationHost plugin,
            @NotNull AttackerAttackDto attack,
            @NotNull Map<String, String> placeholders,
            @NotNull Map<String, String> fragments,
            @NotNull Player viewer) {
        this(plugin, attack, fragments, viewer, new ScreenText<>(
                plugin.investigationMenuConfigProvider().weaponAttackMenuConfig(), placeholders));
    }

    private WeaponAttackMenu(
            @NotNull InvestigationHost plugin,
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
    public @NotNull Dialog render(@NotNull StatusLine status) {
        WeaponAttackMenuSettings settings = text.settings();
        DialogStyle current = plugin.dialogStyle();
        ItemStack weapon = weaponStack();
        boolean hasWeapon = weapon.getType() != Material.AIR;
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, line(settings.titleArea()), subject()),
                status,
                List.of(
                        MenuDialogs.text(current, line(settings.attackerInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.victimInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.damageInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.timeInfoMiniMessage())),
                        MenuDialogs.text(current, line(settings.locationInfoMiniMessage())),
                        attack instanceof HazardAttackDto
                                ? MenuDialogs.text(current, line(settings.hazardInfoMiniMessage())) : MenuDialogs.noLine(),
                        attack instanceof ProjectileAttackDto
                                ? MenuDialogs.text(current, line(settings.shotInfoMiniMessage())) : MenuDialogs.noLine(),
                        MenuDialogs.text(current, line(settings.weaponLabelMiniMessage())),
                        hasWeapon ? MenuDialogs.noLine() : MenuDialogs.text(current, line(settings.noWeaponMiniMessage())),
                        hasWeapon ? weaponDisplay(settings, weapon) : MenuDialogs.noLine()),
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
            case WeaponAttackDto weaponAttack -> weaponAttack.itemStack();
            case HazardAttackDto hazardAttack -> hazardAttack.causeItemStack();
            default -> new ItemStack(Material.AIR);
        };
    }
}
