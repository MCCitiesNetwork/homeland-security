package net.democracycraft.homelandSecurity.internal.util;

import net.democracycraft.homelandSecurity.internal.service.AccountLookups;
import org.bukkit.Bukkit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Nobody by that name and a lookup that could not be made are two answers: the first is null, the
 * second a failed future, so a command or screen can say which one it was.
 */
class PlayerTargetResolverTest {

    private static final UUID STEVE = UUID.fromString("5e7e0000-0000-4000-8000-00000000c0de");
    private static final Duration SHORT = Duration.ofMillis(50);

    // Nobody online and nobody in the offline cache, so every name goes to the profile service.
    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final AccountLookups profiles = mock(AccountLookups.class);

    @AfterEach
    void closeBukkit() {
        bukkit.close();
    }

    @Test
    void aNameNoAccountOwnsResolvesToNull() {
        when(profiles.uuidOrFailure("Nobody")).thenReturn(CompletableFuture.completedFuture(null));

        assertThat(PlayerTargetResolver.resolve(profiles, "Nobody", SHORT, NameLookupsTest.DELAYS).join()).isNull();
    }

    @Test
    void aNameAnAccountOwnsResolvesToThatAccount() {
        when(profiles.uuidOrFailure("Steve")).thenReturn(CompletableFuture.completedFuture(STEVE));

        assertThat(PlayerTargetResolver.resolve(profiles, "Steve", SHORT, NameLookupsTest.DELAYS).join())
                .isEqualTo(new PlayerTargetResolver.ResolvedTarget(STEVE, "Steve", false));
    }

    @Test
    void aLookupThatFailsFailsTheResolution() {
        when(profiles.uuidOrFailure("Steve"))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("profile service down")));

        assertThatThrownBy(() -> PlayerTargetResolver.resolve(profiles, "Steve", SHORT, NameLookupsTest.DELAYS).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void aLookupThatNeverAnswersFailsAtTheTimeLimit() {
        when(profiles.uuidOrFailure("Steve")).thenReturn(new CompletableFuture<>());

        assertThatThrownBy(() -> PlayerTargetResolver.resolve(profiles, "Steve", SHORT, NameLookupsTest.DELAYS).join())
                .isInstanceOf(CompletionException.class)
                .hasCauseInstanceOf(TimeoutException.class);
    }

    @Test
    void aUuidWhoseNameCannotBeLookedUpStillResolvesUnderTheTypedText() {
        when(profiles.nameOrFailure(STEVE)).thenReturn(new CompletableFuture<>());

        assertThat(PlayerTargetResolver.resolve(profiles, STEVE.toString(), SHORT, NameLookupsTest.DELAYS).join())
                .isEqualTo(new PlayerTargetResolver.ResolvedTarget(STEVE, STEVE.toString(), false));
    }
}
