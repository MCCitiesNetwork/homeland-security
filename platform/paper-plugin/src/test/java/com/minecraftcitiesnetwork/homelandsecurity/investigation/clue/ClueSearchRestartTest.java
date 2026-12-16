package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.progress.InvestigationProgressSessionDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ClueItems;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.assertj.core.api.Assertions;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * A search that was called off after clues came out of the ground may be started again, but the
 * clues its detective brushed out count as found: every clue is a real item, so burying them again
 * handed out a second one for each.
 */
class ClueSearchRestartTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");
    private static final UUID TOOTH = UUID.fromString("c1000000-0000-4000-8000-000000000001");
    private static final UUID CORPSE = UUID.fromString("c1000000-0000-4000-8000-0000000000c0");

    private final InvestigationHost host = Mockito.mock(InvestigationHost.class);
    private final InvestigationProgressManager progress = Mockito.mock(InvestigationProgressManager.class);
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final Player alice = SearchedClue.player(Players.ALICE);

    @Test
    @DisplayName("The clues a detective brushed out are the item clues in their sessions, and not the corpse")
    void brushedCluesAreTheItemCluesOfTheirSessions() {
        ClueSearchInitMenu menu = menu(Set.of(CORPSE, TOOTH));

        Assertions.assertThat(menu.keptBy(alice).join().found()).containsExactly(TOOTH);
    }

    @Test
    @DisplayName("Only the corpse examined, nothing brushed out: nothing is counted as found")
    void aSearchThatFoundNothingCountsNothing() {
        ClueSearchInitMenu menu = menu(Set.of(CORPSE));

        Assertions.assertThat(menu.keptBy(alice).join().found()).isEmpty();
    }

    @Test
    @DisplayName("Another detective's brushing is not this one's")
    void anotherDetectivesCluesDoNotCount() {
        ClueSearchInitMenu menu = menu(Set.of(CORPSE, TOOTH));

        Assertions.assertThat(menu.keptBy(SearchedClue.player(Players.BOB)).join().found()).isEmpty();
    }

    @Test
    @DisplayName("What a detective brushed out and analysed is read off one read of the case's sessions, theirs alone")
    void brushedAndAnalysedComeFromOneRead() {
        UUID fur = UUID.fromString("c1000000-0000-4000-8000-000000000002");
        InvestigationProgressSessionDto bobs = new InvestigationProgressSessionDto(
                UUID.fromString("5e550000-0000-4000-8000-000000000002"), CASE, Players.BOB, 4, 1,
                Set.of(fur), Set.of(fur), "RUNNING", 1_700_000_200_000L, 1_700_000_300_000L, OptionalLong.empty());
        InvestigationProgressSessionDto alices = new InvestigationProgressSessionDto(
                UUID.fromString("5e550000-0000-4000-8000-000000000003"), CASE, Players.ALICE, 5, 1,
                Set.of(TOOTH), Set.of(TOOTH), "RUNNING", 1_700_000_400_000L, 1_700_000_500_000L, OptionalLong.empty());
        Mockito.when(progress.listSessionsByInvestigation(CASE))
                .thenReturn(CompletableFuture.completedFuture(List.of(bobs, alices)));

        BrushedClues.Kept kept = BrushedClues.keptBy(progress, CASE, Players.ALICE).join();

        Assertions.assertThat(kept.found()).containsExactly(TOOTH);
        Assertions.assertThat(kept.analysed()).containsExactly(TOOTH);
        Mockito.verify(progress, Mockito.times(1)).listSessionsByInvestigation(CASE);
    }

    @Test
    @DisplayName("Sessions that are still being read are waited for, never read as nothing brushed out")
    void aLookupStillRunningIsWaitedFor() {
        ClueSearchInitMenu menu = menu(Set.of(CORPSE, TOOTH));
        CompletableFuture<Collection<InvestigationProgressSessionDto>> reading = new CompletableFuture<>();
        Mockito.when(progress.listSessionsByInvestigation(CASE)).thenReturn(reading);

        CompletableFuture<BrushedClues.Kept> found = menu.keptBy(alice);
        Assertions.assertThat(found).isNotDone();

        reading.complete(List.of(session(Set.of(TOOTH))));
        Assertions.assertThat(found.join().found()).containsExactly(TOOTH);
    }

    @Test
    @DisplayName("A clue brushed out but not carried keeps the search from starting, whatever is still buried, and is named")
    void foundButNotCarried() {
        UUID fur = UUID.fromString("c1000000-0000-4000-8000-000000000002");
        Set<UUID> clues = Set.of(TOOTH, fur);

        Assertions.assertThat(ClueSearchInitMenu.foundButNotCarried(new BrushedClues.Kept(clues, Set.of()), () -> Set.of(TOOTH))).containsExactly(fur);
        Assertions.assertThat(ClueSearchInitMenu.foundButNotCarried(new BrushedClues.Kept(clues, Set.of()), () -> clues)).isEmpty();
        // The fur found and put in a chest, the tooth still buried: the search would be won without the fur.
        Assertions.assertThat(ClueSearchInitMenu.foundButNotCarried(new BrushedClues.Kept(Set.of(fur), Set.of()), Set::of)).containsExactly(fur);
        Assertions.assertThat(ClueSearchInitMenu.foundButNotCarried(new BrushedClues.Kept(Set.of(TOOTH), Set.of()), () -> Set.of(TOOTH))).isEmpty();
        // The fur analysed, so its item used up: only the tooth must be carried.
        Assertions.assertThat(ClueSearchInitMenu.foundButNotCarried(new BrushedClues.Kept(clues, Set.of(fur)), () -> Set.of(TOOTH))).isEmpty();
        // Nothing found yet: the inventories are not read at all.
        Assertions.assertThat(ClueSearchInitMenu.foundButNotCarried(new BrushedClues.Kept(Set.of(), Set.of()), () -> {
            throw new AssertionError("read the inventories for a search with nothing found");
        })).isEmpty();
    }

    @Test
    @DisplayName("The refusal names the clues to bring, by name")
    void theRefusalNamesTheClues() {
        UUID fur = UUID.fromString("c1000000-0000-4000-8000-000000000002");
        ItemClue tooth = namedClue(TOOTH, "Chipped tooth");
        ItemClue tuft = namedClue(fur, "Tuft of fur");
        ItemClue knife = namedClue(UUID.fromString("c1000000-0000-4000-8000-000000000003"), "Bent knife");

        Assertions.assertThat(ClueSearchInitMenu.clueNames(List.of(tooth, tuft, knife), Set.of(fur, TOOTH)))
                .isEqualTo("Chipped tooth, Tuft of fur");
    }

    @Test
    @DisplayName("A clue in a shulker box, a bundle of any colour, a bundle in a shulker box or a bundle in a bundle is carried")
    void cluesInsideContainersAreCarried() {
        UUID fur = UUID.fromString("c1000000-0000-4000-8000-000000000002");
        UUID knife = UUID.fromString("c1000000-0000-4000-8000-000000000003");
        UUID hair = UUID.fromString("c1000000-0000-4000-8000-000000000004");
        ItemStack bundleInBox = bundle(Material.RED_BUNDLE, ClueItems.of(knife, CASE));
        ItemStack box = shulkerBox(ClueItems.brushedBy(TOOTH, CASE, Players.ALICE), bundleInBox);
        ItemStack bundle = bundle(Material.BUNDLE, ClueItems.of(fur, CASE), bundle(Material.BLUE_BUNDLE, ClueItems.of(hair, CASE)));
        ItemStack ordinary = ClueItems.plain();
        Mockito.when(ordinary.getType()).thenReturn(Material.STONE);
        PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
        Mockito.when(inventory.getContents()).thenReturn(new ItemStack[] {box, null, ordinary});
        Inventory enderChest = Mockito.mock(Inventory.class);
        Mockito.when(enderChest.getContents()).thenReturn(new ItemStack[] {bundle});
        Mockito.when(alice.getInventory()).thenReturn(inventory);
        Mockito.when(alice.getEnderChest()).thenReturn(enderChest);

        Assertions.assertThat(ClueSearchInitMenu.carriedClueIds(alice, CASE)).containsExactlyInAnyOrder(TOOTH, fur, knife, hair);
        // An ordinary item's meta is never copied.
        Mockito.verify(ordinary, Mockito.never()).getItemMeta();
    }

    /** A shulker box item holding these. */
    private static ItemStack shulkerBox(ItemStack... held) {
        Inventory inside = Mockito.mock(Inventory.class);
        Mockito.when(inside.getContents()).thenReturn(held);
        ShulkerBox state = Mockito.mock(ShulkerBox.class);
        Mockito.when(state.getInventory()).thenReturn(inside);
        BlockStateMeta meta = Mockito.mock(BlockStateMeta.class);
        Mockito.when(meta.hasBlockState()).thenReturn(true);
        Mockito.when(meta.getBlockState()).thenReturn(state);
        ItemStack box = ClueItems.plain();
        Mockito.when(box.getType()).thenReturn(Material.SHULKER_BOX);
        Mockito.when(box.getItemMeta()).thenReturn(meta);
        return box;
    }

    /** A bundle item holding these. */
    private static ItemStack bundle(Material colour, ItemStack... held) {
        BundleMeta meta = Mockito.mock(BundleMeta.class);
        Mockito.when(meta.getItems()).thenReturn(List.of(held));
        ItemStack bundle = ClueItems.plain();
        Mockito.when(bundle.getType()).thenReturn(colour);
        Mockito.when(bundle.getItemMeta()).thenReturn(meta);
        return bundle;
    }

    private static ItemClue namedClue(UUID id, String name) {
        KeyedDescribable describable = Mockito.mock(KeyedDescribable.class);
        Mockito.when(describable.name()).thenReturn(Component.text(name));
        ItemClue clue = Mockito.mock(ItemClue.class);
        Mockito.when(clue.uniqueIdentifier()).thenReturn(id);
        Mockito.when(clue.keyedDescribable()).thenReturn(describable);
        return clue;
    }

    @Test
    @DisplayName("A clue in the ender chest is carried; another case's clue in the inventory is not this case's")
    void theEnderChestCounts() {
        UUID fur = UUID.fromString("c1000000-0000-4000-8000-000000000002");
        ItemStack anotherCasesFur = ClueItems.of(fur, UUID.fromString("ca5e0000-0000-4000-8000-000000000002"));
        ItemStack tooth = ClueItems.brushedBy(TOOTH, CASE, Players.ALICE);
        PlayerInventory inventory = Mockito.mock(PlayerInventory.class);
        Mockito.when(inventory.getContents()).thenReturn(new ItemStack[] {null, anotherCasesFur});
        Inventory enderChest = Mockito.mock(Inventory.class);
        Mockito.when(enderChest.getContents()).thenReturn(new ItemStack[] {tooth});
        Mockito.when(alice.getInventory()).thenReturn(inventory);
        Mockito.when(alice.getEnderChest()).thenReturn(enderChest);

        Assertions.assertThat(ClueSearchInitMenu.carriedClueIds(alice, CASE)).containsExactly(TOOTH);
    }


    @Test
    @DisplayName("The searcher at the body again is told it is their own search; anybody else is told whose it is")
    void theSearcherIsToldItIsTheirs() {
        MinigameManager minigames = Mockito.mock(MinigameManager.class);
        MurderClueCaptureMinigame running = Mockito.mock(MurderClueCaptureMinigame.class);
        Mockito.when(running.investigation()).thenReturn(investigation);
        Mockito.when(running.player()).thenReturn(alice);
        Mockito.when(minigames.allMinigames()).thenReturn(List.<Minigame>of(running));
        Mockito.when(host.minigameManager()).thenReturn(minigames);
        Mockito.when(alice.getName()).thenReturn("Alice");
        ClueSearchInitMenu menu = menu(Set.of());

        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer(Players.ALICE)).thenReturn(alice);

            Assertions.assertThat(menu.refusal(alice)).map(PlainTextComponentSerializer.plainText()::serialize)
                    .contains("You are already searching this case.");
            Assertions.assertThat(menu.refusal(SearchedClue.player(Players.BOB))).map(PlainTextComponentSerializer.plainText()::serialize)
                    .contains("Alice is already searching this case.");
        }
    }

    private InvestigationProgressSessionDto session(Set<UUID> processed) {
        return new InvestigationProgressSessionDto(
                UUID.fromString("5e550000-0000-4000-8000-000000000001"), CASE, Players.ALICE, 3, processed.size(),
                processed, Set.of(), "CANCELLED", 1_700_000_000_000L, 1_700_000_100_000L, OptionalLong.empty());
    }

    private ClueSearchInitMenu menu(Set<UUID> alicesProcessed) {
        ItemClue tooth = Mockito.mock(ItemClue.class);
        Mockito.when(tooth.uniqueIdentifier()).thenReturn(TOOTH);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.doReturn(List.of(tooth)).when(investigation).clues();
        Mockito.when(progress.listSessionsByInvestigation(CASE))
                .thenReturn(CompletableFuture.completedFuture(List.of(session(alicesProcessed))));
        Mockito.when(host.investigationProgressManager()).thenReturn(progress);
        ClueSearchInitMenuSettings settings = Mockito.mock(ClueSearchInitMenuSettings.class);
        Mockito.when(settings.ownSearchRunningStatus()).thenReturn("You are already searching this case.");
        Mockito.when(settings.searchRunningStatus()).thenReturn("%searcher_name% is already searching this case.");
        Mockito.when(host.clueSearchInitMenuConfig()).thenReturn(settings);
        return new ClueSearchInitMenu(host, Mockito.mock(Corpse.class), investigation, alice, Map.of());
    }
}
