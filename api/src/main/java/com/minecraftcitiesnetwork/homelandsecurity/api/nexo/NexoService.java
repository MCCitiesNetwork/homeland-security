package com.minecraftcitiesnetwork.homelandsecurity.api.nexo;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public interface NexoService {

    @NotNull Optional<ItemStack> getNexoItem(@NotNull String nexoIdentifier);

}
