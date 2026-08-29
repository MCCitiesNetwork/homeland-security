package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingEntry;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public record JailingEntryImp(
        @NotNull Player officer,
        @NotNull Player processed,
        @NotNull Region region
) implements JailingEntry {
}
