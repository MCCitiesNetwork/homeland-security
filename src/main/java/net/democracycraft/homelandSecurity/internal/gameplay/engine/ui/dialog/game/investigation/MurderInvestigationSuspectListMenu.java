package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackerAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.Attacker;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.Perpetrator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationSuspectListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.SuspectDetailMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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
            int itemsPerPage
    ) {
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

    /**
     * One head per suspect on the page: rendering only the first hid every other suspect.
     */
    @DialogBody(id = "suspect_head_display", order = 5)
    public List<ItemDialogBody> getSuspectHeadDisplay() {
        List<ItemDialogBody> heads = new ArrayList<>();

        for (Perpetrator suspect : getCurrentPageSuspects()) {
            UUID suspectUuid = suspect.getUniqueIdentifier();

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            head.editMeta(meta -> {
                if (meta instanceof SkullMeta skullMeta) {
                    PlayerProfile profile = Bukkit.createProfile(suspectUuid);
                    skullMeta.setPlayerProfile(profile);
                }
            });

            heads.add(io.papermc.paper.registry.data.dialog.body.DialogBody.item(head)
                    .width(config.getSuspectHeadDisplayWidth())
                    .height(config.getSuspectHeadDisplayHeight())
                    .showTooltip(true)
                    .build());
        }

        return heads;
    }

    /**
     * One row per suspect, using the configured {@code suspect-item-button-minimessage} template.
     * Clicking a row opens {@link SuspectDetailMenu} for that suspect.
     * <p>
     * Rows are a button list, so no {@code @DialogButtonHandler} can tell them apart: each carries
     * its own built action, and the suspect it was made for is captured in the click lambda.
     */
    @DialogButton(id = "suspect_items", order = 3)
    public List<ActionButton> getSuspectButtons() {
        List<? extends Perpetrator> pageSuspects = getCurrentPageSuspects();

        if (pageSuspects.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoSuspectsMessage())
                            .width(config.getSuspectItemButtonWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Perpetrator suspect : pageSuspects) {
            String suspectName = resolveSuspectName(suspect.getUniqueIdentifier());

            buttons.add(ActionButton.builder(
                            config.getSuspectItemButton(Map.of("%suspect_name%", suspectName)))
                    .width(config.getSuspectItemButtonWidth())
                    .action(DialogAction.customClick((_, audience) -> {
                        if (audience instanceof Player clicking) {
                            openSuspectDetail(clicking, suspect, suspectName);
                        }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }

        return buttons;
    }

    /**
     * Summarizes what this investigation has on one suspect and opens their detail screen.
     * <p>
     * The fight is walked here rather than in the detail menu: a dialog renders synchronously, and
     * pre-binding the numbers as placeholders is what lets the whole screen be described in YAML.
     */
    private void openSuspectDetail(@NotNull Player viewer, @NotNull Perpetrator suspect, @NotNull String suspectName) {
        UUID suspectId = suspect.getUniqueIdentifier();

        List<AttackDto> attacks = suspect instanceof Attacker attacker
                ? attacker.getAttacks().stream()
                        .filter(attack -> attack instanceof AttackerAttackDto attackerAttack
                                && attackerAttack.getAttackerUniqueIdentifier().equals(suspectId))
                        .toList()
                : List.of();

        double totalDamage = attacks.stream().mapToDouble(AttackDto::getDamage).sum();
        boolean lethalBlow = attacks.stream().anyMatch(AttackDto::wasLethal);

        Map<String, String> placeholders = new HashMap<>(investigation.getPlaceholders());
        placeholders.put("%victim_name%", victimName);
        placeholders.put("%suspect_name%", suspectName);
        placeholders.put("%suspect_uuid%", suspectId.toString());
        placeholders.put("%attack_count%", String.valueOf(attacks.size()));
        placeholders.put("%total_damage%", String.format(Locale.ROOT, "%.1f", totalDamage));
        placeholders.put("%lethal_blow%", lethalBlow ? "Yes" : "No");
        placeholders.put("%weapon%", resolveWeapon(attacks));
        placeholders.put("%location_at_crime%", formatLocation(suspect.getLocationAtCrime()));

        SuspectDetailMenuConfig detailConfig = new SuspectDetailMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getSuspectDetailMenuConfig(),
                placeholders
        );

        SuspectDetailMenu detailMenu = new SuspectDetailMenu(
                plugin,
                investigation,
                investigationManager,
                victimName,
                suspectId,
                currentPage,
                itemsPerPage,
                detailConfig
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    /**
     * Names the weapon of the suspect's last recorded attack, which for a murder is the one that
     * matters. Attacks that carry no weapon (fists, an anonymous hit) read as bare hands.
     */
    private static @NotNull String resolveWeapon(@NotNull List<AttackDto> attacks) {
        for (int index = attacks.size() - 1; index >= 0; index--) {
            if (attacks.get(index) instanceof WeaponAttackDto weaponAttack) {
                ItemStack weapon = weaponAttack.getItemStack();
                if (!weapon.getType().isAir()) {
                    return weapon.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
                }
            }
        }
        return "bare hands";
    }

    private static @NotNull String formatLocation(@NotNull Location location) {
        String worldName = location.getWorld() != null ? location.getWorld().getName() : "unknown";
        return worldName + " " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    /**
     * Resolves a display name without blocking: the live name when online, the server's cached
     * profile name otherwise, and the raw identifier as a last resort.
     */
    private @NotNull String resolveSuspectName(@NotNull UUID suspectUuid) {
        Player online = Bukkit.getPlayer(suspectUuid);
        if (online != null) {
            return online.getName();
        }
        String cachedName = Bukkit.getOfflinePlayer(suspectUuid).getName();
        return cachedName != null ? cachedName : suspectUuid.toString();
    }

    /**
     * Rebuilds this menu at the given page; dialogs have no in-place refresh.
     */
    private void showPage(@NotNull Player viewer, int page) {
        MurderInvestigationSuspectListMenu menu = new MurderInvestigationSuspectListMenu(
                plugin,
                investigation,
                config,
                investigationManager,
                victimName,
                page,
                itemsPerPage
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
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
            showPage(player, currentPage - 1);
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
            showPage(player, currentPage + 1);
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

        Map<String, String> placeholders = investigation.getPlaceholders();
        placeholders.put("%victim_name%", victimName);
        MurderInvestigationMenuConfig detailConfig = new MurderInvestigationMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig(),
                placeholders
        );
        MurderInvestigationMenu detailMenu = new MurderInvestigationMenu(
                plugin,
                investigation,
                detailConfig,
                investigationManager,
                victimName,
                player
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(detailMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }
}
