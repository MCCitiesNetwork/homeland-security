package com.minecraftcitiesnetwork.homelandsecurity.tool.item;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemDtoImp;
import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.List;

public abstract class ItemToolConfig extends DrivenItemDtoImp {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * @param nameMiniMessage        what the tool is called, as its file says
     * @param descriptionMiniMessage what the tool does, as its file says; with the name, the one
     *                               answer every reader of the tool gets, a tool with a Nexo item
     *                               included
     */
    public ItemToolConfig(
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
}
