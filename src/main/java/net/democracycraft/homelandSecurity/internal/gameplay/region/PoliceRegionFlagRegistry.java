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

import java.util.function.Supplier;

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
            StyledLog.debug(plugin.getComponentLogger(), "Regions", "Using the WorldGuard " + kind + " '" + flagName + "' already registered.");
            return type.cast(existing);
        }
        F flag = create.get();
        if (existing != null) {
            StyledLog.error(plugin.getComponentLogger(), "Regions", "Flag '" + flagName + "' is already registered by another plugin as a "
                    + existing.getClass().getSimpleName() + ", not a " + kind + ". Give this flag another name in the police regions config.");
            return flag;
        }
        try {
            flagRegistry.register(flag);
            StyledLog.debug(plugin.getComponentLogger(), "Regions", "WorldGuard " + kind + " '" + flagName + "' successfully registered.");
            return flag;
        } catch (FlagConflictException e) {
            // Declared by register; the lookup above already found no flag by this name.
            StyledLog.error(plugin.getComponentLogger(), "Regions", "WorldGuard reported a conflict for the flag '" + flagName + "': " + e.getMessage());
            return flag;
        } catch (IllegalStateException e) {
            // WorldGuard has started and takes no new flags: a flag added to the config, or renamed, while
            // the server ran. Regions cannot read it until the next restart.
            StyledLog.error(plugin.getComponentLogger(), "Regions", "WorldGuard would not register the " + kind + " '" + flagName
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