package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.jail;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerChargedEvent;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailListMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.SurrenderConfirmMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerEnterRegionEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.JailingEntryImp;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.item.HandCuffsImp;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ProcessingRoomListener implements Listener {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull EventPublisher events;

    public ProcessingRoomListener(@NotNull HomelandSecurity plugin, @NotNull EventPublisher events) {
        this.plugin = plugin;
        this.events = events;
    }

    /**
     * The one escape no server can prevent: pulling the plug while in custody.
     * <p>
     * A wanted player who disconnects while cuffed or while being processed does not walk free -
     * the officer holding them (or, in a processing room, the first present officer allowed to
     * jail) gets the jail menu opened for the now-offline suspect and can sentence them in
     * absentia. The sentence starts paused and their next login delivers them to the facility.
     * A suspect who is not wanted just leaves: custody without charges holds nobody.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCustodyDisconnect(@NotNull PlayerQuitEvent event){
        var quitter = event.getPlayer();

        // Read custody state before anything else touches it - LOWEST runs this handler first, so
        // no cleanup registered later in the quit chain can erase who was holding whom.
        boolean wasCuffed = HandCuffsImp.isCuffedNow(quitter.getUniqueId());
        boolean wasProcessed = plugin.getJailProcessingManager().isBeingProcessed(quitter);
        if (!wasCuffed && !wasProcessed) {
            return;
        }

        Player custodian = resolveCustodian(quitter);

        // Cleanup happens regardless of the outcome; the stale Player reference the menu needs
        // survives it.
        if (wasProcessed) {
            plugin.getJailProcessingManager().stopProcessing(quitter);
        }

        // A custody disconnect is rare and audit-worthy: one line per event, always saying how it
        // ended, so a menu that fails to appear is diagnosable from the log instead of invisible.
        if (custodian == null) {
            StyledLog.warn(plugin.getComponentLogger(), "Custody",
                    quitter.getName() + " disconnected in custody but nobody eligible can sentence them: "
                            + "the cuffing officer is offline or lacks jail permission, and no eligible officer is in the room.");
            return;
        }

        plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(quitter.getUniqueId())
                .thenAccept(record -> {
                    if (record.getWantedLevel() <= 0) {
                        // Not wanted: nothing to answer for, the escape costs nothing. Logged so a
                        // menu the officer expected and did not get explains itself.
                        StyledLog.info(plugin.getComponentLogger(), "Custody",
                                quitter.getName() + " disconnected in custody but is not wanted; no sentencing menu.");
                        return;
                    }
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (!custodian.isOnline()) {
                            return;
                        }
                        Messages.send(custodian, MessageKeys.PROCESSING_QUIT_IN_CUSTODY, Messages.value("player", quitter.getName()));
                        openJailMenu(custodian, quitter);
                    });
                })
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.getComponentLogger(), "Custody",
                            "Could not resolve the record of " + quitter.getName() + " after their custody disconnect: "
                                    + throwable.getMessage());
                    return null;
                });
    }

    /**
     * Who gets to sentence a suspect that just disconnected: the officer holding their cuffs when
     * they have jail permission, otherwise - for a processing room - the first player in that room
     * allowed to jail who is not the suspect themselves.
     */
    private @Nullable Player resolveCustodian(@NotNull Player quitter) {
        var cuffingOfficer = HandCuffsImp.getCuffingOfficer(quitter.getUniqueId())
                .filter(Player::isOnline)
                .filter(HomelandSecurityPermission.JAIL_PLAYER::has)
                .orElse(null);
        if (cuffingOfficer != null) {
            return cuffingOfficer;
        }

        return plugin.getJailProcessingManager().getProcessingEntry(quitter.getUniqueId())
                .map(entry -> firstJailerInRegion(entry.region(), quitter))
                .orElse(null);
    }

    private @Nullable Player firstJailerInRegion(@NotNull Region region, @NotNull Player excluded) {
        for (Player candidate : plugin.getServer().getOnlinePlayers()) {
            if (candidate.getUniqueId().equals(excluded.getUniqueId())
                    || !HomelandSecurityPermission.JAIL_PLAYER.has(candidate)) {
                continue;
            }
            var position = candidate.getLocation();
            if (region.getWorldGuardRegion().contains(position.getBlockX(), position.getBlockY(), position.getBlockZ())) {
                return candidate;
            }
        }
        return null;
    }

    private void openJailMenu(@NotNull Player officer, @NotNull Player offlineTarget) {
        List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.JAIL));

        JailListMenu menu = new JailListMenu(
                plugin,
                offlineTarget,
                jailRegions,
                new JailListMenuConfig(plugin.getJailMenuConfigProvider().getJailListMenuConfig())
        );

        Dialog dialog = DialogFactory.create(menu);
        if (dialog == null) {
            StyledLog.error(plugin.getComponentLogger(), "Custody",
                    "The sentencing menu for the disconnected " + offlineTarget.getName()
                            + " could not be built; " + officer.getName() + " was told but got no dialog.");
            return;
        }
        officer.showDialog(dialog);
    }

    /**
     * Processing starts by arrival, not by teleport: the moment a cuffed, wanted suspect walks into
     * a processing room together with their officer - or any player allowed to jail - custody
     * begins, the escape listener pins the suspect to the room, and the jail menu opens for the
     * officer.
     */
    @EventHandler
    public void onSuspectArrives(@NotNull PlayerEnterRegionEvent event) {
        var suspect = event.getPlayer();
        var region = event.getRegion();

        if (!plugin.getPoliceRegionManager().getTypeForRegion(region)
                .map(type -> type == PoliceFlagType.PROCESSING_ROOM).orElse(false)) {
            return;
        }
        if (!HandCuffsImp.isCuffedNow(suspect.getUniqueId())) {
            return;
        }
        if (plugin.getJailProcessingManager().isBeingProcessed(suspect)) {
            return; // already in custody here
        }

        // The cuffing officer when they may jail, else whoever in the room may.
        Player officer = HandCuffsImp.getCuffingOfficer(suspect.getUniqueId())
                .filter(Player::isOnline)
                .filter(HomelandSecurityPermission.JAIL_PLAYER::has)
                .orElseGet(() -> firstJailerInRegion(region, suspect));
        if (officer == null) {
            return; // nobody here can process them; arrival changes nothing yet
        }

        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(suspect.getUniqueId())
                .thenAccept(record -> {
                    if (record.getWantedLevel() <= 0) {
                        return; // not wanted: walking into the room is not an arrest
                    }
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (!suspect.isOnline() || !officer.isOnline()) {
                            return;
                        }
                        // Only fugitives may be jailed while already sentenced (recapture).
                        var jailingManager = plugin.getJailingManager();
                        if (jailingManager.getRemainingSentenceMs(suspect.getUniqueId()).orElse(0L) > 0L
                                && !jailingManager.getFugitiveManager().isFugitive(suspect)) {
                            plugin.getJailNotificationService().notifyAlreadyJailed(officer, suspect.getName());
                            return;
                        }

                        plugin.getJailProcessingManager().startProcessing(
                                new JailingEntryImp(officer, suspect, region));

                        // The rights are read once, at the moment custody begins - to the cuffed
                        // suspect, not the officer, and only on this arrest path: a surrender or
                        // a plain walk-in has no officer signing a charge sheet.
                        List<String> charges = plugin.getJailingManager().getOutstandingWantedReasons(record);
                        plugin.getJailNotificationService().notifyProcessingRights(
                                suspect.getUniqueId(), charges, officer.getName());
                        events.publish(new PlayerChargedEvent(suspect, officer, charges, region));

                        openJailMenu(officer, suspect);
                    });
                })
                .exceptionally(_ -> null);
    }

    /**
     * The cooperative arrival: a wanted player walking into a processing room under their own
     * power, uncuffed and unescorted, is offered the chance to book themselves in.
     * <p>
     * Deliberately the same doorway as {@link #onSuspectArrives}, which handles the other kind of
     * arrival. The two cannot both fire - that one returns unless the arriver is cuffed, this one
     * unless they are not - so walking in wearing an officer's handcuffs is still an arrest, and
     * walking in on your own is still a surrender.
     * <p>
     * Silent when it declines. This fires for every player entering every processing room, most of
     * them officers going to work, and none of them need to be told they are not wanted enough.
     */
    @EventHandler
    public void onSurrenderArrival(@NotNull PlayerEnterRegionEvent event) {
        var arriving = event.getPlayer();
        var region = event.getRegion();

        if (!plugin.getPoliceRegionManager().getTypeForRegion(region)
                .map(type -> type == PoliceFlagType.PROCESSING_ROOM).orElse(false)) {
            return;
        }
        if (HandCuffsImp.isCuffedNow(arriving.getUniqueId())) {
            return; // brought in, not walked in: that is onSuspectArrives' arrival
        }
        if (plugin.getJailProcessingManager().isBeingProcessed(arriving)) {
            return; // already in custody here
        }
        if (!HomelandSecurityPermission.JAIL_SURRENDER.has(arriving)) {
            return;
        }

        SurrenderConfirmMenu.open(plugin, arriving, region, true);
    }

    @EventHandler
    public void onPlayerInteractEvent(@NotNull PlayerInteractEntityEvent event){
        // The event fires once per hand; without this filter one click runs the whole flow twice.
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if(event.getRightClicked() instanceof Player target){
            var player = event.getPlayer();

            if(plugin.getPoliceRegionManager().isInsideRegionOfType(target.getLocation().toVector(), PoliceFlagType.PROCESSING_ROOM)){
                if(HomelandSecurityPermission.OFFICER.has(player)){
                    plugin.getPlayerRecordManager()
                            .getOrCreateCriminalRecord(target.getUniqueId())
                            .thenAccept(criminalRecord -> {
                                if(criminalRecord.getWantedLevel() > 0){
                                    if(plugin.getJailProcessingManager().isBeingProcessed(target)){
                                        plugin.getServer()
                                                .getScheduler()
                                                .runTask(plugin, () -> {
                                                    // Only fugitives may be jailed while already sentenced (recapture).
                                                    var jailingManager = plugin.getJailingManager();
                                                    if (jailingManager.getRemainingSentenceMs(target.getUniqueId()).orElse(0L) > 0L
                                                            && !jailingManager.getFugitiveManager().isFugitive(target)) {
                                                        plugin.getJailNotificationService().notifyAlreadyJailed(player, target.getName());
                                                        return;
                                                    }
                                                    startJailing(player, target);
                                                }); // back to main thread
                                    }
                                }else{
                                    Messages.send(player, MessageKeys.PROCESSING_NOT_WANTED);
                                }
                            })
                            .exceptionally(_ -> {
                                Messages.send(player, MessageKeys.PROCESSING_RECORD_LOAD_FAILED_FOR,
                                        Messages.value("player", target.getName()));
                                return null;
                            });
                }
            }
        }
    }

    private void startJailing(@NotNull Player officer, @NotNull Player target) {
        List<Region> jailRegions = new ArrayList<>(plugin.getPoliceRegionManager().getPoliceRegions(PoliceFlagType.JAIL));

        JailListMenuConfig config = new JailListMenuConfig(plugin.getJailMenuConfigProvider().getJailListMenuConfig());

        JailListMenu menu = new JailListMenu(
                plugin,
                target,
                jailRegions,
                config
        );

        Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            officer.showDialog(dialog);
        }else{
            Messages.send(officer, MessageKeys.PROCESSING_JAIL_MENU_FAILED);
        }
    }

}
