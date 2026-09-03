package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.OwnedClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationCorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationItemClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationMenuConfigProvider;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Menu that displays a paginated list of clues for a murder investigation.
 * Maintains the resolved victim name to properly navigate back to MurderInvestigationDetailMenu.
 */
@Dialog
public class MurderInvestigationClueListMenu extends InvestigationMenu<MurderInvestigation, InvestigationClueListMenuConfig>
        implements NavigableMenu {

    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final String victimName;
    private final List<Clue<?>> clues;
    private final int currentPage;
    private final int itemsPerPage;

    public MurderInvestigationClueListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationClueListMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            int currentPage,
            int itemsPerPage) {
        super(investigation, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.clues = new ArrayList<>(investigation.getClues());
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
    }

    /**
     * This same list at another page, read from the case as it stands now. Paging and coming back
     * from a clue both route through here, so neither can drift from the other.
     */
    private @NotNull MurderInvestigationClueListMenu atPage(int page) {
        return new MurderInvestigationClueListMenu(
                plugin, investigation, config, investigationManager, victimName, page, itemsPerPage);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return atPage(currentPage);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) clues.size() / itemsPerPage));
    }

    private @NotNull List<Clue<?>> getCurrentPageClues() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, clues.size());
        if (start >= clues.size()) {
            return List.of();
        }
        return clues.subList(start, end);
    }

    @DialogBody(id = "clue_list_info", order = 4)
    public PlainMessageDialogBody getClueListInfo() {
        String info = "Page " + (currentPage + 1) + " of " + getTotalPages() + " | Total clues: " + clues.size();
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(Component.text(info));
    }

    @DialogButton(id = "previous_page", order = 1)
    public @Nullable ActionButton.Builder getPreviousPageButton() {
        // A dialog covers the chat box, so a refusal the player cannot see reads as a dead
        // button. Render no button at the ends of the list instead.
        if (currentPage <= 0) return null;

        return ActionButton.builder(config.getPreviousPageButton())
                .width(config.getPreviousPageButtonWidth());
    }

    /**
     * What a row tells a detective without opening it: who the clue points at.
     * <p>
     * The list used to read {@code Blood [ItemClueImp]} - the clue's name and the name of a Java
     * class - so every row had to be opened to learn anything, and the one fact worth knowing was
     * the one it left out. The detail screens already phrase this per type; the wording here is the
     * same, from config, so the two agree.
     *
     * @return the configured reveal template for this kind of clue, with %owner_name% still in it
     */
    private @NotNull String revealTemplateFor(@NotNull Clue<?> clue) {
        if (!(clue instanceof OwnedClue<?>)) {
            return config.getUnknownRevealTemplate();
        }

        return clue instanceof Corpse<?>
                ? config.getCorpseRevealTemplate()
                : config.getItemRevealTemplate();
    }

    /**
     * The owner's name, or empty for a clue that has none - the unknown template does not ask for
     * it, so nothing renders either way.
     */
    private @NotNull String ownerNameFor(@NotNull Clue<?> clue) {
        return clue instanceof OwnedClue<?> ownedClue
                ? PlayerNames.displayName(ownedClue.getClueOwnerUniqueIdentifier())
                : "";
    }

    @DialogButton(id = "clue_items", order = 3)
    public List<ActionButton> getClueButtons() {
        List<Clue<?>> pageClues = getCurrentPageClues();

        if (pageClues.isEmpty()) {
            return List.of(
                    ActionButton.builder(config.getNoCluesMessage())
                            .width(config.getClueItemButtonWidth())
                            .build()
            );
        }

        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();

        List<ActionButton> buttons = new ArrayList<>();
        for (Clue<?> clue : pageClues) {
            Component buttonLabel = config.getClueItemButton(revealTemplateFor(clue), Map.of(
                    "%clue_name%", plainText.serialize(clue.getKeyedDescribable().getName()),
                    "%owner_name%", ownerNameFor(clue)
            ));

            UUID clueId = clue.getUniqueIdentifier();

            buttons.add(
                    ActionButton.builder(buttonLabel)
                            .width(config.getClueItemButtonWidth())
                            .action(DialogAction.customClick((_, audience) -> {
                                if (audience instanceof Player player) {
                                    Clue<?> selectedClue = investigation.getClueManager().getClue(clueId);
                                    if (selectedClue != null) {
                                        openClueDetail(player, selectedClue);
                                    }
                                }
                            }, ClickCallback.Options.builder().build()))
                            .build()
            );
        }

        return buttons;
    }

    /**
     * Opens the detail view matching the concrete type of the clue, with every value of that clue
     * pre-bound as a config placeholder. The detail screen is pushed onto the player's trail, so its
     * Back button returns to this list at this page without being told anything about it.
     *
     * @param viewer the player clicking the clue row
     * @param clue   the clue the row stands for
     */
    private void openClueDetail(@NotNull Player viewer, @NotNull Clue<?> clue) {
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Location location = clue.getLocation();

        Map<String, String> cluePlaceholders = new HashMap<>();
        cluePlaceholders.put("%investigation_title%", plainText.serialize(investigation.getTitle()));
        cluePlaceholders.put("%victim_name%", victimName);
        cluePlaceholders.put("%clue_name%", plainText.serialize(clue.getKeyedDescribable().getName()));
        cluePlaceholders.put("%clue_description%", plainText.serialize(clue.getKeyedDescribable().getDescription()));
        cluePlaceholders.put("%clue_type%", clue.getClass().getSimpleName());
        cluePlaceholders.put("%location%", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());

        InvestigationMenuConfigProvider configProvider = plugin.getInvestigationMenuConfigProvider();

        NavigableMenu detailMenu;
        if (clue instanceof ItemClue itemClue) {
            detailMenu = new InvestigationItemClueMenu(
                    itemClue,
                    new InvestigationItemClueMenuConfig(configProvider.getInvestigationItemClueMenuConfig(), cluePlaceholders)
            );
        } else if (clue instanceof Corpse<?> corpse) {
            detailMenu = new InvestigationCorpseClueMenu<>(
                    corpse,
                    new InvestigationCorpseClueMenuConfig(configProvider.getInvestigationCorpseClueMenuConfig(), cluePlaceholders),
                    investigation
            );
        } else {
            Messages.send(viewer, MessageKeys.CLUE_NO_DETAIL_VIEW);
            return;
        }

        MenuNavigator.open(viewer, detailMenu);
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (currentPage > 0) {
            MenuNavigator.replace(player, atPage(currentPage - 1));
        }
    }

    @DialogButton(id = "next_page", order = 2)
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
}
