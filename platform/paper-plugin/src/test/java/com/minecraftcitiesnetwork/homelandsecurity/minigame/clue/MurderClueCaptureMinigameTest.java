package com.minecraftcitiesnetwork.homelandsecurity.minigame.clue;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueExtractEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.step.DetectiveStepManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.ClueItems;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Loggers;
import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.MurderClueCaptureMinigameSettings;
import com.minecraftcitiesnetwork.homelandsecurity.settings.PerformanceModeManager;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.entity.Item;
import org.bukkit.World;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.InvestigationLifecycleService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.AfterEach;
import org.mockito.MockedStatic;
import org.assertj.core.api.Assertions;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableManager;
import java.util.UUID;

/**
 * How a search tells the detective what they found, and how it ends.
 * <p>
 * The search used to end before the last clue's line was sent, so "Recovered ..." came after
 * "Every piece of evidence is secured.", and the clue's announcement put the clock back on the
 * action bar of a search that was over. And two detectives on one case could run a search of it
 * each.
 */
class MurderClueCaptureMinigameTest {

    private static final UUID CASE = UUID.fromString("ca5e0000-0000-4000-8000-000000000001");

    private final Player detective = Mockito.mock(Player.class);
    private final MurderInvestigation investigation = Mockito.mock(MurderInvestigation.class);
    private final MinigameManager minigames = Mockito.mock(MinigameManager.class);
    private final DetectiveStepManager steps = Mockito.mock(DetectiveStepManager.class);
    /** Every text a test does not set is blank, as the loader leaves a key switched off. */
    private final MurderClueCaptureMinigameSettings config = Mockito.mock(MurderClueCaptureMinigameSettings.class,
            invocation -> invocation.getMethod().getReturnType() == String.class
                    ? "" : Mockito.RETURNS_DEFAULTS.answer(invocation));
    private final MurderCrimeScene scene = Mockito.mock(MurderCrimeScene.class);
    private final World sceneWorld = Mockito.mock(World.class);
    private final List<Event> published = new ArrayList<>();
    private final Plugin plugin = Mockito.mock(Plugin.class);
    private final InvestigationAccessHelper access = Mockito.mock(InvestigationAccessHelper.class);
    private final InvestigationLifecycleService lifecycle = Mockito.mock(InvestigationLifecycleService.class);
    private MockedStatic<Bukkit> bukkit;
    private final ItemClue tooth = clue("Chipped tooth", "c1000000-0000-4000-8000-000000000001");
    private final ItemClue fur = clue("Tuft of fur", "c1000000-0000-4000-8000-000000000002");

    @BeforeEach
    void setUp() {
        Mockito.when(detective.getUniqueId()).thenReturn(Players.ALICE);
        Mockito.when(detective.isOnline()).thenReturn(true);
        Mockito.when(investigation.uniqueIdentifier()).thenReturn(CASE);
        Mockito.doReturn(Optional.of(scene)).when(investigation).crimeScene();
        Mockito.when(scene.centerLocation()).thenReturn(new Location(sceneWorld, 10, 64, 10));
        Mockito.when(scene.boundingBox()).thenReturn(new BoundingBox(0, 60, 0, 20, 70, 20));
        Mockito.doReturn(List.of(tooth, fur)).when(investigation).clues();

        Mockito.when(config.durationSeconds()).thenReturn(300);
        Mockito.when(config.isShowActionbar()).thenReturn(true);
        Mockito.when(config.clueActionbarFormat()).thenReturn("Time: %time% | Clues: %collected%/%total%");
        Mockito.when(config.messageClueCollected()).thenReturn("Recovered %clue_name%.");
        Mockito.when(config.messageComplete()).thenReturn("Every piece of evidence is secured.");
    }

    @AfterEach
    void tearDown() {
        if (bukkit != null) {
            bukkit.close();
        }
    }

    @Test
    @DisplayName("The last clue's line comes before the line that ends the search")
    void lastClueToldFirst() {
        MurderClueCaptureMinigame search = running();
        published.clear();
        search.collectClue(tooth);
        search.collectClue(fur);

        ArgumentCaptor<Component> lines = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(detective, Mockito.atLeastOnce()).sendMessage(lines.capture());
        Assertions.assertThat(lines.getAllValues()).map(PlainTextComponentSerializer.plainText()::serialize)
                .containsExactly("Recovered Chipped tooth.", "Recovered Tuft of fur.", "Every piece of evidence is secured.");

        // Its extract event goes out while the search is still running, and the case moves on after.
        Assertions.assertThat(published).hasSize(2).allMatch(ClueExtractEvent.class::isInstance);
        InOrder order = Mockito.inOrder(investigation, steps);
        order.verify(investigation).setStatus(InvestigationStatus.SEARCHED);
        order.verify(steps).notifySearchCompleted(detective, CASE);
    }

    @Test
    @DisplayName("Once the search is over, nothing paints its clock on the action bar again")
    void noClockAfterTheEnd() {
        MurderClueCaptureMinigame search = running();
        search.collectClue(tooth);
        search.collectClue(fur);
        Mockito.clearInvocations(detective);

        search.updateDisplay();

        Mockito.verify(detective, Mockito.never()).sendActionBar(ArgumentMatchers.any(Component.class));
    }

    @Test
    @DisplayName("A case's running search is found by the case, whichever copy of it is asked about")
    void runningForTheCase() {
        MurderClueCaptureMinigame running = Mockito.mock(MurderClueCaptureMinigame.class);
        Mockito.when(running.investigation()).thenReturn(investigation);
        MurderClueCaptureMinigame elsewhere = Mockito.mock(MurderClueCaptureMinigame.class);
        MurderInvestigation otherCase = Mockito.mock(MurderInvestigation.class);
        Mockito.when(otherCase.uniqueIdentifier()).thenReturn(UUID.fromString("ca5e0000-0000-4000-8000-000000000002"));
        Mockito.when(elsewhere.investigation()).thenReturn(otherCase);
        Mockito.when(minigames.allMinigames()).thenReturn(List.<Minigame>of(elsewhere, running));

        MurderInvestigation sameCaseAgain = Mockito.mock(MurderInvestigation.class);
        Mockito.when(sameCaseAgain.uniqueIdentifier()).thenReturn(CASE);
        MurderInvestigation quiet = Mockito.mock(MurderInvestigation.class);
        Mockito.when(quiet.uniqueIdentifier()).thenReturn(UUID.fromString("ca5e0000-0000-4000-8000-000000000003"));

        Assertions.assertThat(MurderClueCaptureMinigame.activeFor(minigames, sameCaseAgain)).containsSame(running);
        Assertions.assertThat(MurderClueCaptureMinigame.activeFor(minigames, quiet)).isEmpty();
    }

    @Test
    @DisplayName("A search called off takes its clues off the ground of the scene's world, whichever world the detective is in")
    void aLostSearchTakesItsCluesOffTheGround() {
        PlayerInventory carried = Mockito.mock(PlayerInventory.class);
        Mockito.when(carried.getContents()).thenReturn(new ItemStack[0]);
        Mockito.when(detective.getInventory()).thenReturn(carried);
        Item ours = ClueItems.lying(ClueItems.of(tooth.uniqueIdentifier(), CASE));
        Item anotherCases = ClueItems.lying(ClueItems.of(tooth.uniqueIdentifier(), UUID.fromString("ca5e0000-0000-4000-8000-000000000009")));
        Item noClue = ClueItems.lying(ClueItems.plain());
        Mockito.when(sceneWorld.getNearbyEntities(ArgumentMatchers.any(BoundingBox.class), ArgumentMatchers.any()))
                .thenReturn(List.of(ours, anotherCases, noClue));
        // The detective left by a portal: their world is not the scene's.
        World elsewhere = Mockito.mock(World.class);
        Mockito.when(detective.getWorld()).thenReturn(elsewhere);

        search().onCancel();

        Mockito.verify(ours).remove();
        Mockito.verify(anotherCases, Mockito.never()).remove();
        Mockito.verify(noClue, Mockito.never()).remove();
        Mockito.verifyNoInteractions(elsewhere);
    }

    @Test
    @DisplayName("The inherited completion is the same path as a brushed clue: its line, its event, and the end")
    void inheritedCompletionIsTheSamePath() {
        MurderClueCaptureMinigame search = search();

        search.onEntityComplete(tooth);

        Mockito.verify(detective).sendMessage(ArgumentMatchers.<Component>argThat(line ->
                PlainTextComponentSerializer.plainText().serialize(line).equals("Recovered Chipped tooth.")));
        Assertions.assertThat(published).singleElement().isInstanceOf(ClueExtractEvent.class);
    }

    @Test
    @DisplayName("The count is announced for a clue that is not the last, and not for the last")
    void lastClueIsNotAnnounced() {
        Mockito.when(config.announcementClueCollected()).thenReturn("Found %collected%/%total%");
        MurderClueCaptureMinigame search = Mockito.spy(search());
        Mockito.doNothing().when(search).showAnnouncement(ArgumentMatchers.anyString(), ArgumentMatchers.anyInt());

        search.collectClue(tooth);
        Mockito.verify(search).showAnnouncement("Found 1/2", 40);

        search.collectClue(fur);
        Mockito.verify(search, Mockito.times(1)).showAnnouncement(ArgumentMatchers.anyString(), ArgumentMatchers.anyInt());
    }

    @Test
    @DisplayName("Pausing and resuming tell the detective, with the two configured lines")
    void pauseAndResumeAreToldToTheDetective() {
        Mockito.when(config.messagePausedByStaff()).thenReturn("Search suspended.");
        Mockito.when(config.messageResumed()).thenReturn("Search resumed.");
        MurderClueCaptureMinigame search = running();
        Mockito.clearInvocations(detective);

        search.pause();
        search.resume();

        ArgumentCaptor<Component> lines = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(detective, Mockito.times(2)).sendMessage(lines.capture());
        Assertions.assertThat(lines.getAllValues()).map(PlainTextComponentSerializer.plainText()::serialize)
                .containsExactly("Search suspended.", "Search resumed.");
    }

    @Test
    @DisplayName("A restart counts the clue already brushed out as found, places only the rest, and hands no item")
    void aRestartPlacesOnlyTheRest() {
        PacketBrushableAdapter toothAdapter = Mockito.mock(PacketBrushableAdapter.class);
        Mockito.doReturn(Optional.of(tooth)).when(toothAdapter).clue();
        PacketBrushableAdapter furAdapter = Mockito.mock(PacketBrushableAdapter.class);
        Mockito.doReturn(Optional.of(fur)).when(furAdapter).clue();
        Mockito.doReturn(List.of(toothAdapter, furAdapter)).when(scene).brushableAdapters();
        PacketBrushableManager brushables = Mockito.mock(PacketBrushableManager.class);
        Corpse<?> corpse = Mockito.mock(Corpse.class);
        Mockito.doReturn(corpse).when(investigation).corpse();

        MurderClueCaptureMinigame search = running(Set.of(tooth.uniqueIdentifier()), brushables);

        Assertions.assertThat(search.completedEntityCount()).isEqualTo(1);
        Assertions.assertThat(search.remainingEntityCount()).isEqualTo(1);
        Mockito.verify(brushables).removeAdapter(toothAdapter);
        Mockito.verify(brushables, Mockito.never()).removeAdapter(furAdapter);
        Mockito.verify(detective, Mockito.never()).getInventory();
        // Paid to this claim's session, which pays each clue once: carried over from an earlier
        // claim it is paid now, and the clues still add up to the configured total.
        // The corpse and the tooth are counted together, in one write.
        Mockito.verify(access).awardBrushClues(ArgumentMatchers.eq(detective), ArgumentMatchers.eq(investigation),
                ArgumentMatchers.argThat(clues -> clues.contains(corpse) && clues.contains(tooth) && !clues.contains(fur)));
    }

    @Test
    @DisplayName("A search that runs out after its detective left the case takes its clues back and un-brushes them")
    void aTimeoutUnbrushesWhatItTakesBack() {
        carrying(ClueItems.brushedBy(tooth.uniqueIdentifier(), CASE, Players.ALICE));
        Mockito.when(investigation.isDetective(Players.ALICE)).thenReturn(false);

        search().onTimeout();

        Mockito.verify(access).revokeBrushClues(Players.ALICE, investigation, Set.of(tooth.uniqueIdentifier()));
        Mockito.verifyNoInteractions(lifecycle);
    }

    @Test
    @DisplayName("Staff ending the search as lost un-brush what it takes back, as a timeout does")
    void aForcedLossUnbrushesWhatItTakesBack() {
        carrying(ClueItems.brushedBy(tooth.uniqueIdentifier(), CASE, Players.ALICE));
        Mockito.when(investigation.isDetective(Players.ALICE)).thenReturn(false);
        MurderClueCaptureMinigame search = running();

        search.forceLoss();

        Mockito.verify(access).revokeBrushClues(Players.ALICE, investigation, Set.of(tooth.uniqueIdentifier()));
    }

    @Test
    @DisplayName("A search that runs out on its detective's open case takes its clues back, then sends the case cold")
    void aTimeoutOnTheOpenCaseGoesCold() {
        carrying(ClueItems.brushedBy(tooth.uniqueIdentifier(), CASE, Players.ALICE));
        Mockito.when(investigation.isDetective(Players.ALICE)).thenReturn(true);
        Mockito.when(investigation.status()).thenReturn(InvestigationStatus.OPEN);

        search().onTimeout();

        InOrder order = Mockito.inOrder(access, lifecycle);
        order.verify(access).revokeBrushClues(Players.ALICE, investigation, Set.of(tooth.uniqueIdentifier()));
        order.verify(lifecycle).failSearch(investigation, "clue search timed out");
    }

    @Test
    @DisplayName("The last clue landing while staff have the search paused does not win it; resuming does")
    void aPausedSearchIsWonOnlyOnResume() {
        MurderClueCaptureMinigame search = running();
        search.collectClue(tooth);
        search.pause();

        search.collectClue(fur);
        Mockito.verify(investigation, Mockito.never()).setStatus(InvestigationStatus.SEARCHED);

        search.resume();
        Mockito.verify(investigation).setStatus(InvestigationStatus.SEARCHED);
    }

    @Test
    @DisplayName("Called off after one clue, the search takes its item back and un-brushes it, and a clue put elsewhere stays brushed")
    void aCalledOffSearchUnbrushesWhatItTakesBack() {
        ItemStack toothItem = ClueItems.brushedBy(tooth.uniqueIdentifier(), CASE, Players.ALICE);
        PlayerInventory carried = Mockito.mock(PlayerInventory.class);
        Mockito.when(carried.getContents()).thenReturn(new ItemStack[] {toothItem});
        Mockito.when(detective.getInventory()).thenReturn(carried);
        Mockito.when(sceneWorld.getNearbyEntities(ArgumentMatchers.any(BoundingBox.class), ArgumentMatchers.any()))
                .thenReturn(List.of());

        search().onCancel();

        Mockito.verify(carried).remove(toothItem);
        // The fur was brushed and put in a chest: the cancel never had it, so it stays found.
        Mockito.verify(access).revokeBrushClues(Players.ALICE, investigation, Set.of(tooth.uniqueIdentifier()));
    }

    @Test
    @DisplayName("Called off, each clue item is taken back from the detective it came out for, and one naming nobody is only taken out of the inventory")
    void aCalledOffSearchTakesEachClueFromItsDetective() {
        // Bob brushed the tooth out and handed it to Alice; the fur names nobody.
        carrying(ClueItems.brushedBy(tooth.uniqueIdentifier(), CASE, Players.BOB), ClueItems.of(fur.uniqueIdentifier(), CASE));

        search().onCancel();

        Mockito.verify(access).revokeBrushClues(Players.BOB, investigation, Set.of(tooth.uniqueIdentifier()));
        // The fur is taken out of the inventory, and no clue is un-brushed for it.
        Mockito.verifyNoMoreInteractions(access);
    }

    @Test
    @DisplayName("A clue item that burns while the search runs is taken back when the search is called off")
    void aClueLostWhileRunningIsTakenBackByTheCancel() {
        carrying();
        MurderClueCaptureMinigame search = running();
        search.collectClue(tooth);

        search.clueItemLost(Players.ALICE, tooth.uniqueIdentifier());
        Mockito.verify(access, Mockito.never()).revokeBrushClues(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
        search.cancel();

        Mockito.verify(access).revokeBrushClues(Players.ALICE, investigation, Set.of(tooth.uniqueIdentifier()));
    }

    @Test
    @DisplayName("A clue item that burns while the search runs is kept when the search is won: the case keeps its share")
    void aClueLostWhileRunningIsKeptWhenTheSearchIsWon() {
        MurderClueCaptureMinigame search = running();
        search.collectClue(tooth);
        search.clueItemLost(Players.ALICE, tooth.uniqueIdentifier());

        search.collectClue(fur);

        Mockito.verify(investigation).setStatus(InvestigationStatus.SEARCHED);
        Mockito.verify(access, Mockito.never()).revokeBrushClues(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    @DisplayName("Begun again after that, the clue taken back is buried again and can be brushed out again; the one kept is not")
    void aRestartBuriesWhatTheCancelTookBack() {
        PacketBrushableAdapter toothAdapter = Mockito.mock(PacketBrushableAdapter.class);
        Mockito.doReturn(Optional.of(tooth)).when(toothAdapter).clue();
        PacketBrushableAdapter furAdapter = Mockito.mock(PacketBrushableAdapter.class);
        Mockito.doReturn(Optional.of(fur)).when(furAdapter).clue();
        Mockito.doReturn(List.of(toothAdapter, furAdapter)).when(scene).brushableAdapters();
        PacketBrushableManager brushables = Mockito.mock(PacketBrushableManager.class);

        MurderClueCaptureMinigame search = running(Set.of(fur.uniqueIdentifier()), brushables);

        Mockito.verify(brushables, Mockito.never()).removeAdapter(toothAdapter);
        Mockito.verify(brushables).removeAdapter(furAdapter);
        search.collectClue(tooth);
        Mockito.verify(detective).sendMessage(ArgumentMatchers.<Component>argThat(line ->
                PlainTextComponentSerializer.plainText().serialize(line).equals("Recovered Chipped tooth.")));
        Mockito.verify(investigation).setStatus(InvestigationStatus.SEARCHED);
    }

    @Test
    @DisplayName("Begun again with every clue brushed out and still held, the search says so and ends won on the next tick")
    void aRestartWithEverythingFoundEndsWon() {
        Mockito.when(config.allFoundLine()).thenReturn("You already have every clue from this scene.");
        Mockito.when(plugin.isEnabled()).thenReturn(true);
        Server server = Mockito.mock(Server.class);
        BukkitScheduler nextTick = Mockito.mock(BukkitScheduler.class);
        Mockito.when(plugin.getServer()).thenReturn(server);
        Mockito.when(server.getScheduler()).thenReturn(nextTick);
        Mockito.doReturn(List.of()).when(scene).brushableAdapters();

        running(Set.of(tooth.uniqueIdentifier(), fur.uniqueIdentifier()), Mockito.mock(PacketBrushableManager.class));
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        Mockito.verify(nextTick).runTask(ArgumentMatchers.eq(plugin), task.capture());
        Mockito.verify(investigation, Mockito.never()).setStatus(InvestigationStatus.SEARCHED);
        Mockito.clearInvocations(detective);
        task.getValue().run();

        ArgumentCaptor<Component> lines = ArgumentCaptor.forClass(Component.class);
        Mockito.verify(detective, Mockito.atLeastOnce()).sendMessage(lines.capture());
        Assertions.assertThat(lines.getAllValues()).map(PlainTextComponentSerializer.plainText()::serialize)
                .containsExactly("You already have every clue from this scene.", "Every piece of evidence is secured.");
        Mockito.verify(investigation).setStatus(InvestigationStatus.SEARCHED);
        Mockito.verify(detective, Mockito.never()).getInventory();
    }

    /** A search that has started, with the scheduler stubbed so its timer can be made and cancelled. */
    private MurderClueCaptureMinigame running() {
        return running(Set.of(), Mockito.mock(PacketBrushableManager.class));
    }

    private MurderClueCaptureMinigame running(Set<UUID> brushedOut, PacketBrushableManager brushables) {
        BukkitScheduler scheduler = Mockito.mock(BukkitScheduler.class);
        Mockito.when(scheduler.runTaskTimer(ArgumentMatchers.any(Plugin.class), ArgumentMatchers.any(Runnable.class),
                ArgumentMatchers.anyLong(), ArgumentMatchers.anyLong())).thenReturn(Mockito.mock(BukkitTask.class));
        bukkit = Mockito.mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        MurderClueCaptureMinigame search = search(brushedOut, brushables);
        search.start();
        return search;
    }

    /** The detective carries these, and nothing lies on the ground near the scene. */
    private void carrying(ItemStack... items) {
        PlayerInventory carried = Mockito.mock(PlayerInventory.class);
        Mockito.when(carried.getContents()).thenReturn(items);
        Mockito.when(detective.getInventory()).thenReturn(carried);
        Mockito.when(sceneWorld.getNearbyEntities(ArgumentMatchers.any(BoundingBox.class), ArgumentMatchers.any()))
                .thenReturn(List.of());
    }



    private MurderClueCaptureMinigame search() {
        return search(Set.of(), Mockito.mock(PacketBrushableManager.class));
    }

    private MurderClueCaptureMinigame search(Set<UUID> brushedOut, PacketBrushableManager brushables) {
        PerformanceModeManager focus = Mockito.mock(PerformanceModeManager.class);
        return new MurderClueCaptureMinigame(plugin, Loggers.quiet("MurderClueCaptureMinigameTest"), () -> access, () -> focus, () -> null,
                () -> null, () -> null, () -> brushables, () -> steps, () -> lifecycle, () -> minigames, () -> null,
                detective, investigation, config, published::add, brushedOut);
    }

    private static ItemClue clue(String name, String id) {
        KeyedDescribable describable = Mockito.mock(KeyedDescribable.class);
        Mockito.when(describable.name()).thenReturn(Component.text(name));
        ItemClue clue = Mockito.mock(ItemClue.class);
        Mockito.when(clue.uniqueIdentifier()).thenReturn(UUID.fromString(id));
        Mockito.when(clue.keyedDescribable()).thenReturn(describable);
        return clue;
    }
}
