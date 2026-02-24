package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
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
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.AttackListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.FightMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.WeaponAttackMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Menu that displays a paginated list of attacks from a fight.
 * Shows attack details including damage, weapon used, and timing.
 */
@Dialog
public class AttackListMenu extends HomelandSecurityMenu<AttackListMenuConfig> {

    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("HH:mm:ss");

    private final HomelandSecurity plugin;
    private final MurderInvestigation investigation;
    private final FightDto fight;
    private final InvestigationManager investigationManager;
    private final String victimName;
    private final List<AttackDto> attacks;
    private final int currentPage;
    private final int itemsPerPage;

    public AttackListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull FightDto fight,
            @NotNull AttackListMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            int currentPage,
            int itemsPerPage) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.fight = fight;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.attacks = new ArrayList<>(fight.getAttacks());
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) attacks.size() / itemsPerPage));
    }

    private List<AttackDto> getCurrentPageAttacks() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, attacks.size());
        if (start >= attacks.size()) {
            return List.of();
        }
        return attacks.subList(start, end);
    }

    @DialogBody(id = "page_info", order = 1)
    public PlainMessageDialogBody getPageInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getPageInfo(), config.getPageInfoWidth());
    }

    @DialogButton(id = "attack_items", order = 1)
    public List<ActionButton> getAttackButtons() {
        List<AttackDto> pageAttacks = getCurrentPageAttacks();

        if (pageAttacks.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoAttacksMessage())
                            .width(config.getAttackEntryWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (AttackDto attack : pageAttacks) {
            Map<String, String> attackPlaceholders = createAttackPlaceholders(attack);
            Component attackLabel = MiniMessageUtil.parseOrPlain(config.getAttackEntryMiniMessage(), attackPlaceholders);

            ActionButton button = ActionButton.builder(attackLabel)
                    .action(DialogAction.customClick(((response, audience) ->
                                    attackButtonCallback(response, audience, attack)),
                                    ClickCallback.Options.builder().build()
                            )
                    )
                    .width(config.getAttackEntryWidth())
                    .build();


            buttons.add(button);

        }

        return buttons;
    }

    private @NotNull CompletableFuture<Void> attackButtonCallback(DialogResponseView response, Audience audience, AttackDto attackDto) {

        Map<String, String> placeholders = createAttackPlaceholders(attackDto);

        return CompletableFuture.runAsync(() ->
                {

                    if(audience instanceof Player player) {

                        if(attackDto instanceof AttackerAttackDto attackerAttackDto){

                            plugin.getMojangService().getName(attackerAttackDto.getAttackerUniqueIdentifier()).thenAccept(
                                    attackerName -> {

                                        placeholders.put("%attacker_name%", attackerName);

                                        io.papermc.paper.dialog.Dialog attackDialog = buildAttackDialog(attackDto, placeholders);

                                        player.showDialog(attackDialog);

                                    }
                            );
                        }
                    }
                }
        );



    }

    private io.papermc.paper.dialog.Dialog buildAttackDialog(@NotNull AttackDto attackDto, Map<String, String> placeholders) {
        io.papermc.paper.dialog.Dialog attackDialog;

        switch (attackDto){
            case WeaponAttackDto weaponAttack -> attackDialog = DialogFactory.create(new WeaponAttackMenu(
                    plugin,
                    investigation,
                    fight,
                    weaponAttack,
                    new WeaponAttackMenuConfig(
                            plugin.getInvestigationMenuConfigProvider().getWeaponAttackMenuConfig(),
                            placeholders
                    ),
                    investigationManager,
                    victimName,
                    currentPage
            ));
            default -> throw new IllegalStateException("Unexpected value: " + attackDto);
        }
        return attackDialog;
    }

    @DialogButton(id = "previous_page", order = 2)
    public ActionButton.Builder getPreviousPageButton() {
        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage > 0) {
            Map<String, String> placeholders = createPlaceholders(currentPage - 1);
            AttackListMenuConfig newConfig = new AttackListMenuConfig(
                    plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig(),
                    placeholders
            );

            AttackListMenu previousPageMenu = new AttackListMenu(
                    plugin,
                    investigation,
                    fight,
                    newConfig,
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

    @DialogButton(id = "next_page", order = 3)
    public ActionButton.Builder getNextPageButton() {
        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage < getTotalPages() - 1) {
            Map<String, String> placeholders = createPlaceholders(currentPage + 1);
            AttackListMenuConfig newConfig = new AttackListMenuConfig(
                    plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig(),
                    placeholders
            );

            AttackListMenu nextPageMenu = new AttackListMenu(
                    plugin,
                    investigation,
                    fight,
                    newConfig,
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

        Map<String, String> placeholders = FightDetailMenu.createPlaceholders(investigation, fight);
        FightMenuConfig fightConfig = new FightMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getFightDetailMenuConfig(),
                placeholders
        );

        FightDetailMenu fightMenu = new FightDetailMenu(
                plugin,
                investigation,
                fight,
                fightConfig,
                investigationManager,
                victimName
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(fightMenu);
        if (dialog != null) {
            player.showDialog(dialog);
        }
    }

    private Map<String, String> createPlaceholders(int page) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_count%", String.valueOf(attacks.size()));
        placeholders.put("%current_page%", String.valueOf(page + 1));
        placeholders.put("%total_pages%", String.valueOf(getTotalPages()));
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        return placeholders;
    }

    private Map<String, String> createAttackPlaceholders(@NotNull AttackDto attack) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%attack_id%", attack.getUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_time%", DATE_FORMAT.format(new Date(attack.getTimestamp().toEpochMilliUtc())));
        placeholders.put("%attack_damage%", String.format("%.1f", attack.getDamage()));
        placeholders.put("%attack_was_hit%", attack.wasHit() ? "<green>Hit</green>" : "<red>Missed</red>");
        placeholders.put("%attack_was_lethal%", attack.wasLethal() ? "<dark_red>[LETHAL]</dark_red>" : "<yellow>[NON LETHAL]</yellow>");
        placeholders.put("%victim_id%", attack.getVictimUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%victim_name%", victimName);
        placeholders.put("%attack_location%", String.format("<color:#914658>X: %.1f, Y: %.1f, Z: %.1f<color:#914658>",
                attack.getLocation().x(),
                attack.getLocation().y(),
                attack.getLocation().z()));
        return placeholders;
    }

    public static Map<String, String> createPlaceholders(@NotNull FightDto fight, @NotNull MurderInvestigation investigation, int page, int totalPages) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", fight.getFightUniqueIdentifier().toString().substring(0, 8));
        placeholders.put("%attack_count%", String.valueOf(fight.getAttacks().size()));
        placeholders.put("%current_page%", String.valueOf(page + 1));
        placeholders.put("%total_pages%", String.valueOf(totalPages));
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        return placeholders;
    }
}
