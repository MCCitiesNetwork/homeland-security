package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import com.minecraftcitiesnetwork.homelandsecurity.util.Contents;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The screen a detective sees on clicking a body: the body, and a button that starts the search.
 * Starting the search closes the screen.
 */
public class ClueSearchInitMenu implements SingleCaseScreen {

    /**
     * The items that hold others: shulker boxes and bundles, of every colour. Read off the names, since
     * the server's own tags need a running server and Paper's {@code MaterialTags} is deprecated.
     */
    private static final @NotNull Set<Material> HOLDERS = Arrays.stream(Material.values())
            .filter(material -> material.name().endsWith("SHULKER_BOX") || material.name().endsWith("BUNDLE"))
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(Material.class)));

    private final @NotNull InvestigationHost plugin;
    private final @NotNull Corpse<?> corpse;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<ClueSearchInitMenuSettings> text;

    /**
     * @param placeholders the case's and the body's values, keyed with their percent signs
     */
    public ClueSearchInitMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Corpse<?> corpse,
            @NotNull MurderInvestigation investigation,
            @NotNull Player viewer,
            @NotNull Map<String, String> placeholders
    ) {
        this(plugin, corpse, investigation, viewer, new ScreenText<>(plugin.clueSearchInitMenuConfig(), placeholders));
    }

    private ClueSearchInitMenu(
            @NotNull InvestigationHost plugin,
            @NotNull Corpse<?> corpse,
            @NotNull MurderInvestigation investigation,
            @NotNull Player viewer,
            @NotNull ScreenText<ClueSearchInitMenuSettings> text
    ) {
        this.plugin = plugin;
        this.corpse = corpse;
        this.investigation = investigation;
        this.viewer = viewer;
        this.text = text;
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        ClueSearchInitMenuSettings settings = text.settings();
        Component owner = text.text(settings.ownerInfoMiniMessage(),
                Map.of("%owner_name%", PlayerNames.displayName(corpse.clueOwnerUniqueIdentifier())));

        // A search that may not be started takes the button's place, in red, so the screen says why
        // there is nothing to press. A refused click leaves the status line empty for the same reason.
        Optional<Component> refusal = refusal(viewer);
        DialogBody refusalLine = refusal.map(line -> StatusLine.error(line).body(current))
                .orElseGet(MenuDialogs::noLine);

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(
                        refusalLine,
                        MenuDialogs.text(current, text.text(settings.clueNameMiniMessage())),
                        // The head is left out when the corpse has no skin on record.
                        CorpseHead.of(corpse, settings.corpseHeadDisplayHeight(), settings.corpseHeadDisplayWidth()),
                        MenuDialogs.text(current, text.text(settings.clueDescriptionMiniMessage())),
                        MenuDialogs.text(current, owner)),
                List.of(),
                List.of(refusal.isEmpty() && searchable(viewer) ? MenuDialogs.button(current, ButtonRole.ACTION,
                        text.text(settings.startSearchLabel()), text.text(settings.startSearchButtonTooltip()),
                        (player, _) -> startSearch(player)) : MenuButton.none()),
                MenuDialogs.backExit(current, viewer));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ClueSearchInitMenu(plugin, corpse, investigation, viewer, text);
    }

    /** What a corpse click asks before it offers the search. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return HomelandSecurityPermission.DETECTIVE.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    /**
     * What the corpse asked before it opened this screen, asked again: the case is still open and
     * live, and the player is on it. A case gone back to reported, gone cold or voided meanwhile is
     * never searched.
     */
    private boolean searchable(@NotNull Player player) {
        return investigation.status() == InvestigationStatus.OPEN
                && investigation.isDetective(player.getUniqueId())
                && InvestigationScreens.mayChange(false, plugin.investigationManager(), investigation);
    }

    /**
     * Starts the search once the clues this detective already brushed out, and those they analysed,
     * are known. That is a lookup, so the search starts on the main thread when it answers; a lookup
     * that fails starts nothing, since read as "none found" it would bury and pay every clue again.
     */
    private void startSearch(@NotNull Player player) {
        MenuNavigator.act(plugin, player, this, () -> keptBy(player)
                .thenApplyAsync(kept -> begin(player, kept), MenuNavigator.mainThread(plugin.plugin(), player)));
    }

    /**
     * Starts the search, on the main thread, asking again everything the click asked: the lookup
     * may have taken a while.
     *
     * @param kept the clues this detective already brushed out, and those they analysed
     */
    private @NotNull Outcome begin(@NotNull Player player, @NotNull BrushedClues.Kept kept) {
        if (!searchable(player)) {
            String victimName = PlayerNames.displayName(investigation.victim().uniqueIdentifier());
            return Outcome.refused(investigation.status() == InvestigationStatus.SEARCHED
                    ? StatusLine.error(text.text(text.settings().alreadySearchedStatus()))
                    : InvestigationScreens.staleStatus(plugin.investigationMenuConfigProvider(),
                            InvestigationScreens.casePlaceholders(investigation, victimName)));
        }
        // Shown by the screen itself, in the button's place, so the status line is left empty.
        if (refusal(player).isPresent()) {
            return Outcome.refused(StatusLine.none());
        }
        if (plugin.minigameManager().isInMinigame(player)) {
            return Outcome.refused(StatusLine.error(text.text(text.settings().inMinigameStatus())));
        }
        Set<UUID> notCarried = foundButNotCarried(kept, () -> carriedClueIds(player, investigation.uniqueIdentifier()));
        if (!notCarried.isEmpty()) {
            return Outcome.refused(StatusLine.error(text.text(text.settings().cluesNotCarriedStatus(),
                    Map.of("%clues%", clueNames(investigation.clues(), notCarried)))));
        }

        new MurderClueCaptureMinigame(plugin.plugin(), plugin.plugin().getLogger(), plugin::investigationAccessHelper, plugin::performanceModeManager,
                plugin::sceneReachability,
                plugin::homelandDatabase, plugin::investigationManager, plugin::packetBrushableManager, plugin::detectiveStepManager,
                plugin::investigationLifecycleService, plugin::minigameManager, plugin::crimeSceneManager, player, investigation,
                plugin.murderClueCaptureMinigameConfig(), EventPublisher.bukkit(), kept.found())
                .start();
        player.closeInventory();
        return Outcome.inWorld();
    }

    /**
     * The clues the detective already brushed out, and has not analysed, that are not on them. The
     * search counts such a clue as found and does not bury it again, so it could be won, and the case
     * moved on to the analysis, with evidence the detective does not have. A clue put in a chest is
     * still theirs; they bring it back, and the search can start then. A clue they analysed is done
     * with: the analysis used its item up.
     *
     * @param kept    the item clues the detective already brushed out, and those they analysed
     * @param carried the case's clues the detective carries, read only when a clue found is still
     *                to be analysed
     * @return the clues they must bring, empty when the search may start
     */
    static @NotNull Set<UUID> foundButNotCarried(@NotNull BrushedClues.Kept kept, @NotNull Supplier<Set<UUID>> carried) {
        Set<UUID> owed = kept.unanalysed();
        if (owed.isEmpty()) {
            return Set.of();
        }
        Set<UUID> held = carried.get();
        return owed.stream().filter(clueId -> !held.contains(clueId)).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * A case's clues the player carries: in their inventory or their ender chest, and inside a
     * shulker box or a bundle there, or a bundle inside such a shulker box. Not looked inside, a clue
     * in one was taken for missing, and the detective was told to bring a clue they had.
     */
    static @NotNull Set<UUID> carriedClueIds(@NotNull Player player, @NotNull UUID caseId) {
        return Stream.of(Contents.all(player.getInventory()), Contents.all(player.getEnderChest()))
                .flatMap(Arrays::stream)
                .filter(Objects::nonNull)
                .flatMap(ClueSearchInitMenu::withContents)
                .flatMap(item -> ClueItemMarks.clueOfCase(item, caseId).stream())
                .collect(Collectors.toSet());
    }

    /**
     * The item, and what it holds when it is a shulker box or a bundle, and what those hold in turn.
     * The material is asked first, so an ordinary item's meta is never copied.
     */
    private static @NotNull Stream<ItemStack> withContents(@NotNull ItemStack item) {
        return Stream.concat(Stream.of(item), contents(item).flatMap(ClueSearchInitMenu::withContents));
    }

    /** What a shulker box or a bundle holds; nothing for anything else. */
    private static @NotNull Stream<ItemStack> contents(@NotNull ItemStack item) {
        if (!HOLDERS.contains(item.getType())) {
            return Stream.empty();
        }
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof BundleMeta bundle) {
            return bundle.getItems().stream();
        }
        if (meta instanceof BlockStateMeta held && held.hasBlockState() && held.getBlockState() instanceof ShulkerBox box) {
            return Arrays.stream(Contents.all(box.getInventory())).filter(Objects::nonNull);
        }
        return Stream.empty();
    }

    /** The names of the clues among {@code clues} with these ids, in one line, in name order. */
    static @NotNull String clueNames(@NotNull Collection<? extends Clue<?>> clues, @NotNull Set<UUID> clueIds) {
        return clues.stream()
                .filter(clue -> clueIds.contains(clue.uniqueIdentifier()))
                .map(clue -> PlainTextComponentSerializer.plainText().serialize(clue.keyedDescribable().name()))
                .sorted()
                .collect(Collectors.joining(", "));
    }

    /**
     * Who is searching this case now, if anybody is. Their search buries the case's clues, and only
     * they may brush them out, so a second search of it is never started.
     */
    @NotNull Optional<Player> runningSearch() {
        return MurderClueCaptureMinigame.activeFor(plugin.minigameManager(), investigation)
                .map(MurderClueCaptureMinigame::player);
    }

    /**
     * Why this player may not start a search now, if they may not: somebody is already searching the
     * case. The searcher, at the body again, is told it is their own search.
     */
    @NotNull Optional<Component> refusal(@NotNull Player who) {
        return runningSearch().map(searcher -> searcher.getUniqueId().equals(who.getUniqueId())
                ? text.text(text.settings().ownSearchRunningStatus())
                : takenLine(searcher));
    }

    /**
     * The item clues of the case this detective already brushed out of the ground, and the clues
     * they analysed with the scanner, in every claim of theirs. A search begun again counts the
     * brushed ones as found and places only the rest: every clue is a real item, and a restart that
     * buried them again handed out a second one for each.
     */
    @NotNull CompletableFuture<BrushedClues.Kept> keptBy(@NotNull Player who) {
        Set<UUID> itemClues = itemClueIds();
        return BrushedClues.keptBy(plugin.investigationProgressManager(), investigation.uniqueIdentifier(), who.getUniqueId())
                .thenApply(kept -> new BrushedClues.Kept(
                        kept.found().stream().filter(itemClues::contains).collect(Collectors.toSet()),
                        kept.analysed()));
    }

    /** The case's clues that are items: every clue but the corpse. */
    private @NotNull Set<UUID> itemClueIds() {
        return investigation.clues().stream()
                .filter(ItemClue.class::isInstance)
                .map(Clue::uniqueIdentifier)
                .collect(Collectors.toSet());
    }

    private @NotNull Component takenLine(@NotNull Player searcher) {
        return text.text(text.settings().searchRunningStatus(),
                Map.of("%searcher_name%", PlayerNames.displayName(searcher.getUniqueId())));
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.uniqueIdentifier();
    }
}
