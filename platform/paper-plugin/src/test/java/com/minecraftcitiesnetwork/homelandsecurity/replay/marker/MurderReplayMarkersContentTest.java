package com.minecraftcitiesnetwork.homelandsecurity.replay.marker;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.assertj.core.api.Assertions;


/**
 * The content seams of the murder replay's markers: how a configured template becomes a label,
 * and how a status line - 'Next to attack' or 'No more actions' - joins a role label inside one
 * text display.
 */
class MurderReplayMarkersContentTest {

    @Test
    @DisplayName("a MiniMessage template renders as markup")
    void templateRendersAsMarkup() {
        Component content = MurderReplayMarkers.renderTemplate("<red>Victim", MurderReplayMarkers.VICTIM_FALLBACK);

        Assertions.assertThat(content).isEqualTo(MiniMessage.miniMessage().deserialize("<red>Victim"));
    }

    @Test
    @DisplayName("a blank template falls back to the plain label, not to markup")
    void blankTemplateFallsBackToPlainLabel() {
        Component blank = MurderReplayMarkers.renderTemplate("", MurderReplayMarkers.SUSPECT_FALLBACK);
        Component whitespace = MurderReplayMarkers.renderTemplate("   ", MurderReplayMarkers.NEXT_ATTACKER_FALLBACK);

        Assertions.assertThat(blank).isEqualTo(Component.text("Suspect"));
        Assertions.assertThat(whitespace).isEqualTo(Component.text("Next to attack"));
    }

    @Test
    @DisplayName("a template without markup renders as its own plain text, not the fallback")
    void plainTemplateRendersAsItself() {
        Component content = MurderReplayMarkers.renderTemplate("Prime suspect", MurderReplayMarkers.SUSPECT_FALLBACK);

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(content)).isEqualTo("Prime suspect");
    }

    @Test
    @DisplayName("the name line renders its template with the name bound as plain text")
    void nameLineRendersItsTemplateWithTheNameBound() {
        Component rendered = MurderReplayMarkers.renderNameLine("<gray>%name%", "Steve");
        Component blankTemplate = MurderReplayMarkers.renderNameLine("", "Steve");
        // A nickname is player-authored text: markup inside it must render as literal characters.
        Component hostileName = MurderReplayMarkers.renderNameLine("<gray>%name%", "<red>Steve");

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(rendered)).isEqualTo("Steve");
        Assertions.assertThat(blankTemplate).isEqualTo(Component.text("Steve"));
        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(hostileName)).isEqualTo("<red>Steve");
    }

    @Test
    @DisplayName("the name line sits under the role label - the vanilla tag its mount hides")
    void nameLineSitsUnderTheRoleLabel() {
        Component baseContent = MurderReplayMarkers.withNameLine(
                Component.text("Victim"), Component.text("Steve"));

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(baseContent))
                .isEqualTo("Victim\nSteve");
    }

    @Test
    @DisplayName("a styled role label does not bleed its style into the name line")
    void roleStyleDoesNotBleedIntoTheNameLine() {
        // An appended child inherits its parent's style; the composition must keep the lines as
        // siblings so a red role never paints the name red. MiniMessage shows the inheritance.
        Component baseContent = MurderReplayMarkers.withNameLine(
                MiniMessage.miniMessage().deserialize("<red>Victim"), Component.text("Steve"));

        String markup = MiniMessage.miniMessage().serialize(baseContent);
        Assertions.assertThat(markup).contains("</red>");
        Assertions.assertThat(markup.substring(markup.indexOf("</red>"))).doesNotContain("<red>");
    }

    @Test
    @DisplayName("a status line joins under role and name, all in one component")
    void statusLineSitsUnderRoleAndName() {
        Component baseContent = MurderReplayMarkers.withNameLine(
                Component.text("Suspect"), Component.text("Alex"));
        Component threeLines = MurderReplayMarkers.withStatusLine(
                baseContent, Component.text("Next to attack"));

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(threeLines))
                .isEqualTo("Suspect\nAlex\nNext to attack");
    }

    @Test
    @DisplayName("the no-more-actions line renders from its template")
    void noMoreActionsLineRendersFromItsTemplate() {
        Component content = MurderReplayMarkers.renderTemplate(
                "<gray><i>No more actions</i>", MurderReplayMarkers.NO_MORE_ACTIONS_FALLBACK);

        Assertions.assertThat(content)
                .isEqualTo(MiniMessage.miniMessage().deserialize("<gray><i>No more actions</i>"));
    }

    @Test
    @DisplayName("a blank no-more-actions template falls back to the plain label")
    void blankNoMoreActionsTemplateFallsBackToPlainText() {
        Component blank = MurderReplayMarkers.renderTemplate("", MurderReplayMarkers.NO_MORE_ACTIONS_FALLBACK);
        Component whitespace = MurderReplayMarkers.renderTemplate("  ", MurderReplayMarkers.NO_MORE_ACTIONS_FALLBACK);

        Assertions.assertThat(blank).isEqualTo(Component.text("No more actions"));
        Assertions.assertThat(whitespace).isEqualTo(Component.text("No more actions"));
    }

    @Test
    @DisplayName("the no-more-actions line sits under role and name, in that order")
    void noMoreActionsLineSitsUnderRoleAndName() {
        Component baseContent = MurderReplayMarkers.withNameLine(
                Component.text("Suspect"), Component.text("Alex"));
        Component threeLines = MurderReplayMarkers.composeContent(
                baseContent,
                false,
                true,
                Component.text("Next to attack"),
                Component.text("No more actions"));

        Assertions.assertThat(PlainTextComponentSerializer.plainText().serialize(threeLines))
                .isEqualTo("Suspect\nAlex\nNo more actions");
    }

    @Test
    @DisplayName("a styled role label does not bleed its style into the status line either")
    void roleStyleDoesNotBleedIntoTheStatusLine() {
        // Same sibling rule as the name line: three lines under one styleless root, so the red
        // role label cannot paint the two lines below it.
        Component baseContent = MurderReplayMarkers.withNameLine(
                MiniMessage.miniMessage().deserialize("<red>Victim"), Component.text("Steve"));
        Component threeLines = MurderReplayMarkers.withStatusLine(
                baseContent, Component.text("No more actions"));

        String markup = MiniMessage.miniMessage().serialize(threeLines);
        Assertions.assertThat(markup).contains("</red>");
        Assertions.assertThat(markup.substring(markup.indexOf("</red>"))).doesNotContain("<red>");
    }

    @Nested
    @DisplayName("the two status lines are mutually exclusive")
    class StatusLinesAreMutuallyExclusive {

        private static final Component BASE_CONTENT = MurderReplayMarkers.withNameLine(
                Component.text("Suspect"), Component.text("Alex"));
        private static final Component NEXT_ATTACKER_LINE = Component.text("Next to attack");
        private static final Component NO_MORE_ACTIONS_LINE = Component.text("No more actions");

        private String compose(boolean nextToAttack, boolean noMoreActions) {
            return PlainTextComponentSerializer.plainText().serialize(MurderReplayMarkers.composeContent(
                    BASE_CONTENT, nextToAttack, noMoreActions, NEXT_ATTACKER_LINE, NO_MORE_ACTIONS_LINE));
        }

        @Test
        @DisplayName("neither flag leaves the base content alone")
        void neitherFlagLeavesTheBaseContentAlone() {
            Assertions.assertThat(compose(false, false)).isEqualTo("Suspect\nAlex");
        }

        @Test
        @DisplayName("next to attack alone shows only that line")
        void nextToAttackAloneShowsOnlyThatLine() {
            Assertions.assertThat(compose(true, false)).isEqualTo("Suspect\nAlex\nNext to attack");
        }

        @Test
        @DisplayName("both flags at once show the finished line only - a finished actor is not next")
        void bothFlagsShowTheFinishedLineOnly() {
            // The resolver should never claim both, but the label must be honest even if it does:
            // 'no more actions' is a statement about the rest of the replay, 'next to attack'
            // about one moment, so the moment is the one that must give way.
            Assertions.assertThat(compose(true, true)).isEqualTo("Suspect\nAlex\nNo more actions");
        }
    }
}
