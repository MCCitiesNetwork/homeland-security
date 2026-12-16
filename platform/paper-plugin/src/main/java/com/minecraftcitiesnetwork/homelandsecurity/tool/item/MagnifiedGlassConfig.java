package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import org.jetbrains.annotations.NotNull;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp;

import java.io.Serial;
import java.util.List;

public final class MagnifiedGlassConfig extends ItemToolConfig {

    @Serial
    private static final long serialVersionUID = 1L;

    public MagnifiedGlassConfig(
            @NotNull String nexoIdentifier,
            @NotNull String itemMaterial,
            @NotNull String itemNameMiniMessage,
            @NotNull List<String> itemLoreMiniMessage,
            boolean enchanted,
            @NotNull List<String> customModelDataComponentStrings,
            @NotNull String namespace,
            @NotNull String key,
            @NotNull String nameMiniMessage,
            @NotNull String descriptionMiniMessage
    ) {
        super(
                nexoIdentifier,
                itemMaterial,
                itemNameMiniMessage,
                itemLoreMiniMessage,
                enchanted,
                customModelDataComponentStrings,
                namespace,
                key,
                nameMiniMessage,
                descriptionMiniMessage
        );
    }

    /**
     * Builds the config from its settings.
     *
     * @param settings the file as Configurate read it
     */
    public MagnifiedGlassConfig(@NotNull MagnifiedGlassSettings settings) {
        super(
                settings.nexoIdentifier(),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemMaterial, settings::nexoIdentifier, "item-material",
                        settings.namespace(), settings.key()),
                DrivenItemDtoImp.presentUnlessNexo(settings::itemNameMiniMessage, settings::nexoIdentifier, "item-name-mini-message",
                        settings.namespace(), settings.key()),
                settings.itemLoreMiniMessage(),
                settings.enchanted(),
                settings.customModelDataComponentStrings(),
                settings.namespace(),
                settings.key(),
                settings.nameMiniMessage(),
                settings.descriptionMiniMessage()
        );
    }
}
