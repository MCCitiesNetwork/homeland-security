package net.democracycraft.homelandSecurity.internal.service.integration.names;

import com.minecraftcitiesnetwork.namebook.api.Namebook;
import com.minecraftcitiesnetwork.namebook.api.NamebookFinder;
import net.democracycraft.homelandSecurity.internal.service.names.NameSource;
import org.bukkit.plugin.ServicesManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Names through Namebook, which answers from its own cache and database before it tries the
 * server or the network.
 * <p>
 * Namebook is a soft dependency whose API is {@code compileOnly}. This is the only class that names
 * its types, and the plugin loads it only after checking that Namebook's API is present. Namebook's
 * futures complete on its own threads and never exceptionally, which {@link NameSource} allows.
 */
public final class NamebookNameSource implements NameSource {

    private final @NotNull Namebook namebook;

    private NamebookNameSource(@NotNull Namebook namebook) {
        this.namebook = Objects.requireNonNull(namebook, "namebook");
    }

    /** Null when Namebook is installed but has not registered its service. */
    public static @Nullable NameSource find(@NotNull ServicesManager services) {
        return NamebookFinder.find(services).map(NamebookNameSource::new).orElse(null);
    }

    @Override
    public @NotNull CompletableFuture<Optional<String>> nameOf(@NotNull UUID player) {
        return namebook.nameOf(player);
    }

    @Override
    public @NotNull CompletableFuture<Optional<UUID>> uuidOf(@NotNull String name) {
        return namebook.uuidOf(name);
    }
}
