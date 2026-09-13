package net.democracycraft.homelandSecurity.internal.gameplay.region;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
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
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.region.PoliceFlagType;
import net.democracycraft.homelandSecurity.internal.data.config.region.PoliceRegionsConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PoliceRegionFlagRegistry {

    private final HomelandSecurity plugin;
    private final FlagRegistry flagRegistry;
    private final PoliceRegionsConfig policeRegionsConfig;

    // State flags (booleans)
    private StateFlag jailFlag;
    private StateFlag processingRoomFlag;
    private StateFlag solitaryConfinementFlag;
    private StateFlag jailMineFlag;

    private StringFlag solitaryConfinementJailFlag;

    private StringFlag processingRoomJailFlag;

    private StringFlag governmentAccountFlag;

    /** Allowed unless a region denies it: a death opens a case everywhere nobody switched that off. */
    private StateFlag murderCasesFlag;

    public PoliceRegionFlagRegistry(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
        this.flagRegistry = WorldGuard.getInstance().getFlagRegistry();
        this.policeRegionsConfig = plugin.getPoliceRegionsConfig();
    }

    public void registerFlags() {
        this.jailMineFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.JAIL_MINE), false);
        this.jailFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.JAIL), false);
        this.processingRoomFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.PROCESSING_ROOM), false);
        this.solitaryConfinementFlag = registerOrCreateState(policeRegionsConfig.getFlagName(PoliceFlagType.SOLITARY_CONFINEMENT), false);
        this.solitaryConfinementJailFlag = registerOrCreateString(policeRegionsConfig.getFlagName(PoliceFlagType.SOLITARY_CONFINEMENT_JAIL));
        this.processingRoomJailFlag = registerOrCreateString(policeRegionsConfig.getFlagName(PoliceFlagType.PROCESSING_ROOM_JAIL));
        this.governmentAccountFlag = registerOrCreateString(policeRegionsConfig.getGovernmentAccountFlagName());
        this.murderCasesFlag = registerOrCreateState(policeRegionsConfig.getMurderCasesFlagName(), true);
    }

    /**
     * Whether a death here opens a murder case: true unless a region here denies the murder cases
     * flag. WorldGuard settles overlapping regions by priority, so an arena inside a town can switch
     * cases off for itself alone.
     */
    public boolean opensMurderCases(@NotNull Location location) {
        if (murderCasesFlag == null || location.getWorld() == null) {
            return true;
        }
        RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
        return query.testState(BukkitAdapter.adapt(location), (RegionAssociable) null, murderCasesFlag);
    }

    /**
     * Tries to register a custom StateFlag (boolean) into the WorldGuard registry.
     *
     * @param allowedByDefault what a region that never set the flag reads as
     */
    private @NotNull StateFlag registerOrCreateState(@NotNull String flagName, boolean allowedByDefault) {
        StateFlag flag = new StateFlag(flagName, allowedByDefault);
        try {
            flagRegistry.register(flag);
            StyledLog.debug(plugin.getComponentLogger(), "Regions", "WorldGuard StateFlag '" + flagName + "' successfully registered.");
            return flag;
        } catch (FlagConflictException e) {
            Flag<?> existing = flagRegistry.get(flagName);
            if (existing instanceof StateFlag) {
                StyledLog.warn(plugin.getComponentLogger(), "Regions", "StateFlag '" + flagName + "' is already registered. Using existing reference.");
                return (StateFlag) existing;
            } else {
                StyledLog.error(plugin.getComponentLogger(), "Regions", "Flag Conflict: Flag '" + flagName + "' already exists but it is NOT a StateFlag instance.");
                return flag;
            }
        } catch (Exception e) {
            StyledLog.error(plugin.getComponentLogger(), "Regions", "Unknown error occurred while registering StateFlag '" + flagName + "': " + e.getMessage());
            return flag;
        }
    }

    /**
     * Tries to register a custom StringFlag into the WorldGuard registry.
     */
    private @NotNull StringFlag registerOrCreateString(@NotNull String flagName) {
        StringFlag flag = new StringFlag(flagName);
        try {
            flagRegistry.register(flag);
            StyledLog.debug(plugin.getComponentLogger(), "Regions", "WorldGuard StringFlag '" + flagName + "' successfully registered.");
            return flag;
        } catch (FlagConflictException e) {
            Flag<?> existing = flagRegistry.get(flagName);
            if (existing instanceof StringFlag) {
                StyledLog.warn(plugin.getComponentLogger(), "Regions", "StringFlag '" + flagName + "' is already registered. Using existing reference.");
                return (StringFlag) existing;
            } else {
                StyledLog.error(plugin.getComponentLogger(), "Regions", "Flag Conflict: Flag '" + flagName + "' already exists but it is NOT a StringFlag instance.");
                return flag;
            }
        } catch (Exception e) {
            StyledLog.error(plugin.getComponentLogger(), "Regions", "Unknown error occurred while registering StringFlag '" + flagName + "': " + e.getMessage());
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
    public boolean isFlagType(@Nullable Flag<?> flag, @NotNull PoliceFlagType flagType) {
        if (flag == null) return false;

        Flag<?> targetFlag = getFlagInstance(flagType);
        return flag.equals(targetFlag);
    }

    /**
     * Resolves the current internal generic Flag instance assigned to a specific PoliceFlagType.
     *
     * @param type The police flag type enum.
     * @return The matching Flag instance (StateFlag or StringFlag), or null if uninitialized.
     */
    @Nullable
    public Flag<?> getFlagInstance(@NotNull PoliceFlagType type) {
        return switch (type) {
            case JAIL -> jailFlag;
            case PROCESSING_ROOM -> processingRoomFlag;
            case SOLITARY_CONFINEMENT -> solitaryConfinementFlag;
            case SOLITARY_CONFINEMENT_JAIL -> solitaryConfinementJailFlag;
            case PROCESSING_ROOM_JAIL -> processingRoomJailFlag;
            case JAIL_MINE -> jailMineFlag;
        };
    }

    public @NotNull StateFlag getJailFlag() {
        return jailFlag;
    }

    public @NotNull StateFlag getProcessingRoomFlag() {
        return processingRoomFlag;
    }

    public @NotNull StateFlag getSolitaryConfinementFlag() {
        return solitaryConfinementFlag;
    }

    public @NotNull StringFlag getProcessingRoomJailFlag() {
        return processingRoomJailFlag;
    }

    public @NotNull StringFlag getSolitaryConfinementJailFlag(){
        return solitaryConfinementJailFlag;
    }

    public @NotNull StringFlag getGovernmentAccountFlag() {
        return governmentAccountFlag;
    }
}