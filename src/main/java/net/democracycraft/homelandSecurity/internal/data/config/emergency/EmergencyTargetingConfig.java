package net.democracycraft.homelandSecurity.internal.data.config.emergency;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.data.Dto;
import org.jetbrains.annotations.NotNull;

/**
 * Configuration for emergency targeting system (ray-based corpse detection).
 * <p>
 * Controls the precision and range of corpse targeting for /911 command
 * and emergency reporting system.
 */
@Configurable(name = "GeneratedEmergencyTargetingConfig")
public class EmergencyTargetingConfig implements Dto {

    @ConfigValue(fieldName = "max-distance", comment = "Maximum distance (blocks) from player's eye to corpse")
    private final double maxDistance;

    @ConfigValue(fieldName = "corpse-radius", comment = "Radius (blocks) around corpse location for ray intersection")
    private final double corpseRadius;

    /**
     * Constructor for direct initialization.
     *
     * @param maxDistance  Maximum distance from player's eye to corpse
     * @param corpseRadius Radius around corpse location for ray intersection
     */
    public EmergencyTargetingConfig(
            double maxDistance,
            double corpseRadius
    ) {
        this.maxDistance = maxDistance;
        this.corpseRadius = corpseRadius;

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
}


