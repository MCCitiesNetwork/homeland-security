package com.minecraftcitiesnetwork.homelandsecurity.nexo;

import com.nexomc.nexo.api.NexoItems;
import com.minecraftcitiesnetwork.homelandsecurity.api.nexo.NexoService;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class NexoServiceImp implements NexoService {

    @Override
    public @NotNull Optional<ItemStack> getNexoItem(@NotNull String nexoIdentifier) {

        var nexoItem = NexoItems.itemFromId(nexoIdentifier);

        if(nexoItem != null) {

            var itemStack = nexoItem.build();


            return Optional.of(itemStack);
        }


        return Optional.empty();
    }
}
