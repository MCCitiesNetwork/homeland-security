package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.fixtures.Players;
import org.assertj.core.api.Assertions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionsSettings;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The wanted permission groups move only at the zero boundary.
 * <p>
 * Getting this wrong is quiet and expensive in both directions: adding on every rise re-adds a group
 * the player already has on each point of a spree, and removing on any drop strips a wanted player's
 * groups the moment their level goes 3 to 2.
 * <p>
 * The listener takes a Supplier for each collaborator and reads them inside the handler, so a lambda
 * is enough - no server, no plugin, and no need to boot anything.
 */
class WantedGroupListenerTest {

    private static final List<String> WANTED_GROUPS = List.of("wanted", "no-fly");

    private RecordingPermissionService permissions;
    private Supplier<PermissionsSettings> config;
    private WantedGroupListener listener;

    @BeforeEach
    void setUp() {
        permissions = new RecordingPermissionService();
        config = () -> new PermissionsSettings(List.of(), List.of(), WANTED_GROUPS);
        listener = new WantedGroupListener(() -> config.get(), () -> permissions);
    }

    private void change(int previous, int current) {
        WantedLevelHistoryEntryDto entry = WantedLevelHistoryEntryDto.builder(
                Players.ALICE, previous, current).actor("system:test").reason("reason").build();
        listener.onWantedLevelChanged(new WantedLevelChangedEvent(entry, Players.ALICE));
    }

    @Test
    @DisplayName("becoming wanted adds the groups")
    void becomingWantedAddsTheGroups() {
        change(0, 1);

        Assertions.assertThat(permissions.added).containsExactly(WANTED_GROUPS);
        Assertions.assertThat(permissions.removed).isEmpty();
    }

    @Test
    @DisplayName("reaching zero removes them")
    void reachingZeroRemovesThem() {
        change(3, 0);

        Assertions.assertThat(permissions.removed).containsExactly(WANTED_GROUPS);
        Assertions.assertThat(permissions.added).isEmpty();
    }

    @Test
    @DisplayName("a rise within wanted changes nothing")
    void aRiseWithinWantedChangesNothing() {
        // Re-adding a group the player already has, once per point of a spree, for no benefit.
        change(2, 3);

        Assertions.assertThat(permissions.added).isEmpty();
        Assertions.assertThat(permissions.removed).isEmpty();
    }

    @Test
    @DisplayName("a drop that stays above zero changes nothing")
    void aDropThatStaysAboveZeroChangesNothing() {
        // The expensive direction: stripping a wanted player's groups the moment they go 3 to 2.
        change(3, 2);

        Assertions.assertThat(permissions.added).isEmpty();
        Assertions.assertThat(permissions.removed).isEmpty();
    }

    @Test
    void noGroupsConfiguredMeansNothingHappens() {
        config = () -> new PermissionsSettings(List.of(), List.of(), List.of());

        change(0, 1);

        Assertions.assertThat(permissions.added).isEmpty();
        Assertions.assertThat(permissions.removed).isEmpty();
    }

    @Test
    @DisplayName("an event arriving before the config is loaded is ignored, not fatal")
    void anEventBeforeTheConfigIsLoadedIsIgnored() {
        // Config loading happens asynchronously during lateInit, and a wanted level can change
        // before it finishes. Throwing here would abort whatever fired the event.
        config = () -> {
            throw new IllegalStateException("not initialized yet");
        };

        Assertions.assertThatCode(() -> change(0, 1)).doesNotThrowAnyException();
        Assertions.assertThat(permissions.added).isEmpty();
    }

    /** Records what it was asked to do, so the test can assert on the decision rather than a mock. */
    private static final class RecordingPermissionService implements PermissionService {

        private final List<Collection<String>> added = new ArrayList<>();
        private final List<Collection<String>> removed = new ArrayList<>();

        @Override
        public @NotNull CompletableFuture<Void> addToGroups(@NotNull UUID player, @NotNull Collection<String> groups) {
            added.add(List.copyOf(groups));
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public @NotNull CompletableFuture<Void> removeFromGroups(@NotNull UUID player, @NotNull Collection<String> groups) {
            removed.add(List.copyOf(groups));
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public boolean isAvailable() {
            return true;
        }

        // Groups are what this listener moves. Anything reaching the permission methods would be a
        // change in what it does, so fail loudly rather than record a call nobody asserts on.

        @Override
        public @NotNull CompletableFuture<Void> addPermissions(@NotNull UUID player, @NotNull Collection<String> permissions) {
            throw new UnsupportedOperationException("WantedGroupListener moves groups, not permissions");
        }

        @Override
        public @NotNull CompletableFuture<Void> removePermissions(@NotNull UUID player, @NotNull Collection<String> permissions) {
            throw new UnsupportedOperationException("WantedGroupListener moves groups, not permissions");
        }
    }
}
