package com.minecraftcitiesnetwork.homelandsecurity.scene;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.BrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.brushable.PacketBrushableAdapter;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.Minigame;
import com.minecraftcitiesnetwork.homelandsecurity.api.minigame.MinigameState;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.MurderCrimeScene;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.brushable.PacketBrushableAdapterImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.Firearms;
import com.minecraftcitiesnetwork.homelandsecurity.minigame.clue.MurderClueCaptureMinigame;
import com.minecraftcitiesnetwork.homelandsecurity.util.HomelandSecurityNamespacedKey;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

public class MurderCrimeSceneImp extends CrimeSceneImp<MurderInvestigation, MurderCrimeSceneConfig> implements MurderCrimeScene {

    /** The four horizontal neighbours of a cell, as x and z offsets. */
    private static final int @NotNull [][] HORIZONTAL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final @NotNull List<PacketBrushableAdapter> brushableAdapters = new ArrayList<>();

    private boolean brushablesActivated = false;
    private boolean cluesPlanned = false;

    public MurderCrimeSceneImp(
            @NotNull MurderInvestigation investigation,
            @NotNull SceneHost api,
            @NotNull MurderCrimeSceneConfig config
    ) {
        super(investigation, api, config);
        // Deliberately no world work here. A scene is built for every open case at boot, and the
        // burial planning reads hundreds of blocks per scene - each one a synchronous chunk load
        // when the chunk is cold, which at boot they all are. Planning waits for the first thing
        // that can actually observe a buried clue; see ensureCluesPlanned.
    }

    /**
     * Plans where this scene's clues are buried, the first time anything can observe them.
     * <p>
     * Exactly two things ever look at a burial spot: the search minigame activating the brushables,
     * and a perpetrator being shown the clue displays on entry. Both happen with a player standing
     * in the scene, so the chunks are loaded and the flood fill reads warm blocks. Planned any
     * earlier - construction used to do it - the same work ran once per open case at every boot,
     * against cold chunks the fill itself forced into memory, for spots nothing would look at and a
     * restart would re-roll anyway, since burial locations are not persisted.
     * <p>
     * Once planned, the spots hold for the rest of this scene's life: repeated searches, exits and
     * re-entries all see the same blocks.
     */
    private void ensureCluesPlanned() {
        if (cluesPlanned) {
            return;
        }
        cluesPlanned = true;

        List<ItemClue> itemClues = investigation.clueManager()
                .getCluesByType(ItemClue.class)
                .stream()
                .toList();

        Map<ItemClue, Location> clueLocations = mapCluesToLocations(
                itemClues,
                investigation.crimeLocation(),
                config.clueGenerationRadius(),
                config.clueGenerationYTolerance()
        );

        // we're gonna resolve the original items for the clues here, this avoids saving an extra column for item clues
        //
        // Only the exchange that killed this victim arms the scene. A fight can have swept up a
        // quarrel that was merely happening nearby, and dressing the scene from all of it laid a
        // stranger's sword on the ground as evidence of a murder they had no part in - evidence a
        // detective then matched against the wrong person.
        var attacks = CaseAttribution.attacksInvolving(
                investigation.fight(), investigation.victim().uniqueIdentifier());

        Iterator<ItemStack> meleeWeapons = swings(attacks).stream()
                .map(WeaponAttackDto::itemStack)
                .iterator();

        // Bows and guns are both projectile attacks; a casing clue stands in for a gun and an
        // arrow clue for a bow, so each kind draws from its own weapons.
        Iterator<ItemStack> rangedWeapons = attacks.stream()
                .filter(ProjectileAttackDto.class::isInstance)
                .map(ProjectileAttackDto.class::cast)
                .filter(attack -> !Firearms.isFirearm(attack.weaponBytes()))
                .map(ProjectileAttackDto::itemStack)
                .iterator();

        Iterator<ItemStack> firearms = attacks.stream()
                .filter(ProjectileAttackDto.class::isInstance)
                .map(ProjectileAttackDto.class::cast)
                .filter(attack -> Firearms.isFirearm(attack.weaponBytes()))
                .map(ProjectileAttackDto::itemStack)
                .iterator();

        brushableAdapters.addAll(createPacketBrushableAdapters(
                investigation,
                clueLocations,
                meleeWeapons,
                rangedWeapons,
                firearms
        ));
    }

    /**
     * The attacks made with a weapon in the hand that landed. A shot is a weapon attack by type, since
     * the attack types nest, and read as one a gun was laid at the scene as the melee weapon. A swing
     * a shield stopped left its mark as a clue already, and laid at the scene its item would come out
     * of the killer's clue though it never touched anybody.
     */
    static @NotNull List<WeaponAttackDto> swings(@NotNull List<AttackDto> attacks) {
        return attacks.stream()
                .filter(AttackDto::wasHit)
                .filter(WeaponAttackDto.class::isInstance)
                .filter(attack -> !(attack instanceof ProjectileAttackDto))
                .map(WeaponAttackDto.class::cast)
                .toList();
    }

    /**
     * The stand-in weapon for a clue of this kind, for a scene that has no real one left to show.
     * <p>
     * Narrowing the scene to one killing means running out is now ordinary rather than a sign
     * something went wrong: a case can have three melee clues and one sword swung, or a victim who
     * died to a fall inside somebody else's fight and no weapon at all.
     * <p>
     * Resolved per clue rather than once per scene. It hands out a fresh stack instead of aliasing
     * one across every clue that needs it, and a scene that never asks for a projectile no longer
     * fails to build on a server with no projectile clue type configured - which is what the eager
     * version did, for every scene, whether or not it had any ranged evidence.
     */
    private @NotNull ItemStack fallbackWeapon(@NotNull AttackType attackType) {
        return api.drivenItemClueManager().getActiveCluesByAttackType(attackType).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No active " + attackType + " item clue is configured to stand in for a missing weapon."))
                .createItemStack();
    }

    private @NotNull List<PacketBrushableAdapter> createPacketBrushableAdapters(
            @NotNull MurderInvestigation investigation,
            @NotNull Map<ItemClue, Location> clueLocations,
            @NotNull Iterator<ItemStack> meleeWeapons,
            @NotNull Iterator<ItemStack> rangedWeapons,
            @NotNull Iterator<ItemStack> firearms
    ) {
        return clueLocations.entrySet().stream()
                .<PacketBrushableAdapter>map(entry -> {
                    ItemClue clue = entry.getKey();
                    AttackType attackType = resolveAttackType(clue);

                    // Running out is expected: there are as many clues as the scene was told to
                    // lay, and only as many weapons as this killing actually used.
                    ItemStack fakeOriginalItem = switch (attackType) {
                        case MELEE ->
                                meleeWeapons.hasNext() ? meleeWeapons.next() : fallbackWeapon(AttackType.MELEE);
                        case PROJECTILE ->
                                rangedWeapons.hasNext() ? rangedWeapons.next() : fallbackWeapon(AttackType.PROJECTILE);
                        case FIREARM ->
                                firearms.hasNext() ? firearms.next() : fallbackWeapon(AttackType.FIREARM);
                        default -> clue.item(); // fallback to the clue item itself
                    };

                    return new PacketBrushableAdapterImp(
                            entry.getValue(),
                            clue.item(),
                            fakeOriginalItem,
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
                HomelandSecurityNamespacedKey.CLUE_UNIQUE_IDENTIFIER.key(),
                PersistentDataType.STRING
        );

        if (extractedIdString == null) {
            StyledLog.warn(api.plugin().getLogger(), "MurderCrimeScene",
                    "Clue " + clue.uniqueIdentifier().toString() + " item missing tag (clue_unique_identifier) - falling back");
            return false;
        }

        UUID extractedClueId;
        try {
            extractedClueId = UUID.fromString(extractedIdString);
        } catch (IllegalArgumentException e) {
            StyledLog.warn(api.plugin().getLogger(), "MurderCrimeScene",
                    "Clue " + clue.uniqueIdentifier().toString() + " item has malformed UUID tag — falling back");
            return false;
        }

        boolean matches = extractedClueId.equals(clue.uniqueIdentifier());
        if (!matches) {
            StyledLog.warn(api.plugin().getLogger(), "MurderCrimeScene",
                    "Clue UUID mismatch: found " + extractedClueId.toString() + ", expected " + clue.uniqueIdentifier().toString() + " - falling back");
        }
        return matches;
    }

    /**
     * Resolves the {@link AttackType} for a given item clue by reading {@code ATTACK_TYPE} from the item's
     * PDC, but only once the item's identity has been verified via {@link #isClueIdentityVerified}.
     * Falls back to {@link AttackType#MELEE} if the type can't be determined or verification fails.
     */
    private @NotNull AttackType resolveAttackType(@NotNull ItemClue clue) {
        ItemStack item = clue.item();
        Optional<AttackType> attackType = Optional.empty();

        if (isClueIdentityVerified(item, clue)) {
            try {
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    String attackStr = meta.getPersistentDataContainer().get(
                            HomelandSecurityNamespacedKey.ATTACK_TYPE.key(),
                            PersistentDataType.STRING
                    );
                    if (attackStr != null) {
                        attackType = AttackType.valueOfIgnoreCase(attackStr);
                    }
                }
            } catch (Exception ignored) {}
        }

        if (attackType.isEmpty()) {
            StyledLog.warn(api.plugin().getLogger(), "MurderCrimeScene",
                    "Could not resolve attack type for clue " + clue.uniqueIdentifier().toString() + " - falling back to MELEE (check configuration)");
        }

        return attackType.orElse(AttackType.MELEE);
    }

    @Override
    public void showCluesDisplay(@NotNull Player player) {
        // The other observer besides the search: a perpetrator shown the spots on entry. Whoever
        // is asking, someone is about to see burial locations, so they must exist now.
        ensureCluesPlanned();
        for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
            // Only show display for non-revealed clues
            if (brushableAdapter.isHidden()) {
                brushableAdapter.showDisplay(player);
            }
        }
    }

    @Override
    public void showCluesHints(@NotNull Player player) {
        ensureCluesPlanned();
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
            ensureCluesPlanned();
            ensureBrushableLocationsValid();
            for (PacketBrushableAdapter brushableAdapter : brushableAdapters) {
                // A fresh activation starts every clue unrevealed: the reveal pipeline ignores
                // revealed adapters, so a flag left over from an aborted run would make the clue
                // permanently unbrushable and the replayed minigame unwinnable.
                brushableAdapter.setRevealed(false);
                api.packetBrushableManager().register(brushableAdapter); //  registers to manager first so the block never changes for the user
                brushableAdapter.apply(playersInScene().toArray(new Player[0])); // apply to all current players in scene
            }
            brushablesActivated = true;
        }
    }

    /**
     * Re-judges every burial spot against the live world before the brushables are placed, and
     * scatters replacements for the ones players tampered with since the scene was built - a clue
     * buried under blocks, its block swapped for a container, or dug out entirely would otherwise
     * become an unbrushable spot and an unwinnable search. Each spot passes through
     * {@link #isValidBuriedLocation} exactly as when it was planned, and a relocated clue gets a
     * fresh adapter so the snapshot, packet and display all describe the new block.
     */
    private void ensureBrushableLocationsValid() {
        Location center = investigation.crimeLocation();
        int yTolerance = config.clueGenerationYTolerance();

        Set<String> occupiedBlocks = new HashSet<>();
        occupiedBlocks.add(blockKey(center.getBlock()));

        List<Integer> invalidIndices = new ArrayList<>();
        for (int i = 0; i < brushableAdapters.size(); i++) {
            Block currentBlock = brushableAdapters.get(i).location().getBlock();
            if (!isValidBuriedLocation(currentBlock, center, yTolerance) || !occupiedBlocks.add(blockKey(currentBlock))) {
                invalidIndices.add(i);
            }
        }

        if (invalidIndices.isEmpty()) {
            return;
        }

        List<Location> replacements = getBuriedLocations(
                center,
                invalidIndices.size(),
                config.clueGenerationRadius(),
                yTolerance,
                occupiedBlocks
        );

        int relocated = Math.min(invalidIndices.size(), replacements.size());
        for (int i = 0; i < relocated; i++) {
            int index = invalidIndices.get(i);
            PacketBrushableAdapter stale = brushableAdapters.get(index);
            PacketBrushableAdapter fresh = stale.rebuildAt(replacements.get(i));
            brushableAdapters.set(index, fresh);

            // The rebuilt display starts hidden like every display; viewers already watching the
            // old one (perpetrators inside the scene) would otherwise lose the clue without a trace.
            showToThoseWatching(fresh);

            StyledLog.info(api.plugin().getLogger(), "MurderCrimeScene",
                    "Relocated clue " + fresh.clue().map(clue -> clue.uniqueIdentifier().toString()).orElse("<no clue>") + " from "
                            + formatBlock(stale.location()) + " to " + formatBlock(fresh.location()) + " - the old spot is no longer a valid burial");
        }

        int unplaced = invalidIndices.size() - relocated;
        if (unplaced > 0) {
            StyledLog.warn(api.plugin().getLogger(), "MurderCrimeScene",
                    "No valid replacement spot for " + unplaced + " tampered clue location(s) of investigation "
                            + investigation.uniqueIdentifier().toString());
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
            api.packetBrushableManager().removeAdapter(brushableAdapter);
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
           api.packetEventsAPI().getPlayerManager().sendPacket(player, brushableAdapter.blockChangePacket());
        }
    }

    @Override
    public @NotNull List<BrushableAdapter> brushableAdapters() {
        // The API promise is 'this scene's buried clues', not 'whatever has been planned so far' -
        // a caller asking before any search would otherwise read an empty scene as a bare one.
        ensureCluesPlanned();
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
        // Reaching a scene ends the guidance that was pointing at it. Walking in and teleporting in
        // both come through here, from the move the client sends (AsyncCrimeSceneListener), and only
        // active scenes are registered with the manager, so this never fires for an inactive one.
        stopGuidanceInto(player);

        Corpse<?> corpse = this.investigation.corpse();

        // Entry shows the body only when the visibility rules agree: a searcher focused on
        // another case keeps this scene's corpse hidden even while standing inside it.
        if (api.performanceModeManager().shouldSeeCorpse(player, this)) {
            corpse.spawn(player);
        }

        this.showBorders(player);

        if (showsCluesTo(player)) {
            // only show clue displays to perpetrators on entry
            this.showCluesDisplay(player);
        }
    }

    /**
     * Whether this player is shown where the scene's clues are buried on sight.
     * <p>
     * Only a perpetrator ever was: they watched it happen, so the game let them watch the evidence
     * of it - their own weapons among the buried items - being left behind. It is off by default
     * ({@code show-clues-to-perpetrators}) because it also tells a killer exactly which blocks to
     * dig out before a detective arrives.
     */
    private boolean showsCluesTo(@NotNull Player player) {
        return config.isShowCluesToPerpetrators() && investigation.isPerpetrator(player.getUniqueId());
    }

    @Override
    public void managePlayerExit(@NotNull Player player) {
        this.hideBorders(player);
        this.hideCluesDisplay(player);

        // Leaving decides by the exit variant of the visibility rules: the trigger fires just
        // inside the border, so the position-based check would still read as inside. A focused
        // searcher keeps their case's body; a performance-mode player loses this one.
        if (!api.performanceModeManager().shouldSeeCorpseLeaving(player, this)) {
            investigation.corpse().despawn(player);
        }
        if(playersInScene().isEmpty() && !isSearchInProgress()){
            this.deactivateBrushables();
        }
    }

    /**
     * The scene tape only exists during the search and only for the one searching: it toggles on
     * with the minigame, follows the searcher out and back in across the scene edge, and dies
     * with the run - everyone else, detective or not, sees the world bare. Gated here, the one
     * choke point every show path crosses, so no caller can leak it to bystanders.
     */
    @Override
    public void showBorders(@NotNull Player player) {
        if (!isSearchPlayer(player)) {
            return;
        }
        super.showBorders(player);
    }

    /** Whether this player is the one currently running this scene's clue search. */
    private boolean isSearchPlayer(@NotNull Player player) {
        Optional<Minigame> found = api.minigameManager().getMinigameByPlayer(player);
        return found.isPresent() && found.orElseThrow() instanceof MurderClueCaptureMinigame minigame
                && minigame.investigation().equals(investigation)
                && (minigame.state() == MinigameState.RUNNING || minigame.state() == MinigameState.PAUSED);
    }

    /**
     * Whether this scene's clue-capture minigame is still alive. An empty scene must not tear the
     * brushables down mid-search: the detective slipping past the border for a moment - a world
     * hop, a dash across the edge - would restore every block and unregister every adapter while
     * the timer keeps running, leaving hints glowing over dead blocks and a search that can no
     * longer be won. Disposal during a search belongs to the minigame's own end paths.
     */
    private boolean isSearchInProgress() {
        return api.minigameManager().allMinigames().stream()
                .filter(MurderClueCaptureMinigame.class::isInstance)
                .map(MurderClueCaptureMinigame.class::cast)
                .filter(minigame -> minigame.investigation().equals(investigation))
                .anyMatch(minigame -> minigame.state() == MinigameState.RUNNING
                        || minigame.state() == MinigameState.PAUSED);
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
        // Floors reached by walking out from the death spot, not any floor at the right height.
        // Picking blind (x,z) columns landed clues behind unbreakable walls - the far side of a
        // cave wall, a sealed room next door - at the right level but with no way for a detective
        // to reach them. Propagating from the origin keeps every clue on ground connected to where
        // the victim died.
        List<Block> reachableFloors = findReachableFloors(center, radius, yTolerance);
        Collections.shuffle(reachableFloors, ThreadLocalRandom.current());

        // Tallied rather than counted: the shortfall below is only actionable if it names which rule
        // the terrain kept failing. Insertion-ordered so the log reads in the order the rules run.
        Map<String, Integer> refusalsByReason = new LinkedHashMap<>();

        List<Location> results = new ArrayList<>();
        for (Block candidateBlock : reachableFloors) {
            if (results.size() >= amount) {
                break;
            }
            Optional<String> refusal = buriedLocationRefusal(candidateBlock, center, yTolerance);
            if (refusal.isPresent()) {
                refusalsByReason.merge(refusal.orElseThrow(), 1, Integer::sum);
                continue;
            }
            if (!occupiedBlocks.add(blockKey(candidateBlock))) {
                refusalsByReason.merge("already_taken", 1, Integer::sum);
                continue; // another clue already took this block
            }

            Location finalLoc = candidateBlock.getLocation().clone();
            finalLoc.setYaw(center.getYaw());
            finalLoc.setPitch(center.getPitch());

            results.add(finalLoc);
        }

        // Whatever was found is handed back - a partial scene is still a scene - but a shortfall is
        // said out loud. Coming up short was silent, so a case that buried nothing at all looked
        // from the console exactly like a case that buried everything, and the only symptom was a
        // detective finding an empty crime scene. The floor count separates the two causes worth
        // telling apart: zero means the fill never started (a centre with no standable cell under
        // it), non-zero means the terrain around it had nothing buriable.
        if (results.size() < amount) {
            StyledLog.entry("Investigations", "Fewer burial spots than clues at a crime scene")
                    .field("case", CaseReference.of(investigation.uniqueIdentifier()))
                    .field("placed", results.size())
                    .field("requested", amount)
                    .field("reachable_floors", reachableFloors.size())
                    .field("refused", describeRefusals(refusalsByReason))
                    .field("center", formatBlock(center))
                    .warn(api.plugin().getLogger());
        }

        return results;
    }

    /**
     * The refusal tally as one log field, commonest first, e.g. {@code excluded_by_config=22,
     * something_on_top=9, below_the_victims_ground=3}. Empty reads as {@code none}, which is itself
     * the answer worth seeing: the floors were fine and the scene simply ran out of them.
     */
    private static @NotNull String describeRefusals(@NotNull Map<String, Integer> refusalsByReason) {
        if (refusalsByReason.isEmpty()) {
            return "none";
        }
        return refusalsByReason.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(refusal -> refusal.getKey() + "=" + refusal.getValue())
                .collect(Collectors.joining(", "));
    }

    /**
     * Identity of a block for occupancy checks. Location equality also compares yaw and pitch,
     * which the placement code sets, so it cannot be used as a key here.
     */
    private static @NotNull String blockKey(@NotNull Block block) {
        return block.getWorld().getUID() + ":" + block.getX() + "," + block.getY() + "," + block.getZ();
    }

    private static @NotNull String formatBlock(@NotNull Location location) {
        return "(" + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + ")";
    }

    /**
     * The floors a detective can walk to from the death spot, within the scene's radius and Y
     * band. A flood fill out from the origin through standable space - a cell of air with
     * headroom over solid ground, stepping up or down one block the way a player moves - so a
     * clue can only ever land somewhere reachable on foot, never behind a wall it shares a
     * coordinate with but no path to.
     * <p>
     * Traversal runs a little wider vertically than clues may bury, so a corridor that dips and
     * climbs back still connects; only floors the caller's {@link #isValidBuriedLocation} accepts
     * become burial spots.
     *
     * @return the reachable floor blocks (the solid block under each standable cell)
     */
    private @NotNull List<Block> findReachableFloors(@NotNull Location center, int radius, int yTolerance) {
        World world = center.getWorld();
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        // Traversal band, looser than the burial band so walkable dips and rises still connect.
        WalkArea area = new WalkArea(cx, cz, radius, cy - yTolerance - 2, cy + yTolerance + 2);

        Optional<int[]> startCell = findStandableCell(world, cx, cz, center, yTolerance);
        List<Block> floors = new ArrayList<>();
        if (startCell.isEmpty()) {
            return floors;
        }
        int[] start = startCell.orElseThrow();

        Set<Long> visited = new HashSet<>();
        Deque<int[]> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(cellKey(start[0], start[1], start[2]));

        while (!queue.isEmpty()) {
            int[] cell = queue.poll();
            floors.add(world.getBlockAt(cell[0], cell[1] - 1, cell[2]));
            queueSteps(world, cell, area, visited, queue);
        }
        return floors;
    }

    /**
     * Where a walk may spread: the square of {@code radius} around {@code cx, cz}, between the
     * heights {@code cellFloor} and {@code cellTop}.
     */
    private record WalkArea(int cx, int cz, int radius, int cellFloor, int cellTop) {

        boolean contains(int x, int z) {
            return Math.abs(x - cx) <= radius && Math.abs(z - cz) <= radius;
        }
    }

    /** Queues each neighbour of {@code cell} a walking player can step into and nobody has visited yet. */
    private void queueSteps(@NotNull World world, int @NotNull [] cell, @NotNull WalkArea area,
                            @NotNull Set<Long> visited, @NotNull Deque<int[]> queue) {
        int x = cell[0];
        int y = cell[1];
        int z = cell[2];
        double standingHeight = standingHeight(world, x, y, z);
        for (int[] dir : HORIZONTAL) {
            int nx = x + dir[0];
            int nz = z + dir[1];
            if (!area.contains(nx, nz)) {
                continue;
            }
            OptionalInt step = stepInto(world, nx, nz, y, area.cellFloor(), area.cellTop(), standingHeight);
            if (step.isPresent() && visited.add(cellKey(nx, step.getAsInt(), nz))) {
                queue.add(new int[]{nx, step.getAsInt(), nz});
            }
        }
    }

    /**
     * The height a walking player enters the column at {@code nx, nz} at from a cell at height {@code y}:
     * a step up one, level, or down one, the highest standable of the three, so a column is entered once.
     * Empty when none of the three is standable between {@code cellFloor} and {@code cellTop}, or when the
     * highest is too tall to step onto.
     */
    private @NotNull OptionalInt stepInto(@NotNull World world, int nx, int nz, int y, int cellFloor, int cellTop,
                                          double standingHeight) {
        for (int ny = y + 1; ny >= y - 1; ny--) {
            if (ny < cellFloor || ny > cellTop) {
                continue;
            }
            if (isStandableCell(world, nx, ny, nz)) {
                // Solid is not enough to step onto. A fence or wall is solid and a block
                // and a half tall, so without this the fill climbed over every fence line
                // - into gardens and plots a detective cannot walk into.
                if (standingHeight(world, nx, ny, nz) - standingHeight > BlockShapes.MAX_STEP_UP) {
                    return OptionalInt.empty();
                }
                return OptionalInt.of(ny);
            }
        }
        return OptionalInt.empty();
    }

    /** Shows a rebuilt clue display to everyone in the scene who sees its clues. */
    private void showToThoseWatching(@NotNull PacketBrushableAdapter fresh) {
        for (Player viewer : playersInScene()) {
            if (showsCluesTo(viewer)) {
                fresh.showDisplay(viewer);
            }
        }
    }

    /** How high a player in this cell stands: the top of the floor block under it. */
    private static double standingHeight(@NotNull World world, int x, int y, int z) {
        Block floor = world.getBlockAt(x, y - 1, z);
        return (y - 1) + BlockShapes.topHeight(floor.getCollisionShape().getBoundingBoxes());
    }

    /** The standable cell of the origin column: highest one in the band a player could occupy. */
    private @NotNull Optional<int[]> findStandableCell(@NotNull World world, int x, int z, @NotNull Location center, int yTolerance) {
        int top = center.getBlockY() + yTolerance + 1;
        int bottom = center.getBlockY() - 1;
        for (int y = top; y >= bottom; y--) {
            if (isStandableCell(world, x, y, z)) {
                return Optional.of(new int[]{x, y, z});
            }
        }
        return Optional.empty();
    }

    /**
     * Whether a player could stand in this cell: passable here and overhead, solid underfoot.
     * <p>
     * Water is air to all three: it is passable, so a cell full of it is occupiable, and it is not
     * solid, so it is never mistaken for the floor. A scene on a seabed therefore floods out across
     * the seabed exactly as one on dry land does.
     */
    private boolean isStandableCell(@NotNull World world, int x, int y, int z) {
        return isWalkThrough(world.getBlockAt(x, y, z))
                && isWalkThrough(world.getBlockAt(x, y + 1, z))
                && world.getBlockAt(x, y - 1, z).getType().isSolid();
    }

    /**
     * Whether a detective could walk through this block.
     * <p>
     * Passable, or something they would open on the way. A shut door is not passable, and without
     * this the fill stops dead at every doorway: a death indoors then has its whole scene confined
     * to the one room the body is in, however much of the building is open to whoever walks in.
     * Iron is not included - without a redstone signal it really is a wall.
     * <p>
     * Only about walking through. A clue is never buried in an openable; {@code isValidBuriedLocation}
     * refuses that separately, because the brushable overwrite would corrupt it.
     */
    private static boolean isWalkThrough(@NotNull Block block) {
        if (block.isPassable()) {
            return true;
        }
        Material material = block.getType();
        return material != Material.IRON_DOOR
                && (Tag.DOORS.isTagged(material) || Tag.FENCE_GATES.isTagged(material));
    }

    private static long cellKey(int x, int y, int z) {
        return (((long) x & 0x3FFFFFF) << 38) | (((long) z & 0x3FFFFFF) << 12) | ((long) y & 0xFFF);
    }

    private boolean isValidBuriedLocation(@NotNull Block candidateBlock, @NotNull Location center, int yTolerance) {
        return buriedLocationRefusal(candidateBlock, center, yTolerance).isEmpty();
    }

    /**
     * Why this block cannot hold a clue, or empty when it can.
     * <p>
     * A reason rather than a boolean because the shortfall this feeds is otherwise unactionable: a
     * scene can walk out to thirty-six floors and bury two, and 'not valid' thirty-four times over
     * says nothing about whether the map is paved in slabs, sloping away downhill, or carpeted. The
     * strings are log fields, not player text, so they stay terse and stable enough to grep.
     */
    private @NotNull Optional<String> buriedLocationRefusal(
            @NotNull Block candidateBlock,
            @NotNull Location center,
            int yTolerance
    ) {
        // Upward only, relative to where the victim stood: -1 is the block under their feet, the
        // natural ground of the death spot. Anything deeper is a cave or hollow under the scene,
        // where a buried clue is out of reach for a detective walking the surface.
        int heightAboveOrigin = candidateBlock.getY() - center.getBlockY();
        if (heightAboveOrigin < -1) {
            return Optional.of("below_the_victims_ground");
        }
        if (heightAboveOrigin > yTolerance) {
            return Optional.of("above_y_tolerance");
        }

        // Solidity is also what keeps a clue out of water: water is not solid, so it can never
        // become the block a clue is buried in, and neither can lava or a plant.
        if (!candidateBlock.getType().isSolid()) {
            return Optional.of("not_solid");
        }

        // The clue is a full cube on the server whatever players are shown, so only a full cube can
        // hold one. See BlockShapes.fillsBlock for what a fence, a wall or a pane does otherwise.
        if (!BlockShapes.fillsBlock(candidateBlock.getCollisionShape().getBoundingBoxes())) {
            return Optional.of("not_a_full_block");
        }

        // Instance checks, never material lists. isSolid() stays deliberately permissive, so these
        // three reject what solidity cannot: the brushable overwrite would erase a container's
        // inventory (and any other block entity), corrupt an openable, or hijack another scene's -
        // or a natural - archeology block.
        BlockData candidateData = candidateBlock.getBlockData();
        if (candidateData instanceof Brushable) {
            return Optional.of("already_archeology");
        }
        if (candidateData instanceof Openable) {
            return Optional.of("openable");
        }
        if (candidateBlock.getState() instanceof TileState) {
            return Optional.of("block_entity");
        }

        // Everything the shape rules allow but the server owner does not want dug up - a clue
        // sitting in a slab or an anvil reads as a full block of sand where the build had neither.
        // Named per server rather than judged here, because which blocks look wrong is a matter of
        // how the map is built.
        if (config.isExcludedBurialBlock(candidateBlock.getType())) {
            return Optional.of("excluded_by_config");
        }

        // A clue has to be visible from above to be brushed, so something must not be sitting on it.
        // Water is nothing: an ocean floor is as diggable as a beach, and requiring bare air here
        // meant a murder underwater passed no candidate at all and buried no clues whatsoever.
        if (!isAirOrWater(candidateBlock.getRelative(BlockFace.UP))) {
            return Optional.of("something_on_top");
        }

        return Optional.empty();
    }

    /**
     * Whether this block counts as nothing being there.
     * <p>
     * Named materials rather than {@code isLiquid()} or {@code !isSolid()}: lava is a liquid and
     * must stay an obstacle, and half the non-solid blocks in the game are plants and carpets that
     * really are sitting on the ground.
     */
    private static boolean isAirOrWater(@NotNull Block block) {
        return block.isEmpty()
                || block.getType() == Material.WATER
                || block.getType() == Material.BUBBLE_COLUMN;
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
            Location originalLocation = clue.location();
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
