package com.minecraftcitiesnetwork.homelandsecurity.profile;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.assertj.core.api.Assertions;
import org.mockito.Mockito;


class ProfileServiceImpTest {

    private static final UUID PLAYER = UUID.fromString("6f1c2a3b-4d5e-4f60-8172-93a4b5c6d7e8");
    private static final ProfileProperty SKIN = new ProfileProperty("textures", "skin-value", "skin-signature");

    private final MutableClock clock = new MutableClock(Instant.parse("2031-04-17T09:21:43Z"));

    @Test
    void callersAskingTogetherShareOneNameLookup() {
        CountingNames names = new CountingNames();
        ProfileServiceImp service = service(names, new CountingProfiles());

        CompletableFuture<Optional<String>> first = service.getName(PLAYER);
        CompletableFuture<Optional<String>> second = service.getName(PLAYER);
        names.pending.getFirst().complete(Optional.of("Alice"));

        Assertions.assertThat(names.pending).hasSize(1);
        Assertions.assertThat(first).isCompletedWithValue(Optional.of("Alice"));
        Assertions.assertThat(second).isCompletedWithValue(Optional.of("Alice"));
        Assertions.assertThat(service.getName(PLAYER)).isCompletedWithValue(Optional.of("Alice"));
        Assertions.assertThat(names.pending).hasSize(1);
    }

    @Test
    void aMissIsNotAskedAgainUntilTheWindowHasPassed() {
        CountingNames names = new CountingNames();
        ProfileServiceImp service = service(names, new CountingProfiles());

        CompletableFuture<Optional<String>> missed = service.getName(PLAYER);
        names.pending.getFirst().complete(Optional.empty());
        Assertions.assertThat(missed).isCompletedWithValue(Optional.empty());

        clock.advance(ProfileServiceImp.MISS_RETRY_AFTER.minusSeconds(1));
        Assertions.assertThat(service.getName(PLAYER)).isCompletedWithValue(Optional.empty());
        Assertions.assertThat(names.pending).hasSize(1);

        clock.advance(Duration.ofSeconds(1));
        CompletableFuture<Optional<String>> retried = service.getName(PLAYER);
        Assertions.assertThat(names.pending).hasSize(2);
        names.pending.get(1).complete(Optional.of("Alice"));
        Assertions.assertThat(retried).isCompletedWithValue(Optional.of("Alice"));
    }

    @Test
    void aSkinMissIsNotAskedAgainUntilTheWindowHasPassed() {
        CountingProfiles profiles = new CountingProfiles();
        ProfileServiceImp service = service(new CountingNames(), profiles);

        CompletableFuture<Optional<ProfileProperty>> missed = service.getSkin(PLAYER);
        profiles.pending.getFirst().complete(profile("Alice", Set.of()));
        Assertions.assertThat(missed).isCompletedWithValue(Optional.empty());

        clock.advance(ProfileServiceImp.MISS_RETRY_AFTER.minusSeconds(1));
        Assertions.assertThat(service.getSkin(PLAYER)).isCompletedWithValue(Optional.empty());
        Assertions.assertThat(profiles.pending).hasSize(1);

        clock.advance(Duration.ofSeconds(1));
        service.getSkin(PLAYER);
        Assertions.assertThat(profiles.pending).hasSize(2);
    }

    @Test
    void oneCompletedProfileAnswersBothTheNameAndTheSkin() {
        CountingProfiles profiles = new CountingProfiles();
        PaperProfileNameSource paper = new PaperProfileNameSource(profiles::complete);
        ProfileServiceImp service = new ProfileServiceImp(paper, paper, _ -> Optional.empty(), clock, false);

        CompletableFuture<Optional<ProfileProperty>> skin = service.getSkin(PLAYER);
        CompletableFuture<Optional<String>> name = service.getName(PLAYER);
        profiles.pending.getFirst().complete(profile("Alice", Set.of(SKIN)));

        Assertions.assertThat(profiles.pending).hasSize(1);
        Assertions.assertThat(skin).isCompletedWithValue(Optional.of(SKIN));
        Assertions.assertThat(name).isCompletedWithValue(Optional.of("Alice"));
    }

    @Test
    void aSkinLookupAnswersALaterNameFromMemory() {
        CountingProfiles profiles = new CountingProfiles();
        PaperProfileNameSource paper = new PaperProfileNameSource(profiles::complete);
        ProfileServiceImp service = new ProfileServiceImp(paper, paper, _ -> Optional.empty(), clock, false);

        service.getSkin(PLAYER);
        profiles.pending.getFirst().complete(profile("Alice", Set.of(SKIN)));

        Assertions.assertThat(service.getName(PLAYER)).isCompletedWithValue(Optional.of("Alice"));
        Assertions.assertThat(profiles.pending).hasSize(1);
    }

    @Test
    void aNameFromAnotherSourceIsNotTakenFromTheProfile() {
        CountingNames names = new CountingNames();
        CountingProfiles profiles = new CountingProfiles();
        ProfileServiceImp service = service(names, profiles);

        service.getSkin(PLAYER);
        profiles.pending.getFirst().complete(profile("PaperName", Set.of(SKIN)));
        CompletableFuture<Optional<String>> name = service.getName(PLAYER);
        names.pending.getFirst().complete(Optional.of("NamebookName"));

        Assertions.assertThat(name).isCompletedWithValue(Optional.of("NamebookName"));
    }

    @Test
    void aLookupThatCouldNotBeMadeFailsInternallyReadsAsNullOutsideAndIsAskedAgain() {
        CountingNames names = new CountingNames();
        ProfileServiceImp service = service(names, new CountingProfiles());

        CompletableFuture<Optional<String>> internal = service.nameOrFailure(PLAYER);
        CompletableFuture<Optional<String>> published = service.getName(PLAYER);
        names.pending.getFirst().completeExceptionally(new IllegalStateException("name service unreachable"));

        Assertions.assertThat(internal).isCompletedExceptionally();
        Assertions.assertThat(published).isCompletedWithValue(Optional.empty());

        CompletableFuture<Optional<String>> retried = service.nameOrFailure(PLAYER);
        Assertions.assertThat(names.pending).hasSize(2);
        names.pending.get(1).complete(Optional.of("Alice"));
        Assertions.assertThat(retried).isCompletedWithValue(Optional.of("Alice"));
    }

    @Test
    void aSkinLookupThatCouldNotBeMadeIsAskedAgain() {
        CountingProfiles profiles = new CountingProfiles();
        ProfileServiceImp service = service(new CountingNames(), profiles);

        CompletableFuture<Optional<ProfileProperty>> failed = service.getSkin(PLAYER);
        profiles.pending.getFirst().completeExceptionally(new IllegalStateException("Mojang unreachable"));
        Assertions.assertThat(failed).isCompletedWithValue(Optional.empty());

        service.getSkin(PLAYER);
        Assertions.assertThat(profiles.pending).hasSize(2);
    }

    @Test
    void aTypedGamertagIsOneSegmentOfTheRequestPath() {
        // A space is a legal gamertag character that URI.create refuses; a slash or a query must not leave the segment.
        Assertions.assertThat(ProfileServiceImp.pathSegment("two words")).contains("two%20words");
        // As Floodgate shows it: the space written as an underscore.
        Assertions.assertThat(ProfileServiceImp.pathSegment("two_words")).contains("two%20words");
        Assertions.assertThat(URI.create("https://api.geysermc.org/v2/xbox/xuid/" + ProfileServiceImp.pathSegment("two words").orElseThrow()).getPath())
                .isEqualTo("/v2/xbox/xuid/two words");
        Assertions.assertThat(ProfileServiceImp.pathSegment("Modern Tag#1234")).contains("Modern%20Tag%231234");
        // Nothing is sent for what cannot be a gamertag, "." and ".." included, which a server may resolve to another path.
        for (String refused : List.of(".", "..", "a/../b?c#d", "a/b", "a?b", "", " ", "a.b", "sixteen chars abc")) {
            Assertions.assertThat(ProfileServiceImp.pathSegment(refused)).as(refused).isEmpty();
        }
    }

    private ProfileServiceImp service(NameSource names, CountingProfiles profiles) {
        return new ProfileServiceImp(names, new PaperProfileNameSource(profiles::complete), _ -> Optional.empty(), clock, false);
    }

    private static PlayerProfile profile(String name, Set<ProfileProperty> properties) {
        PlayerProfile profile = Mockito.mock(PlayerProfile.class);
        Mockito.when(profile.getName()).thenReturn(name);
        Mockito.when(profile.getProperties()).thenReturn(properties);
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
