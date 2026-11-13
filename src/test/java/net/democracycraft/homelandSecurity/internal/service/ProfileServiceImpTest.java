package net.democracycraft.homelandSecurity.internal.service;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import net.democracycraft.homelandSecurity.internal.service.names.NameSource;
import net.democracycraft.homelandSecurity.internal.service.names.PaperProfileNameSource;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProfileServiceImpTest {

    private static final UUID PLAYER = UUID.fromString("6f1c2a3b-4d5e-4f60-8172-93a4b5c6d7e8");
    private static final ProfileProperty SKIN = new ProfileProperty("textures", "skin-value", "skin-signature");

    private final MutableClock clock = new MutableClock(Instant.parse("2031-04-17T09:21:43Z"));

    @Test
    void callersAskingTogetherShareOneNameLookup() {
        CountingNames names = new CountingNames();
        ProfileServiceImp service = service(names, new CountingProfiles());

        CompletableFuture<String> first = service.getName(PLAYER);
        CompletableFuture<String> second = service.getName(PLAYER);
        names.pending.getFirst().complete(Optional.of("Alice"));

        assertThat(names.pending).hasSize(1);
        assertThat(first).isCompletedWithValue("Alice");
        assertThat(second).isCompletedWithValue("Alice");
        assertThat(service.getName(PLAYER)).isCompletedWithValue("Alice");
        assertThat(names.pending).hasSize(1);
    }

    @Test
    void aMissIsNotAskedAgainUntilTheWindowHasPassed() {
        CountingNames names = new CountingNames();
        ProfileServiceImp service = service(names, new CountingProfiles());

        CompletableFuture<String> missed = service.getName(PLAYER);
        names.pending.getFirst().complete(Optional.empty());
        assertThat(missed).isCompletedWithValue(null);

        clock.advance(ProfileServiceImp.MISS_RETRY_AFTER.minusSeconds(1));
        assertThat(service.getName(PLAYER)).isCompletedWithValue(null);
        assertThat(names.pending).hasSize(1);

        clock.advance(Duration.ofSeconds(1));
        CompletableFuture<String> retried = service.getName(PLAYER);
        assertThat(names.pending).hasSize(2);
        names.pending.get(1).complete(Optional.of("Alice"));
        assertThat(retried).isCompletedWithValue("Alice");
    }

    @Test
    void aSkinMissIsNotAskedAgainUntilTheWindowHasPassed() {
        CountingProfiles profiles = new CountingProfiles();
        ProfileServiceImp service = service(new CountingNames(), profiles);

        CompletableFuture<ProfileProperty> missed = service.getSkin(PLAYER);
        profiles.pending.getFirst().complete(profile("Alice", Set.of()));
        assertThat(missed).isCompletedWithValue(null);

        clock.advance(ProfileServiceImp.MISS_RETRY_AFTER.minusSeconds(1));
        assertThat(service.getSkin(PLAYER)).isCompletedWithValue(null);
        assertThat(profiles.pending).hasSize(1);

        clock.advance(Duration.ofSeconds(1));
        service.getSkin(PLAYER);
        assertThat(profiles.pending).hasSize(2);
    }

    @Test
    void oneCompletedProfileAnswersBothTheNameAndTheSkin() {
        CountingProfiles profiles = new CountingProfiles();
        PaperProfileNameSource paper = new PaperProfileNameSource(profiles::complete);
        ProfileServiceImp service = new ProfileServiceImp(paper, paper, _ -> null, clock, false);

        CompletableFuture<ProfileProperty> skin = service.getSkin(PLAYER);
        CompletableFuture<String> name = service.getName(PLAYER);
        profiles.pending.getFirst().complete(profile("Alice", Set.of(SKIN)));

        assertThat(profiles.pending).hasSize(1);
        assertThat(skin).isCompletedWithValue(SKIN);
        assertThat(name).isCompletedWithValue("Alice");
    }

    @Test
    void aSkinLookupAnswersALaterNameFromMemory() {
        CountingProfiles profiles = new CountingProfiles();
        PaperProfileNameSource paper = new PaperProfileNameSource(profiles::complete);
        ProfileServiceImp service = new ProfileServiceImp(paper, paper, _ -> null, clock, false);

        service.getSkin(PLAYER);
        profiles.pending.getFirst().complete(profile("Alice", Set.of(SKIN)));

        assertThat(service.getName(PLAYER)).isCompletedWithValue("Alice");
        assertThat(profiles.pending).hasSize(1);
    }

    @Test
    void aNameFromAnotherSourceIsNotTakenFromTheProfile() {
        CountingNames names = new CountingNames();
        CountingProfiles profiles = new CountingProfiles();
        ProfileServiceImp service = service(names, profiles);

        service.getSkin(PLAYER);
        profiles.pending.getFirst().complete(profile("PaperName", Set.of(SKIN)));
        CompletableFuture<String> name = service.getName(PLAYER);
        names.pending.getFirst().complete(Optional.of("NamebookName"));

        assertThat(name).isCompletedWithValue("NamebookName");
    }

    @Test
    void aLookupThatCouldNotBeMadeFailsInternallyReadsAsNullOutsideAndIsAskedAgain() {
        CountingNames names = new CountingNames();
        ProfileServiceImp service = service(names, new CountingProfiles());

        CompletableFuture<String> internal = service.nameOrFailure(PLAYER);
        CompletableFuture<String> published = service.getName(PLAYER);
        names.pending.getFirst().completeExceptionally(new IllegalStateException("name service unreachable"));

        assertThat(internal).isCompletedExceptionally();
        assertThat(published).isCompletedWithValue(null);

        CompletableFuture<String> retried = service.nameOrFailure(PLAYER);
        assertThat(names.pending).hasSize(2);
        names.pending.get(1).complete(Optional.of("Alice"));
        assertThat(retried).isCompletedWithValue("Alice");
    }

    @Test
    void aSkinLookupThatCouldNotBeMadeIsAskedAgain() {
        CountingProfiles profiles = new CountingProfiles();
        ProfileServiceImp service = service(new CountingNames(), profiles);

        CompletableFuture<ProfileProperty> failed = service.getSkin(PLAYER);
        profiles.pending.getFirst().completeExceptionally(new IllegalStateException("Mojang unreachable"));
        assertThat(failed).isCompletedWithValue(null);

        service.getSkin(PLAYER);
        assertThat(profiles.pending).hasSize(2);
    }

    private ProfileServiceImp service(NameSource names, CountingProfiles profiles) {
        return new ProfileServiceImp(names, new PaperProfileNameSource(profiles::complete), _ -> null, clock, false);
    }

    private static PlayerProfile profile(String name, Set<ProfileProperty> properties) {
        PlayerProfile profile = mock(PlayerProfile.class);
        when(profile.getName()).thenReturn(name);
        when(profile.getProperties()).thenReturn(properties);
        return profile;
    }

    /** A name source whose lookups stay open until the test completes them. */
    private static final class CountingNames implements NameSource {
        final List<CompletableFuture<Optional<String>>> pending = new ArrayList<>();

        @Override
        public CompletableFuture<Optional<String>> nameOf(UUID player) {
            CompletableFuture<Optional<String>> lookup = new CompletableFuture<>();
            pending.add(lookup);
            return lookup;
        }

        @Override
        public CompletableFuture<Optional<UUID>> uuidOf(String name) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
    }

    /** Profile completions that stay open until the test completes them. */
    private static final class CountingProfiles {
        final List<CompletableFuture<PlayerProfile>> pending = new ArrayList<>();

        CompletableFuture<PlayerProfile> complete(UUID player) {
            CompletableFuture<PlayerProfile> completion = new CompletableFuture<>();
            pending.add(completion);
            return completion;
        }
    }

    private static final class MutableClock implements InstantSource {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
