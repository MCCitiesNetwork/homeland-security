package net.democracycraft.homelandSecurity.internal.command;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearchResolution;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearches;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit.AdminSearchMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.EnumParser;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@code /hs search} - the standalone case search, a menu with no arguments and a typed form
 * {@code /hs search <type> <player> [resolution]}.
 * <p>
 * It used to live under {@code /hs admin investigation search}, gated on the audit permission it
 * shared with the entry buttons. It now stands on its own node with its own permission
 * ({@link HomelandSecurityPermission#SEARCH}), so the lookup can be handed out without the admin
 * tools or the entry-level audit buttons.
 */
public record SearchCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String SEARCH = AdminSearchMenu.PERMISSION.getPermission();

    public SearchCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        return List.of(searchOpen(builder), searchTyped(builder));
    }

    private @NotNull Command<Source> searchOpen(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("search")
                .permission(SEARCH)
                .commandDescription(Description.of("Opens the case search menu"))
                .handler(this::executeSearchOpen)
                .build();
    }

    private void executeSearchOpen(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;
        CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY).ifPresent(admin ->
                AdminSearchMenu.open(plugin, admin, AdminInvestigationSearch.SUSPECT, AdminSearchResolution.DEFAULT));
    }

    private @NotNull Command<Source> searchTyped(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("search")
                .permission(SEARCH)
                .required("type", EnumParser.enumParser(AdminInvestigationSearch.class))
                // A plain string: the resolver behind it accepts a UUID, an offline name from the
                // server cache and a Mojang lookup, none of which Cloud's player parsers reach.
                .required("player", StringParser.stringParser(), CommandPlayers.onlineNames())
                .optional("resolution", EnumParser.enumParser(AdminSearchResolution.class))
                .commandDescription(Description.of("Searches cases by suspect, victim or detective, optionally only self-defence"))
                .handler(this::executeSearchTyped)
                .build();
    }

    private void executeSearchTyped(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        if (notReady(sender)) return;
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_CLUES_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return;
        }
        Player admin = asPlayer.get();
        AdminInvestigationSearch type = context.get("type");
        String playerArg = context.get("player");
        AdminSearchResolution resolution = context.<AdminSearchResolution>optional("resolution")
                .orElse(AdminSearchResolution.DEFAULT);
        AdminSearches.run(plugin, admin, MenuNavigator.Placement.ROOT, type, resolution, playerArg);
    }

    /**
     * The manager can still be loading when a command lands. Readiness can flip between argument
     * parsing and the handler running, so it is re-checked here.
     */
    private boolean notReady(@NotNull CommandSender sender) {
        if (plugin.isInvestigationManagerReady()) {
            return false;
        }
        Messages.send(sender, MessageKeys.INVESTIGATION_LOADING);
        return true;
    }
}
