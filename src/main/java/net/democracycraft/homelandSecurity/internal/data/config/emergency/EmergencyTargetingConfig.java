package net.democracycraft.homelandSecurity.internal.data.config.emergency;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

/**
 * Configuration for what {@code /911} can report.
 * <p>
 * Controls the precision and range of ray-based corpse targeting, and how long after respawning a
 * victim may still report their own death without a body in view.
 */
@Configurable(name = "GeneratedEmergencyTargetingConfig")
public class EmergencyTargetingConfig implements Dto {

    /** Used when {@code self-report-window-seconds} is missing or not positive. */
    private static final int DEFAULT_SELF_REPORT_WINDOW_SECONDS = 120;

    @ConfigValue(fieldName = "max-distance", comment = "Maximum distance (blocks) from player's eye to corpse")
    private final double maxDistance;

    @ConfigValue(fieldName = "corpse-radius", comment = "Radius (blocks) around corpse location for ray intersection")
    private final double corpseRadius;

    @ConfigValue(fieldName = "self-report-window-seconds", comment = "Seconds after respawning that a victim may still report their own death with /911, with no body in view. Zero or missing uses the built-in 120.")
    private final int selfReportWindowSeconds;

    /**
     * Constructor for direct initialization.
     *
     * @param maxDistance             Maximum distance from player's eye to corpse
     * @param corpseRadius            Radius around corpse location for ray intersection
     * @param selfReportWindowSeconds Seconds after respawning that a victim may report their own death
     */
    public EmergencyTargetingConfig(
            double maxDistance,
            double corpseRadius,
            int selfReportWindowSeconds
    ) {
        this.maxDistance = maxDistance;
        this.corpseRadius = corpseRadius;
        this.selfReportWindowSeconds = selfReportWindowSeconds;

    }        /**
         * Constructor transformer that receives the generated config class.
         * Used by ConfigLoader.loadAndTransform().
         *
         * @param generated The auto-generated configuration from YAML
         */
        public EmergencyTargetingConfig(
               @NotNull GeneratedEmergencyTargetingConfig generated
            ) {
             this.maxDistance = generated.getMaxDistance();
            this.corpseRadius = generated.getCorpseRadius();
            this.selfReportWindowSeconds = generated.getSelfReportWindowSeconds();
        }


        /**
         * Gets the maximum distance (blocks) from player's eye to corpse.
         *
         * @return maximum distance in blocks
         */
        public double getMaxDistance() {
            return maxDistance;
        }


        /**
         * Gets the radius (blocks) around corpse location for ray intersection.
         *
         * @return corpse radius in blocks
         */
        public double getCorpseRadius () {
            return corpseRadius;
        }


        /**
         * Gets how long after respawning a victim may still report their own death.
         * <p>
         * Floors to the built-in default rather than honoring zero: a missing key reads as zero, and
         * a zero window would close the moment the player respawned, so the death they were just
         * told to report would never be reportable.
         *
         * @return the window in seconds, never zero or negative
         */
        public int getSelfReportWindowSeconds() {
            return selfReportWindowSeconds > 0 ? selfReportWindowSeconds : DEFAULT_SELF_REPORT_WINDOW_SECONDS;
        }
}


