package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.HazardAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.Attacker;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationSuspectListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.SuspectDetailMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.util.weapon.WeaponLabels;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The suspect list of a murder: one row per suspect, each opening what the case has on them.
 */
public class MurderInvestigationSuspectListMenu extends ListScreen<Perpetrator> implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull List<Perpetrator> suspects;

    private @Nullable Map<String, String> placeholders;
    private @Nullable ScreenText<InvestigationSuspectListMenuSettings> text;

    public MurderInvestigationSuspectListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view
    ) {
        this(plugin, investigation, victimName, viewer, view, null, null);
    }

    private MurderInvestigationSuspectListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view,
            @Nullable Map<String, String> placeholders,
            @Nullable ScreenText<InvestigationSuspectListMenuSettings> text
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.suspects = new ArrayList<>(investigation.getPerpetrators());
        this.placeholders = placeholders;
        this.text = text;
    }

    /**
     * This same list at another view: a page turn or Apply. The suspects are read from the case as
     * it stands now, since they are added while it is worked. The case's placeholders were worked out
     * when the list opened and are carried over rather than worked out again.
     */
    @Override
    protected @NotNull ListScreen<Perpetrator> at(@NotNull ListView view) {
        return new MurderInvestigationSuspectListMenu(plugin, investigation, victimName, viewer, view,
                placeholders(), text());
    }

    /** This list with its case's placeholders worked out again. Coming back from a suspect goes through here. */
    @Override
    public @NotNull NavigableMenu reopen() {
        return new MurderInvestigationSuspectListMenu(plugin, investigation, victimName, viewer, view);
    }

    @Override
    protected @NotNull Collection<Perpetrator> items() {
        return suspects;
    }

    private @NotNull InvestigationSuspectListMenuSettings settings() {
        return plugin.getInvestigationMenuConfigProvider().getInvestigationSuspectListMenuConfig();
    }

    /** The case's placeholders, worked out the first time they are needed. */
    private @NotNull Map<String, String> placeholders() {
        if (placeholders == null) {
            placeholders = investigation.getPlaceholders();
        }
        return placeholders;
    }

    @Override
    protected @NotNull ScreenText<InvestigationSuspectListMenuSettings> text() {
        if (text == null) {
            text = new ScreenText<>(settings(), placeholders());
        }
        return text;
    }

    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(settings(), CaseScreens.titlePlaceholders(investigation)).title();
    }

    /** The case's name and status, then one head per suspect on the page. */
    @Override
    protected @NotNull List<? extends @Nullable DialogBody> header(@NotNull DialogStyle style) {
        ScreenText<InvestigationSuspectListMenuSettings> text = text();
        List<DialogBody> header = new ArrayList<>();
        header.add(MenuDialogs.text(style, text.text(text.settings().investigationNameMiniMessage())));
        header.add(MenuDialogs.text(style,
                CaseScreens.statusLine(text, text.settings().investigationStatusMiniMessage(), investigation)));
        for (Perpetrator suspect : shown().items()) {
            header.add(head(text.settings(), suspect.getUniqueIdentifier()));
        }
        return header;
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text().text(text().settings().noSuspectsMiniMessage());
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<Perpetrator> page) {
        return text().text(text().settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.matches())));
    }

    @Override
    protected @NotNull ListRow row(@NotNull Perpetrator suspect) {
        String suspectName = PlayerNames.displayName(suspect.getUniqueIdentifier());
        return ListRow.button(
                text().text(text().settings().suspectItemButtonMiniMessage(), Map.of("%suspect_name%", suspectName)),
                (player, _) -> openSuspectDetail(player, suspect, suspectName));
    }

    private static @NotNull DialogBody head(@NotNull InvestigationSuspectListMenuSettings settings, @NotNull UUID suspectUuid) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                PlayerProfile profile = Bukkit.createProfile(suspectUuid);
                skullMeta.setPlayerProfile(profile);
            }
        });
        return DialogBody.item(head)
                .width(settings.suspectHeadDisplayWidth())
                .height(settings.suspectHeadDisplayHeight())
                .showTooltip(true)
                .build();
    }

    /**
     * Sums up what this case has on one suspect and opens their detail screen. The fight is walked
     * here, so the detail screen is described in YAML with the numbers already bound.
     */
    private void openSuspectDetail(@NotNull Player player, @NotNull Perpetrator suspect, @NotNull String suspectName) {
        UUID suspectId = suspect.getUniqueIdentifier();
        SuspectDetailMenuSettings detail = plugin.getInvestigationMenuConfigProvider().getSuspectDetailMenuConfig();

        List<AttackDto> attacks = suspect instanceof Attacker attacker
                ? attacker.getAttacks().stream()
                        .filter(attack -> attack instanceof AttackerAttackDto attackerAttack
                                && attackerAttack.getAttackerUniqueIdentifier().equals(suspectId))
                        .toList()
                : List.of();

        double totalDamage = attacks.stream().mapToDouble(AttackDto::getDamage).sum();
        boolean lethalBlow = attacks.stream().anyMatch(AttackDto::wasLethal);

        Map<String, String> detailPlaceholders = new HashMap<>(placeholders());
        detailPlaceholders.put("%victim_name%", victimName);
        detailPlaceholders.put("%suspect_name%", suspectName);
        detailPlaceholders.put("%suspect_uuid%", suspectId.toString());
        detailPlaceholders.put("%attack_count%", String.valueOf(attacks.size()));
        detailPlaceholders.put("%total_damage%", String.format(Locale.ROOT, "%.1f", totalDamage));
        detailPlaceholders.put("%lethal_blow%", DisplayValues.yesNo(lethalBlow));
        detailPlaceholders.put("%weapon%", resolveWeapon(attacks).orElse(detail.noWeaponText()));
        detailPlaceholders.put("%location_at_crime%",
                formatLocation(suspect.getLocationAtCrime(), detail.unknownWorldText()));

        MenuNavigator.open(player, new SuspectDetailMenu(plugin, suspectId, detailPlaceholders, player));
    }

    /**
     * Names the weapon of the suspect's last recorded attack, which for a murder is the one that
     * matters. Empty when none of their attacks carried a weapon.
     */
    private static @NotNull Optional<String> resolveWeapon(@NotNull List<AttackDto> attacks) {
        for (int index = attacks.size() - 1; index >= 0; index--) {
            // A hazard's item is what put the victim in its way. It is the nearest thing a fall has
            // to a weapon, and without it somebody launched with a fishing rod reads as bare hands.
            Optional<String> weapon = switch (attacks.get(index)) {
                case WeaponAttackDto weaponAttack -> WeaponLabels.name(weaponAttack.getItemStack());
                case HazardAttackDto hazardAttack -> WeaponLabels.name(hazardAttack.getCauseItemStack());
                default -> Optional.empty();
            };
            if (weapon.isPresent()) {
                return weapon;
            }
        }
        return Optional.empty();
    }

    private static @NotNull String formatLocation(@NotNull Location location, @NotNull String unknownWorld) {
        String worldName = location.getWorld() != null ? location.getWorld().getName() : unknownWorld;
        return worldName + " " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
