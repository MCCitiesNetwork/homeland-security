package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.OwnedClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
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
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;

/**
 * The evidence list of a murder: one row per clue, each opening the clue.
 */
public class MurderInvestigationClueListMenu extends ListScreen<Clue<?>> implements SingleCaseScreen {

    private final @NotNull InvestigationHost plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull List<Clue<?>> clues;

    private @Nullable Map<String, String> placeholders;
    private @Nullable ScreenText<InvestigationClueListMenuSettings> text;

    public MurderInvestigationClueListMenu(
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view) {
        this(plugin, investigation, victimName, viewer, view, List.copyOf(investigation.clues()));
    }

    private MurderInvestigationClueListMenu(
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view,
            @NotNull List<Clue<?>> clues) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.clues = clues;
    }

    /** This list with the case's placeholders and text already worked out. */
    private MurderInvestigationClueListMenu(
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull String victimName,
            @NotNull Player viewer,
            @NotNull ListView view,
            @NotNull List<Clue<?>> clues,
            @NotNull Map<String, String> placeholders,
            @NotNull ScreenText<InvestigationClueListMenuSettings> text) {
        this(plugin, investigation, victimName, viewer, view, clues);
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
        return plugin.investigationMenuConfigProvider().investigationClueListMenuConfig();
    }

    /** The case's placeholders, worked out the first time they are needed. */
    private @NotNull Map<String, String> placeholders() {
        if (placeholders == null) {
            placeholders = investigation.placeholders();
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
    protected @NotNull List<? extends DialogBody> header(@NotNull DialogStyle style) {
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
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<Clue<?>> page) {
        return Optional.of(text().text(text().settings().countMiniMessage(), Map.of("%count%", String.valueOf(page.matches()))));
    }

    @Override
    protected @NotNull ListRow row(@NotNull Clue<?> clue) {
        ScreenText<InvestigationClueListMenuSettings> text = text();
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Component label = text.text(
                MiniMessageUtil.composeTemplate(text.settings().clueItemButtonMiniMessage(),
                        Map.of("%clue_reveal%", revealTemplateFor(text.settings(), clue))),
                Map.of("%clue_name%", plainText.serialize(clue.keyedDescribable().name()),
                        "%owner_name%", ownerNameFor(clue)));
        // A clue of any other kind has no detail screen, so its row would be a button that does nothing.
        if (!hasDetail(clue)) {
            return ListRow.text(label);
        }
        UUID clueId = clue.uniqueIdentifier();
        return ListRow.button(label, (player, _) -> {
            investigation.clueManager().getClue(clueId).ifPresent(selected -> openClueDetail(player, selected));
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
                ? PlayerNames.displayName(ownedClue.clueOwnerUniqueIdentifier())
                : "";
    }

    /**
     * Opens the detail screen for the clue's type, with every value of that clue bound as a
     * placeholder. The detail screen goes on the player's trail, so its Back returns to this list
     * at this page.
     */
    private void openClueDetail(@NotNull Player player, @NotNull Clue<?> clue) {
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        Location location = clue.location();

        Map<String, String> cluePlaceholders = new HashMap<>(placeholders());
        cluePlaceholders.put("%investigation_title%", plainText.serialize(investigation.title()));
        cluePlaceholders.put("%victim_name%", victimName);
        cluePlaceholders.put("%clue_name%", plainText.serialize(clue.keyedDescribable().name()));
        cluePlaceholders.put("%clue_description%", plainText.serialize(clue.keyedDescribable().description()));
        cluePlaceholders.put("%location%", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());

        // Each detail screen's own file says what its kind of evidence is called.
        if (clue instanceof ItemClue itemClue) {
            cluePlaceholders.put("%clue_type%", plugin.investigationMenuConfigProvider().investigationItemClueMenuConfig().clueType());
            MenuNavigator.open(player, new InvestigationItemClueMenu(plugin, itemClue, cluePlaceholders, player));
        } else if (clue instanceof Corpse<?> corpse) {
            cluePlaceholders.put("%clue_type%", plugin.investigationMenuConfigProvider().investigationCorpseClueMenuConfig().clueType());
            MenuNavigator.open(player, new InvestigationCorpseClueMenu(plugin, corpse, cluePlaceholders, player));
        }
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.uniqueIdentifier();
    }
}
