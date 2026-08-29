package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.service.NexoService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public class MockNexoServiceImp implements NexoService {
    @Override
    public @NotNull Optional<ItemStack> getNexoItem(@NotNull String nexoIdentifier) {
        var item = new ItemStack(Material.PAPER, 1);
        // editMeta writes the mutated meta back; getItemMeta() alone hands out a copy whose
        // changes are lost, which produced mock papers with no name at all.
        item.editMeta(meta -> meta.displayName(Component.text("Mock Nexo Item: " + nexoIdentifier)));

        return Optional.of(item);
    }
}
