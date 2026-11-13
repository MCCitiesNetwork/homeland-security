package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelActions;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.investigation.fight.CombatState;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel.DuelChallengeMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel.IncomingDuelMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel.DuelScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.service.DuelManager;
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
 * Bare {@code /duel} opens the challenge form; {@code /duel <player>} challenges somebody, and
 * shows them the incoming challenge; {@code accept}, {@code decline} and {@code end} do what they
 * say. The form and the incoming screen call the same {@link DuelActions} as these commands.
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
        Command.Builder<Source> duel = root.permission(DuelChallengeMenu.PERMISSION.getPermission());

        return List.of(
                duel
                        .optional(TARGET, StringParser.stringParser(), CommandPlayers.onlineNames())
                        .commandDescription(Description.of("Challenge an online player to a duel, or open the challenge form"))
                        .handler(this::challengeOrForm)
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
                duel.literal("view")
                        .required(TARGET, StringParser.stringParser(), CommandPlayers.onlineNames())
                        .commandDescription(Description.of("Open the screen for a player's duel challenge"))
                        .handler(this::view)
                        .build(),
                duel.literal("end")
                        .commandDescription(Description.of("End your duel: a kill between you is a crime again"))
                        .handler(this::end)
                        .build()
        );
    }

    private void challengeOrForm(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player == null) {
            return;
        }

        String targetName = context.<String>optional(TARGET).orElse(null);
        if (targetName == null) {
            DuelChallengeMenu.open(player, plugin, MenuNavigator.Placement.ROOT);
            return;
        }
        tell(player, actions().challenge(player, targetName));
    }

    private void accept(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player != null) {
            tell(player, actions().accept(player, context.get(TARGET)));
        }
    }

    private void decline(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player != null) {
            tell(player, actions().decline(player, context.get(TARGET)));
        }
    }

    /** Opens the incoming-duel screen, from the [View] link in the challenge message. */
    private void view(@NotNull CommandContext<Source> context) {
        Player player = player(context);
        if (player == null) {
            return;
        }
        String challengerName = context.get(TARGET);
        Optional<Player> named = CommandPlayers.onlineOrTell(player, challengerName, MessageKeys.DUEL_NO_CHALLENGE);
        if (named.isEmpty()) {
            return;
        }
        Player challenger = named.get();
        if (!plugin.getDuelManager().hasChallenge(challenger.getUniqueId(), player.getUniqueId())) {
            Messages.send(player, MessageKeys.DUEL_NO_CHALLENGE, Messages.value("player", challengerName));
            return;
        }
        IncomingDuelMenu.openRoot(player, plugin, challenger);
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

    /** Tells the player why an action did not happen, when it did not. */
    private static void tell(@NotNull Player player, @NotNull Optional<DuelActions.Refused> refused) {
        refused.ifPresent(why -> Messages.send(player, why.reason().messageKey(),
                Messages.value("player", why.playerName())));
    }

    private boolean inCombat(@NotNull Player player) {
        return CombatState.isInCombat(plugin.getFightManager(), plugin.getServer(), player.getUniqueId());
    }

    private static @Nullable Player player(@NotNull CommandContext<Source> context) {
        return CommandPlayers.playerOrTell(context.sender().source(), MessageKeys.DUEL_PLAYERS_ONLY).orElse(null);
    }

    private @NotNull DuelActions actions() {
        return DuelScreens.actions(plugin);
    }

    private @NotNull DuelManager duels() {
        return plugin.getDuelManager();
    }
}
