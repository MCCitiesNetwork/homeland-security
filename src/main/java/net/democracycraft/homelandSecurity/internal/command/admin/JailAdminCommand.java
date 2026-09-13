package net.democracycraft.homelandSecurity.internal.command.admin;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.internal.command.CommandPlayers;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailListMenu;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.incendo.cloud.parser.standard.StringParser;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * {@code /hs admin jail <player>} - jails a player as staff.
 * <p>
 * Opens the same two screens an officer gets - the jail list, then the jailing dialog with the
 * reason and the sentence - but reached directly instead of through an arrest. That skips the two
 * gates the normal route imposes: the target does not have to be wanted, and they do not have to be
 * walked into a processing room. Everything past the dialog is the ordinary jailing, so the sentence
 * is recorded, audited and served exactly like any other.
 */
public record JailAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    private static final String PLAYER = "player";

    public JailAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("admin")
                .literal("jail")
                .commandDescription(Description.of("Jails an online player directly, skipping the arrest flow"))
                .permission(JailAdminSupport.PERMISSION)
                // The target still resolves through the offline-capable resolver, so a name typed
                // for somebody who just logged off fails with "offline" rather than "not found".
                .required(PLAYER, StringParser.stringParser(), CommandPlayers.onlineNames())
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();

        // The jailing flow is a dialog, which the console has nobody to show it to.
        Player staff = CommandPlayers.playerOrTell(sender, MessageKeys.ADMIN_JAIL_PLAYERS_ONLY);
        if (staff == null) {
            return;
        }

        JailingManager jailingManager = JailAdminSupport.jailingManager(plugin, sender);
        if (jailingManager == null) {
            return;
        }

        JailAdminSupport.withTarget(plugin, sender, context.get(PLAYER), target -> {
            Player onlineTarget = Bukkit.getPlayer(target.uniqueIdentifier());
            if (onlineTarget == null) {
                Messages.send(sender, MessageKeys.ADMIN_JAIL_TARGET_OFFLINE, Messages.value("player", target.name()));
                return;
            }

            // Checked here as well as inside jailPlayer so the staff member is told before picking a
            // jail, instead of after filling in the whole dialog.
            boolean alreadyServing = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L) > 0L;
            if (alreadyServing && !jailingManager.getFugitiveManager().isFugitive(onlineTarget)) {
                plugin.getJailNotificationService().notifyAlreadyJailed(staff, onlineTarget.getName());
                Messages.send(sender, MessageKeys.ADMIN_JAIL_USE_SENTENCE, Messages.value("player", onlineTarget.getName()));
                return;
            }

            openJailList(staff, onlineTarget);
        });
    }

    /**
     * Opens the jail list for the target, the same screen the processing room opens.
     */
    private void openJailList(@NotNull Player staff, @NotNull Player target) {
        List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.JAIL));
        if (jailRegions.isEmpty()) {
            Messages.send(staff, MessageKeys.ADMIN_JAIL_NO_REGIONS);
            return;
        }

        JailListMenu menu = new JailListMenu(
                plugin,
                target,
                jailRegions,
                new JailListMenuConfig(plugin.getJailMenuConfigProvider().getJailListMenuConfig())
        );

        Dialog dialog = DialogFactory.create(menu);
        if (dialog == null) {
            Messages.send(staff, MessageKeys.ADMIN_JAIL_MENU_FAILED);
            return;
        }

        staff.showDialog(dialog);
    }
}
