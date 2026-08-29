package net.democracycraft.homelandSecurity.internal.command.module.admin;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailListMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Jails a player as staff: {@code /hs admin jail <player>}.
 * <p>
 * Opens the same two screens an officer gets - the jail list, then the jailing dialog with the
 * reason and the sentence - but reached directly instead of through an arrest. That skips the two
 * gates the normal route imposes: the target does not have to be wanted, and they do not have to be
 * walked into a processing room. Everything past the dialog is the ordinary jailing, so the sentence
 * is recorded, audited and served exactly like any other.
 */
public class JailAdminSubModule extends JailAdminSubModuleBase {

    public JailAdminSubModule(@NotNull HomelandSecurity plugin) {
        super(plugin);
    }

    @Override
    public @NotNull String getName() {
        return "jail";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Jails an online player directly, skipping the arrest flow");
    }

    @Override
    public int getMinArgs() {
        return 1; // player
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        // Jailing teleports the target, so only players who can actually be sent somewhere.
        return completeOnlinePlayers(args[0], _ -> true);
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length < 1) {
            sender.sendMessage(Component.text("Usage: /hs admin jail <player>", NamedTextColor.RED));
            return false;
        }

        // The jailing flow is a dialog, which the console has nobody to show it to.
        if (!(sender instanceof Player staff)) {
            sender.sendMessage(Component.text("Only players can jail: the jailing flow is a dialog. Use /hs admin sentence to change an existing one.", NamedTextColor.RED));
            return false;
        }

        JailingManager jailingManager = jailingManager(sender);
        if (jailingManager == null) {
            return false;
        }

        withTarget(sender, args[0], target -> {
            Player onlineTarget = Bukkit.getPlayer(target.uniqueIdentifier());
            if (onlineTarget == null) {
                sender.sendMessage(Component.text(target.name() + " is offline; a player has to be here to be taken to jail.", NamedTextColor.RED));
                return;
            }

            // Checked here as well as inside jailPlayer so the staff member is told before picking a
            // jail, instead of after filling in the whole dialog.
            boolean alreadyServing = jailingManager.getRemainingSentenceMs(target.uniqueIdentifier()).orElse(0L) > 0L;
            if (alreadyServing && !jailingManager.getFugitiveManager().isFugitive(onlineTarget)) {
                plugin.getJailNotificationService().notifyAlreadyJailed(staff, onlineTarget.getName());
                sender.sendMessage(Component.text("Use /hs admin sentence " + onlineTarget.getName()
                        + " set <duration> to change their current sentence.", NamedTextColor.YELLOW));
                return;
            }

            openJailList(staff, onlineTarget);
        });

        return true;
    }

    /**
     * Opens the jail list for the target, the same screen the processing room opens.
     */
    private void openJailList(@NotNull Player staff, @NotNull Player target) {
        List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.JAIL));
        if (jailRegions.isEmpty()) {
            staff.sendMessage(Component.text("There are no jail regions configured.", NamedTextColor.RED));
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
            staff.sendMessage(Component.text("Failed to build the jail menu.", NamedTextColor.RED));
            return;
        }

        staff.showDialog(dialog);
    }
}
