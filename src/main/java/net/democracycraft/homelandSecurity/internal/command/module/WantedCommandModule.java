package net.democracycraft.homelandSecurity.internal.command.module;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedCreateMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedCreateMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.WantedListMenu;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The wanted list and the entries behind it.
 * <p>
 * Usage:
 * <ul>
 *   <li>{@code /hs wanted} - everyone currently wanted, highest level first</li>
 *   <li>{@code /hs wanted create <player>} - file a wanted entry by hand</li>
 * </ul>
 * Reachable as {@code /wanted} too, which forwards its arguments here.
 */
public class WantedCommandModule implements CommandModule {

    private static final String CREATE = "create";

    private final @NotNull HomelandSecurity plugin;

    public WantedCommandModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "wanted";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Shows the wanted list and files wanted entries");
    }

    @Override
    public int getMinArgs() {
        return 0;
    }

    @Override
    public @NotNull List<String> getPermissions() {
        // Any-of gate; creating is checked separately against its own node.
        return List.of(
                HomelandSecurityPermission.WANTED_VIEW.getPermission(),
                HomelandSecurityPermission.WANTED_CREATE.getPermission()
        );
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!HomelandSecurityPermission.WANTED_CREATE.has(sender)) {
            return List.of();
        }

        return switch (args.length) {
            case 1 -> CREATE.startsWith(args[0].toLowerCase(Locale.ROOT)) ? List.of(CREATE) : List.of();
            case 2 -> args[0].equalsIgnoreCase(CREATE) ? onlinePlayerNames(args[1]) : List.of();
            default -> List.of();
        };
    }

    private @NotNull List<String> onlinePlayerNames(@NotNull String partial) {
        String prefix = partial.toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .toList();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (!(sender instanceof Player viewer)) {
            sender.sendMessage(Component.text("Only players can use the wanted screens: they are dialogs.", NamedTextColor.RED));
            return false;
        }

        if (!plugin.isPlayerRecordManagerReady()) {
            sender.sendMessage(Component.text("Records are still loading. Please try again in a moment.", NamedTextColor.YELLOW));
            return false;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase(CREATE)) {
            return executeCreate(viewer, args);
        }

        if (!HomelandSecurityPermission.WANTED_VIEW.has(sender)) {
            sender.sendMessage(Component.text("You don't have permission to view the wanted list.", NamedTextColor.RED));
            return false;
        }

        WantedListMenu.open(viewer, plugin, 0);
        return true;
    }

    private boolean executeCreate(@NotNull Player officer, @NotNull String[] args) {
        if (!HomelandSecurityPermission.WANTED_CREATE.has(officer)) {
            officer.sendMessage(Component.text("You don't have permission to create wanted entries.", NamedTextColor.RED));
            return false;
        }

        if (args.length < 2) {
            officer.sendMessage(Component.text("Usage: /wanted create <player>", NamedTextColor.RED));
            return false;
        }

        String targetInput = args[1];
        PlayerTargetResolver.resolve(plugin, targetInput)
                .thenAccept(target -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!officer.isOnline()) {
                        return;
                    }
                    if (target == null) {
                        officer.sendMessage(Component.text("Player not found: " + targetInput, NamedTextColor.RED));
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
                    plugin.getServer().getScheduler().runTask(plugin, () -> officer.sendMessage(
                            Component.text("Failed to resolve " + targetInput + ": " + throwable.getMessage(), NamedTextColor.RED)));
                    return null;
                });

        return true;
    }
}
