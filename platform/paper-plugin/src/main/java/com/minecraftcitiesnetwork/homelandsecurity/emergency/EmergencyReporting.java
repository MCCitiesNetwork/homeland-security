package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Filing an emergency report, wherever it is filed from.
 * <p>
 * There are two ways to call a body in - {@code /911} while looking at it, and right-clicking it -
 * and they are the same act, so they are one implementation. Two copies would be two chances for a
 * report submitted by hand and one submitted by click to answer differently.
 * <p>
 * Nothing is decided here. Whether a case may be reported at all belongs to
 * {@code EmergencyManager#submitReport}, which speaks for itself about a case already claimed,
 * already reported or closed - hence the silence on a {@code null} report.
 */
public final class EmergencyReporting {

    private EmergencyReporting() {}

    /**
     * Files a report on one case and tells the reporter how it went.
     *
     * @param emergencyManager the emergency manager, read when the report is filed
     * @param reporter      who is calling it in
     * @param investigation the case the body belongs to
     */
    public static void submit(
            @NotNull Supplier<EmergencyManager> emergencyManager,
            @NotNull Player reporter,
            @NotNull Investigation<?, ?> investigation) {

        emergencyManager.get()
                .submitReport(investigation.uniqueIdentifier(), reporter.getUniqueId())
                .thenAccept(found -> found.ifPresent(dto ->
                        Messages.send(reporter, MessageKeys.EMERGENCY_SUBMITTED,
                                Messages.value("victim", PlayerNames.displayName(investigation.victim().uniqueIdentifier())),
                                Messages.value("reference", CaseReference.label(dto.id())))))
                .exceptionally(throwable -> {
                    Messages.send(reporter, MessageKeys.EMERGENCY_SUBMIT_FAILED,
                            Messages.value("error", Failures.messageOf(throwable)));
                    return null;
                });
    }
}
