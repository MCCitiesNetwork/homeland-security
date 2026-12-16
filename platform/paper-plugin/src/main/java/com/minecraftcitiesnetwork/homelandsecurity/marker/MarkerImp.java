package com.minecraftcitiesnetwork.homelandsecurity.marker;

import com.minecraftcitiesnetwork.homelandsecurity.api.marker.Marker;
import com.minecraftcitiesnetwork.homelandsecurity.api.marker.MarkerAnchor;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The marker mechanics every implementation shares: identity, content, scale, anchor, and the
 * viewer bookkeeping around the three render hooks. How a marker actually reaches a client -
 * packets, holograms, anything - is the subclass's business, through
 * {@link #render(Player)}, {@link #derender(Player)} and {@link #rerenderContent()}.
 */
public abstract class MarkerImp implements Marker {

    private final @NotNull UUID uniqueIdentifier = UUID.randomUUID();

    private final double scale;

    private final @NotNull MarkerAnchor anchor;

    // Concurrent set: show/hide run per-player while destroy iterates, same shape as ReplayImp.
    private final @NotNull Set<UUID> viewers = ConcurrentHashMap.newKeySet();

    private volatile @NotNull Component content;

    protected MarkerImp(@NotNull Component content, double scale, @NotNull MarkerAnchor anchor) {
        this.content = Objects.requireNonNull(content, "content");
        this.scale = scale;
        this.anchor = Objects.requireNonNull(anchor, "anchor");
    }

    @Override
    public final @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public final @NotNull Component content() {
        return content;
    }

    @Override
    public final void setContent(@NotNull Component content) {
        Objects.requireNonNull(content, "content");
        // Component equality is structural, so an unchanged label costs nothing - which lets a
        // caller set content unconditionally on every tick without spamming re-renders.
        if (this.content.equals(content)) {
            return;
        }
        this.content = content;
        rerenderContent();
    }

    @Override
    public final double scale() {
        return scale;
    }

    @Override
    public final @NotNull MarkerAnchor anchor() {
        return anchor;
    }

    @Override
    public final void showTo(@NotNull Player viewer) {
        if (viewers.add(viewer.getUniqueId())) {
            render(viewer);
        }
    }

    @Override
    public final void refreshFor(@NotNull Player viewer) {
        // Unconditional render, registering as a side effect: the client dropped the display with
        // the chunk, so what the bookkeeping believes the viewer sees is exactly what must not be
        // trusted here. Re-rendering reuses the same entity id, so the client replaces, not stacks.
        viewers.add(viewer.getUniqueId());
        render(viewer);
    }

    @Override
    public final void hideFrom(@NotNull Player viewer) {
        if (viewers.remove(viewer.getUniqueId())) {
            derender(viewer);
        }
    }

    @Override
    public final @NotNull Collection<UUID> viewers() {
        return Collections.unmodifiableSet(viewers);
    }

    @Override
    public void destroy() {
        // Snapshot: removal happens while we iterate.
        for (UUID viewerUniqueIdentifier : List.copyOf(viewers)) {
            viewers.remove(viewerUniqueIdentifier);
            resolveOnlineViewer(viewerUniqueIdentifier).ifPresent(this::derender);
        }
    }

    /** Renders the current content to a viewer who was not seeing the marker before. */
    protected abstract void render(@NotNull Player viewer);

    /** Removes everything {@link #render(Player)} put into one viewer's world. */
    protected abstract void derender(@NotNull Player viewer);

    /** Re-renders the (already changed) content for every current viewer. */
    protected abstract void rerenderContent();

    /** The viewer as an online player, or empty when there is no client left to send to. */
    protected abstract @NotNull Optional<Player> resolveOnlineViewer(@NotNull UUID viewerUniqueIdentifier);
}
