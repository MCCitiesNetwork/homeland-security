package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class MurderCrimeSceneImp extends CrimeSceneImp<MurderInvestigation, MurderCrimeSceneConfig> implements MurderCrimeScene {

    private final List<PacketBrushableAdapter> brushableAdapters;

    private boolean brushablesActivated = false;

    public MurderCrimeSceneImp(@NonNull MurderInvestigation investigation, @NotNull HomelandSecurityApi api, @NotNull MurderCrimeSceneConfig config) {
        super(investigation, api, config);

        List<ItemClue> itemClues = investigation.getClueManager().getCluesByType(ItemClue.class).stream().toList();

        Map<ItemClue, Location> clueLocations = mapCluesToLocations(
                itemClues,
                investigation.getCrimeLocation(),
                config.getClueGenerationRadius(),
                config.getClueGenerationYTolerance()
        );

        this.brushableAdapters = clueLocations.entrySet().stream()
                .map(entry -> PacketBrushableAdapter
                        .of(
                                entry.getValue(),
                                entry.getKey().getItem(),
                                api.getBrushableAdapterConfig()
                        )
                )
                .collect(Collectors.toList());
    }

    @Override
    public void showCluesDisplay(Player player) {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            brushableAdapter.showDisplay(player);
        }
    }

    @Override
    public void activateBrushables() {
        if (!brushablesActivated) {
            for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
                brushableAdapter.apply();
                api.getPacketBrushableManager().register(brushableAdapter);
            }
            brushablesActivated = true;
        }

        for (Player player : getPlayersInScene()) {
            sendBrushablePackets(player);
        }
    }

    @Override
    public void deactivateBrushables() {
        if (!brushablesActivated) return;
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            brushableAdapter.restore();
        }

        brushablesActivated = false;
    }

    @Override
    public void hideCluesDisplay(Player player) {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            brushableAdapter.hideDisplay(player);
        }
    }

    @Override
    public void sendBrushablePackets(@NotNull Player player) {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
           api.getPacketEventsAPI().getPlayerManager().sendPacket(player, brushableAdapter.getBlockChangePacket());
        }
    }

    @Override
    public void managePlayerEntry(Player player) {
        // Player is deep inside -> Show Wall
        boolean viewer = false;

        Corpse<?> corpse = this.investigation.getCorpse();
        if(corpse instanceof PlayerCorpse playerCorpse){
            NPC npc = playerCorpse.getNPC();
            if (npc.getViewers().contains(player.getUniqueId())){
                viewer = true;
            }
        }
        if (!viewer){
            corpse.spawn(player);
        }
        if (investigation.getPerpetrators().stream().anyMatch(perpetrator -> perpetrator.getUniqueIdentifier().equals(player.getUniqueId()))) {
            // only show clue displays to perpetrators on entry
            this.showBorders(player);
            this.showCluesDisplay(player);
        }
    }

    @Override
    public void managePlayerExit(Player player) {
        this.hideBorders(player);
        this.hideCluesDisplay(player);
        if(getPlayersInScene().isEmpty()){
            this.deactivateBrushables();
        }
    }

    private @NonNull List<Location> getBuriedLocations(@NonNull Location center, int amount, int radius, int yTolerance) {
        List<Location> results = new ArrayList<>();
        World world = center.getWorld();

        int maxAttempts = amount * 30; // avoid infinite loops
        int attempts = 0;

        while (results.size() < amount && attempts < maxAttempts) {
            attempts++;

            //  get random X,Z within radius
            int dx = ThreadLocalRandom.current().nextInt(-radius, radius + 1);
            int dz = ThreadLocalRandom.current().nextInt(-radius, radius + 1);
            int x = center.getBlockX() + dx;
            int z = center.getBlockZ() + dz;

            // get highest Y at (x,z)
            int highestY = world.getHighestBlockYAt(x, z);

            // is within yTolerance?
            if (Math.abs(highestY - center.getBlockY()) > yTolerance) {
                continue;
            }

            Block candidateBlock = world.getBlockAt(x, highestY, z);

            // only full blocks
            if (!candidateBlock.getType().isOccluding()) {
                continue;
            }

            // empty on top
            Block blockAbove = candidateBlock.getRelative(BlockFace.UP);
            if (!blockAbove.isEmpty()) {
                continue;
            }


            Location finalLoc = candidateBlock.getLocation().clone();

            finalLoc.setYaw(center.getYaw());
            finalLoc.setPitch(center.getPitch());

            results.add(finalLoc);
        }

        return results;
    }

    private @NonNull Map<ItemClue, Location> mapCluesToLocations(@NonNull List<ItemClue> clues, Location center, int radius, int yTolerance) {
        Map<ItemClue, Location> map = new HashMap<>();
        if (clues.isEmpty()) return map;

        // generate enough unique locations for all clues
        List<Location> validLocations = getBuriedLocations(center, clues.size(), radius, yTolerance);

        // if we found fewer locations than clues (unlikely but possible in bad terrain),
        // we only map what we found.
        int count = Math.min(clues.size(), validLocations.size());

        for (int i = 0; i < count; i++) {

            map.put(clues.get(i), validLocations.get(i));
        }

        return map;
    }
}
