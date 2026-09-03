package net.democracycraft.homelandSecurity.internal.data.config.game;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import org.bukkit.Server;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Worlds a wanted criminal may not travel to.
 * <p>
 * A blacklist rather than a whitelist: a world nobody has thought about stays reachable, which is
 * the safe way round for a rule that stops people moving. A new world added to the server does not
 * silently become a prison.
 */
@Configurable(name = "GeneratedWantedWorldsConfig")
public class WantedWorldsConfig {

    @ConfigValue(fieldName = "blacklisted-worlds", comment = "Worlds a wanted criminal may not travel to, by name. Leave empty to let them go anywhere.")
    private final List<String> blacklistedWorlds;

    @ConfigValue(fieldName = "minimum-wanted-level", comment = "How wanted somebody has to be for the blacklist to apply to them. 1 means any wanted level at all.")
    private final int minimumWantedLevel;

    @ConfigValue(fieldName = "ejection-world", comment = "Where somebody found in a blacklisted world while wanted is sent, by world name. They arrive at its spawn. Leave empty to refuse entry but leave anyone already inside where they are.")
    private final String ejectionWorld;

    /** Lower-cased once, because the check runs on every teleport. */
    private final Set<String> blacklistedWorldNames;

    public WantedWorldsConfig(
            @Nullable List<String> blacklistedWorlds,
            int minimumWantedLevel,
            @Nullable String ejectionWorld
    ) {
        this.blacklistedWorlds = blacklistedWorlds == null ? List.of() : List.copyOf(blacklistedWorlds);
        this.minimumWantedLevel = minimumWantedLevel;
        this.ejectionWorld = ejectionWorld;
        this.blacklistedWorldNames = this.blacklistedWorlds.stream()
                .filter(name -> name != null && !name.isBlank())
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public WantedWorldsConfig(@NotNull GeneratedWantedWorldsConfig generated) {
        this(generated.getBlacklistedWorlds(), generated.getMinimumWantedLevel(), generated.getEjectionWorld());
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
    public boolean isBlocked(@Nullable World world, int wantedLevel) {
        if (world == null || wantedLevel < threshold()) {
            return false;
        }
        return blacklistedWorldNames.contains(world.getName().toLowerCase(Locale.ROOT));
    }

    /**
     * Where somebody caught in a blacklisted world is sent, or null when nowhere is configured.
     * <p>
     * A name resolved on each use rather than a world held onto: worlds are unloaded and reloaded,
     * and a stale reference would teleport somebody into a world the server no longer has.
     */
    public @Nullable World ejectionWorld(@NotNull Server server) {
        if (ejectionWorld == null || ejectionWorld.isBlank()) {
            return null;
        }
        return server.getWorld(ejectionWorld.trim());
    }

    /** The configured name, for saying why nothing happened when it does not resolve. */
    public @Nullable String ejectionWorldName() {
        return ejectionWorld == null || ejectionWorld.isBlank() ? null : ejectionWorld.trim();
    }

    /** Floored at 1: a threshold of zero would blacklist worlds for everybody, wanted or not. */
    private int threshold() {
        return Math.max(1, minimumWantedLevel);
    }
}
