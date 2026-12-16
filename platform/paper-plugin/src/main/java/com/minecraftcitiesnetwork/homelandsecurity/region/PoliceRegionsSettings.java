package com.minecraftcitiesnetwork.homelandsecurity.region;

import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import org.jetbrains.annotations.NotNull;

/**
 * Configuration for police region matching via WorldGuard flags.
 * <p>
 * Each police region type has a flag name and expected value that determines
 * whether a WorldGuard region is considered that type of police region.
 */
@ConfigSerializable
public record PoliceRegionsSettings(
        // Processing Room
        @Setting("processing-room-flag") @Required @NotNull String processingRoomFlag,
        // Solitary Confinement
        @Setting("solitary-confinement-flag") @Required @NotNull String solitaryConfinementFlag,
        @Setting("solitary-confinement-jail-flag") @Required @NotNull String solitaryConfinementJailFlag,
        @Setting("processing-room-jail-flag") @Required @NotNull String processingRoomJailFlag,
        // Jail
        @Setting("jail-flag") @Required @NotNull String jailFlag,
        @Setting("jail-mine") @Required @NotNull String jailMineFlag,
        @Setting("government-account-flag") @Required @NotNull String governmentAccountFlag,
        @Setting("murder-cases-flag") @Required @NotNull String murderCasesFlag
) {
    /**
     * The flag that switches murder cases off inside a region, for arenas and event areas.
     * <p>
     * Not a {@link PoliceFlagType} either, for the same reason as the government account flag: an
     * arena is not a police facility, and matching it as one would give it police handling.
     */
    public @NotNull String murderCasesFlagName() {
        return murderCasesFlag;
    }

    /**
     * The flag naming the government that pays for police work in a region.
     * <p>
     * Deliberately not a {@link PoliceFlagType}: every region is tested against every type and
     * indexed on a match, so a town wearing this flag would start answering yes to
     * {@code isPoliceRegion} and pick up the fugitive and solitary handling that goes with it. This
     * flag says who funds a jurisdiction, not that the jurisdiction is a police facility.
     */
    public @NotNull String governmentAccountFlagName() {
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
