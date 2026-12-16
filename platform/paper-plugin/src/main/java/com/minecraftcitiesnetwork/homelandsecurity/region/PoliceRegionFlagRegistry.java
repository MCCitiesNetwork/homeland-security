package com.minecraftcitiesnetwork.homelandsecurity.region;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.association.RegionAssociable;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.StringFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Location;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

public class PoliceRegionFlagRegistry {

    private final @NotNull Logger logger;
    private final @NotNull FlagRegistry flagRegistry;

    // State flags (booleans)
    private final @NotNull StateFlag jailFlag;
    private final @NotNull StateFlag processingRoomFlag;
    private final @NotNull StateFlag solitaryConfinementFlag;
    private final @NotNull StateFlag jailMineFlag;

    private final @NotNull StringFlag solitaryConfinementJailFlag;

    private final @NotNull StringFlag processingRoomJailFlag;

    private final @NotNull StringFlag governmentAccountFlag;

    /** Allowed unless a region denies it: a death opens a case everywhere nobody switched that off. */
    private final @NotNull StateFlag murderCasesFlag;

    public PoliceRegionFlagRegistry(@NotNull Logger logger, @NotNull Supplier<PoliceRegionsSettings> policeRegionsConfigSupplier) {
        this.logger = logger;
        this.flagRegistry = WorldGuard.getInstance().getFlagRegistry();
        PoliceRegionsSettings policeRegionsConfig = policeRegionsConfigSupplier.get();
        // WorldGuard takes flags only while it loads, and the flags cannot follow a config reload.
        this.jailMineFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.JAIL_MINE), false);
        this.jailFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.JAIL), false);
        this.processingRoomFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.PROCESSING_ROOM), false);
        this.solitaryConfinementFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.SOLITARY_CONFINEMENT), false);
        this.solitaryConfinementJailFlag = registerOrCreateString(policeRegionsConfig.getFlagName(PoliceFlagType.SOLITARY_CONFINEMENT_JAIL));
        this.processingRoomJailFlag = registerOrCreateString(policeRegionsConfig.getFlagName(PoliceFlagType.PROCESSING_ROOM_JAIL));
        this.governmentAccountFlag = registerOrCreateString(policeRegionsConfig.governmentAccountFlagName());
        this.murderCasesFlag = registerOrCreateState(policeRegionsConfig.murderCasesFlagName(), true);
    }

    /**
     * Whether a death here opens a murder case: true unless a region here denies the murder cases
     * flag. WorldGuard settles overlapping regions by priority, so an arena inside a town can switch
     * cases off for itself alone.
     */
    public boolean opensMurderCases(@NotNull Location location) {
        if (location.getWorld() == null) {
            return true;
        }
        RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
        return query.testState(BukkitAdapter.adapt(location), (RegionAssociable) null, murderCasesFlag);
    }

    /**
     * The StateFlag named {@code flagName}: the one WorldGuard already holds, or a new one registered.
     * A flag is looked up before it is registered, so loading the plugin again on a running server (as
     * PlugMan does) reuses the flags the first load registered: WorldGuard keeps them, and refuses new
     * flags once it has started.
     *
     * @param allowedByDefault what a region that never set the flag reads as
     */
    private @NotNull StateFlag registerOrCreateState(@NotNull String flagName, boolean allowedByDefault) {
        return registerOrReuse(flagName, StateFlag.class, () -> new StateFlag(flagName, allowedByDefault));
    }

    /** {@link #registerOrCreateState}, for a StringFlag. */
    private @NotNull StringFlag registerOrCreateString(@NotNull String flagName) {
        return registerOrReuse(flagName, StringFlag.class, () -> new StringFlag(flagName));
    }

    private <F extends Flag<?>> @NotNull F registerOrReuse(@NotNull String flagName, @NotNull Class<F> type,
                                                           @NotNull Supplier<F> create) {
        String kind = type.getSimpleName();
        Flag<?> existing = flagRegistry.get(flagName);
        if (type.isInstance(existing)) {
            StyledLog.debug(logger, "Regions", "Using the WorldGuard " + kind + " '" + flagName + "' already registered.");
            return type.cast(existing);
        }
        F flag = create.get();
        if (existing != null) {
            StyledLog.error(logger, "Regions", "Flag '" + flagName + "' is already registered by another plugin as a "
                    + existing.getClass().getSimpleName() + ", not a " + kind + ". Give this flag another name in the police regions config.");
            return flag;
        }
        try {
            flagRegistry.register(flag);
            StyledLog.debug(logger, "Regions", "WorldGuard " + kind + " '" + flagName + "' successfully registered.");
            return flag;
        } catch (FlagConflictException e) {
            // Declared by register; the lookup above already found no flag by this name.
            StyledLog.error(logger, "Regions", "WorldGuard reported a conflict for the flag '" + flagName + "'", e);
            return flag;
        } catch (IllegalStateException e) {
            // WorldGuard has started and takes no new flags: a flag added to the config, or renamed, while
            // the server ran. Regions cannot read it until the next restart.
            StyledLog.error(logger, "Regions", "WorldGuard would not register the " + kind + " '" + flagName
                    + "' because the server has already started. Restart the server for this flag to work.");
            return flag;
        }
    }

    /**
     * Checks if a generic WorldGuard flag matches a specific internal PoliceFlagType mapping.
     *
     * @param flag The generic flag instance to compare.
     * @param flagType The target police flag type enum.
     * @return true if the checked flag corresponds to the expected custom flag type.
     */
    public boolean isFlagType(@NotNull Flag<?> flag, @NotNull PoliceFlagType flagType) {
        Flag<?> targetFlag = getFlagInstance(flagType);
        return flag.equals(targetFlag);
    }

    /**
     * Resolves the current internal generic Flag instance assigned to a specific PoliceFlagType.
     *
     * @param type The police flag type enum.
     * @return The matching Flag instance (StateFlag or StringFlag).
     */
    public @NotNull Flag<?> getFlagInstance(@NotNull PoliceFlagType type) {
        return switch (type) {
            case JAIL -> jailFlag;
            case PROCESSING_ROOM -> processingRoomFlag;
            case SOLITARY_CONFINEMENT -> solitaryConfinementFlag;
            case SOLITARY_CONFINEMENT_JAIL -> solitaryConfinementJailFlag;
            case PROCESSING_ROOM_JAIL -> processingRoomJailFlag;
            case JAIL_MINE -> jailMineFlag;
        };
    }

    public @NotNull StateFlag jailFlag() {
        return jailFlag;
    }

    public @NotNull StateFlag processingRoomFlag() {
        return processingRoomFlag;
    }

    public @NotNull StateFlag solitaryConfinementFlag() {
        return solitaryConfinementFlag;
    }

    public @NotNull StringFlag processingRoomJailFlag() {
        return processingRoomJailFlag;
    }

    public @NotNull StringFlag solitaryConfinementJailFlag(){
        return solitaryConfinementJailFlag;
    }

    public @NotNull StringFlag governmentAccountFlag() {
        return governmentAccountFlag;
    }
}