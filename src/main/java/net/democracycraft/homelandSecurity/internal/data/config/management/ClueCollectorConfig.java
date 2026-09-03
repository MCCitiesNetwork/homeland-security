package net.democracycraft.homelandSecurity.internal.data.config.management;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Map;

@Configurable(name = "GeneratedClueCollectorConfig")
public class ClueCollectorConfig implements Dto {

    @ConfigValue(fieldName =  "max-item-clues", comment = "The maximum number of clues that are generated per investigation")
    private final int maxItemClues;

    @ConfigValue(fieldName = "default-murder-investigation-title-mini-message", comment = "Default title for murder investigation includes %player% placeholder")
    private final String defaultMurderInvestigationTitleMiniMessage;

    @ConfigValue(fieldName = "investigation-worlds", comment = "World names where deaths may create investigations. A death in a world not listed creates no case. Leave empty to allow every world.")
    private final List<String> investigationWorlds;

    @ConfigValue(fieldName = "disable-pet-murders", comment = "Set true to stop pet deaths from creating investigations. Off by default: killing an owned tameable opens a case.")
    private final boolean disablePetMurders;

    public ClueCollectorConfig(
            int maxItemClues,
            @NotNull String defaultMurderInvestigationTitleMiniMessage,
            @Nullable List<String> investigationWorlds,
            boolean disablePetMurders
    ) {
        this.maxItemClues = maxItemClues;
        this.defaultMurderInvestigationTitleMiniMessage = defaultMurderInvestigationTitleMiniMessage;
        this.investigationWorlds = investigationWorlds;
        this.disablePetMurders = disablePetMurders;
    }

    public ClueCollectorConfig(@NonNull GeneratedClueCollectorConfig generatedConfig){
        this(
                generatedConfig.getMaxItemClues(),
                generatedConfig.getDefaultMurderInvestigationTitleMiniMessage(),
                generatedConfig.getInvestigationWorlds(),
                generatedConfig.isDisablePetMurders()
        );
    }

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
        if (investigationWorlds == null || investigationWorlds.isEmpty()) {
            return true;
        }
        for (String worldName : investigationWorlds) {
            if (worldName != null && worldName.equalsIgnoreCase(world.getName())) {
                return true;
            }
        }
        return false;
    }

    public int getMaxItemClues() {
        return maxItemClues;
    }

    public Component getDefaultMurderTitle(@NotNull Map<String, String> placeholderMap)  {
        return MiniMessageUtil.parseOrPlain(defaultMurderInvestigationTitleMiniMessage, placeholderMap);
    }

}
