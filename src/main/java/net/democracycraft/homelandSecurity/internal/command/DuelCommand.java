package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.Duel;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.CombatState;
import net.democracycraft.homelandSecurity.internal.service.DuelManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /duel}, also reachable as {@code /hs duel} - two players agreeing to fight, so a kill
 * between them opens no case.
 * <p>
 * Bare {@code /duel} reports the player's duel; {@code /duel <player>} challenges somebody;
 * {@code accept}, {@code decline} and {@code end} do what they say.
 *
 * <h2>Not while fighting</h2>
 * A duel cannot start or end while either player is in a fight, for the reason consent cannot
 * change mid-fight: starting one would erase the case for a fight already underway, and ending one
 * would spring a case on somebody mid-swing. The state a fight starts under is the state it is
 * judged by. Running out is the one ending nobody chooses, which is why both players are warned
 * before it.
 */
public final class DuelCommand implements HomelandSecurityCommandBean {

    private static final String TARGET = "player";

    private final @NotNull HomelandSecurity plugin;

    public DuelCommand(@NotNull HomelandSecurity plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return build(builder.literal("duel"));
    }

    /**
     * The same commands under the top-level {@code /duel} name, built by the same method as the
     * subcommands, so the short name and the long one cannot drift apart.
     */
    public @NotNull List<Command<? extends Source>> shortcutCommands(@NotNull CommandManager<Source> manager) {
        return build(manager.commandBuilder("duel"));
    }

    private @NotNull List<Command<? extends Source>> build(@NotNull Command.Builder<Source> root) {
        Command.Builder<Source> duel = root.permission(HomelandSecurityPermission.DUEL.getPermission());

        return List.of(
                duel
                        .optional(TARGET, StringParser.stringParser(), CommandPlayers.onlineNames())
                        .commandDescription(Description.of("Challenge an online player to a duel, or show your duel"))
                        .handler(this::challengeOrStatus)
                        .build(),
                duel.literal("accept")
                        .required(TARGET, StringParser.stringParser(), CommandPlayers.onlineNames())
                        .commandDescription(Description.of("Accept a player's duel challenge"))
                        .handler(this::accept)
                        .build(),
                duel.literal("decline")
                        .required(TARGET, StringParser.stringParser(), CommandPlayers.onlineNames())
                        .commandDescription(Description.of("Decline a player's duel challenge"))
                        .handler(this::decline)
                        .build(),
                duel.literal("end")
                        .commandDescription(Description.of("End your duel: a kill between you is a crime again"))
                        .handler(this::end)
                        .build()
        );
    }

    private void challengeOrStatus(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player == null) {
            return;
        }

        String targetName = context.<String>optional(TARGET).orElse(null);
        if (targetName == null) {
            status(player);
            return;
        }

        Player target = online(player, targetName);
        if (target == null) {
            return;
        }
        if (target.equals(player)) {
            Messages.send(player, MessageKeys.DUEL_SELF);
            return;
        }
        if (freeToDuel(player, target)) {
            duels().challenge(player, target);
        }
    }

    private void accept(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        Player challenger = player == null ? null : online(player, context.get(TARGET));
        if (challenger == null) {
            return;
        }
        // Asked first, so somebody with nothing to accept hears that rather than why they couldn't.
        if (!duels().hasChallenge(challenger.getUniqueId(), player.getUniqueId())) {
            noChallenge(player, challenger);
            return;
        }
        // Checked again here, not only when the challenge went out: either of them may have started
        // a fight or another duel since.
        if (freeToDuel(player, challenger)) {
            duels().accept(player, challenger);
        }
    }

    private void decline(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        Player challenger = player == null ? null : online(player, context.get(TARGET));
        if (challenger != null && !duels().decline(player, challenger)) {
            noChallenge(player, challenger);
        }
    }

    private void end(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player == null) {
            return;
        }
        if (duels().duelOf(player.getUniqueId()).isEmpty()) {
            Messages.send(player, MessageKeys.DUEL_NOT_DUELLING);
            return;
        }
        if (inCombat(player)) {
            Messages.send(player, MessageKeys.DUEL_IN_COMBAT);
            return;
        }
        duels().end(player);
    }

    private void status(@NotNull Player player) {
        Optional<Duel> duel = duels().duelOf(player.getUniqueId());
        if (duel.isEmpty()) {
            Messages.send(player, MessageKeys.DUEL_STATUS_NONE);
            return;
        }
        Messages.send(player, MessageKeys.DUEL_STATUS_DUELLING,
                Messages.value("player", PlayerNames.displayName(duel.get().opponentOf(player.getUniqueId()))),
                Messages.value("time", DurationUtil.format(duels().remainingMillis(duel.get()))));
    }

    /** Neither player is in a duel or a fight; when one is, the player asking is told which. */
    private boolean freeToDuel(@NotNull Player player, @NotNull Player other) {
        return free(player, player, MessageKeys.DUEL_ALREADY_DUELLING, MessageKeys.DUEL_IN_COMBAT)
                && free(player, other, MessageKeys.DUEL_TARGET_DUELLING, MessageKeys.DUEL_TARGET_IN_COMBAT);
    }

    private boolean free(@NotNull Player asking, @NotNull Player who, @NotNull String duellingKey, @NotNull String inCombatKey) {
        String refusal = duels().duelOf(who.getUniqueId()).isPresent() ? duellingKey
                : inCombat(who) ? inCombatKey
                : null;
        if (refusal == null) {
            return true;
        }
        Messages.send(asking, refusal, Messages.value("player", PlayerNames.displayName(who.getUniqueId())));
        return false;
    }

    private void noChallenge(@NotNull Player player, @NotNull Player challenger) {
        Messages.send(player, MessageKeys.DUEL_NO_CHALLENGE,
                Messages.value("player", PlayerNames.displayName(challenger.getUniqueId())));
    }

    private boolean inCombat(@NotNull Player player) {
        return CombatState.isInCombat(plugin.getFightManager(), plugin.getServer(), player.getUniqueId());
    }

    private static @Nullable Player player(@NotNull CommandContext<Source> context) {
        return CommandPlayers.playerOrTell(context.sender().source(), MessageKeys.DUEL_PLAYERS_ONLY);
    }

    private static @Nullable Player online(@NotNull Player asking, @NotNull String name) {
        return CommandPlayers.onlineOrTell(asking, name, MessageKeys.DUEL_TARGET_OFFLINE);
    }

    private @NotNull DuelManager duels() {
        return plugin.getDuelManager();
    }
}
