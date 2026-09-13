package net.democracycraft.homelandSecurity.internal.util.pathfinding;

import de.bsommerfeld.pathetic.api.wrapper.PathPosition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static net.democracycraft.homelandSecurity.internal.util.pathfinding.WalkableGrid.FLOOR_Y;
import static net.democracycraft.homelandSecurity.internal.util.pathfinding.WalkableGrid.position;
import static org.assertj.core.api.Assertions.assertThat;

/** The step rule on its own: which single moves a player's body has, and which only a point has. */
class PlayerStepRuleTest {

    /**
     * The pinch. Two walls meet at a corner and touch nowhere else, so (1,1) and (2,2) are diagonally
     * adjacent with both cells between them blocked. A point slips through; a player does not.
     */
    private static final WalkableGrid PINCH = new WalkableGrid(
            "....",
            "..#.",
            ".#..",
            "....");

    @Test
    @DisplayName("a diagonal squeeze between two blocked cells is refused")
    void diagonalSqueezeIsRefused() {
        // From (1,1) to (2,2): the cells beside it, (2,1) and (1,2), are both walls.
        assertThat(PlayerStepRule.permits(position(1, 1), position(2, 2), PINCH))
                .as("""
                        Both cells flanking this diagonal are blocked, so a player - who is wider \
                        than a point - cannot pass. The 26-cell neighbour strategy offers the move \
                        anyway, and accepting it is how a clue ends up behind a wall while the \
                        check calls it reachable.""")
                .isFalse();
    }

    @Test
    @DisplayName("the destination alone would accept the squeeze")
    void theDestinationAloneWouldAcceptTheSqueeze() {
        // What the replay pathfinder's only validator asks, and why it is not enough here: the cell
        // the step lands in is perfectly standable. The move is wrong, not the destination.
        assertThat(PINCH.getNavigationPoint(position(2, 2)).isTraversable()).isTrue();
    }

    @Test
    @DisplayName("a diagonal with one cell open beside it is still refused")
    void aDiagonalWithOneCellOpenIsStillRefused() {
        WalkableGrid halfOpen = new WalkableGrid(
                "....",
                "..#.",
                "....",
                "....");
        // From (1,1) to (2,2): (1,2) is open but (2,1) is a wall. One shoulder still hits it.
        assertThat(PlayerStepRule.permits(position(1, 1), position(2, 2), halfOpen)).isFalse();
    }

    @Test
    @DisplayName("a diagonal across open ground is allowed")
    void aDiagonalAcrossOpenGroundIsAllowed() {
        WalkableGrid open = new WalkableGrid(
                "....",
                "....",
                "....",
                "....");
        assertThat(PlayerStepRule.permits(position(1, 1), position(2, 2), open)).isTrue();
    }

    @Test
    @DisplayName("a straight step past a wall is allowed")
    void aStraightStepPastAWallIsAllowed() {
        // Nothing about a wall to the side stops a step straight ahead; only the corner cut does.
        assertThat(PlayerStepRule.permits(position(1, 1), position(1, 0), PINCH)).isTrue();
    }

    @Test
    @DisplayName("the start of a search is judged as a cell, not as a step")
    void theStartOfASearchIsJudgedAsACell() {
        // The engine evaluates the start node with no previous position. It is standable, so it is
        // valid; a rule that read a step there would refuse every search outright.
        assertThat(PlayerStepRule.permits(null, position(0, 0), PINCH)).isTrue();
        assertThat(PlayerStepRule.permits(null, position(2, 2), PINCH)).isTrue();
    }

    @Test
    @DisplayName("a step into a wall is refused wherever it comes from")
    void aStepIntoAWallIsRefused() {
        assertThat(PlayerStepRule.permits(position(2, 0), position(2, 1), PINCH)).isFalse();
        assertThat(PlayerStepRule.permits(null, position(2, 1), PINCH)).isFalse();
    }

    @Test
    @DisplayName("a climb of more than one block is refused")
    void aClimbOfMoreThanOneBlockIsRefused() {
        // Nothing in a walkable world can be two blocks up in one step, and the rule says so rather
        // than trusting the neighbour strategy never to offer it.
        WalkableGrid open = new WalkableGrid("..", "..");
        assertThat(PlayerStepRule.permits(
                PathPosition.of(0, FLOOR_Y - 2, 0), position(0, 0), open)).isFalse();
    }

    @Test
    @DisplayName("a corner that rises at the same time is refused")
    void aCornerThatRisesIsRefused() {
        // A player climbs one axis at a time. Spelling the move out as two steps is what makes the
        // question 'which cells are beside this diagonal' answerable at all.
        WalkableGrid open = new WalkableGrid("..", "..");
        assertThat(PlayerStepRule.permits(
                PathPosition.of(0, FLOOR_Y - 1, 0), position(1, 1), open)).isFalse();
    }

    @Test
    @DisplayName("a step up along one axis is allowed, so stairs stay walkable")
    void aStepUpAlongOneAxisIsAllowed() {
        // Under this walkability model a purely vertical move can never be valid - the cell above
        // needs solid ground exactly where the cell below needs empty space - so refusing the
        // diagonal step up would make every staircase in the game unreachable.
        WalkableGrid open = new WalkableGrid("..", "..");
        assertThat(PlayerStepRule.permits(
                PathPosition.of(0, FLOOR_Y - 1, 0), position(1, 0), open)).isTrue();
    }
}
