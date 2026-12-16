package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminInvestigationSearch;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminSearchMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminSearchResolution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.search.AdminSearches;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /hs search} - the standalone case search, a menu with no arguments and a typed form
 * {@code /hs search <type> <player> [resolution]}.
 * <p>
 * It used to live under {@code /hs admin investigation search}, gated on the audit permission it
 * shared with the entry buttons. It now stands on its own node with its own permission
 * ({@link HomelandSecurityPermission#SEARCH}), so the lookup can be handed out without the admin
 * tools or the entry-level audit buttons.
 */
public final class SearchCommand {

    private static final @NotNull String TYPE = "type";
    private static final @NotNull String PLAYER = "player";
    private static final @NotNull String RESOLUTION = "resolution";

    private SearchCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        Command<CommandSourceStack> typed = context -> executeSearchTyped(plugin, context);
        commands.hs().then(Commands.literal("search")
                .requires(CommandGates.anyOf(AdminSearchMenu.PERMISSION))
                .executes(context -> executeSearchOpen(plugin, context))
                .then(CommandArguments.enumNode(TYPE, AdminInvestigationSearch.class)
                        // A plain string: the resolver behind it accepts a UUID, an offline name from the
                        // server cache and a Mojang lookup, none of which a player argument reaches.
                        .then(Commands.argument(PLAYER, StringArgumentType.word())
                                .suggests(CommandPlayers.onlineNames())
                                .executes(typed)
                                .then(CommandArguments.enumNode(RESOLUTION, AdminSearchResolution.class)
                                        .executes(typed)))));
        commands.help("/hs search", "Opens the case search menu", AdminSearchMenu.PERMISSION).playersOnly();
        commands.help("/hs search <type> <player> [resolution]",
                "Searches cases by suspect, victim or detective, optionally only self-defence",
                AdminSearchMenu.PERMISSION).playersOnly();
    }

    private static int executeSearchOpen(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;
        CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY).ifPresent(admin ->
                AdminSearchMenu.open(plugin.investigationHost(), admin, AdminInvestigationSearch.SUSPECT, AdminSearchResolution.DEFAULT));
        return Command.SINGLE_SUCCESS;
    }

    private static int executeSearchTyped(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<AdminInvestigationSearch> type = CommandArguments.enumOrTell(context, TYPE, AdminInvestigationSearch.class);
        if (type.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        AdminSearchResolution resolution = AdminSearchResolution.DEFAULT;
        if (CommandArguments.has(context, RESOLUTION)) {
            Optional<AdminSearchResolution> typedResolution =
                    CommandArguments.enumOrTell(context, RESOLUTION, AdminSearchResolution.class);
            if (typedResolution.isEmpty()) {
                return Command.SINGLE_SUCCESS;
            }
            resolution = typedResolution.get();
        }
        if (notReady(plugin, sender)) return Command.SINGLE_SUCCESS;
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player admin = asPlayer.get();
        String playerArg = CommandArguments.string(context, PLAYER);
        AdminSearches.run(plugin.investigationHost(), admin, MenuNavigator.Placement.ROOT, type.get(), resolution, playerArg);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * The manager can still be loading when a command lands. Readiness can flip between argument
     * parsing and the handler running, so it is re-checked here.
     */
    private static boolean notReady(@NotNull AdminHost plugin, @NotNull CommandSender sender) {
        if (plugin.isInvestigationManagerReady()) {
            return false;
        }
        Messages.send(sender, MessageKeys.INVESTIGATION_LOADING);
        return true;
    }
}
