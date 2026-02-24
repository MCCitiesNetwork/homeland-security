package net.democracycraft.homelandSecurity.internal.data.config.management;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.Dto;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Map;

@Configurable(name = "GeneratedClueCollectorConfig")
public class ClueCollectorConfig implements Dto {

    @ConfigValue(fieldName =  "max-item-clues", comment = "The maximum number of clues that are generated per investigation")
    private final int maxItemClues;

    @ConfigValue(fieldName = "default-murder-investigation-title-mini-message", comment = "Default title for murder investigation includes %player% placeholder")
    private final String defaultMurderInvestigationTitleMiniMessage;

    public ClueCollectorConfig(int maxItemClues, @NotNull String defaultMurderInvestigationTitleMiniMessage) {
        this.maxItemClues = maxItemClues;
        this.defaultMurderInvestigationTitleMiniMessage = defaultMurderInvestigationTitleMiniMessage;
    }

    public ClueCollectorConfig(@NonNull GeneratedClueCollectorConfig generatedConfig){
        this.maxItemClues = generatedConfig.getMaxItemClues();
        this.defaultMurderInvestigationTitleMiniMessage = generatedConfig.getDefaultMurderInvestigationTitleMiniMessage();
    }

    public int getMaxItemClues() {
        return maxItemClues;
    }

    public Component getDefaultMurderTitle(@NotNull Map<String, String> placeholderMap)  {
        return MiniMessageUtil.parseOrPlain(defaultMurderInvestigationTitleMiniMessage, placeholderMap);
    }

}
