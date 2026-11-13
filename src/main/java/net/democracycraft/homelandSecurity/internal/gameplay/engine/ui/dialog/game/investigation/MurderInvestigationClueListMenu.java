package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.OwnedClue;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationClueListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The evidence list of a murder: one row per clue, each opening the clue.
 */
public class MurderInvestigationClueListMenu extends ListScreen<Clue<?>> implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull List<Clue<?>> clues;

    private @Nullable Map<String, String> placeholders;
    private @Nullable ScreenText<InvestigationClueListMenuSettings> text;

    public MurderInvestigationClueListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view) {
        this(plugin, investigation, victimName, viewer, view, List.copyOf(investigation.getClues()), null, null);
    }

    private MurderInvestigationClueListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view,
            @NotNull List<Clue<?>> clues,
            @Nullable Map<String, String> placeholders,
            @Nullable ScreenText<InvestigationClueListMenuSettings> text) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.clues = clues;
        this.placeholders = placeholders;
        this.text = text;
    }

    /**
     * This same list at another view: a page turn or Apply. The clues and the case's placeholders
     * were worked out when the list opened and do not change while it is paged, so they are carried
     * over rather than worked out again.
     */
    @Override
    protected @NotNull ListScreen<Clue<?>> at(@NotNull ListView view) {
        return new MurderInvestigationClueListMenu(plugin, investigation, victimName, viewer, view, clues,
                placeholders(), text());
    }

    /** This list read from the case as it stands now. Coming back from a clue goes through here. */
    @Override
    public @NotNull NavigableMenu reopen() {
        return new MurderInvestigationClueListMenu(plugin, investigation, victimName, viewer, view);
    }

    @Override
    protected @NotNull Collection<Clue<?>> items() {
        return clues;
    }

    private @NotNull InvestigationClueListMenuSettings settings() {
        return plugin.getInvestigationMenuConfigProvider().getInvestigationClueListMenuConfig();
    }

    /** The case's placeholders, worked out the first time they are needed. */
    private @NotNull Map<String, String> placeholders() {
        if (placeholders == null) {
            placeholders = investigation.getPlaceholders();
        }
        return placeholders;
    }

    @Override
    protected @NotNull ScreenText<InvestigationClueListMenuSettings> text() {
        if (text == null) {
            text = new ScreenText<>(settings(), placeholders());
        }
        return text;
    }

    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(settings(), CaseScreens.titlePlaceholders(investigation)).title();
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> header(@NotNull DialogStyle style) {
        ScreenText<InvestigationClueListMenuSettings> text = text();
        return List.of(
                MenuDialogs.text(style, text.text(text.settings().investigationNameMiniMessage())),
                MenuDialogs.text(style,
                        CaseScreens.statusLine(text, text.settings().investigationStatusMiniMessage(), investigation)));
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text().text(text().settings().noCluesMiniMessage());
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<Clue<?>> page) {
        return text().text(text().settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.matches())));
    }

    @Override
    protected @NotNull ListRow row(@NotNull Clue<?> clue) {
        ScreenText<InvestigationClueListMenuSettings> text = text();
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Component label = text.text(
                MiniMessageUtil.composeTemplate(text.settings().clueItemButtonMiniMessage(),
                        Map.of("%clue_reveal%", revealTemplateFor(text.settings(), clue))),
                Map.of("%clue_name%", plainText.serialize(clue.getKeyedDescribable().getName()),
                        "%owner_name%", ownerNameFor(clue)));
        // A clue of any other kind has no detail screen, so its row would be a button that does nothing.
        if (!hasDetail(clue)) {
            return ListRow.text(label);
        }
        UUID clueId = clue.getUniqueIdentifier();
        return ListRow.button(label, (player, _) -> {
            Clue<?> selected = investigation.getClueManager().getClue(clueId);
            if (selected != null) {
                openClueDetail(player, selected);
            }
        });
    }

    private static boolean hasDetail(@NotNull Clue<?> clue) {
        return clue instanceof ItemClue || clue instanceof Corpse<?>;
    }

    /**
     * What a row says the clue points at. The detail screens phrase this per type, and the wording
     * here is the same, from config, so the two agree.
     *
     * @return the configured reveal template for this kind of clue, with %owner_name% still in it
     */
    private static @NotNull String revealTemplateFor(@NotNull InvestigationClueListMenuSettings settings,
                                                     @NotNull Clue<?> clue) {
        if (!(clue instanceof OwnedClue<?>)) {
            return settings.clueRevealUnknownMiniMessage();
        }
        return clue instanceof Corpse<?> ? settings.clueRevealCorpseMiniMessage() : settings.clueRevealItemMiniMessage();
    }

    /** The owner's name, or empty for a clue that has none. */
    private static @NotNull String ownerNameFor(@NotNull Clue<?> clue) {
        return clue instanceof OwnedClue<?> ownedClue
                ? PlayerNames.displayName(ownedClue.getClueOwnerUniqueIdentifier())
                : "";
    }

    /**
     * Opens the detail screen for the clue's type, with every value of that clue bound as a
     * placeholder. The detail screen goes on the player's trail, so its Back returns to this list
     * at this page.
     */
    private void openClueDetail(@NotNull Player player, @NotNull Clue<?> clue) {
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Location location = clue.getLocation();

        Map<String, String> cluePlaceholders = new HashMap<>(placeholders());
        cluePlaceholders.put("%investigation_title%", plainText.serialize(investigation.getTitle()));
        cluePlaceholders.put("%victim_name%", victimName);
        cluePlaceholders.put("%clue_name%", plainText.serialize(clue.getKeyedDescribable().getName()));
        cluePlaceholders.put("%clue_description%", plainText.serialize(clue.getKeyedDescribable().getDescription()));
        cluePlaceholders.put("%clue_type%", clue.getClass().getSimpleName());
        cluePlaceholders.put("%location%", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());

        if (clue instanceof ItemClue itemClue) {
            MenuNavigator.open(player, new InvestigationItemClueMenu(plugin, itemClue, cluePlaceholders, player));
        } else if (clue instanceof Corpse<?> corpse) {
            MenuNavigator.open(player, new InvestigationCorpseClueMenu(plugin, corpse, cluePlaceholders, player));
        }
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
