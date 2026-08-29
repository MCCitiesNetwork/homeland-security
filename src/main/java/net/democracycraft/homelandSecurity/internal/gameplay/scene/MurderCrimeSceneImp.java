package net.democracycraft.homelandSecurity.internal.gameplay.scene;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackType;
import net.democracycraft.homelandSecurity.api.data.damage.ProjectileAttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.WeaponAttackDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.BrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.brushable.PacketBrushableAdapter;
import net.democracycraft.homelandSecurity.api.gameplay.scene.MurderCrimeScene;
import net.democracycraft.homelandSecurity.internal.data.config.game.scene.MurderCrimeSceneConfig;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Brushable;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class MurderCrimeSceneImp extends CrimeSceneImp<MurderInvestigation, MurderCrimeSceneConfig> implements MurderCrimeScene {

    private final List<PacketBrushableAdapter> brushableAdapters;

    private boolean brushablesActivated = false;

    public MurderCrimeSceneImp(
            @NotNull MurderInvestigation investigation,
            @NotNull HomelandSecurity api,
            @NotNull MurderCrimeSceneConfig config
    ) {
        super(investigation, api, config);

        List<ItemClue> itemClues = investigation.getClueManager()
                .getCluesByType(ItemClue.class)
                .stream()
                .toList();

        // Not logged: a scene is built for every open case at boot as well as on every death, and
        // the clue counts it would print are already in the load summary and the death line.
        Map<ItemClue, Location> clueLocations = mapCluesToLocations(
                itemClues,
                investigation.getCrimeLocation(),
                config.getClueGenerationRadius(),
                config.getClueGenerationYTolerance()
        );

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

        var fallbackMeleeItem = activeMeleeClues.stream()
                .findFirst()
                .orElseThrow()
                .createItemStack();

        var fallbackRangedItem = activeProjectileClues.stream()
                .findFirst()
                .orElseThrow()
                .createItemStack();

        this.brushableAdapters = createPacketBrushableAdapters(
                investigation,
                clueLocations,
                meleeWeapons,
                fallbackMeleeItem,
                rangedWeapons,
                fallbackRangedItem
        );
    }

    private @NotNull List<PacketBrushableAdapter> createPacketBrushableAdapters(
            @NotNull MurderInvestigation investigation,
            @NotNull Map<ItemClue, Location> clueLocations,
            @NotNull Iterator<ItemStack> meleeWeapons,
            @NotNull ItemStack fallbackMeleeItem,
            @NotNull Iterator<ItemStack> rangedWeapons,
            @NotNull ItemStack fallbackRangedItem
    ) {
        return clueLocations.entrySet().stream()
                .map(entry -> {
                    ItemClue clue = entry.getKey();
                    AttackType attackType = resolveAttackType(clue);

                    ItemStack fakeOriginalItem = switch (attackType) {
                        case MELEE ->
                                meleeWeapons.hasNext() ? meleeWeapons.next() : fallbackMeleeItem; // apply item clue's if we run out (we shouldn't)
                        case PROJECTILE ->
                                rangedWeapons.hasNext() ? rangedWeapons.next() : fallbackRangedItem; // apply item clue's if we run out (we shouldn't)
                        default -> clue.getItem(); // fallback to the clue item itself
                    };

                    return PacketBrushableAdapter.of(
                            entry.getValue(),
                            clue.getItem(),
                            fakeOriginalItem,
                            api.getBrushableAdapterConfig(),
                            clue,
                            investigation,
                            api
                    );
                }).collect(Collectors.toList());
    }

    /**
     * Verifies that the clue UUID tagged on the item's PDC ({@code CLUE_UNIQUE_IDENTIFIER}) matches the
     * clue it's supposed to represent.
     * <p>
     * There are no legacy items to account for (not yet in production), so every item clue is expected
     * to carry this tag. A missing, malformed, or mismatched UUID means the item can't be trusted and
     * counts as a failed verification.
     */
    private boolean isClueIdentityVerified(@NotNull ItemStack item, @NotNull ItemClue clue) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;

        String extractedIdString = meta.getPersistentDataContainer().get(
                HomelandSecurityNamespacedKey.CLUE_UNIQUE_IDENTIFIER.getKey(),
                PersistentDataType.STRING
        );

        if (extractedIdString == null) {
            api.getComponentLogger().warn(
                    Component.text()
                            .append(Component.text("[MurderCrimeScene] ", NamedTextColor.GOLD, TextDecoration.BOLD))
                            .append(Component.text("Clue ", NamedTextColor.GRAY))
                            .append(Component.text(clue.getUniqueIdentifier().toString(), NamedTextColor.YELLOW))
                            .append(Component.text(" item missing tag ", NamedTextColor.GRAY))
                            .append(Component.text("(clue_unique_identifier)", NamedTextColor.DARK_GRAY))
                            .append(Component.text(" - falling back", NamedTextColor.RED))
                            .build()
            );
            return false;
        }

        UUID extractedClueId;
        try {
            extractedClueId = UUID.fromString(extractedIdString);
        } catch (IllegalArgumentException e) {
            api.getComponentLogger().warn(
                    Component.text()
                            .append(Component.text("[MurderCrimeScene] ", NamedTextColor.GOLD, TextDecoration.BOLD))
                            .append(Component.text("Clue ", NamedTextColor.GRAY))
                            .append(Component.text(clue.getUniqueIdentifier().toString(), NamedTextColor.YELLOW))
                            .append(Component.text(" item has malformed UUID tag — falling back", NamedTextColor.RED))
                            .build()
            );
            return false;
        }

        boolean matches = extractedClueId.equals(clue.getUniqueIdentifier());
        if (!matches) {
            api.getComponentLogger().warn(
                    Component.text()
                            .append(Component.text("[MurderCrimeScene] ", NamedTextColor.GOLD, TextDecoration.BOLD))
                            .append(Component.text("Clue UUID mismatch: found ", NamedTextColor.GRAY))
                            .append(Component.text(extractedClueId.toString(), NamedTextColor.RED))
                            .append(Component.text(", expected ", NamedTextColor.GRAY))
                            .append(Component.text(clue.getUniqueIdentifier().toString(), NamedTextColor.GREEN))
                            .append(Component.text(" - falling back", NamedTextColor.RED))
                            .build()
            );
        }
        return matches;
    }

    /**
     * Resolves the {@link AttackType} for a given item clue by reading {@code ATTACK_TYPE} from the item's
     * PDC, but only once the item's identity has been verified via {@link #isClueIdentityVerified}.
     * Falls back to {@link AttackType#MELEE} if the type can't be determined or verification fails.
     */
    private @NotNull AttackType resolveAttackType(@NotNull ItemClue clue) {
        ItemStack item = clue.getItem();
        AttackType attackType = null;

        if (isClueIdentityVerified(item, clue)) {
            try {
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    String attackStr = meta.getPersistentDataContainer().get(
                            HomelandSecurityNamespacedKey.ATTACK_TYPE.getKey(),
                            PersistentDataType.STRING
                    );
                    attackType = attackStr != null ? AttackType.valueOfIgnoreCase(attackStr) : null;
                }
            } catch (Exception ignored) {}
        }

        if (attackType == null) {
            api.getComponentLogger().warn(
                    Component.text()
                            .append(Component.text("[MurderCrimeScene] ", NamedTextColor.GOLD, TextDecoration.BOLD))
                            .append(Component.text("Could not resolve attack type for clue ", NamedTextColor.GRAY))
                            .append(Component.text(clue.getUniqueIdentifier().toString(), NamedTextColor.YELLOW))
                            .append(Component.text(" - falling back to ", NamedTextColor.GRAY))
                            .append(Component.text("MELEE", NamedTextColor.AQUA))
                            .append(Component.text(" (check configuration)", NamedTextColor.DARK_GRAY))
                            .build()
            );
            attackType = AttackType.MELEE;
        }

        return attackType;
    }

    @Override
    public void showCluesDisplay(@NotNull Player player) {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            // Only show display for non-revealed clues
            if (brushableAdapter.isHidden()) {
                brushableAdapter.showDisplay(player);
            }
        }
    }

    @Override
    public void showCluesHints(@NotNull Player player) {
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
                // A fresh activation starts every clue unrevealed: the reveal pipeline ignores
                // revealed adapters, so a flag left over from an aborted run would make the clue
                // permanently unbrushable and the replayed minigame unwinnable.
                brushableAdapter.setRevealed(false);
                api.getPacketBrushableManager().register(brushableAdapter); //  registers to manager first so the block never changes for the user
                brushableAdapter.apply(api, getPlayersInScene().toArray(new Player[0])); // apply to all current players in scene
            }
            brushablesActivated = true;
        }
    }

    @Override
    public void deactivateBrushables() {
        if (!brushablesActivated) {
            return;
        }
        disposeBrushables();
    }

    @Override
    public void disposeBrushables() {
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            api.getPacketBrushableManager().removeAdapter(brushableAdapter.getLocation()); // unregister first so the restore packet is not rewritten back to fake sand
            brushableAdapter.restore();
        }

        brushablesActivated = false;
    }

    @Override
    public void hideCluesDisplay(@NotNull Player player) {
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
    public @NotNull List<BrushableAdapter> getBrushableAdapters() {
        return this.brushableAdapters.stream().map(adapter -> (BrushableAdapter) adapter).toList();
    }

    @Override
    public boolean isBrushable(@NotNull BrushableAdapter brushableAdapter) {
        if(brushableAdapter instanceof PacketBrushableAdapter packetAdapter){
            return this.brushableAdapters.contains(packetAdapter);
        }
        return false;
    }

    @Override
    public void managePlayerEntry(@NotNull Player player) {
        Corpse<?> corpse = this.investigation.getCorpse();

        corpse.spawn(player);

        this.showBorders(player);

        if (investigation.isPerpetrator(player.getUniqueId())) {
            // only show clue displays to perpetrators on entry
            this.showCluesDisplay(player);
        }
    }

    @Override
    public void managePlayerExit(@NotNull Player player) {
        this.hideBorders(player);
        this.hideCluesDisplay(player);
        if(getPlayersInScene().isEmpty()){
            this.deactivateBrushables();
        }
    }

    /**
     * Picks distinct blocks to bury clues in.
     *
     * @param occupiedBlocks blocks already taken (the corpse's block and any clue placed before);
     *                       mutated as picks are made so no two clues share a block
     */
    private @NotNull List<Location> getBuriedLocations(
            @NotNull Location center,
            int amount,
            int radius,
            int yTolerance,
            @NotNull Set<String> occupiedBlocks
    ) {
        List<Location> results = new ArrayList<>();
        World world = center.getWorld();

        int maxAttempts = amount * 30; // avoid infinite loops
        int attempts = 0;

        while (results.size() < amount && attempts < maxAttempts) {
            attempts++;

            int dx = ThreadLocalRandom.current().nextInt(-radius, radius + 1);
            int dz = ThreadLocalRandom.current().nextInt(-radius, radius + 1);
            int x = center.getBlockX() + dx;
            int z = center.getBlockZ() + dz;

            int highestY = world.getHighestBlockYAt(x, z);
            Block candidateBlock = world.getBlockAt(x, highestY, z);

            if (!isValidBuriedLocation(candidateBlock, center, yTolerance)) {
                continue;
            }

            if (!occupiedBlocks.add(blockKey(candidateBlock))) {
                continue; // another clue already took this block
            }

            Location finalLoc = candidateBlock.getLocation().clone();
            finalLoc.setYaw(center.getYaw());
            finalLoc.setPitch(center.getPitch());

            results.add(finalLoc);
        }

        return results;
    }

    /**
     * Identity of a block for occupancy checks. Location equality also compares yaw and pitch,
     * which the placement code sets, so it cannot be used as a key here.
     */
    private static @NotNull String blockKey(@NotNull Block block) {
        return block.getWorld().getUID() + ":" + block.getX() + "," + block.getY() + "," + block.getZ();
    }

    private boolean isValidBuriedLocation(@NotNull Block candidateBlock, @NotNull Location center, int yTolerance) {
        if (Math.abs(candidateBlock.getY() - center.getBlockY()) > yTolerance) {
            return false;
        }

        if (!candidateBlock.getType().isSolid()) {
            return false;
        }

        // Instance checks, never material lists. isSolid() stays deliberately permissive so slabs
        // and stairs remain valid burial spots; these three reject what solidity cannot: the
        // brushable overwrite would erase a container's inventory (and any other block entity),
        // corrupt an openable, or hijack another scene's - or a natural - archeology block.
        BlockData candidateData = candidateBlock.getBlockData();
        if (candidateData instanceof Brushable) {
            return false;
        }
        if (candidateData instanceof Openable) {
            return false;
        }
        if (candidateBlock.getState() instanceof TileState) {
            return false;
        }

        Block blockAbove = candidateBlock.getRelative(BlockFace.UP);
        return blockAbove.isEmpty();
    }

    private @NotNull Map<ItemClue, Location> mapCluesToLocations(
            @NotNull List<ItemClue> clues,
            @NotNull Location center,
            int radius,
            int yTolerance
    ) {
        Map<ItemClue, Location> map = new HashMap<>();
        if (clues.isEmpty()) return map;

        List<ItemClue> unplacedClues = new ArrayList<>();

        Set<String> occupiedBlocks = new HashSet<>();
        occupiedBlocks.add(blockKey(center.getBlock()));

        for (ItemClue clue : clues) {
            Location originalLocation = clue.getLocation();
            Block originalBlock = originalLocation.getBlock();

            if (isValidBuriedLocation(originalBlock, center, yTolerance) && occupiedBlocks.add(blockKey(originalBlock))) {
                map.put(clue, originalLocation);
            } else {
                unplacedClues.add(clue);
            }
        }

        if (!unplacedClues.isEmpty()) {
            List<Location> validLocations = getBuriedLocations(center, unplacedClues.size(), radius, yTolerance, occupiedBlocks);

            int count = Math.min(unplacedClues.size(), validLocations.size());

            for (int i = 0; i < count; i++) {
                map.put(unplacedClues.get(i), validLocations.get(i));
            }
        }

        return map;
    }
}
