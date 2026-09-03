package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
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
     * @param plugin        the plugin, for the emergency manager
     * @param reporter      who is calling it in
     * @param investigation the case the body belongs to
     */
    public static void submit(
            @NotNull HomelandSecurity plugin,
            @NotNull Player reporter,
            @NotNull Investigation<?, ?> investigation) {

        plugin.getEmergencyManager()
                .submitReport(investigation.getUniqueIdentifier(), reporter.getUniqueId())
                .thenAccept(dto -> {
                    if (dto == null) {
                        return;
                    }
                    Messages.send(reporter, MessageKeys.EMERGENCY_SUBMITTED,
                            Messages.value("reference", CaseReference.of(dto.id())));
                })
                .exceptionally(throwable -> {
                    Messages.send(reporter, MessageKeys.EMERGENCY_SUBMIT_FAILED,
                            Messages.value("error", throwable.getMessage()));
                    return null;
                });
    }
}
