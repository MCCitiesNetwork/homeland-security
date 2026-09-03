package net.democracycraft.homelandSecurity.internal.command;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedCreateMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedCreateMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedBoardMenu;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.CommandManager;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.parser.standard.StringParser;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.permission.Permission;
import org.incendo.cloud.suggestion.SuggestionProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * The wanted list and the entries behind it.
 * <ul>
 *   <li>{@code /hs wanted} - everyone currently wanted, highest level first</li>
 *   <li>{@code /hs wanted create <player>} - file a wanted entry by hand</li>
 * </ul>
 */
public record WantedCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean {

    private static final String TARGET = "player";

    /**
     * The any-of gate the old module declared. Viewing and creating are checked separately against
     * their own nodes, because each denial has its own message to explain itself with.
     */
    private static final Permission WANTED = Permission.anyOf(
            Permission.permission(HomelandSecurityPermission.WANTED_VIEW.getPermission()),
            Permission.permission(HomelandSecurityPermission.WANTED_CREATE.getPermission()));

    public WantedCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull List<Command<? extends Source>> commands(@NotNull Command.Builder<Source> builder) {
        Command<Source> list = builder
                .literal("wanted")
                .commandDescription(Description.of("Shows everyone currently wanted"))
                .permission(WANTED)
                .handler(this::executeList)
                .build();

        Command<Source> create = builder
                .literal("wanted")
                .literal("create")
                // A name, not an online player: the resolver behind it accepts UUIDs and accounts
                // that have never joined this server, so an officer can file on someone offline.
                .required(TARGET, StringParser.stringParser(), createSuggestions())
                .commandDescription(Description.of("Files a wanted entry against a player"))
                .permission(WANTED)
                .handler(this::executeCreate)
                .build();

        return List.of(list, create);
    }

    /**
     * {@code /wanted} and {@code /wanted create <player>}, the standalone forms.
     * <p>
     * A root of its own rather than an alias, so it needs the manager the tree is registered with
     * rather than the {@code /hs} builder every other bean receives. Both run the same handlers as
     * the subcommands: a shortcut that reimplements what it points at drifts from it.
     *
     * @param manager the manager these commands will be registered with
     */
    public @NotNull List<Command<? extends Source>> shortcutCommands(@NotNull CommandManager<Source> manager) {
        return List.of(
                manager.commandBuilder("wanted")
                        .commandDescription(Description.of("Shows everyone currently wanted"))
                        .permission(WANTED)
                        .handler(this::executeList)
                        .build(),
                manager.commandBuilder("wanted")
                        .literal("create")
                        .required(TARGET, StringParser.stringParser(), createSuggestions())
                        .commandDescription(Description.of("Files a wanted entry against a player"))
                        .permission(WANTED)
                        .handler(this::executeCreate)
                        .build()
        );
    }

    /** Online names, but only for senders who may actually file an entry. */
    private @NotNull SuggestionProvider<Source> createSuggestions() {
        return SuggestionProvider.blockingStrings((context, input) -> {
            if (!HomelandSecurityPermission.WANTED_CREATE.has(context.sender().source())) {
                return List.of();
            }

            String prefix = input.peekString().toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        });
    }

    private void executeList(@NotNull CommandContext<Source> context) {
        Player viewer = viewer(context);
        if (viewer == null) {
            return;
        }

        if (!HomelandSecurityPermission.WANTED_VIEW.has(viewer)) {
            Messages.send(viewer, MessageKeys.WANTED_LIST_NO_PERMISSION);
            return;
        }

        WantedBoardMenu.open(viewer, plugin);
    }

    private void executeCreate(@NotNull CommandContext<Source> context) {
        Player officer = viewer(context);
        if (officer == null) {
            return;
        }

        if (!HomelandSecurityPermission.WANTED_CREATE.has(officer)) {
            Messages.send(officer, MessageKeys.WANTED_CREATE_NO_PERMISSION);
            return;
        }

        String targetInput = context.get(TARGET);
        PlayerTargetResolver.resolve(plugin, targetInput)
                .thenAccept(target -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!officer.isOnline()) {
                        return;
                    }
                    if (target == null) {
                        Messages.send(officer, MessageKeys.COMMON_PLAYER_NOT_FOUND, Messages.value("player", targetInput));
                        return;
                    }

                    WantedCreateMenuConfig config = new WantedCreateMenuConfig(
                            plugin.getWantedCreateMenuConfig(),
                            Map.of(
                                    "%player_name%", target.name(),
                                    "%officer_name%", officer.getName()
                            )
                    );

                    Dialog dialog = DialogFactory.create(
                            new WantedCreateMenu(plugin, target.uniqueIdentifier(), target.name(), config));

                    if (dialog != null) {
                        officer.showDialog(dialog);
                    }
                }))
                .exceptionally(throwable -> {
                    plugin.getServer().getScheduler().runTask(plugin, () -> Messages.send(officer, MessageKeys.WANTED_RESOLVE_FAILED,
                            Messages.value("player", targetInput),
                            Messages.value("error", throwable.getMessage())));
                    return null;
                });
    }

    /**
     * The player behind the command, or null once the reason they cannot have one has been sent.
     * Both branches end in a dialog, and the record store both read from may still be loading.
     */
    private @Nullable Player viewer(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        if (!(sender instanceof Player player)) {
            Messages.send(sender, MessageKeys.WANTED_PLAYERS_ONLY);
            return null;
        }
        if (!plugin.isPlayerRecordManagerReady()) {
            Messages.send(sender, MessageKeys.WANTED_RECORDS_LOADING);
            return null;
        }
        return player;
    }
}
