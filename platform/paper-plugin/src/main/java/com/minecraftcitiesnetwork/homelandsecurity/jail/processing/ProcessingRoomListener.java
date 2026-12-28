package com.minecraftcitiesnetwork.homelandsecurity.jail.processing;

import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.util.Positions;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.region.PlayerEnterRegionEvent;
import com.minecraftcitiesnetwork.homelandsecurity.tool.item.HandCuffsImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.jail.Jailers;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingEntryImp;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderConfirmMenu;

public final class ProcessingRoomListener implements Listener {

    private final @NotNull JailHost plugin;
    private final @NotNull EventPublisher events;

    public ProcessingRoomListener(@NotNull JailHost plugin, @NotNull EventPublisher events) {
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
        boolean wasProcessed = plugin.jailProcessingManager().isBeingProcessed(quitter);
        if (!wasCuffed && !wasProcessed) {
            return;
        }

        Optional<Player> custodian = resolveCustodian(quitter);

        // Cleanup happens regardless of the outcome; the stale Player reference the menu needs
        // survives it.
        if (wasProcessed) {
            plugin.jailProcessingManager().stopProcessing(quitter);
        }

        // A custody disconnect is rare and audit-worthy: one line per event, always saying how it
        // ended, so a menu that fails to appear is diagnosable from the log instead of invisible.
        custodian.ifPresentOrElse(
                custody -> offerSentencing(custody, quitter),
                () -> StyledLog.warn(plugin.plugin().getLogger(), "Custody",
                        quitter.getName() + " disconnected in custody but nobody eligible can sentence them: "
                                + "the cuffing officer is offline or lacks jail permission, and no eligible officer is in the room."));
    }

    private void offerSentencing(@NotNull Player custodian, @NotNull Player quitter) {
        plugin.playerRecordManager()
                .getOrCreateCriminalRecord(quitter.getUniqueId())
                .thenAccept(record -> {
                    if (record.wantedLevel() <= 0) {
                        // Not wanted: nothing to answer for, the escape costs nothing. Logged so a
                        // menu the officer expected and did not get explains itself.
                        StyledLog.info(plugin.plugin().getLogger(), "Custody",
                                quitter.getName() + " disconnected in custody but is not wanted; no sentencing menu.");
                        return;
                    }
                    plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> {
                        if (!custodian.isOnline()) {
                            return;
                        }
                        Messages.send(custodian, MessageKeys.PROCESSING_QUIT_IN_CUSTODY, Messages.value("player", quitter.getName()));
                        openJailMenu(custodian, quitter);
                    });
                })
                .exceptionally(throwable -> {
                    StyledLog.error(plugin.plugin().getLogger(), "Custody",
                            "Could not resolve the record of " + quitter.getName() + " after their custody disconnect", throwable);
                    return null;
                });
    }

    /**
     * Who gets to sentence a suspect that just disconnected: the officer holding their cuffs when
     * they have jail permission, otherwise - for a processing room - the first player in that room
     * allowed to jail who is not the suspect themselves.
     */
    private @NotNull Optional<Player> resolveCustodian(@NotNull Player quitter) {
        Optional<Player> cuffingOfficer = HandCuffsImp.getCuffingOfficer(quitter.getUniqueId())
                .filter(Player::isOnline)
                .filter(Jailers::mayJail);
        if (cuffingOfficer.isPresent()) {
            return cuffingOfficer;
        }

        return plugin.jailProcessingManager().getProcessingEntry(quitter.getUniqueId())
                .flatMap(entry -> firstJailerInRegion(entry.region(), quitter, _ -> true));
    }

    /**
     * Who in the room books in a suspect whose own officer cannot. Never a hidden player: the suspect
     * and the Discord channel are told the officer's name.
     */
    @NotNull Optional<Player> bookingOfficer(@NotNull Region region, @NotNull Player suspect) {
        Visibility visibility = Visibility.of(plugin.plugin().getServer());
        return firstJailerInRegion(region, suspect, candidate -> !visibility.isHidden(candidate.getUniqueId()));
    }

    private @NotNull Optional<Player> firstJailerInRegion(
            @NotNull Region region, @NotNull Player excluded, @NotNull Predicate<Player> eligible) {
        for (Player candidate : plugin.plugin().getServer().getOnlinePlayers()) {
            if (candidate.getUniqueId().equals(excluded.getUniqueId())
                    || !Jailers.mayJail(candidate)
                    || !eligible.test(candidate)) {
                continue;
            }
            var position = Positions.of(candidate);
            if (region.worldGuardRegion().contains(position.getBlockX(), position.getBlockY(), position.getBlockZ())) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    private void openJailMenu(@NotNull Player officer, @NotNull Player offlineTarget) {
        List<Region> jailRegions = new ArrayList<>(plugin.policeRegionManager().getPoliceRegions(PoliceFlagType.JAIL));

        JailListMenu.open(plugin, officer, offlineTarget, jailRegions, MenuNavigator.Placement.ROOT);
    }

    /**
     * Processing starts by arrival, not by teleport: the moment a cuffed, wanted suspect walks into
     * a processing room together with their officer - or any player allowed to jail - custody
     * begins, the escape listener pins the suspect to the room, and the jail menu opens for the
     * officer.
     */
    @EventHandler
    public void onSuspectArrives(@NotNull PlayerEnterRegionEvent event) {
        var suspect = event.player();
        var region = event.region();

        if (!plugin.policeRegionManager().getTypeForRegion(region)
                .map(type -> type == PoliceFlagType.PROCESSING_ROOM).orElse(false)) {
            return;
        }
        if (!HandCuffsImp.isCuffedNow(suspect.getUniqueId())) {
            return;
        }
        if (plugin.jailProcessingManager().isBeingProcessed(suspect)) {
            return; // already in custody here
        }

        // The cuffing officer when they may jail, else whoever in the room may.
        // Nobody here who can process them leaves the arrival changing nothing yet.
        HandCuffsImp.getCuffingOfficer(suspect.getUniqueId())
                .filter(Player::isOnline)
                .filter(Jailers::mayJail)
                .or(() -> bookingOfficer(region, suspect))
                .ifPresent(officer -> processArrival(suspect, officer, region));
    }

    private void processArrival(@NotNull Player suspect, @NotNull Player officer, @NotNull Region region) {
        plugin.playerRecordManager().getOrCreateCriminalRecord(suspect.getUniqueId())
                .thenAccept(record -> {
                    if (record.wantedLevel() <= 0) {
                        return; // not wanted: walking into the room is not an arrest
                    }
                    plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () -> {
                        if (!suspect.isOnline() || !officer.isOnline()) {
                            return;
                        }
                        // Only fugitives may be jailed while already sentenced (recapture).
                        var jailingManager = plugin.jailingManager();
                        if (jailingManager.getRemainingSentenceMs(suspect.getUniqueId()).orElse(0L) > 0L
                                && !jailingManager.fugitiveManager().isFugitive(suspect)) {
                            plugin.jailNotificationService().notifyAlreadyJailed(officer, suspect.getName());
                            return;
                        }

                        plugin.jailProcessingManager().startProcessing(
                                new JailingEntryImp(officer, suspect, region));

                        // The rights are read once, at the moment custody begins - to the cuffed
                        // suspect, not the officer, and only on this arrest path: a surrender or
                        // a plain walk-in has no officer signing a charge sheet.
                        List<String> charges = plugin.jailingManager().getOutstandingWantedReasons(record);
                        plugin.jailNotificationService().notifyProcessingRights(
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
        var arriving = event.player();
        var region = event.region();

        if (!plugin.policeRegionManager().getTypeForRegion(region)
                .map(type -> type == PoliceFlagType.PROCESSING_ROOM).orElse(false)) {
            return;
        }
        if (HandCuffsImp.isCuffedNow(arriving.getUniqueId())) {
            return; // brought in, not walked in: that is onSuspectArrives' arrival
        }
        if (plugin.jailProcessingManager().isBeingProcessed(arriving)) {
            return; // already in custody here
        }
        if (!SurrenderConfirmMenu.PERMISSION.has(arriving)) {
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

            if(plugin.policeRegionManager().isInsideRegionOfType(Positions.of(target).toVector(), PoliceFlagType.PROCESSING_ROOM)){
                if(Jailers.mayJail(player)){
                    plugin.playerRecordManager()
                            .getOrCreateCriminalRecord(target.getUniqueId())
                            .thenAccept(criminalRecord -> {
                                if(criminalRecord.wantedLevel() > 0){
                                    if(plugin.jailProcessingManager().isBeingProcessed(target)){
                                        plugin.plugin().getServer()
                                                .getScheduler()
                                                .runTask(plugin.plugin(), () -> {
                                                    // Only fugitives may be jailed while already sentenced (recapture).
                                                    var jailingManager = plugin.jailingManager();
                                                    if (jailingManager.getRemainingSentenceMs(target.getUniqueId()).orElse(0L) > 0L
                                                            && !jailingManager.fugitiveManager().isFugitive(target)) {
                                                        plugin.jailNotificationService().notifyAlreadyJailed(player, target.getName());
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
        List<Region> jailRegions = new ArrayList<>(plugin.policeRegionManager().getPoliceRegions(PoliceFlagType.JAIL));

        JailListMenu.open(plugin, officer, target, jailRegions, MenuNavigator.Placement.ROOT);
    }

}
