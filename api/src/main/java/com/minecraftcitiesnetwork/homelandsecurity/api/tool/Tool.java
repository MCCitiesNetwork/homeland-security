package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventActivable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

public interface Tool<EventType extends Event> extends EventActivable<Player,EventType>, KeyedDescribable {
    @NotNull KeyedDescribable keyedDescribable();
}
