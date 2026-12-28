package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandPlayers;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * {@code /hs admin jail <player>} - jails a player as staff.
 * <p>
 * Opens the same two screens an officer gets - the jail list, then the jailing dialog with the
 * reason and the sentence - but reached directly instead of through an arrest. That skips the two
 * gates the normal route imposes: the target does not have to be wanted, and they do not have to be
 * walked into a processing room. Everything past the dialog is the ordinary jailing, so the sentence
 * is recorded, audited and served exactly like any other.
 */
public final class JailAdminCommand {

    private static final @NotNull String PLAYER = "player";

    private JailAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        commands.admin().then(Commands.literal("jail")
                .requires(JailAdminSupport.GATE)
                // The target still resolves through the offline-capable resolver, so a name typed
                // for somebody who just logged off fails with "offline" rather than "not found".
                .then(Commands.argument(PLAYER, StringArgumentType.word())
                        .suggests(CommandPlayers.onlineNames())
                        .executes(context -> execute(plugin, context))));
        commands.helpAllOf("/hs admin jail <player>", "Jails an online player directly, skipping the arrest flow",
                JailAdminSupport.PERMISSIONS).playersOnly();
    }

    private static int execute(@NotNull AdminHost plugin, @NotNull CommandContext<CommandSourceStack> context) {
        CommandSender sender = CommandArguments.sender(context);

        // The jailing flow is a dialog, which the console has nobody to show it to.
        Optional<Player> asPlayer = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_JAIL_PLAYERS_ONLY);
        if (asPlayer.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        Player staff = asPlayer.get();

        Optional<JailingManager> readyManager = JailAdminSupport.jailingManager(plugin, sender);
        if (readyManager.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        JailingManager jailingManager = readyManager.orElseThrow();

        CommandPlayers.withTarget(plugin, sender, CommandArguments.string(context, PLAYER), target -> {
            Optional<Player> found = Visibility.of(plugin.plugin().getServer()).find(staff, target.uniqueIdentifier());
            if (found.isEmpty()) {
                Messages.send(sender, MessageKeys.ADMIN_JAIL_TARGET_OFFLINE, Messages.value("player", target.name()));
                return;
            }
            Player onlineTarget = found.get();

            // Checked here as well as inside jailPlayer so the staff member is told before picking a
            // jail, instead of after filling in the whole dialog.
            boolean alreadyServing = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L) > 0L;
            if (alreadyServing && !jailingManager.fugitiveManager().isFugitive(onlineTarget)) {
                plugin.jailNotificationService().notifyAlreadyJailed(staff, onlineTarget.getName());
                Messages.send(sender, MessageKeys.ADMIN_JAIL_USE_SENTENCE, Messages.value("player", onlineTarget.getName()));
                return;
            }

            openJailList(plugin, staff, onlineTarget);
        });
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Opens the jail list for the target, the same screen the processing room opens.
     */
    private static void openJailList(@NotNull AdminHost plugin, @NotNull Player staff, @NotNull Player target) {
        List<Region> jailRegions = new ArrayList<>(plugin.policeRegionManager().getPoliceRegions(PoliceFlagType.JAIL));
        if (jailRegions.isEmpty()) {
            Messages.send(staff, MessageKeys.ADMIN_JAIL_NO_REGIONS);
            return;
        }

        JailListMenu.open(plugin.jailHost(), staff, target, jailRegions, MenuNavigator.Placement.ROOT);
    }
}
