package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.HomelandSecurityCorpseInteractEvent;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.emergency.EmergencyReporting;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ClueSearchInitMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.CaseClaim;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.lifecycle.ClaimCaseConfirmMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public final class CorpseInteractListener implements Listener {

    private final @NotNull InvestigationHost api;

    public CorpseInteractListener(@NotNull InvestigationHost api) {
        this.api = api;
    }

    @EventHandler
    public void onCorpseInteract(@NotNull HomelandSecurityCorpseInteractEvent event) {
        MurderInvestigation investigation = event.investigation();
        Player player = event.player();

        // One gesture, and the case's own state decides what it means - which is the whole of the
        // arc a body goes through: call it in, take it, work it. Nothing here is behind a crouch.
        // A click used to answer by naming a menu somewhere else to go and open, which is a strange
        // thing to be told while standing over the body it is about.
        if (investigation.status() == InvestigationStatus.NOT_REPORTED) {
            reportBody(investigation, player);
            return;
        }

        if (investigation.status().isClaimable()) {
            offerToClaim(investigation, player);
            return;
        }

        openClueSearchMenu(investigation, player);
    }

    /**
     * Calls the body in, the same act {@code /911} performs on the body a player is looking at.
     * <p>
     * Filed straight away rather than behind a confirmation, unlike claiming: a report costs the
     * reporter nothing, is what an accidental click on a corpse should most likely have meant, and
     * an emergency call is not improved by a second screen. What the case does with it -
     * duplicate, already claimed, closed - is {@code EmergencyManager}'s to answer, and it does.
     */
    private void reportBody(@NotNull MurderInvestigation investigation, @NotNull Player player) {
        if (!HomelandSecurityPermission.EMERGENCY_SEND.has(player)) {
            Messages.send(player, MessageKeys.EMERGENCY_SEND_NO_PERMISSION);
            return;
        }
        EmergencyReporting.submit(api::emergencyManager, player, investigation);
    }

    /**
     * Asks whether this detective wants the case, and claims it if they say yes.
     * <p>
     * Asked rather than done: a crouch is easy to be in already, and claiming is a commitment - it
     * counts against the workload limit and makes the scene theirs to work.
     * <p>
     * Saying yes claims the case and opens the search on the same body, so the crouch is one
     * gesture rather than a claim followed by a second click on the corpse.
     * <p>
     * Nothing is decided here. Whether they may take it at all is {@link CaseClaim}'s to answer,
     * and it answers on the confirm rather than on the click that opened this, because the case can
     * be taken by somebody else while the question sits on screen.
     * <p>
     * If the screen cannot be built the case is not taken. There is no answer to a question that
     * was never asked, and claiming on the player's behalf is the one outcome they did not ask for.
     */
    private void offerToClaim(@NotNull MurderInvestigation investigation, @NotNull Player player) {
        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            Messages.send(player, MessageKeys.EMERGENCY_CLAIM_NOT_A_DETECTIVE);
            return;
        }

        MenuNavigator.openRoot(player, ClaimCaseConfirmMenu.forCase(api, investigation,
                // Start the search.
                claiming -> openClueSearchMenu(investigation, claiming)));
    }

    /**
     * Which explanation this status earns.
     * <p>
     * Only a claimed case can be searched, and the advice differs by why: an unclaimed case is
     * waiting for somebody to take it - which, standing over the body, is a sneak and a right-click
     * away. {@code NOT_REPORTED} no longer reaches here from a click, since that click now files
     * the report itself; the branch stays because this method is reached from the claim callback
     * too, and a status that cannot happen is not a status worth crashing on.
     */
    private @NotNull String notSearchableKey(@NotNull InvestigationStatus status) {
        return switch (status) {
            case NOT_REPORTED -> MessageKeys.SEARCH_NOT_SEARCHABLE_UNREPORTED;
            case REPORTED -> MessageKeys.SEARCH_NOT_SEARCHABLE_UNCLAIMED;
            case SEARCHED -> MessageKeys.SEARCH_NOT_SEARCHABLE_SEARCHED;
            case SOLVED -> MessageKeys.SEARCH_NOT_SEARCHABLE_SOLVED;
            case COLD -> MessageKeys.SEARCH_NOT_SEARCHABLE_COLD;
            default -> MessageKeys.SEARCH_NOT_SEARCHABLE_OTHER;
        };
    }

    private void openClueSearchMenu(@NotNull MurderInvestigation investigation, @NotNull Player player) {
        Corpse<?> corpse = investigation.corpse();
        Component corpseName = corpse.keyedDescribable().name();

        if (!HomelandSecurityPermission.DETECTIVE.has(player)) {
            Messages.send(player, MessageKeys.SEARCH_NO_PERMISSION);
            return;
        }

        // The state of the case before this detective's part in it. An unclaimed case is nobody's,
        // so answering "you are not the detective on this case" was true and useless - what the
        // detective standing over it needs to hear is that it is there for the taking.
        if (!investigation.status().isSearchable()) {
            Messages.send(player, notSearchableKey(investigation.status()));
            return;
        }

        if (!investigation.isDetective(player.getUniqueId())) {
            Messages.send(player, MessageKeys.SEARCH_NOT_DETECTIVE);
            return;
        }


        // No skin lookup here: the search menu never used it, and gating on it dead-ended every
        // corpse whose owner has no Mojang skin - which is every pet corpse.
        {
            Map<String, String> placeholders = investigation.placeholders();
            placeholders.put("%player%", PlainTextComponentSerializer.plainText().serialize(corpseName));
            placeholders.put("%clue_name%", PlainTextComponentSerializer.plainText().serialize(corpse.keyedDescribable().name()));
            placeholders.put("%clue_description%", PlainTextComponentSerializer.plainText().serialize(corpse.keyedDescribable().description()));
            placeholders.put("%owner_name%", PlainTextComponentSerializer.plainText().serialize(corpse.keyedDescribable().name()));

            new BukkitRunnable(){
                @Override
                public void run() {
                    if(investigation.status().equals(InvestigationStatus.SEARCHED)) {
                       Messages.send(player, MessageKeys.SEARCH_ALREADY_SEARCHED);
                       return;
                    }

                    MenuNavigator.openRoot(player,
                            new ClueSearchInitMenu(api, corpse, investigation, player, placeholders));
                }
            }.runTask(api.plugin());
        }
    }

}
