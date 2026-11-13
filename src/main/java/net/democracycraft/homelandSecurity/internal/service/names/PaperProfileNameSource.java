package net.democracycraft.homelandSecurity.internal.service.names;

import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Names through Paper's profile API, for a server without Namebook. {@link PlayerProfile#update()}
 * answers from the server's profile cache first and asks Mojang only when that misses, on Paper's
 * own profile thread.
 * <p>
 * A completed profile carries the skin as well as the name, so {@link #profileOf} is public: the
 * profile service reads both off one completion instead of completing the profile twice.
 */
public final class PaperProfileNameSource implements NameSource {

    private final @NotNull Function<UUID, CompletableFuture<PlayerProfile>> completeProfile;

    public PaperProfileNameSource() {
        this(player -> Bukkit.createProfile(player).update());
    }

    /** For tests: completes a profile without a running server. */
    public PaperProfileNameSource(@NotNull Function<UUID, CompletableFuture<PlayerProfile>> completeProfile) {
        this.completeProfile = Objects.requireNonNull(completeProfile, "completeProfile");
    }

    /**
     * The player's completed profile, or empty when Paper completed none. Fails when Paper could not
     * complete it, such as when Mojang cannot be reached.
     */
    public @NotNull CompletableFuture<Optional<PlayerProfile>> profileOf(@NotNull UUID player) {
        return completeProfile.apply(player).thenApply(Optional::ofNullable);
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player) {
        return profileOf(player).thenApply(profile -> profile.map(PlayerProfile::getName));
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name) {
        PlayerProfile profile;
        try {
            profile = Bukkit.createProfile(name);
        } catch (IllegalArgumentException notAName) {
            // Too long, or characters no Java account can have.
            return CompletableFuture.completedFuture(Optional.empty());
        }
        return profile.update().thenApply(completed -> Optional.ofNullable(completed.getId()));
    }
}
