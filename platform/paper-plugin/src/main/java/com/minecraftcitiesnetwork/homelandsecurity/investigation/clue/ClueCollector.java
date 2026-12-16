package com.minecraftcitiesnetwork.homelandsecurity.investigation.clue;

import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationFactory;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.weapon.Firearms;
import io.papermc.paper.entity.CollarColorable;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AnonymousProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackType;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.ProjectileAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.WeaponAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.driven.DrivenItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.npc.ClueCollectorSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse.PlayerCorpseImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse.TameableCorpseImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.driven.DrivenItemClueManager;
import net.kyori.adventure.nbt.BinaryTagIO;
import net.kyori.adventure.nbt.BinaryTagIO.Compression;
import net.kyori.adventure.nbt.CompoundBinaryTag;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Helper responsible for collecting investigation clues from runtime data.
 * <p>
 * Responsibilities:
 * <ul>
 *     <li>Create a corpse clue for the victim.</li>
 *     <li>Select and wrap item evidence bytes into {@link Clue} instances with descriptions.</li>
 * </ul>
 */
public final class ClueCollector {

    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<MurderInvestigationFactory> murderInvestigationFactory;
    private final @NotNull Supplier<DrivenItemClueManager> drivenItemClueManagerSupplier;
    private final @NotNull Supplier<ProfileService> profileService;
    private final @NotNull Supplier<NPCManager> npcManager;
    private final @NotNull ClueCollectorSettings clueCollectorConfig;

    public ClueCollector(@NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<MurderInvestigationFactory> murderInvestigationFactory,
            @NotNull Supplier<DrivenItemClueManager> drivenItemClueManagerSupplier, @NotNull Supplier<ProfileService> profileService,
            @NotNull Supplier<NPCManager> npcManager, @NotNull ClueCollectorSettings clueCollectorConfig) {
        this.plugin = plugin;
        this.logger = logger;
        this.murderInvestigationFactory = murderInvestigationFactory;
        this.drivenItemClueManagerSupplier = drivenItemClueManagerSupplier;
        this.profileService = profileService;
        this.npcManager = npcManager;
        this.clueCollectorConfig = clueCollectorConfig;
    }

    public record EvidenceItem(@NotNull UUID owner, byte @NotNull [] itemBytes, @NotNull AttackType attackType) {

        public EvidenceItem(@NotNull UUID owner, byte @NotNull [] itemBytes, @NotNull AttackType attackType) {
            this.owner = owner;
            this.itemBytes = itemBytes.clone();
            this.attackType = attackType;
        }

        /** A copy: the record keeps its own, so nothing outside it can change what it holds. */
        @Override
        public byte @NotNull [] itemBytes() {
            return itemBytes.clone();
        }

        /** Equal when they hold the same bytes, not the same array. */
        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof EvidenceItem that && owner.equals(that.owner) && Arrays.equals(itemBytes, that.itemBytes)
                    && attackType.equals(that.attackType);
        }

        @Override
        public int hashCode() {
            return Objects.hash(owner, Arrays.hashCode(itemBytes), attackType);
        }
    }

    /** Whose item-less evidence, and of what kind: what there is one of. */
    private record Noted(@NotNull UUID owner, @NotNull AttackType kind) {}

    /**
     * Builds the initial clues for a player-victim investigation.
     */
    public @NotNull CompletableFuture<MurderInvestigation> createInvestigation(
            @NotNull Player victim,
            @NotNull Location atCrimeLocation,
            @NotNull TimestampDto timeOfDeath,
            @NotNull FightDto fight
    ) {
        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath);
        clues.add(corpse);

        Evidence evidenceItems = collectEvidenceFromFight(fight, victim.getUniqueId());

        return addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                atCrimeLocation,
                evidenceItems
        ).thenCompose(_ -> {
            if (!hasItemClues(clues)) {
                logEvidencelessFight(victim.getUniqueId(), fight, evidenceItems);
                return CompletableFuture.completedFuture(null);
            }
            return murderInvestigationFactory.get().create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
        });
    }

    public @NotNull ClueCollectorSettings clueCollectorConfig() {
        return clueCollectorConfig;
    }

    /**
     * Builds the initial clues for a tameable-victim investigation.
     * <p>
     * Note: only supported when the tameable has an owner UUID.
     */
    public @NotNull CompletableFuture<MurderInvestigation> createInvestigation(
            @NotNull Tameable victim,
            @NotNull Location atCrimeLocation,
            @NotNull TimestampDto timeOfDeath,
            @NotNull FightDto fight
    ) {

        UUID investigationUniqueIdentifier = UUID.randomUUID();
        List<Clue<?>> clues = new ArrayList<>();

        EntityCorpse<?> corpse = createCorpse(investigationUniqueIdentifier, victim, atCrimeLocation, timeOfDeath);
        clues.add(corpse);

        Evidence evidenceItems = collectEvidenceFromFight(fight, victim.getUniqueId());

        return addItemEvidenceClues(
                clues,
                investigationUniqueIdentifier,
                atCrimeLocation,
                evidenceItems
        ).thenCompose(_ -> {
            if (!hasItemClues(clues)) {
                logEvidencelessFight(victim.getUniqueId(), fight, evidenceItems);
                return CompletableFuture.completedFuture(null);
            }
            return murderInvestigationFactory.get().create(investigationUniqueIdentifier, victim, atCrimeLocation, fight, clues, corpse);
        });
    }

    /**
     * Whether anything beyond the corpse made it into the clue list.
     */
    private static boolean hasItemClues(@NotNull List<Clue<?>> clues) {
        return clues.stream().anyMatch(clue -> clue instanceof ItemClue);
    }

    /**
     * Reports a fight that produced no evidence, and therefore no case.
     * <p>
     * Only reachable for real fights - deaths without a perpetrator are dropped silently by the
     * death listener before any clue building starts, and that silence is correct. Getting here
     * means a player was attacked by somebody and still nothing became an item clue: an
     * uninvestigable case, which is refused rather than opened, and worth a loud line because it
     * should never happen - every attack that carried an item is supposed to match at least a
     * driven-clue fallback, and an attack made with no item leaves evidence of its own. The likely
     * trigger is a server whose driven-clue files have all been deleted.
     */
    private void logEvidencelessFight(@NotNull UUID victimId, @NotNull FightDto fight, @NotNull Evidence evidenceItems) {
        StyledLog.entry("Investigations", "A fight produced no evidence, so no case was opened")
                .field("victim", victimId)
                .field("fight", fight.fightUniqueIdentifier())
                .field("attacks", fight.attacks().size())
                .field("evidence_items", evidenceItems.all().size())
                .field("available_driven_clues", drivenItemClueManagerSupplier.get().activeClues().size())
                .error(logger);
    }

    private static boolean hasBytes(byte @NotNull [] bytes) {
        return bytes.length > 0;
    }

    /**
     * The items that become clues at the scene: the ones swung in the exchange this death was about.
     * <p>
     * Read off the whole fight, a stranger's sword from a separate scuffle nearby was laid out at
     * the victim's crime scene and tagged with an attacker the case does not name. The crime scene
     * itself was narrowed to this exchange and the clues were not, which is why weapons had to fall
     * back to a generic item so often.
     *
     * <p>
     * An attack made with no item leaves evidence too, with no item bytes: bare hands, a pet's bite,
     * an explosion somebody lit. One for each player behind any, however many blows landed. Without
     * it a killing by fists, by a wolf or by TNT alone had no clue at all, and was refused as a case
     * nobody could investigate.
     * <p>
     * How a scene takes it is {@link Evidence#ordered}.
     *
     * @param fight the fight the death happened in
     * @param victimUniqueIdentifier whose death this evidence belongs to
     */
    static @NotNull Evidence collectEvidenceFromFight(@NotNull FightDto fight, @NotNull UUID victimUniqueIdentifier) {
        List<AttackDto> caseFile = CaseAttribution.attacksInvolving(fight, victimUniqueIdentifier);
        return new Evidence(
                evidenceOf(caseFile.stream().filter(AttackDto::wasHit).toList()),
                evidenceOf(caseFile.stream().filter(attack -> !attack.wasHit()).toList()),
                LethalAttacks.lastLethalOn(fight, victimUniqueIdentifier).flatMap(AttackDto::answeringAttacker));
    }

    /**
     * What a death leaves to find: the evidence of the blows that landed, and of the ones that did
     * not, each in the order they were dealt.
     *
     * @param landed the evidence of the blows that landed, on either end of the case file
     * @param missed the evidence of the ones that did not: a swing a shield stopped, an arrow that went wide
     * @param killer whoever answers for the killing blow, or nobody
     */
    record Evidence(@NotNull List<EvidenceItem> landed, @NotNull List<EvidenceItem> missed, @NotNull Optional<UUID> killer) {

        /** Every piece of it, landed first. */
        @NotNull List<EvidenceItem> all() {
            List<EvidenceItem> all = new ArrayList<>(landed);
            all.addAll(missed);
            return all;
        }

        /**
         * The evidence as a scene takes it, from the front. Only a piece that becomes a clue counts,
         * and {@code becomesAClue} says which do.
         * <ul>
         *   <li>The killer's turn comes first. It holds the killer's landed evidence, or their miss
         *       when their landed blows left none: a landing somebody was launched into leaves
         *       nothing of its own, so the rod that pulled them is the launcher's evidence.</li>
         *   <li>The others' landed evidence comes in turns with it: one from each before a second
         *       from anybody.</li>
         *   <li>Then the misses of players whose landed blows left no clue, in turns.</li>
         * </ul>
         * Taken like a landed blow, a blocked swing of somebody the case does not name was laid at
         * the scene beside the killer's weapon, and filled places a landed blow's clue should have
         * had. Taken after every landed blow, the killer's rod was cut from a full scene. And "left
         * none" is what becomes a clue: an item whose bytes cannot be read, or that no driven clue
         * takes, leaves nothing, so that player's miss still speaks for them. Counted as evidence,
         * it dropped their miss, and a case that opened before was refused for having no clue.
         */
        @NotNull List<EvidenceItem> ordered(@NotNull Predicate<EvidenceItem> becomesAClue) {
            List<EvidenceItem> landedClues = landed.stream().filter(becomesAClue).toList();
            Set<UUID> leftAClue = landedClues.stream().map(EvidenceItem::owner).collect(Collectors.toSet());
            List<EvidenceItem> missedClues = missed.stream()
                    .filter(item -> !leftAClue.contains(item.owner()))
                    .filter(becomesAClue)
                    .toList();
            Predicate<EvidenceItem> theKillers = item -> killer.filter(item.owner()::equals).isPresent();

            List<EvidenceItem> inTheTurns = new ArrayList<>(landedClues);
            inTheTurns.addAll(missedClues.stream().filter(theKillers).toList());
            List<EvidenceItem> ordered = new ArrayList<>(killer.map(by -> inTurns(inTheTurns, by)).orElseGet(() -> inTurns(inTheTurns)));
            ordered.addAll(inTurns(missedClues.stream().filter(theKillers.negate()).toList()));
            return ordered;
        }
    }

    /** The evidence these attacks leave, in the order they were dealt. */
    private static @NotNull List<EvidenceItem> evidenceOf(@NotNull List<AttackDto> attacks) {
        List<EvidenceItem> evidence = new ArrayList<>();
        // One piece of item-less evidence for each player and kind, however many blows landed.
        Set<Noted> noted = new HashSet<>();
        for (AttackDto attack : attacks) {
            if (attack instanceof ProjectileAttackDto pad) {
                addShot(evidence, pad.attackerUniqueIdentifier(), pad.weaponBytes(), pad.projectileBytes());
            } else if (attack instanceof WeaponAttackDto wad) {
                UUID attacker = wad.attackerUniqueIdentifier();
                // A pet's bite, which is its owner's.
                Optional<UUID> petOwner = wad.answeringAttacker().filter(answering -> !answering.equals(attacker));
                byte[] weapon = wad.weaponBytes();
                if (hasBytes(weapon)) {
                    evidence.add(new EvidenceItem(attacker, weapon, AttackType.MELEE));
                } else {
                    addOnce(evidence, noted, petOwner.orElse(attacker), petOwner.isPresent() ? AttackType.BITE : AttackType.UNARMED);
                }
            } else if (attack instanceof AnonymousProjectileAttackDto shot) {
                // A shot with no shooter written on it: its archer had left the world when it
                // landed. Whoever answers for it left the bow and what it threw, as a shot does.
                shot.answeringAttacker().ifPresent(archer -> addShot(evidence, archer, shot.weaponBytes(), shot.projectileBytes()));
            } else if (CaseAttribution.leavesEvidence(attack)) {
                attack.answeringAttacker().ifPresent(lighter -> addOnce(evidence, noted, lighter, AttackType.EXPLOSIVE));
            }
        }
        return evidence;
    }

    /**
     * The evidence with each player's taken in turn, the killer's first: one from each before a
     * second from anybody.
     * <p>
     * A scene holds only so many clues, and they are taken from the front. In the order the blows
     * fell, four swings of one player's sword filled a scene of four, and the player who then
     * killed the victim with an axe left nothing to find.
     */
    private static @NotNull List<EvidenceItem> inTurns(@NotNull List<EvidenceItem> evidence, @NotNull UUID killer) {
        Map<UUID, Deque<EvidenceItem>> byOwner = new LinkedHashMap<>();
        byOwner.put(killer, new ArrayDeque<>());
        return inTurns(evidence, byOwner);
    }

    /** The evidence with each player's taken in turn, in the order they first left any. */
    private static @NotNull List<EvidenceItem> inTurns(@NotNull List<EvidenceItem> evidence) {
        return inTurns(evidence, new LinkedHashMap<>());
    }

    private static @NotNull List<EvidenceItem> inTurns(@NotNull List<EvidenceItem> evidence,
            @NotNull Map<UUID, Deque<EvidenceItem>> byOwner) {
        for (EvidenceItem item : evidence) {
            byOwner.computeIfAbsent(item.owner(), _ -> new ArrayDeque<>()).add(item);
        }
        List<EvidenceItem> ordered = new ArrayList<>(evidence.size());
        // Until a turn finds nobody with anything left, so it ends however the turns fall.
        int taken;
        do {
            taken = takeOneEach(byOwner.values(), ordered);
        } while (taken > 0);
        return ordered;
    }

    /**
     * Takes the next of each player's evidence, for one turn round them all.
     *
     * @return how many were taken: none once everybody's is gone
     */
    private static int takeOneEach(@NotNull Collection<Deque<EvidenceItem>> owners, @NotNull List<EvidenceItem> ordered) {
        int taken = 0;
        for (Deque<EvidenceItem> theirs : owners) {
            EvidenceItem next = theirs.poll();
            if (next != null) {
                ordered.add(next);
                taken++;
            }
        }
        return taken;
    }

    /** What a shot leaves: the bow or gun, and what it threw. */
    private static void addShot(@NotNull List<EvidenceItem> evidence, @NotNull UUID shooter,
                                byte @NotNull [] weaponBytes, byte @NotNull [] projectileBytes) {
        // A gun is a shot whose weapon carries a firearms title. Its clue is a casing, not an
        // arrow, and it has no projectile item to leave behind.
        AttackType type = Firearms.isFirearm(weaponBytes) ? AttackType.FIREARM : AttackType.PROJECTILE;
        if (hasBytes(weaponBytes)) {
            evidence.add(new EvidenceItem(shooter, weaponBytes, type));
        }
        if (hasBytes(projectileBytes)) {
            evidence.add(new EvidenceItem(shooter, projectileBytes, type));
        }
    }

    /** Adds evidence with no item, unless this player has already left one of its kind. */
    private static void addOnce(@NotNull List<EvidenceItem> evidence, @NotNull Set<Noted> noted,
                                @NotNull UUID owner, @NotNull AttackType kind) {
        if (noted.add(new Noted(owner, kind))) {
            evidence.add(new EvidenceItem(owner, new byte[0], kind));
        }
    }

    public @NotNull CompletableFuture<Void> addItemEvidenceClues(
            @NotNull List<Clue<?>> clues,
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Location clueLocation,
            @NotNull Evidence evidenceItems
    ) {

        CompletableFuture<Void> loadedFuture = drivenItemClueManagerSupplier.get().loadedFuture();

        // If data is already loaded (or the future is null), process immediately
        if (loadedFuture == null || loadedFuture.isDone()) {
            processEvidenceClues(clues, investigationUniqueIdentifier, clueLocation, evidenceItems, plugin, drivenItemClueManagerSupplier);
            return CompletableFuture.completedFuture(null);
        }

        CompletableFuture<Void> completionFuture = new CompletableFuture<>();

        loadedFuture.thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                processEvidenceClues(clues, investigationUniqueIdentifier, clueLocation, evidenceItems, plugin, drivenItemClueManagerSupplier);
                completionFuture.complete(null);
            } catch (Exception e) {
                StyledLog.error(logger, "Clues", "Error processing evidence clues", e);
                completionFuture.completeExceptionally(e);
            }
        }));

        return completionFuture;
    }

    private void processEvidenceClues(@NotNull List<Clue<?>> clues,
                                      @NotNull UUID investigationUniqueIdentifier,
                                      @NotNull Location clueLocation,
                                      @NotNull Evidence evidenceItems,
                                      @NotNull Plugin plugin, @NotNull Supplier<DrivenItemClueManager> drivenItemClueManager) {

        int amount = clueCollectorConfig.maxItemClues();
        Collection<DrivenItemClue> availableClues = drivenItemClueManager.get().activeClues();

        // Every piece is matched before the order, so each warning is said once a case, a stand-in only for a piece placed.
        Set<String> warnings = new LinkedHashSet<>();
        Map<EvidenceItem, Match> candidates = new IdentityHashMap<>();
        for (EvidenceItem evidence : evidenceItems.all()) {
            candidates.put(evidence, candidatesFor(evidence, availableClues, warnings));
        }

        for (EvidenceItem evidence : evidenceItems.ordered(item -> candidates.getOrDefault(item, Match.NONE).becomesAClue())) {
            if (clues.size() >= amount + 1) break; // +1 for corpse
            Match match = candidates.getOrDefault(evidence, Match.NONE);
            if (match.standsIn()) {
                warnings.add(standInWarning(evidence.attackType));
            }
            List<DrivenItemClue> matchingClues = match.clues();
            DrivenItemClue selectedClue = matchingClues.get(ThreadLocalRandom.current().nextInt(matchingClues.size()));
            clues.add(selectedClue.buildItemClue(evidence.owner, clueLocation, investigationUniqueIdentifier));
        }
        warnings.forEach(warning -> StyledLog.warn(logger, "Clues", warning));
    }

    /**
     * The driven clues a piece of evidence could become.
     *
     * @param clues     what it could become, empty when nothing takes it
     * @param standsIn  whether they are another kind's clues, standing in for item-less evidence
     */
    private record Match(@NotNull List<DrivenItemClue> clues, boolean standsIn) {

        static final @NotNull Match NONE = new Match(List.of(), false);

        boolean becomesAClue() {
            return !clues.isEmpty();
        }
    }

    /**
     * The driven clues a piece of evidence could become, or none, with a warning added to the
     * case's, when its bytes cannot be read or nothing takes it.
     */
    private @NotNull Match candidatesFor(@NotNull EvidenceItem evidence,
                                         @NotNull Collection<DrivenItemClue> availableClues,
                                         @NotNull Set<String> warnings) {
        // Evidence with no item - bare hands, a bite, a blast - has no material, and is matched
        // on its attack type alone.
        boolean hasItem = hasBytes(evidence.itemBytes);
        Optional<Material> material = hasItem ? materialOf(evidence.itemBytes, warnings) : Optional.empty();
        if (hasItem && material.isEmpty()) {
            return Match.NONE;
        }
        Predicate<DrivenItemClue> takesMaterial = clue ->
                clue.triggerMaterials().isEmpty() || (material.isPresent() && clue.triggerMaterials().contains(material.orElseThrow()));

        List<DrivenItemClue> matchingClues;
        String matchingStage = "strict";

        // Strict
        matchingClues = new ArrayList<>(availableClues.stream()
                .filter(takesMaterial)
                .filter(clue -> clue.triggerAttackType() == evidence.attackType)
                .toList());

        // Fallback 1
        if (matchingClues.isEmpty()) {
            matchingStage = "material-only";
            matchingClues = new ArrayList<>(availableClues.stream().filter(takesMaterial).toList());
        }

        // Fallback 2
        if (matchingClues.isEmpty()) {
            matchingStage = "attack-only";
            matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> (
                    clue.triggerAttackType() == evidence.attackType
            )).toList());
        }

        // Fallback 3
        if (matchingClues.isEmpty()) {
            matchingStage = "generic";
            matchingClues = new ArrayList<>(availableClues.stream().filter(clue -> clue.triggerMaterials().isEmpty()).toList());
        }

        if(matchingClues.isEmpty()) {
            warnings.add(
                    "No matching driven clues for material " + material.map(found -> found.name().toLowerCase(Locale.ROOT)).orElse("none") + " & attack "
                            + evidence.attackType.name().toLowerCase() + " (stage: " + matchingStage + ", total available: " + availableClues.size()
                            + ")");
            return Match.NONE;
        }

        // An item has its own look to fall back on; item-less evidence has only its kind.
        return new Match(List.copyOf(matchingClues), !hasItem && !"strict".equals(matchingStage));
    }

    /** Another kind's clue stood in for item-less evidence, so the scene says the wrong thing. */
    private static @NotNull String standInWarning(@NotNull AttackType kind) {
        return "No driven clue has trigger-attack-type " + kind.name()
                + ", so another clue stands in for it. Restore the shipped file from defaults/driven-clues/ "
                + "or add a clue with that trigger-attack-type and empty trigger-materials.";
    }

    /** The material of a stored item, or empty, with a warning added to the case's, when its bytes cannot be read. */
    private @NotNull Optional<Material> materialOf(byte @NotNull [] itemBytes, @NotNull Set<String> warnings) {
        String materialName = null;
        try {
            CompoundBinaryTag tag = BinaryTagIO.reader().read(new ByteArrayInputStream(itemBytes), Compression.GZIP);
            materialName = tag.getString("id");
        } catch (Exception ignored) {
            try {
                CompoundBinaryTag tag = BinaryTagIO.reader().read(new ByteArrayInputStream(itemBytes));
                materialName = tag.getString("id");
            } catch (Exception ignored2) {}
        }

        if (materialName == null || materialName.isEmpty()) {
            warnings.add("Could not parse material name from evidence bytes");
            return Optional.empty();
        }

        Optional<Material> material = resolveMaterial(materialName);
        if (material.isEmpty()) {
            warnings.add("Could not match material: " + materialName);
        }
        return material;
    }

    /**
     * Resolve a material name from evidence bytes robustly by trying several common formats.
     */
    private @NotNull Optional<Material> resolveMaterial(@NotNull String materialName) {
        Optional<Material> m = Optional.ofNullable(Material.matchMaterial(materialName));
        if (m.isPresent()) return m;

        // strip namespace if present: minecraft:iron_sword -> iron_sword
        if (materialName.contains(":")) {
            String stripped = materialName.substring(materialName.indexOf(":") + 1);
            m = Optional.ofNullable(Material.matchMaterial(stripped));
            if (m.isPresent()) return m;
            // try uppercase with underscores
            m = Optional.ofNullable(Material.matchMaterial(stripped.toUpperCase(Locale.ROOT)));
            if (m.isPresent()) return m;
        }

        // try replacing ':' with '_' and uppercase
        String replaced = materialName.replace(':', '_').toUpperCase(Locale.ROOT);
        m = Optional.ofNullable(Material.matchMaterial(replaced));
        if (m.isPresent()) return m;

        // final attempt: uppercase original
        return Optional.ofNullable(Material.matchMaterial(materialName.toUpperCase(Locale.ROOT)));
    }

    private @NotNull PlayerCorpse createCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Player victim,
            @NotNull Location location,
            @NotNull TimestampDto timeOfDeath
    ) {
        UUID corpseId = UUID.randomUUID();
        return new PlayerCorpseImp(victim, investigationUniqueIdentifier, corpseId, location, timeOfDeath, plugin, profileService, npcManager);
    }

    private @NotNull TameableCorpse createCorpse(
            @NotNull UUID investigationUniqueIdentifier,
            @NotNull Tameable victim,
            @NotNull Location location,
            @NotNull TimestampDto timeOfDeath
    ) {
        if (victim.getOwnerUniqueId() == null) {
            throw new IllegalArgumentException("Unsupported tameable corpse: missing owner UUID (" + victim.getType() + ")");
        }

        UUID corpseId = UUID.randomUUID();

        if (victim instanceof CollarColorable collarColorable) {
            return new TameableCorpseImp(
                    victim.getType(),
                    investigationUniqueIdentifier,
                    victim.getOwnerUniqueId(),
                    victim.getUniqueId(),
                    corpseId,
                    timeOfDeath,
                    location,
                    victim.name(),
                    collarColorable.getCollarColor(),
                    plugin, npcManager
            );
        }

        return new TameableCorpseImp(
                victim.getType(),
                investigationUniqueIdentifier,
                victim.getOwnerUniqueId(),
                victim.getUniqueId(),
                corpseId,
                timeOfDeath,
                location,
                victim.name(),
                plugin, npcManager
        );
    }
}
