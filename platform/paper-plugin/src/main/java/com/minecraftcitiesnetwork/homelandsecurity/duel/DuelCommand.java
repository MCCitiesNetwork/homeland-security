package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.CombatState;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
public final class DuelCommand {

    private static final @NotNull String TARGET = "player";

    /** What a bare {@code /duel} does, which is also what the server's {@code /help} says of it. */
    private static final @NotNull String CHALLENGE_DESCRIPTION = "Challenge an online player to a duel, or open the challenge form";

    private DuelCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull DuelHost plugin) {
        LiteralArgumentBuilder<CommandSourceStack> duel = Commands.literal("duel");
        addTo(duel, plugin);
        commands.hs().then(duel);
        // The same commands under the top-level /duel name, built by the same method as the
        // subcommands, so the short name and the long one cannot drift apart.
        addTo(commands.root("duel", CHALLENGE_DESCRIPTION), plugin);

        HomelandSecurityPermission permission = DuelChallengeMenu.PERMISSION;
        commands.help("/hs duel [player]", CHALLENGE_DESCRIPTION, permission).playersOnly();
        commands.help("/hs duel accept <player>", "Accept a player's duel challenge", permission).playersOnly();
        commands.help("/hs duel decline <player>", "Decline a player's duel challenge", permission).playersOnly();
        commands.help("/hs duel view <player>", "Open the screen for a player's duel challenge", permission).playersOnly();
        commands.help("/hs duel end", "End your duel: a kill between you is a crime again", permission).playersOnly();
    }

    private static void addTo(@NotNull LiteralArgumentBuilder<CommandSourceStack> duel, @NotNull DuelHost plugin) {
        Command<CommandSourceStack> challengeOrForm = context -> challengeOrForm(plugin, context);
        duel.requires(CommandGates.anyOf(DuelChallengeMenu.PERMISSION))
                .executes(challengeOrForm)
                .then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNames())
                        .executes(challengeOrForm))
                .then(Commands.literal("accept")
                        .then(Commands.argument(TARGET, StringArgumentType.word())
                                .suggests(CommandPlayers.onlineNames())
                                .executes(context -> accept(plugin, context))))
                .then(Commands.literal("decline")
                        .then(Commands.argument(TARGET, StringArgumentType.word())
                                .suggests(CommandPlayers.onlineNames())
                                .executes(context -> decline(plugin, context))))
                .then(Commands.literal("view")
                        .then(Commands.argument(TARGET, StringArgumentType.word())
                                .suggests(CommandPlayers.onlineNames())
                                .executes(context -> view(plugin, context))))
                .then(Commands.literal("end")
                        .executes(context -> end(plugin, context)));
    }

    private static int challengeOrForm(@NotNull DuelHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> sender = player(context);
        if (sender.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = sender.orElseThrow();

        Optional<String> targetName = CommandArguments.optionalString(context, TARGET);
        if (targetName.isEmpty()) {
            DuelChallengeMenu.open(player, plugin, MenuNavigator.Placement.ROOT);
            return Command.SINGLE_SUCCESS;
        }
        tell(player, actions(plugin).challenge(player, targetName.orElseThrow()));
        return Command.SINGLE_SUCCESS;
    }

    private static int accept(@NotNull DuelHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        player(context).ifPresent(player -> tell(player, actions(plugin).accept(player, CommandArguments.string(context, TARGET))));
        return Command.SINGLE_SUCCESS;
    }

    private static int decline(@NotNull DuelHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        player(context).ifPresent(player -> tell(player, actions(plugin).decline(player, CommandArguments.string(context, TARGET))));
        return Command.SINGLE_SUCCESS;
    }

    /** Opens the incoming-duel screen, from the [View] link in the challenge message. */
    private static int view(@NotNull DuelHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> sender = player(context);
        if (sender.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = sender.orElseThrow();
        String challengerName = CommandArguments.string(context, TARGET);
        Optional<Player> named = CommandPlayers.onlineOrTell(player, challengerName, MessageKeys.DUEL_NO_CHALLENGE);
        if (named.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player challenger = named.get();
        if (!plugin.duelManager().hasChallenge(challenger.getUniqueId(), player.getUniqueId())) {
            Messages.send(player, MessageKeys.DUEL_NO_CHALLENGE, Messages.value("player", challengerName));
            return Command.SINGLE_SUCCESS;
        }
        IncomingDuelMenu.openRoot(player, plugin, challenger);
        return Command.SINGLE_SUCCESS;
    }

    private static int end(@NotNull DuelHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> sender = player(context);
        if (sender.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = sender.orElseThrow();
        if (duels(plugin).duelOf(player.getUniqueId()).isEmpty()) {
            Messages.send(player, MessageKeys.DUEL_NOT_DUELLING);
            return Command.SINGLE_SUCCESS;
        }
        if (inCombat(plugin, player)) {
            Messages.send(player, MessageKeys.DUEL_IN_COMBAT);
            return Command.SINGLE_SUCCESS;
        }
        duels(plugin).end(player);
        return Command.SINGLE_SUCCESS;
    }

    /** Tells the player why an action did not happen, when it did not. */
    private static void tell(@NotNull Player player, @NotNull Optional<DuelActions.Refused> refused) {
        refused.ifPresent(why -> Messages.send(player, why.reason().messageKey(),
                Messages.value("player", why.playerName())));
    }

    private static boolean inCombat(@NotNull DuelHost plugin, @NotNull Player player) {
        return CombatState.isInCombat(plugin.fightManager(), plugin.fightLimits(), plugin.plugin().getServer(), player.getUniqueId());
    }

    private static @NotNull Optional<Player> player(@NotNull CommandContext<CommandSourceStack> context) {
        return CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.DUEL_PLAYERS_ONLY);
    }

    private static @NotNull DuelActions actions(@NotNull DuelHost plugin) {
        return DuelScreens.actions(plugin);
    }

    private static @NotNull DuelManager duels(@NotNull DuelHost plugin) {
        return plugin.duelManager();
    }
}
