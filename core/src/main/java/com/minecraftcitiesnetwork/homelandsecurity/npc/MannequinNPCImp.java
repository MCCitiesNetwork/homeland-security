package com.minecraftcitiesnetwork.homelandsecurity.npc;

import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.destroystokyo.paper.SkinParts;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.MannequinNPC;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * A player's corpse as a mannequin. The server writes its entity data, so the client always gets
 * the layout its own version expects - a packet-built fake player carries hand-written field
 * indices, and one left behind by a version change disconnects everyone who sees the body.
 * <p>
 * Visibility and the unsaved, rebuilt-on-demand entity are {@link EntityNPCImp}'s; this class only
 * makes the entity look like the player lying dead.
 */
public final class MannequinNPCImp extends EntityNPCImp<Mannequin> implements MannequinNPC {

    /** A mannequin in the default skin, in the world and registered with the manager. */
    public static @NotNull MannequinNPCImp create(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String name,
            @NotNull Location location,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager
    ) {
        return registered(new MannequinNPCImp(playerUniqueIdentifier, name, location, plugin, npcManager));
    }

    /** A mannequin wearing {@code skin}, in the world and registered with the manager. */
    public static @NotNull MannequinNPCImp create(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String name,
            @NotNull Location location,
            @NotNull ProfileProperty skin,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager
    ) {
        return registered(new MannequinNPCImp(playerUniqueIdentifier, name, location, skin, plugin, npcManager));
    }

    private MannequinNPCImp(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String name,
            @NotNull Location location,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager
    ) {
        super(location, plugin, npcManager, Mannequin.class, mannequin -> dress(mannequin, playerUniqueIdentifier, name, _ -> { }));
    }

    private MannequinNPCImp(
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String name,
            @NotNull Location location,
            @NotNull ProfileProperty skin,
            @NotNull Plugin plugin, @NotNull Supplier<NPCManager> npcManager
    ) {
        super(location, plugin, npcManager, Mannequin.class,
                mannequin -> dress(mannequin, playerUniqueIdentifier, name, profile -> profile.setProperty(skin)));
    }

    private static void dress(
            @NotNull Mannequin mannequin,
            @NotNull UUID playerUniqueIdentifier,
            @NotNull String name,
            @NotNull Consumer<PlayerProfile> wearing
    ) {
        // The skin is the signed texture from the moment of death, so the profile is complete here
        // and the client never has to resolve it.
        PlayerProfile profile = Bukkit.createProfile(playerUniqueIdentifier, name);
        wearing.accept(profile);
        mannequin.setProfile(ResolvableProfile.resolvableProfile(profile));
        mannequin.setSkinParts(SkinParts.allParts());
        // A mannequin is labelled "NPC" under its name by default. The name is the victim's, as a
        // player's own tag would read.
        mannequin.setDescription(null);
        mannequin.customName(Component.text(name));
        mannequin.setCustomNameVisible(true);
        mannequin.setImmovable(true);

        Pose pose = isAgainstWall(mannequin.getLocation()) ? Pose.SWIMMING : Pose.SLEEPING;
        if (Mannequin.validPoses().contains(pose)) {
            mannequin.setPose(pose, true);
        }
    }

    /**
     * Whether a solid block stands two blocks away on any side. Lying flat into a wall would sink
     * the body into it, so a body against one lies prone instead - the same test the packet corpse
     * made.
     */
    private static boolean isAgainstWall(@NotNull Location location) {
        Location center = location.toCenterLocation();
        int[][] offsets = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}};
        for (int[] offset : offsets) {
            if (!center.clone().add(offset[0], 0, offset[1]).getBlock().isPassable()) {
                return true;
            }
        }
        return false;
    }
}
