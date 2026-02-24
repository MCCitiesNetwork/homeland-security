package net.democracycraft.homelandSecurity.internal.data.config.region;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.gameplay.region.FlagExpectedValue;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceRegionType;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Configuration for police region matching via WorldGuard flags.
 * <p>
 * Each police region type has a flag name and expected value that determines
 * whether a WorldGuard region is considered that type of police region.
 */
@Configurable(name = "GeneratedPoliceRegionsConfig")
public class PoliceRegionsConfig {

    // Processing Room
    @ConfigValue(fieldName = "processing-room-flag", comment = "WorldGuard flag name for processing room regions")
    private final String processingRoomFlag;

    @ConfigValue(fieldName = "processing-room-expected-value", comment = "Expected flag value: ALLOW, DENY, TRUE, FALSE, or ANY")
    private final String processingRoomExpectedValue;

    // Solitary Confinement
    @ConfigValue(fieldName = "solitary-confinement-flag", comment = "WorldGuard flag name for solitary confinement regions")
    private final String solitaryConfinementFlag;

    @ConfigValue(fieldName = "solitary-confinement-expected-value", comment = "Expected flag value: ALLOW, DENY, TRUE, FALSE, or ANY")
    private final String solitaryConfinementExpectedValue;

    // Jail
    @ConfigValue(fieldName = "jail-flag", comment = "WorldGuard flag name for jail regions")
    private final String jailFlag;

    @ConfigValue(fieldName = "jail-expected-value", comment = "Expected flag value: ALLOW, DENY, TRUE, FALSE, or ANY")
    private final String jailExpectedValue;

    public PoliceRegionsConfig(
            @NotNull String processingRoomFlag,
            @NotNull String processingRoomExpectedValue,
            @NotNull String solitaryConfinementFlag,
            @NotNull String solitaryConfinementExpectedValue,
            @NotNull String jailFlag,
            @NotNull String jailExpectedValue
    ) {
        this.processingRoomFlag = processingRoomFlag;
        this.processingRoomExpectedValue = processingRoomExpectedValue;
        this.solitaryConfinementFlag = solitaryConfinementFlag;
        this.solitaryConfinementExpectedValue = solitaryConfinementExpectedValue;
        this.jailFlag = jailFlag;
        this.jailExpectedValue = jailExpectedValue;
    }

    public PoliceRegionsConfig(@NotNull GeneratedPoliceRegionsConfig generated) {
        this(
                generated.getProcessingRoomFlag(),
                generated.getProcessingRoomExpectedValue(),
                generated.getSolitaryConfinementFlag(),
                generated.getSolitaryConfinementExpectedValue(),
                generated.getJailFlag(),
                generated.getJailExpectedValue()
        );
    }

    /**
     * Gets the flag name for the specified police region type.
     */
    public @NotNull String getFlagName(@NotNull PoliceRegionType type) {
        return switch (type) {
            case PROCESSING_ROOM -> processingRoomFlag;
            case SOLITARY_CONFINEMENT -> solitaryConfinementFlag;
            case JAIL -> jailFlag;
        };
    }

    /**
     * Gets the expected flag value for the specified police region type.
     */
    public @NotNull FlagExpectedValue getExpectedValue(@NotNull PoliceRegionType type) {
        String value = switch (type) {
            case PROCESSING_ROOM -> processingRoomExpectedValue;
            case SOLITARY_CONFINEMENT -> solitaryConfinementExpectedValue;
            case JAIL -> jailExpectedValue;
        };
        return parseExpectedValue(value);
    }

    private @NotNull FlagExpectedValue parseExpectedValue(String value) {
        if (value == null || value.isBlank()) {
            return FlagExpectedValue.ALLOW;
        }
        try {
            return FlagExpectedValue.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return FlagExpectedValue.ALLOW;
        }
    }
}
