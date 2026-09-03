package net.democracycraft.homelandSecurity.internal.command;

import org.incendo.cloud.Command;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * One command, or one family of them, described declaratively.
 * <p>
 * The old command layer answered two questions separately: {@code execute} did the work and
 * {@code getCompletions} guessed, from a flat string array, what the player might be typing. The
 * two drifted - a completion could offer an argument the executor rejected - and neither knew the
 * shape of the command it belonged to.
 * <p>
 * A bean describes the shape once. Cloud derives parsing, completion, permission checks and help
 * from the same declaration, so an argument that completes is an argument that parses.
 *
 * @see <a href="https://cloud.incendo.org/">Cloud</a>, the same framework Realty registers with
 */
public interface HomelandSecurityCommandBean {

    /**
     * @param builder the root {@code /homelandsecurity} builder, already carrying the aliases
     * @return every command this bean contributes
     */
    @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder);

    /** A bean contributing exactly one command. */
    interface Single extends HomelandSecurityCommandBean {

        @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder);

        @Override
        default @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
            return List.of(command(builder));
        }
    }
}
