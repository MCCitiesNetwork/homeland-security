package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * Custody has begun: a cuffed suspect has been brought into a processing room by an officer and
 * read the charge sheet. Fired on the arrest path only - a surrender has no officer signing one.
 */
public class PlayerChargedEvent extends Event {

    private static final @NotNull HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull Player suspect;
    private final @NotNull Player officer;
    private final @NotNull List<String> charges;
    private final @NotNull Region room;

    /**
     * @param suspect the player in custody
     * @param officer who brought them in
     * @param charges their outstanding wanted reasons, oldest first
     * @param room    the processing room
     */
    public PlayerChargedEvent(@NotNull Player suspect, @NotNull Player officer, @NotNull List<String> charges, @NotNull Region room) {
        this.suspect = Objects.requireNonNull(suspect, "suspect");
        this.officer = Objects.requireNonNull(officer, "officer");
        this.charges = List.copyOf(charges);
        this.room = Objects.requireNonNull(room, "room");
    }

    public @NotNull Player suspect() {
        return suspect;
    }

    public @NotNull Player officer() {
        return officer;
    }

    public @NotNull List<String> charges() {
        return charges;
    }

    public @NotNull Region room() {
        return room;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
