package net.democracycraft.homelandSecurity.internal.service;

import com.nexomc.nexo.api.NexoItems;
import net.democracycraft.homelandSecurity.api.service.NexoService;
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
