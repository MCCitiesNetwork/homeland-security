package com.minecraftcitiesnetwork.homelandsecurity.api.tool;

import java.util.Optional;
import org.bukkit.event.Event;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

public interface RunnableTool<EventType extends Event> extends Tool<EventType>{

    /**
     * if the tool has a running BukkitRunnable associated with it, return it here, if not, the tools is probably not in use
     * According to {@link BukkitRunnable} the cancel function will attempt to stop the task from running,
     * if the task is not running, it will throw an {@link IllegalStateException}
     *
     * For security purposes, all tools that implement RunnableTool should ensure that they make sure the task is initialized when making it available
     * or catch the exception when attempting to cancel a non-running task
     */
    @NotNull Optional<BukkitRunnable> runnable();
}
