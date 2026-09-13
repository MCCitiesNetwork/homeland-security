package net.democracycraft.homelandSecurity.internal.gameplay.replay.marker;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.NPCReplayActor;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.ReplayActor;
import net.democracycraft.homelandSecurity.api.util.marker.Marker;
import net.democracycraft.homelandSecurity.api.util.marker.MarkerAnchor;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.democracycraft.homelandSecurity.internal.util.marker.PacketMarkerImp;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The murder replay's markers: one floating label per actor that has a body to carry it - the role
 * ('Victim' over the victim, 'Suspect' over everyone else) with the portrayed player's display
 * name under it, plus one status line under that: 'Next to attack' for whoever attacks next, or
 * 'No more actions' for an actor the scene is done with, both moving as the fight progresses.
 * The name line is not decoration: mounting the marker as a passenger hides the vanilla name tag,
 * so the label carries the name it displaced.
 * <p>
 * Deliberately <b>one marker per actor, never two</b>: the next-attacker line is baked into that
 * actor's single text display as a second line rather than stacked as a second display. Mounting
 * is a set-passengers packet that replaces the vehicle's whole passenger list per client, so two
 * markers riding one actor would have to coordinate a union on every send; one display with a
 * newline in its content needs no coordination, and swapping the line is one metadata packet.
 * <p>
 * Labels come from the {@link ReplayConfig} MiniMessage templates, read once at
 * {@link #attachTo(Map, UUID)}: markers live only as long as one replay, so a config reload
 * reaches the next replay rather than restyling one mid-flight. A blank template falls back to a
 * plain-text label, never to markup.
 */
public final class MurderReplayMarkers {

    static final String VICTIM_FALLBACK = "Victim";
    static final String SUSPECT_FALLBACK = "Suspect";
    static final String NEXT_ATTACKER_FALLBACK = "Next to attack";
    static final String NO_MORE_ACTIONS_FALLBACK = "No more actions";

    /** Supplier, not value: {@code /hs reload} swaps the config instance. */
    private final @NotNull Supplier<ReplayConfig> replayConfig;

    private final @NotNull HomelandSecurity plugin;

    /** One marker per actor, keyed by the portrayed player. Iteration order follows the actors. */
    private final Map<UUID, Marker> markersByActorUniqueIdentifier = new LinkedHashMap<>();

    /**
     * Each actor's base content - role label over their display name - what the marker shows while
     * it carries no status line. The name line exists because mounting the marker as a passenger
     * hides the vanilla name tag: the label must carry the name it displaced.
     */
    private final Map<UUID, Component> baseContentByActorUniqueIdentifier = new LinkedHashMap<>();

    /**
     * The actors the scene is done with - those past their own last attack. A set rather than a
     * single holder, because unlike 'next to attack' this is not a baton: everyone finishes
     * eventually, and by the end of a fight every actor is in here.
     */
    private final Set<UUID> finishedActorUniqueIdentifiers = new HashSet<>();

    private @NotNull Component nextAttackerLine = Component.empty();

    private @NotNull Component noMoreActionsLine = Component.empty();

    private @Nullable UUID victimActorUniqueIdentifier;

    private @Nullable UUID nextAttackerActorUniqueIdentifier;

    public MurderReplayMarkers(@NotNull Supplier<ReplayConfig> replayConfig, @NotNull HomelandSecurity plugin) {
        this.replayConfig = Objects.requireNonNull(replayConfig, "replayConfig");
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /**
     * Builds one marker per actor, mounted on that actor's NPC entity. Safe to call once only;
     * the replay calls it at construction.
     * <p>
     * Only actors with a body get a marker: a marker rides its actor as a passenger, so an actor
     * that is not an {@link NPCReplayActor} has no entity to mount and would leave the label
     * floating loose at the world origin. Skipping it is the honest answer - the actor is still
     * rendered, it simply carries no label - and it keeps this class from asking every future kind
     * of actor for an entity id it may not have.
     *
     * @param actorsByActorUniqueIdentifier the replay's actors, keyed by portrayed player
     * @param victimActorUniqueIdentifier   which of them is the victim - their label differs
     */
    public void attachTo(
            @NotNull Map<UUID, ReplayActor> actorsByActorUniqueIdentifier,
            @NotNull UUID victimActorUniqueIdentifier
    ) {
        ReplayConfig config = replayConfig.get();
        this.victimActorUniqueIdentifier = victimActorUniqueIdentifier;
        readStatusLines(config.markerNextAttackerMiniMessage(), config.markerNoMoreActionsMiniMessage());

        for (Map.Entry<UUID, ReplayActor> actorEntry : actorsByActorUniqueIdentifier.entrySet()) {
            if (!(actorEntry.getValue() instanceof NPCReplayActor<?> npcActor)) {
                continue; // no body, nothing to ride
            }
            boolean victim = actorEntry.getKey().equals(victimActorUniqueIdentifier);
            Component roleContent = renderTemplate(
                    victim ? config.markerVictimMiniMessage() : config.markerSuspectMiniMessage(),
                    victim ? VICTIM_FALLBACK : SUSPECT_FALLBACK);
            Component nameLine = renderNameLine(config.markerNameMiniMessage(), npcActor.getDisplayNameText());
            Component baseContent = withNameLine(roleContent, nameLine);

            addMarker(actorEntry.getKey(), new PacketMarkerImp(
                    plugin,
                    baseContent,
                    config.markerScale(),
                    config.markerVerticalOffsetBlocks(),
                    MarkerAnchor.entity(npcActor.getNpcEntityId())), baseContent);
        }
    }

    /**
     * Renders the two status lines once, at attach time. Package-private and taking the templates
     * rather than the config, because this and {@link #addMarker} are the whole of what the line
     * rules need - which line hangs under which label, and when - while everything
     * {@link #attachTo} does above them is finding a body to ride and a name to read off it.
     */
    void readStatusLines(@NotNull String nextAttackerTemplate, @NotNull String noMoreActionsTemplate) {
        this.nextAttackerLine = renderTemplate(nextAttackerTemplate, NEXT_ATTACKER_FALLBACK);
        this.noMoreActionsLine = renderTemplate(noMoreActionsTemplate, NO_MORE_ACTIONS_FALLBACK);
    }

    /** Registers one actor's marker together with the base content it shows carrying no status. */
    void addMarker(@NotNull UUID actorUniqueIdentifier, @NotNull Marker marker, @NotNull Component baseContent) {
        markersByActorUniqueIdentifier.put(actorUniqueIdentifier, marker);
        baseContentByActorUniqueIdentifier.put(actorUniqueIdentifier, baseContent);
    }

    /**
     * One actor's marker, shown to one viewer. Per actor rather than in bulk on purpose: a marker
     * rides its actor as a passenger, so it may only be shown to somebody who has that actor. A
     * bulk 'show everything' cannot know which actors have walked on yet, and the ones it showed
     * too early hung in the air with nothing to ride.
     */
    public void showMarkerTo(@NotNull UUID actorUniqueIdentifier, @NotNull Player viewer) {
        Marker marker = markersByActorUniqueIdentifier.get(actorUniqueIdentifier);
        if (marker != null) {
            marker.showTo(viewer);
        }
    }

    /** One actor's marker, taken off one viewer - its ride is leaving, so it goes with it. */
    public void hideMarkerFrom(@NotNull UUID actorUniqueIdentifier, @NotNull Player viewer) {
        Marker marker = markersByActorUniqueIdentifier.get(actorUniqueIdentifier);
        if (marker != null) {
            marker.hideFrom(viewer);
        }
    }

    public void hideFrom(@NotNull Player viewer) {
        for (Marker marker : markersByActorUniqueIdentifier.values()) {
            marker.hideFrom(viewer);
        }
    }

    /**
     * Re-sends one actor's marker to a viewer whose client just recovered the actor with a chunk
     * load - the display was discarded with the chunk, so the bookkeeping's idea of what the
     * viewer sees cannot be trusted and the render goes out unconditionally.
     */
    public void refreshMarkerFor(@NotNull UUID actorUniqueIdentifier, @NotNull Player viewer) {
        Marker marker = markersByActorUniqueIdentifier.get(actorUniqueIdentifier);
        if (marker != null) {
            marker.refreshFor(viewer);
        }
    }

    /** The victim's marker alone, for the corpse swap: their actor just respawned for this viewer. */
    public void showVictimMarkerTo(@NotNull Player viewer) {
        Marker victimMarker = victimActorUniqueIdentifier == null
                ? null
                : markersByActorUniqueIdentifier.get(victimActorUniqueIdentifier);
        if (victimMarker != null) {
            victimMarker.showTo(viewer);
        }
    }

    /** The victim's marker alone, for the corpse swap: their actor just despawned for this viewer. */
    public void hideVictimMarkerFrom(@NotNull Player viewer) {
        Marker victimMarker = victimActorUniqueIdentifier == null
                ? null
                : markersByActorUniqueIdentifier.get(victimActorUniqueIdentifier);
        if (victimMarker != null) {
            victimMarker.hideFrom(viewer);
        }
    }

    /**
     * Moves the 'Next to attack' line to the given actor: re-renders the previous holder without
     * it and the new holder with it. Passing the current holder again is a no-op, so the replay
     * may call this every render tick; null clears the line entirely.
     */
    public void setNextAttacker(@Nullable UUID actorUniqueIdentifier) {
        if (Objects.equals(actorUniqueIdentifier, nextAttackerActorUniqueIdentifier)) {
            return;
        }
        UUID previousActorUniqueIdentifier = nextAttackerActorUniqueIdentifier;
        this.nextAttackerActorUniqueIdentifier = actorUniqueIdentifier;

        renderMarkerFor(previousActorUniqueIdentifier);
        renderMarkerFor(actorUniqueIdentifier);
    }

    /**
     * Marks an actor as having nothing left to do, or takes the mark back: an attack moves exactly
     * its two participants, so an actor past its own last attack simply stays where it stopped,
     * and the label says so instead of leaving a detective to wonder why it froze.
     * <p>
     * Both ways round, because a replay runs backwards too - an actor rewound to before its last
     * attack has actions ahead of it again. Setting the value an actor already has is a no-op, so
     * the replay may call this for every actor on every render tick.
     */
    public void setNoMoreActions(@NotNull UUID actorUniqueIdentifier, boolean finished) {
        Objects.requireNonNull(actorUniqueIdentifier, "actorUniqueIdentifier");
        boolean changed = finished
                ? finishedActorUniqueIdentifiers.add(actorUniqueIdentifier)
                : finishedActorUniqueIdentifiers.remove(actorUniqueIdentifier);
        if (!changed) {
            return;
        }
        renderMarkerFor(actorUniqueIdentifier);
    }

    /** Destroys every marker. The coordinator is done after this. */
    public void destroy() {
        for (Marker marker : markersByActorUniqueIdentifier.values()) {
            marker.destroy();
        }
        markersByActorUniqueIdentifier.clear();
        baseContentByActorUniqueIdentifier.clear();
        finishedActorUniqueIdentifiers.clear();
        nextAttackerActorUniqueIdentifier = null;
    }

    /**
     * Rebuilds one actor's label from the current state and sends it. Null and unknown actors are
     * ignored - the previous next-attacker may be nobody, and an actor without a body has no
     * marker to speak of.
     * <p>
     * Every state change goes through here rather than appending to whatever the marker already
     * shows, which is what keeps the two status lines from stacking: the content is derived from
     * the flags each time, never edited in place.
     */
    private void renderMarkerFor(@Nullable UUID actorUniqueIdentifier) {
        if (actorUniqueIdentifier == null) {
            return;
        }
        Marker marker = markersByActorUniqueIdentifier.get(actorUniqueIdentifier);
        Component baseContent = baseContentByActorUniqueIdentifier.get(actorUniqueIdentifier);
        if (marker == null || baseContent == null) {
            return;
        }
        marker.setContent(composeContent(
                baseContent,
                actorUniqueIdentifier.equals(nextAttackerActorUniqueIdentifier),
                finishedActorUniqueIdentifiers.contains(actorUniqueIdentifier),
                nextAttackerLine,
                noMoreActionsLine));
    }

    /**
     * A configured label, or the plain fallback when the template is blank. Plain text, never
     * markup: a blank config value means 'no styling was chosen', not 'invent some'.
     */
    static @NotNull Component renderTemplate(@NotNull String template, @NotNull String plainFallback) {
        if (template.isBlank()) {
            return Component.text(plainFallback);
        }
        return MiniMessageUtil.parseOrPlain(template);
    }

    /**
     * The name line through its configured template, the name bound as the unparsed {@code %name%}
     * value - a nickname is player-authored text and must never run as markup. A blank template
     * shows the bare name.
     */
    static @NotNull Component renderNameLine(@NotNull String template, @NotNull String displayNameText) {
        if (template.isBlank()) {
            return Component.text(displayNameText);
        }
        return MiniMessageUtil.parseOrPlain(template, Map.of("%name%", displayNameText));
    }

    /**
     * Role over name: the name line rides second because the marker's mount hides the vanilla
     * name tag, and the name it displaced must stay readable.
     * <p>
     * Siblings under a styleless root, never children of the role: an appended child inherits its
     * parent's style, so a red role label would silently paint the name line red too. As siblings
     * each line inherits only the empty root and keeps exactly the style its template chose.
     */
    static @NotNull Component withNameLine(@NotNull Component roleContent, @NotNull Component nameLine) {
        return Component.text()
                .append(roleContent)
                .append(Component.newline())
                .append(nameLine)
                .build();
    }

    /**
     * The whole label for one actor, derived from its two status flags rather than appended to
     * what it already shows.
     * <p>
     * The mutual exclusion lives here and nowhere else, which is the point: an actor with no
     * actions left is by definition not the one attacking next, and deciding that in one place
     * means no ordering of {@link #setNextAttacker} and {@link #setNoMoreActions} calls - and no
     * disagreement between the resolver's two answers - can ever put both lines on one label.
     * Finished wins, because it is a statement about the whole of the rest of the replay while
     * 'next to attack' is about one moment, and the contradiction can only be the moment's.
     */
    static @NotNull Component composeContent(
            @NotNull Component baseContent,
            boolean nextToAttack,
            boolean noMoreActions,
            @NotNull Component nextAttackerLine,
            @NotNull Component noMoreActionsLine
    ) {
        if (noMoreActions) {
            return withStatusLine(baseContent, noMoreActionsLine);
        }
        if (nextToAttack) {
            return withStatusLine(baseContent, nextAttackerLine);
        }
        return baseContent;
    }

    /**
     * The base content with a status line under it, still one display. The base is the styleless
     * root {@link #withNameLine} built, so the appended line joins as one more sibling and
     * inherits nothing from the role or the name.
     */
    static @NotNull Component withStatusLine(@NotNull Component baseContent, @NotNull Component statusLine) {
        return baseContent.append(Component.newline()).append(statusLine);
    }
}
