package com.minecraftcitiesnetwork.homelandsecurity.tool;

import com.minecraftcitiesnetwork.homelandsecurity.api.tool.Tool;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.Describable;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.KeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.config.KeyedDescribableConfig;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.SimpleKeyedDescribable;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;


public abstract class ToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event>
        extends SimpleKeyedDescribable implements Tool<EventType> {

    protected final @NotNull ToolConfigType config;

    protected final @NotNull KeyedDescribable describable;

    protected final @NotNull Class<EventType> eventClass;

    protected final @NotNull ToolHost plugin;

    public ToolImp(@NotNull ToolConfigType config, @NotNull Class<EventType> eventClass, @NotNull ToolHost plugin) {
        super(
                config.keyedDescribable().namespaceKey(),
                config.keyedDescribable()
        );
        this.config = config;
        this.plugin = plugin;
        this.describable = buildDescribable();
        this.eventClass = eventClass;
    }

    private @NotNull KeyedDescribable buildDescribable() {
        Component name = MiniMessageUtil.parseOrPlain(config.nameMiniMessage());
        Component description = MiniMessageUtil.parseOrPlain(config.descriptionMiniMessage());
        return KeyedDescribable.of(
                new NamespacedKey(
                        config.namespace(),
                        config.key()
                ),
                Describable.of(
                        name,
                        description
                )
        );
    }

    @Override
    public @NotNull KeyedDescribable keyedDescribable() {
        return describable;
    }

    @Override
    public @NotNull NamespacedKey namespaceKey(){
        return describable.namespaceKey();
    }

    @Override
    public @NotNull Class<EventType> eventClass() {
       return eventClass;
    }
}
