package com.minecraftcitiesnetwork.homelandsecurity.npc;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

@ConfigSerializable
public record ClueCollectorSettings(
        @Setting("max-item-clues") int maxItemClues,
        @Setting("default-murder-investigation-title-mini-message") @Required @NotNull String defaultMurderInvestigationTitleMiniMessage,
        @Setting("investigation-worlds") @Required @NotNull List<String> investigationWorlds,
        @Setting("disable-pet-murders") boolean disablePetMurders
) implements Dto {

    /**
     * Whether pet deaths open investigations. Phrased as a disable switch in the file so a
     * missing key keeps the feature on.
     */
    public boolean isPetMurdersEnabled() {
        return !disablePetMurders;
    }

    /**
     * Whether deaths in this world may become investigations. An empty or missing list allows
     * every world - an unfilled key must not silently disable the whole feature.
     */
    public boolean isInvestigationWorld(@NotNull World world) {
        if (investigationWorlds.isEmpty()) {
            return true;
        }
        for (String worldName : investigationWorlds) {
            if (worldName != null && worldName.equalsIgnoreCase(world.getName())) {
                return true;
            }
        }
        return false;
    }

    public @NotNull Component getDefaultMurderTitle(@NotNull Map<String, String> placeholderMap)  {
        return MiniMessageUtil.parseOrPlain(defaultMurderInvestigationTitleMiniMessage, placeholderMap);
    }

}
