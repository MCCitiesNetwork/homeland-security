package com.minecraftcitiesnetwork.homelandsecurity.settings;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.CombatState;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * {@code /consent}, also reachable as {@code /hs consent} - whether the player's own death is
 * treated as a crime.
 * <p>
 * With consent on, dying opens no case: no scene, no clues, no search, and nobody charged for it.
 * It is the player's own choice about their own death, so {@code on} and {@code off} take no target
 * argument and no permission gates them - consenting on somebody else's behalf is the one thing
 * consent cannot mean.
 *
 * <h2>Three forms, not a toggle</h2>
 * Bare {@code /consent} reports the current state and changes nothing; {@code on} and {@code off}
 * set it. A bare toggle would be shorter, but a mistyped or repeated command would silently flip a
 * player into having consented, and finding that out costs them a case they wanted opened.
 *
 * <h2>Checking somebody else</h2>
 * The status form alone takes an optional online player name, open to everyone: deciding whether
 * killing somebody opens a case is exactly the thing worth knowing before a fight starts, and
 * unlike a police or criminal record, there is nothing about it worth gating. Lookup is online-only
 * - this answers "is it safe to fight them right now", not a historical record - so an offline name
 * reads as not found rather than falling back to the profile cache.
 *
 * <h2>Not while fighting</h2>
 * Both {@code on} and {@code off} are refused mid-fight, and for opposite reasons: turning it on
 * would erase the case for a fight already underway, and turning it off would spring one on
 * somebody who started swinging at a consenting player. The state a fight starts under is the
 * state it is judged by.
 */
public final class ConsentCommand {

    private static final @NotNull String TARGET = "player";

    /** What a bare {@code /consent} does, which is also what the server's {@code /help} says of it. */
    private static final @NotNull String STATUS_DESCRIPTION = "Show whether you or another online player have consented to being killed";

    private ConsentCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull SettingsHost plugin) {
        LiteralArgumentBuilder<CommandSourceStack> consent = Commands.literal("consent");
        addTo(consent, plugin);
        commands.hs().then(consent);
        // The same three commands under the top-level /consent name, on the very handlers the
        // subcommands run, so the short name and the long one cannot drift apart.
        addTo(commands.root("consent", STATUS_DESCRIPTION), plugin);

        commands.help("/hs consent [player]", STATUS_DESCRIPTION).playersOnly();
        commands.help("/hs consent on", "Consent to being killed: your death opens no case").playersOnly();
        commands.help("/hs consent off", "Withdraw consent: your death opens a case again").playersOnly();
    }

    private static void addTo(@NotNull LiteralArgumentBuilder<CommandSourceStack> consent, @NotNull SettingsHost plugin) {
        Command<CommandSourceStack> status = context -> status(plugin, context);
        consent.executes(status)
                .then(Commands.argument(TARGET, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNames())
                        .executes(status))
                .then(Commands.literal("on").executes(context -> set(plugin, context, true)))
                .then(Commands.literal("off").executes(context -> set(plugin, context, false)));
    }

    private static int status(@NotNull SettingsHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.CONSENT_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        Optional<String> targetName = CommandArguments.optionalString(context, TARGET);
        Optional<Player> named = targetName.isEmpty()
                ? Optional.of(player)
                : CommandPlayers.onlineOrTell(player, targetName.orElseThrow(), MessageKeys.CONSENT_TARGET_OFFLINE);
        if (named.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player target = named.get();

        boolean consented = plugin.killConsentManager().hasConsented(target.getUniqueId());
        if (target.equals(player)) {
            Messages.send(player, consented ? MessageKeys.CONSENT_STATUS_ON : MessageKeys.CONSENT_STATUS_OFF);
        } else {
            Messages.send(player, consented ? MessageKeys.CONSENT_STATUS_ON_OTHER : MessageKeys.CONSENT_STATUS_OFF_OTHER,
                    Messages.value("player", target.getName()));
        }
        return Command.SINGLE_SUCCESS;
    }

    private static int set(@NotNull SettingsHost plugin, @NotNull CommandContext<CommandSourceStack> context, boolean on) {
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(CommandArguments.sender(context), MessageKeys.CONSENT_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player player = asPlayer.get();

        if (CombatState.isInCombat(plugin.fightManager(), plugin.fightLimits(), plugin.plugin().getServer(), player.getUniqueId())) {
            Messages.send(player, MessageKeys.CONSENT_IN_COMBAT);
            return Command.SINGLE_SUCCESS;
        }

        plugin.killConsentManager().setConsenting(player, on);
        // Confirms the state either way: repeating the command is an idempotent no-op, not an error.
        Messages.send(player, on ? MessageKeys.CONSENT_ON : MessageKeys.CONSENT_OFF);
        return Command.SINGLE_SUCCESS;
    }
}
