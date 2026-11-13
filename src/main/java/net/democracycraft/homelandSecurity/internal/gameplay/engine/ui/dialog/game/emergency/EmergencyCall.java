package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.emergency;

import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.service.dto.EmergencyReportDto;
import org.bukkit.Location;
import org.bukkit.World;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * One unanswered emergency report, with the place of its case.
 *
 * @param reportId          the report
 * @param caseId            the case the report was filed for
 * @param reporterId        who made the call
 * @param world             the name of the crime scene's world
 * @param x                 the crime scene's block x
 * @param y                 the crime scene's block y
 * @param z                 the crime scene's block z
 * @param reportedAtEpochMs when the call was made
 */
public record EmergencyCall(
        @NotNull UUID reportId,
        @NotNull UUID caseId,
        @NotNull UUID reporterId,
        @NotNull String world,
        int x,
        int y,
        int z,
        long reportedAtEpochMs
) {

    public EmergencyCall {
        Objects.requireNonNull(reportId, "reportId");
        Objects.requireNonNull(caseId, "caseId");
        Objects.requireNonNull(reporterId, "reporterId");
        Objects.requireNonNull(world, "world");
    }

    /**
     * The call for {@code report}, placed at its case's crime scene.
     *
     * @param unknownWorld the world name to show when the crime scene's world is not loaded
     */
    public static @NotNull EmergencyCall of(@NotNull EmergencyReportDto report,
                                            @NotNull Investigation<?, ?> investigation,
                                            @NotNull String unknownWorld) {
        Location scene = investigation.getCrimeLocation();
        World world = scene.getWorld();
        return new EmergencyCall(report.id(), report.investigationId(), report.reporterId(),
                world != null ? world.getName() : unknownWorld,
                scene.getBlockX(), scene.getBlockY(), scene.getBlockZ(), report.createdAtEpochMs());
    }
}
