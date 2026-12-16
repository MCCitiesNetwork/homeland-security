package com.minecraftcitiesnetwork.homelandsecurity.emergency;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.Dto;

/**
 * Configuration for what {@code /911} can report.
 * <p>
 * Controls the precision and range of ray-based corpse targeting, and how long after respawning a
 * victim may still report their own death without a body in view.
 *
 * @param maxDistance             how far from the player's eyes, in blocks, a corpse can be targeted
 * @param selfReportWindowSeconds how long after respawning a victim may still report their own
 *                                death. Zero or less reads as the built-in default: a zero window
 *                                would close the moment the player respawned, so the death they
 *                                were just told to report would never be reportable
 */
@ConfigSerializable
public record EmergencyTargetingSettings(
        @Setting("max-distance") double maxDistance,
        @Setting("corpse-radius") double corpseRadius,
        @Setting("self-report-window-seconds") int selfReportWindowSeconds
) implements Dto {

    /** Used when {@code self-report-window-seconds} is missing or not positive. */
    private static final int DEFAULT_SELF_REPORT_WINDOW_SECONDS = 120;

    public EmergencyTargetingSettings {
        selfReportWindowSeconds = selfReportWindowSeconds > 0 ? selfReportWindowSeconds : DEFAULT_SELF_REPORT_WINDOW_SECONDS;
    }
}
