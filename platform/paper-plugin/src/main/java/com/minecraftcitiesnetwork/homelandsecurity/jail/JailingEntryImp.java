package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingEntry;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public record JailingEntryImp(
        @NotNull Player officer,
        @NotNull Player processed,
        @NotNull Region region
) implements JailingEntry {
}
