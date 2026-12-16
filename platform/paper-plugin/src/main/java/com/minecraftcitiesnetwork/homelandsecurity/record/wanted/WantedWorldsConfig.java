package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import org.bukkit.Server;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Worlds a wanted criminal may not travel to.
 * <p>
 * A blacklist rather than a whitelist: a world nobody has thought about stays reachable, which is
 * the safe way round for a rule that stops people moving. A new world added to the server does not
 * silently become a prison.
 */
public class WantedWorldsConfig {

    private final @NotNull List<String> blacklistedWorlds;

    private final int minimumWantedLevel;

    private final @NotNull String ejectionWorld;

    /** Lower-cased once, because the check runs on every teleport. */
    private final @NotNull Set<String> blacklistedWorldNames;

    public WantedWorldsConfig(
            @NotNull List<String> blacklistedWorlds,
            int minimumWantedLevel,
            @NotNull String ejectionWorld
    ) {
        this.blacklistedWorlds = List.copyOf(blacklistedWorlds);
        this.minimumWantedLevel = minimumWantedLevel;
        this.ejectionWorld = ejectionWorld;
        this.blacklistedWorldNames = this.blacklistedWorlds.stream()
                .filter(name -> !name.isBlank())
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public WantedWorldsConfig(@NotNull WantedWorldsSettings settings) {
        this(settings.blacklistedWorlds(), settings.minimumWantedLevel(), settings.ejectionWorld());
    }

    /**
     * Whether this rule is doing anything at all, which is what lets the listener leave every
     * teleport alone on a server that never configured it.
     */
    public boolean isEnabled() {
        return !blacklistedWorldNames.isEmpty();
    }

    /**
     * Whether a criminal this wanted is kept out of this world.
     *
     * @param world       where they are trying to go
     * @param wantedLevel how wanted they are
     */
    public boolean isBlocked(@NotNull World world, int wantedLevel) {
        if (wantedLevel < threshold()) {
            return false;
        }
        return blacklistedWorldNames.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    /**
     * Where somebody caught in a blacklisted world is sent, empty when nowhere is configured or no
     * world has that name.
     * <p>
     * A name resolved on each use rather than a world held onto: worlds are unloaded and reloaded,
     * and a stale reference would teleport somebody into a world the server no longer has.
     */
    public @NotNull Optional<World> ejectionWorld(@NotNull Server server) {
        if (ejectionWorld.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(server.getWorld(ejectionWorld.trim()));
    }

    /** The configured name, for saying why nothing happened when it does not resolve; empty when blank. */
    public @NotNull Optional<String> ejectionWorldName() {
        return ejectionWorld.isBlank() ? Optional.empty() : Optional.of(ejectionWorld.trim());
    }

    /** Floored at 1: a threshold of zero would blacklist worlds for everybody, wanted or not. */
    private int threshold() {
        return Math.max(1, minimumWantedLevel);
    }
}
