package net.democracycraft.homelandSecurity.internal.gameplay.engine.listener.scene;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPosition;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerPositionAndRotation;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.scene.CrimeScene;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.jspecify.annotations.NonNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class AsyncCrimeSceneListener extends PacketListenerAbstract {

    private final HomelandSecurity api;

    private final Map<UUID, Position> lastPositions = new ConcurrentHashMap<>();

    public AsyncCrimeSceneListener(HomelandSecurity api) {
        this.api = api;
    }

    @Override
    public void onPacketReceive(@NonNull PacketReceiveEvent event) {
        if (event.getPacketType() != PacketType.Play.Client.PLAYER_POSITION &&
                event.getPacketType() != PacketType.Play.Client.PLAYER_POSITION_AND_ROTATION) {
            return;
        }

        double x, y, z;
        if (event.getPacketType() == PacketType.Play.Client.PLAYER_POSITION) {
            var wrapper = new WrapperPlayClientPlayerPosition(event);
            x = wrapper.getPosition().getX();
            y = wrapper.getPosition().getY();
            z = wrapper.getPosition().getZ();
        } else {
            var wrapper = new WrapperPlayClientPlayerPositionAndRotation(event);
            x = wrapper.getPosition().getX();
            y = wrapper.getPosition().getY();
            z = wrapper.getPosition().getZ();
        }

        UUID uid = event.getUser().getUUID();
        Position lastPos = lastPositions.get(uid);

        if (lastPos != null && lastPos.x == x && lastPos.y == y && lastPos.z == z) {
            return;
        }

        // update cache
        lastPositions.put(uid, new Position(x, y, z));

        // Skip if investigation manager is not initialized yet
        if (!api.isInvestigationManagerReady()) {
            return;
        }

        for (Investigation<?,?> investigation : api.getInvestigationManager().getInvestigations()) {

            if (investigation.getStatus() == InvestigationStatus.CLOSED) {
                continue;
            }

            CrimeScene<?> crimeScene = investigation.getCrimeScene();
            if (crimeScene == null) continue;

            BoundingBox region = crimeScene.getBoundingBox();

            // trigger zone to hide / show borders (smaller than full region for smoother transitions)
            BoundingBox triggerZone = region.clone().expand(-1.2, 0, -1.2);

            // async math check using the TRIGGER zone, not the full region
            boolean isNowInside = triggerZone.contains(x, y, z);
            boolean wasInside = (lastPos != null) && triggerZone.contains(lastPos.x, lastPos.y, lastPos.z);

            // skip if no state change
            if (isNowInside == wasInside) {
                continue;
            }

            new BukkitRunnable(){
                @Override
                public void run() {
                    var player = Bukkit.getPlayer(uid);
                    if (player == null || !player.isOnline()) return;

                    // check world
                    if (!player.getWorld().equals(crimeScene.getCenterLocation().getWorld())) {
                        return;
                    }

                    if (isNowInside) {
                        crimeScene.managePlayerEntry(player);
                    } else {
                        crimeScene.managePlayerExit(player);
                    }
                }
            }.runTask(api);
        }
    }


    private record Position(double x, double y, double z) {}
}
