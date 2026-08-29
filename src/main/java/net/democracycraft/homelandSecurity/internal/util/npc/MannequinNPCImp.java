/**
package net.democracycraft.homelandSecurity.internal.util.npc;

import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.npc.MannequinNPC;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Pose;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Optional;
import java.util.logging.Level;

public class MannequinNPCImp extends EntityNPCImp<Mannequin> implements MannequinNPC {

    private final @NotNull PlayerSnapshot playerSnapshot;

    private @Nullable PlayerProfile playerProfile;

    private static final String TEXTURES_PROPERTY = "textures";

    public MannequinNPCImp(
            @NotNull PlayerSnapshot playerSnapshot,
            @NotNull HomelandSecurity plugin
    ) {
        super(playerSnapshot.location(), plugin, Mannequin.class);
        this.playerSnapshot = playerSnapshot;
        update(plugin, playerSnapshot);
    }

    @SuppressWarnings("UnstableApiUsage") // ResolvableProfile is experimental
    public void update(@NotNull HomelandSecurity plugin, @NotNull PlayerSnapshot playerSnapshot) {
        var uuid = playerSnapshot.profile().getUUID();

        plugin.getMojangService().getSkin(uuid).thenAccept(skin -> {
            if (skin == null) {
                StyledLog.warn(plugin.getComponentLogger(), "NPC", "No skin data found for player " + uuid);
                return;
            }

            var profile = Bukkit.createProfile(uuid);
            profile.setProperty(new ProfileProperty(TEXTURES_PROPERTY, skin.value(), skin.signature()));

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!getEntity().isValid()) {
                    return;
                }
                playerProfile = profile;
                getEntity().setProfile(ResolvableProfile.resolvableProfile(profile));
            });
        }).exceptionally(throwable -> {
            StyledLog.error(plugin.getComponentLogger(), "NPC", "Failed to fetch skin for player " + uuid, throwable);
            playerProfile = null;
            return null;
        });

        updateWallRelativePose();
    }

    void updateWallRelativePose(){
        if (!getEntity().isValid()) {
            return;
        }

        Location loc = getEntity().getLocation();
        boolean againstWall = isCorpseAgainstWall(loc);

        if (againstWall) {
            getEntity().setPose(Pose.SWIMMING);
        } else {
            getEntity().setPose(Pose.SLEEPING);
        }
    }

    private boolean isCorpseAgainstWall(@NotNull Location loc) {
        Location checkLoc = loc.clone().toCenterLocation();
        double checkDistance = 2.0;

        // Check all 4 cardinal directions
        Vector[] directions = {
                new Vector(1, 0, 0),    // +X
                new Vector(-1, 0, 0),   // -X
                new Vector(0, 0, 1),    // +Z
                new Vector(0, 0, -1)    // -Z
        };

        for (Vector dir : directions) {
            Location testLoc = checkLoc.clone().add(dir.multiply(checkDistance));
            if (!testLoc.getBlock().isPassable()) {
                return true;
            }
        }

        return false;
    }

    @Override
    public @NotNull PlayerSnapshot getSnapshot() {
        return playerSnapshot;
    }

    public @NotNull Optional<PlayerProfile> getPlayerProfile() {
        return Optional.ofNullable(playerProfile);
    }
}
**/
