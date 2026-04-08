package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.PlayerCorpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.api.util.npc.NPC;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class MurderCrimeSceneImp extends CrimeSceneImp<MurderInvestigation, MurderCrimeSceneConfig> implements MurderCrimeScene {

    private final List<PacketBrushableAdapter> brushableAdapters;

    private boolean brushablesActivated = false;

    public MurderCrimeSceneImp(@NonNull MurderInvestigation investigation, @NotNull HomelandSecurity api, @NotNull MurderCrimeSceneConfig config) {
        super(investigation, api, config);

        List<ItemClue> itemClues = investigation.getClueManager().getCluesByType(ItemClue.class).stream().toList();

        api.getLogger().info("[MurderCrimeScene] Creating crime scene for investigation: " + investigation.getUniqueIdentifier());
        api.getLogger().info("[MurderCrimeScene] Total clues in investigation: " + investigation.getClues().size());
        api.getLogger().info("[MurderCrimeScene] ItemClues found: " + itemClues.size());

        // Log each ItemClue for debugging
        for (int i = 0; i < itemClues.size(); i++) {
            ItemClue clue = itemClues.get(i);
            clue.getItem();
            api.getLogger().info("[MurderCrimeScene] ItemClue[" + i + "]: uuid=" + clue.getUniqueIdentifier()
                    + ", item=" + clue.getItem().getType());
        }

        Map<ItemClue, Location> clueLocations = mapCluesToLocations(
                itemClues,
                investigation.getCrimeLocation(),
                config.getClueGenerationRadius(),
                config.getClueGenerationYTolerance()
        );

        api.getLogger().info("[MurderCrimeScene] Clue locations mapped: " + clueLocations.size()
                + " (radius: " + config.getClueGenerationRadius() + ", yTolerance: " + config.getClueGenerationYTolerance() + ")");

        // we're gonna resolve the original items for the clues here, this avoids saving an extra column for item clues
        var attacks = investigation.getFight().getAttacks();

        Iterator<ItemStack> meleeWeapons = attacks.stream()
                .filter(WeaponAttackDto.class::isInstance)
                .map(WeaponAttackDto.class::cast)
                .map(WeaponAttackDto::getItemStack)
                .iterator();

        Iterator<ItemStack> rangedWeapons = attacks.stream()
                .filter(ProjectileAttackDto.class::isInstance)
                .map(ProjectileAttackDto.class::cast)
                .map(ProjectileAttackDto::getItemStack)
                .iterator();

        // solve original item clue for each attack type
        var activeMeleeClues = api.getDrivenItemClueManager().getActiveCluesByAttackType(AttackType.MELEE);
        var activeProjectileClues = api.getDrivenItemClueManager().getActiveCluesByAttackType(AttackType.PROJECTILE);

        var fallbackMeleeItem = activeMeleeClues.stream().findFirst().orElseThrow().createItemStack();
        var fallbackRangedItem = activeProjectileClues.stream().findFirst().orElseThrow().createItemStack();

        this.brushableAdapters = clueLocations.entrySet().stream()
                .map(entry -> {
                    // resolve whether the clue is melee or projectile
                    AttackType attackType = null;
                    ItemStack itemKey = entry.getKey().getItem();

                    for (var drivenClue : activeProjectileClues) {
                        if (itemKey.getType() == drivenClue.getMaterial() &&
                            itemKey.getItemMeta() != null && itemKey.getItemMeta().hasDisplayName() &&
                            java.util.Objects.equals(itemKey.getItemMeta().displayName(), drivenClue.getName())) {
                            attackType = AttackType.PROJECTILE;
                            break;
                        }
                    }

                    if (attackType == null) {
                        for (var drivenClue : activeMeleeClues) {
                            if (itemKey.getType() == drivenClue.getMaterial() &&
                                itemKey.getItemMeta() != null && itemKey.getItemMeta().hasDisplayName() &&
                                java.util.Objects.equals(itemKey.getItemMeta().displayName(), drivenClue.getName())) {
                                attackType = AttackType.MELEE;
                                break;
                            }
                        }
                    }

                    ItemStack fakeOriginalItem = switch (attackType) {
                        case MELEE ->
                                meleeWeapons.hasNext() ? meleeWeapons.next() : fallbackMeleeItem; // apply item clue's if we run out (we shouldn't)
                        case PROJECTILE ->
                                rangedWeapons.hasNext() ? rangedWeapons.next() : fallbackRangedItem; // apply item clue's if we run out (we shouldn't)
                        case null ->
                                throw new IllegalStateException("Could not determine attack type for clue: " + entry.getKey().getUniqueIdentifier() + " Check your driven clue configuration");
                        default -> entry.getKey().getItem(); // fallback to the clue item itself
                    };

                    return PacketBrushableAdapter.of(
                            entry.getValue(),
                            entry.getKey().getItem(),
                            fakeOriginalItem,
                            api.getBrushableAdapterConfig(),
                            entry.getKey(),
                            investigation
                    );
                }).collect(Collectors.toList());

        api.getLogger().info("[MurderCrimeScene] Brushable adapters created: " + brushableAdapters.size());
    }

    @Override
    public void showCluesDisplay(Player player) {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            // Only show display for non-revealed clues
            if (brushableAdapter.isHidden()) {
                brushableAdapter.showDisplay(player);
            }
        }
    }

    @Override
    public void showCluesHints(Player player) {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            // Only show hints for non-revealed clues
            if (brushableAdapter.isHidden()) {
                brushableAdapter.showHint(player);
            }
        }
    }

    @Override
    public void activateBrushables() {
        if (!brushablesActivated) {
            for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
                api.getPacketBrushableManager().register(brushableAdapter); //  registers to manager first so the block never changes for the user
                brushableAdapter.apply(api, getPlayersInScene().toArray(new Player[0])); // apply to all current players in scene
            }
            brushablesActivated = true;
        }
    }

    @Override
    public void deactivateBrushables() {
        if (!brushablesActivated) return;
        for (BrushableAdapter brushableAdapter : brushableAdapters) {
            brushableAdapter.restore();
        }

        brushablesActivated = false;
    }

    @Override
    public void hideCluesDisplay(Player player) {
        for (BrushableAdapter brushableAdapter : brushableAdapters) {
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
        int yToleranceFails = 0;
        int occludingFails = 0;
        int aboveEmptyFails = 0;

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
                yToleranceFails++;
                continue;
            }

            Block candidateBlock = world.getBlockAt(x, highestY, z);

            // only full blocks
            if (!candidateBlock.getType().isOccluding()) {
                occludingFails++;
                continue;
            }

            // empty on top
            Block blockAbove = candidateBlock.getRelative(BlockFace.UP);
            if (!blockAbove.isEmpty()) {
                aboveEmptyFails++;
                continue;
            }


            Location finalLoc = candidateBlock.getLocation().clone();

            finalLoc.setYaw(center.getYaw());
            finalLoc.setPitch(center.getPitch());

            results.add(finalLoc);
        }

        api.getLogger().info("[MurderCrimeScene] getBuriedLocations stats: requested=" + amount
                + ", found=" + results.size()
                + ", attempts=" + attempts
                + ", yToleranceFails=" + yToleranceFails
                + ", occludingFails=" + occludingFails
                + ", aboveEmptyFails=" + aboveEmptyFails);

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
