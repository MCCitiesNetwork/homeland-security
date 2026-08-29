package net.democracycraft.homelandSecurity.internal.data.config.region;

import net.democracycraft.democracyLib.api.config.ConfigValue;
import net.democracycraft.democracyLib.api.config.Configurable;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import org.jetbrains.annotations.NotNull;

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

    // Solitary Confinement
    @ConfigValue(fieldName = "solitary-confinement-flag", comment = "WorldGuard flag name for solitary confinement regions")
    private final String solitaryConfinementFlag;

    @ConfigValue(fieldName = "solitary-confinement-jail-flag", comment = "WorldGuard flag name for solitary confinement regions and getting their main region")
    private final String solitaryConfinementJailFlag;

    @ConfigValue(fieldName = "processing-room-jail-flag", comment = "WorldGuard flag name for solitary confinement regions and getting their main region")
    private final String processingRoomJailFlag;

    // Jail
    @ConfigValue(fieldName = "jail-flag", comment = "WorldGuard flag name for jail regions")
    private final String jailFlag;

    @ConfigValue(fieldName = "jail-mine", comment = "WorldGuard flag name for jail mine regions")
    private final String jailMineFlag;


    public PoliceRegionsConfig(
            @NotNull String processingRoomFlag,
            @NotNull String solitaryConfinementFlag,
            @NotNull String solitaryConfinementJailFlag,
            @NotNull String processingRoomJailFlag,
            @NotNull String jailFlag,
            @NotNull String jailMineFlag
    ) {
        this.processingRoomFlag = processingRoomFlag;
        this.solitaryConfinementFlag = solitaryConfinementFlag;
        this.solitaryConfinementJailFlag = solitaryConfinementJailFlag;
        this.processingRoomJailFlag = processingRoomJailFlag;
        this.jailFlag = jailFlag;
        this.jailMineFlag = jailMineFlag;
    }
    public PoliceRegionsConfig(@NotNull GeneratedPoliceRegionsConfig generated) {
        this(
                generated.getProcessingRoomFlag(),
                generated.getSolitaryConfinementFlag(),
                generated.getSolitaryConfinementJailFlag(),
                generated.getProcessingRoomJailFlag(),
                generated.getJailFlag(),
                generated.getJailMineFlag()
        );
    }
    /**
     * Gets the flag name for the specified police region type.
     */
    public @NotNull String getFlagName(@NotNull PoliceFlagType type) {
        return switch (type) {
            case PROCESSING_ROOM -> processingRoomFlag;
            case PROCESSING_ROOM_JAIL -> processingRoomJailFlag;
            case SOLITARY_CONFINEMENT -> solitaryConfinementFlag;
            case SOLITARY_CONFINEMENT_JAIL -> solitaryConfinementJailFlag;
            case JAIL -> jailFlag;
            case JAIL_MINE -> jailMineFlag;
        };
    }


}
