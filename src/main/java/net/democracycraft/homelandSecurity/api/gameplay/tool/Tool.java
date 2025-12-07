package net.democracycraft.homelandSecurity.api.gameplay.tool;

import net.democracycraft.homelandSecurity.api.gameplay.engine.activable.Activable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import org.bukkit.inventory.ItemStack;

public interface Tool<ActivableType extends Activable<Object>> {

    ItemStack getItem();

    ActivableType getActivable();

    KeyedDescribable getKeyedDescribable();
}
