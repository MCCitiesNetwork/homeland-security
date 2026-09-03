package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.AttackListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu that displays a paginated list of attacks from a fight.
 * Shows attack details including damage, weapon used, and timing.
 */
@Dialog
public class AttackListMenu extends HomelandSecurityMenu<AttackListMenuConfig> implements NavigableMenu {

    private final HomelandSecurity plugin;
    private final MurderInvestigation investigation;
    private final FightDto fight;
    private final InvestigationManager investigationManager;
    private final List<AttackDto> attacks;
    private final int currentPage;
    private final int itemsPerPage;

    public AttackListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull FightDto fight,
            @NotNull AttackListMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            int currentPage,
            int itemsPerPage
    ) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.fight = fight;
        this.investigationManager = investigationManager;
        // The exchange that killed this victim, not the whole fight. A fight can have swept up a
        // quarrel that was merely happening nearby, and a log that shows a detective two strangers
        // trading blows reads as evidence about this death.
        this.attacks = new ArrayList<>(CaseAttribution.attacksInvolving(
                fight, investigation.getVictim().getUniqueIdentifier()));
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    /**
     * This same list at another page, rebuilt against the fight as it stands now. Paging and coming
     * back from an attack both route through here.
     */
    /**
     * Opens the attack log at its first page.
     * <p>
     * The screen that sends a detective here used to build the config itself, which meant guessing
     * at paging it does not own: it set the current page to 1 and had no way to work out the total,
     * so "Page 1 of %total_pages%" was shown until the reader paged and the list rebuilt the
     * placeholders properly. Only the list knows how many attacks there are and how many fit.
     */
    public static void open(
            @NotNull Player viewer,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull FightDto fight,
            @NotNull InvestigationManager investigationManager) {
        int itemsPerPage = plugin.getInvestigationMenuConfigProvider()
                .getAttackListMenuConfig().getItemsPerPage();

        AttackListMenu menu = new AttackListMenu(
                plugin, investigation, fight,
                new AttackListMenuConfig(
                        plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig(),
                        Map.of()),
                investigationManager, 0, itemsPerPage);

        MenuNavigator.open(viewer, menu.atPage(0));
    }

    private @NotNull AttackListMenu atPage(int page) {
        return new AttackListMenu(
                plugin, investigation, fight,
                new AttackListMenuConfig(
                        plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig(),
                        createPlaceholders(page)),
                investigationManager, page, itemsPerPage);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return atPage(currentPage);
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
            Map<String, String> attackPlaceholders = AttackDetailMenus.attackPlaceholders(attack);
            Component attackLabel = MiniMessageUtil.parseOrPlain(
                    MiniMessageUtil.composeTemplate(config.getAttackEntryMiniMessage(), AttackDetailMenus.attackBadges(attack)),
                    attackPlaceholders);

            ActionButton button = ActionButton.builder(attackLabel)
                    .action(DialogAction.customClick(((response, audience) ->
                                    openAttackDetail(audience, attack)),
                                    ClickCallback.Options.builder().build()
                            )
                    )
                    .width(config.getAttackEntryWidth())
                    .build();


            buttons.add(button);

        }

        return buttons;
    }

    private void openAttackDetail(@NotNull Audience audience, @NotNull AttackDto attackDto) {
        if (audience instanceof Player player) {
            // Shared with the audit menu, so both open the same attack detail screen.
            AttackDetailMenus.open(plugin, player, attackDto);
        }
    }

    @DialogButton(id = "previous_page", order = 2)
    public @Nullable ActionButton.Builder getPreviousPageButton() {
        // A dialog covers the chat box, so a refusal the player cannot see reads as a dead
        // button. Render no button at the ends of the list instead.
        if (currentPage <= 0) return null;

        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage > 0) {
            MenuNavigator.replace(player, atPage(currentPage - 1));
        }
    }

    @DialogButton(id = "next_page", order = 3)
    public @Nullable ActionButton.Builder getNextPageButton() {
        if (currentPage >= getTotalPages() - 1) return null;

        return ActionButton.builder(config.getNextPageButton())
                .width(config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage < getTotalPages() - 1) {
            MenuNavigator.replace(player, atPage(currentPage + 1));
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

        MenuNavigator.back(player);
    }

    private @NotNull Map<String, String> createPlaceholders(int page) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%fight_id%", CaseReference.of(fight.getFightUniqueIdentifier()));
        placeholders.put("%attack_count%", String.valueOf(attacks.size()));
        placeholders.put("%current_page%", String.valueOf(page + 1));
        placeholders.put("%total_pages%", String.valueOf(getTotalPages()));
        placeholders.put("%investigation_title%", PlainTextComponentSerializer.plainText().serialize(investigation.getTitle()));
        return placeholders;
    }

}
