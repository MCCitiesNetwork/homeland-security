package net.democracycraft.homelandSecurity.internal.gameplay.tool;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.tool.Tool;
import net.democracycraft.homelandSecurity.api.util.Describable;
import net.democracycraft.homelandSecurity.api.util.KeyedDescribable;
import net.democracycraft.homelandSecurity.internal.data.config.KeyedDescribableConfig;
import net.democracycraft.homelandSecurity.internal.util.KeyedDescribableImp;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;


public abstract class ToolImp<ToolConfigType extends KeyedDescribableConfig, EventType extends Event> extends KeyedDescribableImp implements Tool<EventType> {

    protected final ToolConfigType config;

    protected final KeyedDescribable describable;

    protected final Class<EventType> eventClass;

    protected final HomelandSecurity plugin;

    public ToolImp(@NotNull ToolConfigType config, @NotNull Class<EventType> eventClass, @NotNull HomelandSecurity plugin) {
        super(
                config.getKeyedDescribable().getNamespaceKey(),
                config.getKeyedDescribable()
        );
        this.config = config;
        this.plugin = plugin;
        this.describable = buildDescribable();
        this.eventClass = eventClass;
    }

    private @NonNull KeyedDescribable buildDescribable() {
        Component name = MiniMessageUtil.parseOrPlain(config.getNameMiniMessage());
        Component description = MiniMessageUtil.parseOrPlain(config.getDescriptionMiniMessage());
        return KeyedDescribable.of(
                new NamespacedKey(
                        config.getNamespace(),
                        config.getKey()
                ),
                Describable.of(
                        name,
                        description
                )
        );
    }

    @Override
    public @NotNull KeyedDescribable getKeyedDescribable() {
        return describable;
    }

    @Override
    public @NotNull NamespacedKey getNamespaceKey(){
        return describable.getNamespaceKey();
    }

    @Override
    public @NotNull Class<EventType> getEventClass() {
       return eventClass;
    }
}
