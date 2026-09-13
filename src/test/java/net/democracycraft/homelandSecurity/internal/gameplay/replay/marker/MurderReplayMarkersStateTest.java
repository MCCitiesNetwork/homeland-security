package net.democracycraft.homelandSecurity.internal.gameplay.replay.marker;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.marker.Marker;
import net.democracycraft.homelandSecurity.api.util.marker.MarkerAnchor;
import net.democracycraft.homelandSecurity.internal.data.config.game.ReplayConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * The label state machine: which status line hangs under which actor's marker as the replay runs,
 * and how little it says to the client while nothing changes.
 * <p>
 * Driven through the two public setters against recording markers, because the properties that
 * matter here are about <em>sequences</em> of calls - a repeated call must send nothing, and no
 * ordering of the two setters may put both status lines on one label.
 */
class MurderReplayMarkersStateTest {

    private static final UUID KILLER = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID VICTIM = UUID.fromString("bbbbbbbb-cccc-dddd-eeee-ffffffffffff");

    /** Distinct templates with no markup, so a rendered label reads back as its own plain text. */
    private static final String NEXT_ATTACKER_TEMPLATE = "Next to attack";
    private static final String NO_MORE_ACTIONS_TEMPLATE = "No more actions";

    private MurderReplayMarkers markers;
    private RecordingMarker killerMarker;
    private RecordingMarker victimMarker;

    @BeforeEach
    void setUp() {
        // The config supplier is never read: readStatusLines and addMarker are the seam below the
        // bodies, and nothing under them touches the config. A throwing supplier says so.
        Supplier<ReplayConfig> unreadConfig = () -> {
            throw new AssertionError("the label state machine must not read the config");
        };
        markers = new MurderReplayMarkers(unreadConfig, mock(HomelandSecurity.class));
        markers.readStatusLines(NEXT_ATTACKER_TEMPLATE, NO_MORE_ACTIONS_TEMPLATE);

        killerMarker = new RecordingMarker(baseContent("Suspect", "Alex"));
        victimMarker = new RecordingMarker(baseContent("Victim", "Steve"));
        markers.addMarker(KILLER, killerMarker, killerMarker.getContent());
        markers.addMarker(VICTIM, victimMarker, victimMarker.getContent());
    }

    private static Component baseContent(String role, String name) {
        return MurderReplayMarkers.withNameLine(Component.text(role), Component.text(name));
    }

    private static String plain(Component content) {
        return PlainTextComponentSerializer.plainText().serialize(content);
    }

    @Test
    @DisplayName("marking an actor finished puts the line under its role and name")
    void markingAnActorFinishedPutsTheLineUnderRoleAndName() {
        markers.setNoMoreActions(KILLER, true);

        assertThat(plain(killerMarker.getContent())).isEqualTo("Suspect\nAlex\nNo more actions");
        // One actor's status is nobody else's business.
        assertThat(plain(victimMarker.getContent())).isEqualTo("Victim\nSteve");
    }

    @Test
    @DisplayName("unmarking an actor takes the line away again - a replay also runs backwards")
    void unmarkingAnActorTakesTheLineAway() {
        markers.setNoMoreActions(KILLER, true);
        markers.setNoMoreActions(KILLER, false);

        assertThat(plain(killerMarker.getContent())).isEqualTo("Suspect\nAlex");
    }

    @Test
    @DisplayName("setting the value an actor already has sends nothing")
    void settingAnUnchangedValueSendsNothing() {
        // Called for every actor on every render tick, so the guard is the whole reason this is
        // affordable. Asserted on the coordinator's own calls, not on what the marker chose to
        // re-render: a send that MarkerImp happens to swallow is still a send too many here.
        markers.setNoMoreActions(KILLER, false);
        assertThat(killerMarker.sentContents()).isEmpty();

        markers.setNoMoreActions(KILLER, true);
        assertThat(killerMarker.sentContents()).hasSize(1);

        markers.setNoMoreActions(KILLER, true);
        markers.setNoMoreActions(KILLER, true);
        assertThat(killerMarker.sentContents()).hasSize(1);
    }

    @Test
    @DisplayName("an actor unknown to the coordinator is ignored, not an error")
    void anUnknownActorIsIgnored() {
        // Actors without a body carry no marker at all, and the replay does not track which.
        UUID bystanderWithoutABody = UUID.fromString("01234567-89ab-cdef-0123-456789abcdef");

        markers.setNoMoreActions(bystanderWithoutABody, true);

        assertThat(killerMarker.sentContents()).isEmpty();
        assertThat(victimMarker.sentContents()).isEmpty();
    }

    @Test
    @DisplayName("finishing the actor that is already next to attack replaces the line, never adds to it")
    void finishingTheCurrentNextAttackerReplacesTheLine() {
        markers.setNextAttacker(KILLER);
        markers.setNoMoreActions(KILLER, true);

        assertThat(plain(killerMarker.getContent())).isEqualTo("Suspect\nAlex\nNo more actions");
    }

    @Test
    @DisplayName("naming a finished actor next to attack does not bring its line back")
    void namingAFinishedActorNextToAttackKeepsTheFinishedLine() {
        markers.setNoMoreActions(KILLER, true);
        markers.setNextAttacker(KILLER);

        assertThat(plain(killerMarker.getContent())).isEqualTo("Suspect\nAlex\nNo more actions");
    }

    @Test
    @DisplayName("no ordering of the two setters ever shows both lines at once")
    void noOrderingShowsBothLinesAtOnce() {
        List<Runnable> steps = List.of(
                () -> markers.setNextAttacker(KILLER),
                () -> markers.setNoMoreActions(KILLER, true),
                () -> markers.setNextAttacker(VICTIM),
                () -> markers.setNoMoreActions(KILLER, false),
                () -> markers.setNextAttacker(KILLER),
                () -> markers.setNextAttacker(null));

        for (Runnable step : steps) {
            step.run();
            for (Component sent : killerMarker.sentContents()) {
                assertThat(plain(sent))
                        .as("a label may carry at most one status line")
                        .doesNotContain(NEXT_ATTACKER_TEMPLATE + "\n" + NO_MORE_ACTIONS_TEMPLATE)
                        .doesNotContain(NO_MORE_ACTIONS_TEMPLATE + "\n" + NEXT_ATTACKER_TEMPLATE);
                assertThat(plain(sent).lines().count())
                        .as("role, name and at most one status line")
                        .isLessThanOrEqualTo(3L);
            }
        }
    }

    @Test
    @DisplayName("unmarking a finished actor that is still the next attacker restores its line")
    void unmarkingRestoresTheNextAttackerLine() {
        markers.setNextAttacker(KILLER);
        markers.setNoMoreActions(KILLER, true);
        markers.setNoMoreActions(KILLER, false);

        // The next-attacker holder never changed, so unfinishing must hand its line back rather
        // than leaving the label bare until some later tick happens to move the baton.
        assertThat(plain(killerMarker.getContent())).isEqualTo("Suspect\nAlex\nNext to attack");
    }

    @Test
    @DisplayName("destroy forgets the finished actors, not only the markers")
    void destroyForgetsTheFinishedActors() {
        markers.setNoMoreActions(KILLER, true);
        markers.destroy();

        assertThat(killerMarker.destroyed()).isTrue();

        // Re-registering the same actor must start from a clean slate: leftover state would put a
        // 'No more actions' line on a label the moment anything re-rendered it.
        RecordingMarker rebuilt = new RecordingMarker(baseContent("Suspect", "Alex"));
        markers.addMarker(KILLER, rebuilt, rebuilt.getContent());
        markers.setNextAttacker(KILLER);

        assertThat(plain(rebuilt.getContent())).isEqualTo("Suspect\nAlex\nNext to attack");
    }

    /**
     * A marker that records every {@code setContent} it is handed, including one identical to what
     * it already shows. {@code MarkerImp} deliberately swallows those, which is exactly what must
     * not be relied upon here: the property under test is that the coordinator does not send.
     */
    private static final class RecordingMarker implements Marker {

        private final UUID uniqueIdentifier = UUID.randomUUID();
        private final List<Component> sentContents = new ArrayList<>();
        private final Set<UUID> viewers = new LinkedHashSet<>();
        private Component content;
        private boolean destroyed;

        private RecordingMarker(@NotNull Component initialContent) {
            this.content = initialContent;
        }

        private List<Component> sentContents() {
            return List.copyOf(sentContents);
        }

        private boolean destroyed() {
            return destroyed;
        }

        @Override
        public @NotNull UUID getUniqueIdentifier() {
            return uniqueIdentifier;
        }

        @Override
        public @NotNull Component getContent() {
            return content;
        }

        @Override
        public void setContent(@NotNull Component content) {
            sentContents.add(content);
            this.content = content;
        }

        @Override
        public double getScale() {
            return 1.0D;
        }

        @Override
        public @NotNull MarkerAnchor getAnchor() {
            return MarkerAnchor.entity(1234567);
        }

        @Override
        public void showTo(@NotNull Player viewer) {
            viewers.add(viewer.getUniqueId());
        }

        @Override
        public void refreshFor(@NotNull Player viewer) {
            viewers.add(viewer.getUniqueId());
        }

        @Override
        public void hideFrom(@NotNull Player viewer) {
            viewers.remove(viewer.getUniqueId());
        }

        @Override
        public @NotNull Collection<UUID> getViewers() {
            return List.copyOf(viewers);
        }

        @Override
        public void destroy() {
            destroyed = true;
            viewers.clear();
        }
    }
}
