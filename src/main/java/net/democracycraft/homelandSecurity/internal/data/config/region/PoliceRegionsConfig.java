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

    @ConfigValue(fieldName = "government-account-flag", comment = "WorldGuard flag naming the government whose treasury pays for police work in a region. Set it on a town or a jail; regions without it fund nothing. Its value is either a Treasury account id (a number) or the UUID that owns a government account - use the account id for a government that is not a real account, since it has no owner UUID to be found by. Nested regions resolve by WorldGuard priority, highest first, so a prison inside a town pays its own police by outranking it. Example: /rg flag <region> police-government-account 42")
    private final String governmentAccountFlag;


    public PoliceRegionsConfig(
            @NotNull String processingRoomFlag,
            @NotNull String solitaryConfinementFlag,
            @NotNull String solitaryConfinementJailFlag,
            @NotNull String processingRoomJailFlag,
            @NotNull String jailFlag,
            @NotNull String jailMineFlag,
            @NotNull String governmentAccountFlag
    ) {
        this.processingRoomFlag = processingRoomFlag;
        this.solitaryConfinementFlag = solitaryConfinementFlag;
        this.solitaryConfinementJailFlag = solitaryConfinementJailFlag;
        this.processingRoomJailFlag = processingRoomJailFlag;
        this.jailFlag = jailFlag;
        this.jailMineFlag = jailMineFlag;
        this.governmentAccountFlag = governmentAccountFlag;
    }
    public PoliceRegionsConfig(@NotNull GeneratedPoliceRegionsConfig generated) {
        this(
                generated.getProcessingRoomFlag(),
                generated.getSolitaryConfinementFlag(),
                generated.getSolitaryConfinementJailFlag(),
                generated.getProcessingRoomJailFlag(),
                generated.getJailFlag(),
                generated.getJailMineFlag(),
                generated.getGovernmentAccountFlag()
        );
    }
    /**
     * The flag naming the government that pays for police work in a region.
     * <p>
     * Deliberately not a {@link PoliceFlagType}: every region is tested against every type and
     * indexed on a match, so a town wearing this flag would start answering yes to
     * {@code isPoliceRegion} and pick up the fugitive and solitary handling that goes with it. This
     * flag says who funds a jurisdiction, not that the jurisdiction is a police facility.
     */
    public @NotNull String getGovernmentAccountFlagName() {
        return governmentAccountFlag;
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
