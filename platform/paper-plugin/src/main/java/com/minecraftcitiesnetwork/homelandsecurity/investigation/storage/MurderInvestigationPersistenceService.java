package com.minecraftcitiesnetwork.homelandsecurity.investigation.storage;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.emergency.EmergencyManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.Clue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClue;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.ItemClueDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.Corpse;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.EntityCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.PlayerCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.clue.corpse.TameableCorpseDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.LethalAttacks;
import com.minecraftcitiesnetwork.homelandsecurity.api.npc.NPCManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.ProfileService;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.perpetrator.MurderPerpetrator;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.victim.MurderVictim;
import com.minecraftcitiesnetwork.homelandsecurity.api.scene.CrimeSceneManager;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.database.StoredCaseRows;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScope;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationSaveModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationDtoBuilder;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.MurderInvestigationImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.CorpseCluesModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ItemClueImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.ItemCluesModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse.PlayerCorpseImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.clue.corpse.TameableCorpseImp;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.AttacksModule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.FightModule;
import com.minecraftcitiesnetwork.homelandsecurity.role.perpetrator.MurderPerpetratorImp;
import com.minecraftcitiesnetwork.homelandsecurity.role.victim.MurderVictimImp;
import com.minecraftcitiesnetwork.homelandsecurity.util.SaveQueue;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * MySQL-backed persistence implementation for investigations.
 * <p>
 * Uses a modular architecture where each {@link InvestigationSaveModule} is responsible
 * for persisting and loading a specific normalized subset of the investigation data.
 * <p>
 * Modules are executed sequentially for saves (to maintain referential integrity),
 * and can be executed in phases for loads.
 * <p>
 * Currently supports murder investigations only.
 */
public final class MurderInvestigationPersistenceService implements InvestigationPersistenceService<MurderInvestigationDto> {
    private static final int MAX_SAVE_RETRIES = 2;
    private static final @NotNull Duration SAVE_RETRY_DELAY = Duration.ofMillis(300);

    private final @NotNull HomelandDatabase database;
    private final @NotNull Logger logger;
    private final @NotNull Plugin plugin;
    private final @NotNull Supplier<ProfileService> profileService;
    private final @NotNull Supplier<InvestigationManager> investigationManager;
    private final @NotNull Supplier<CrimeSceneManager> crimeSceneManager;
    private final @NotNull Supplier<EmergencyManager> emergencyManager;
    private final @NotNull Supplier<NPCManager> npcManager;

    /**
     * Ordered list of save/load modules. Order matters for FK integrity when saving:
     * 1. Base investigation (parent table)
     * 2. Murder subtype
     * 3. Fight
     * 4. Attacks
     * 5. Corpse clues
     * 6. Item clues
     * 7. Detectives
     */
    private final @NotNull List<InvestigationSaveModule> modules;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycleConfig;

    /**
     * What of each case is known to be stored, so a save writes only what is new or changed. Filled
     * by the load, and by each save once it commits.
     */
    private final @NotNull Map<UUID, StoredCaseRows> storedRows = new ConcurrentHashMap<>();

    /**
     * The saves of each case. They run one after another: each works out what
     * to write from what the one before it stored, and two at once could leave the database holding
     * an older status than the one recorded as stored.
     */
    private final @NotNull SaveQueue<UUID> saves = new SaveQueue<>();

    public MurderInvestigationPersistenceService(
            @NotNull HomelandDatabase database,
            @NotNull Plugin plugin, @NotNull Logger logger, @NotNull Supplier<InvestigationLifecycleSettings> investigationLifecycleConfig,
            @NotNull Supplier<ProfileService> profileService, @NotNull Supplier<InvestigationManager> investigationManager,
            @NotNull Supplier<CrimeSceneManager> crimeSceneManager, @NotNull Supplier<EmergencyManager> emergencyManager,
            @NotNull Supplier<NPCManager> npcManager
    ) {
        this.database = database;
        this.logger = logger;
        this.plugin = plugin;
        this.profileService = profileService;
        this.investigationManager = investigationManager;
        this.crimeSceneManager = crimeSceneManager;
        this.emergencyManager = emergencyManager;
        this.npcManager = npcManager;
        this.lifecycleConfig = investigationLifecycleConfig;
        this.modules = List.of(
                new MurderInvestigationModule(database),
                new MurderSubtypeModule(database),
                new FightModule(database, logger),
                new AttacksModule(database, logger),
                new CorpseCluesModule(database),
                new ItemCluesModule(database),
                new DetectivesModule(database)
        );
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAllAsync() {
        return loadDtosAsync()
                .thenCompose(loaded -> convertDtosOnMainThread(loaded.dtos(), loaded.failedCount()))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Investigations", "Failed to load investigations", ex);
                    return null;
                });
    }

    /**
     * Reads every murder case off the database, without putting any of them into the game, and
     * remembers each one read as stored.
     */
    public @NotNull CompletableFuture<BuildResult> loadDtosAsync() {
        return loadBuildersAsync().thenApply(this::buildDtoList);
    }

    /**
     * Result of building DTOs from builders.
     */
    public record BuildResult(@NotNull List<MurderInvestigationDto> dtos, int failedCount) {}

    /**
     * Builds DTO list from builders, counting failures.
     *
     * @param builders the map of investigation UUID to DTO builders
     * @return the build result containing DTOs and failure count
     */
    @Contract("_ -> new")
    private @NotNull BuildResult buildDtoList(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders) {
        List<MurderInvestigationDto> dtos = new ArrayList<>();
        int failedBuild = 0;

        for (Map.Entry<UUID, MurderInvestigationDtoBuilder> entry : builders.entrySet()) {
            MurderInvestigationDtoBuilder builder = entry.getValue();
            if (builder.isComplete()) {
                try {
                    MurderInvestigationDto dto = builder.build();
                    dtos.add(dto);
                    storedRows.put(dto.uniqueIdentifier(), StoredCaseRows.loaded(dto));
                } catch (Exception e) {
                    StyledLog.warn(logger, "Investigations", "Failed to build investigation DTO for " + entry.getKey(), e);
                    failedBuild++;
                }
            } else {
                StyledLog.warn(logger, "Investigations", "Incomplete investigation data for " + entry.getKey());
                failedBuild++;
            }
        }

        return new BuildResult(dtos, failedBuild);
    }

    /**
     * Looks up the skin of each body the boot put back in the world that was saved without one - a
     * corpse from before skins were kept, or a Bedrock player's whose skin arrived after the save.
     * Each corpse wears its skin as it arrives, and those found are written back together, so each
     * is asked for once and not on every boot.
     * <p>
     * Nothing waits for this. A body in a case that keeps no scene is not looked up here: it is
     * looked up the first time something shows it, through {@link #recoverSkin}.
     *
     * @param skinless the corpses of active scenes that have no skin, each already claimed by
     *                 {@link PlayerCorpseImp#beginSkinLookup()}
     */
    private void lookUpMissingSkins(@NotNull List<PlayerCorpseImp> skinless) {
        if (skinless.isEmpty()) {
            return;
        }
        Map<UUID, CompletableFuture<Optional<ProfileProperty>>> lookups = new HashMap<>();
        Map<UUID, ProfileProperty> skinsByCorpse = new ConcurrentHashMap<>();
        List<CompletableFuture<Void>> worn = new ArrayList<>();
        for (PlayerCorpseImp corpse : skinless) {
            CompletableFuture<Optional<ProfileProperty>> lookup = lookups.computeIfAbsent(corpse.entityUniqueIdentifier(),
                    player -> profileService.get().getSkin(player).exceptionally(_ -> Optional.empty()));
            worn.add(lookup.thenAccept(skin -> skin.ifPresent(found -> {
                corpse.wear(found);
                skinsByCorpse.put(corpse.uniqueIdentifier(), found);
            })));
        }

        // Written back as one batch: one statement per corpse sent separately is what boot must
        // never do, with thousands of cases on the server.
        CompletableFuture.allOf(worn.toArray(new CompletableFuture<?>[0]))
                .thenCompose(_ -> new CorpseCluesModule(database).saveSkinsAsync(skinsByCorpse))
                .exceptionally(failed -> {
                    StyledLog.warn(logger, "Investigations", "Failed to save the skins of " + skinsByCorpse.size() + " corpses", failed);
                    return null;
                });
    }

    /**
     * Looks up the skin of one corpse saved without one, when something shows it, and writes it back
     * to the corpse's row.
     */
    private @NotNull CompletableFuture<Optional<ProfileProperty>> recoverSkin(@NotNull PlayerCorpseDto corpse) {
        return profileService.get().getSkin(corpse.entityUniqueIdentifier())
                .exceptionally(_ -> Optional.empty())
                .thenApply(found -> {
                    found.ifPresent(recovered -> new CorpseCluesModule(database).saveSkinAsync(corpse.uniqueIdentifier(), recovered)
                            .exceptionally(failed -> {
                                StyledLog.warn(logger, "Investigations", "Failed to save the skin of corpse " + corpse.uniqueIdentifier(), failed);
                                return null;
                            }));
                    return found;
                });
    }

    /**
     * Converts DTOs to domain objects on the main thread.
     *
     * @param dtos the list of DTOs to convert
     * @param initialFailedCount the initial count of failed builds
     * @return a future that completes when all conversions are done
     */
    private @NotNull CompletableFuture<Void> convertDtosOnMainThread(
            @NotNull List<MurderInvestigationDto> dtos,
            int initialFailedCount
    ) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        Bukkit.getScheduler().runTask(plugin, () -> {
            List<PlayerCorpseImp> skinless = new ArrayList<>();
            LoadStats stats = convertAndRegisterInvestigations(dtos, initialFailedCount, skinless);
            StyledLog.info(logger, "Investigations", String.format("Loaded %d investigations (%d failed)",
                    stats.loadedCount(), stats.failedCount()));
            lookUpMissingSkins(skinless);
            future.complete(null);
        });

        return future;
    }

    /**
     * Statistics for investigation loading.
     */
    private record LoadStats(int loadedCount, int failedCount) {}

    /**
     * Converts DTOs to domain objects and registers them with the manager.
     * Must be called on the main thread.
     *
     * @param dtos the list of DTOs to convert
     * @param initialFailedCount the initial count of failed builds
     * @param skinless filled with the skinless player corpses of the cases whose scene is put back
     * @return the loading statistics
     */
    @Contract("_,_,_ -> new")
    private @NotNull LoadStats convertAndRegisterInvestigations(
            @NotNull List<MurderInvestigationDto> dtos,
            int initialFailedCount,
            @NotNull List<PlayerCorpseImp> skinless
    ) {
        int loadedCount = 0;
        int failedCount = initialFailedCount;

        for (MurderInvestigationDto dto : dtos) {
            try {
                toDomainSync(dto).ifPresent(investigation -> {
                    registerInvestigation(investigation);
                    // The same test registerInvestigation activates the scene by.
                    if (investigation.status().requiresActiveScene()
                            && investigation.corpse() instanceof PlayerCorpseImp corpse
                            && corpse.beginSkinLookup()) {
                        skinless.add(corpse);
                    }
                });
                loadedCount++;
            } catch (Exception e) {
                StyledLog.warn(logger, "Investigations", "Failed to convert DTO to domain for " + dto.uniqueIdentifier(), e);
                failedCount++;
            }
        }

        return new LoadStats(loadedCount, failedCount);
    }

    /**
     * Builds the case without registering it, saving it, or activating a scene. Building spawns
     * nothing: a corpse builds its NPC only when a scene asks for it. Main thread.
     *
     * @return the case, or empty if it cannot be built
     */
    public @NotNull Optional<MurderInvestigation> buildUnregistered(@NotNull MurderInvestigationDto dto) {
        return toDomainSync(dto);
    }

    /**
     * Registers a reinstated case as the boot would, and records its rows as stored, so its next
     * save writes only what changed. Main thread.
     */
    public void registerReinstated(@NotNull MurderInvestigation investigation, @NotNull MurderInvestigationDto dto) {
        storedRows.put(dto.uniqueIdentifier(), StoredCaseRows.loaded(dto));
        registerInvestigation(investigation);
    }

    /**
     * Registers an investigation with the manager without re-persisting.
     *
     * @param investigation the investigation to register
     */
    private void registerInvestigation(@NotNull MurderInvestigation investigation) {
        investigationManager.get()
                .addInvestigation(investigation, false);

        // Only statuses that require a scene get one at load; the enum is the single source of truth.
        if (investigation.status().requiresActiveScene()) {
            crimeSceneManager.get()
                    .activateScene(investigation);
        }

        // Put back on the reports list quietly. This is the load restoring a report somebody already
        // made, not a new 911 call: as a call it told the victim, named as the reporter, that the
        // case had already been reported whenever they were online for the load.
        if(investigation.status().equals(InvestigationStatus.REPORTED)){
            var reportDto = emergencyManager.get()
                    .reissueReport(investigation.uniqueIdentifier(), investigation.victim().uniqueIdentifier());

            reportDto.exceptionally(ex -> {
                StyledLog.error(logger, "Investigations", "Failed to submit emergency report for investigation "
                        + investigation.uniqueIdentifier(), ex);
                return null;
            });
        }
    }

    /**
     * Converts a MurderInvestigationDto to a MurderInvestigation domain object.
     * <p>
     * Called on the main thread, since it looks worlds up. It spawns nothing: the corpse holds a
     * factory for its NPC, which runs only when a scene is activated.
     * A corpse saved without a skin is built without one; its skin is looked up later.
     *
     * @param dto the DTO to convert
     * @return the domain object, or empty if conversion fails
     */
    private @NotNull Optional<MurderInvestigation> toDomainSync(@NotNull MurderInvestigationDto dto) {
        try {
            // Validate corpse type
            if (!(dto.corpse() instanceof EntityCorpseDto entityCorpseDto)) {
                StyledLog.warn(logger, "Investigations", "Unsupported corpse type for investigation " + dto.uniqueIdentifier().toString());
                return Optional.empty();
            }

            // Resolve crime location
            Optional<Location> resolvedLocation = resolveLethalLocation(dto, entityCorpseDto.entityUniqueIdentifier());
            if (resolvedLocation.isEmpty()) {
                StyledLog.warn(logger, "Investigations", "Could not resolve crime location for investigation " + dto.uniqueIdentifier().toString());
                return Optional.empty();
            }
            Location crimeLocation = resolvedLocation.orElseThrow();

            Optional<Corpse<? extends EntityCorpseDto>> builtCorpse = buildCorpseSync(dto, crimeLocation);
            if (builtCorpse.isEmpty()) {
                StyledLog.warn(logger, "Investigations", "Could not build corpse for investigation " + dto.uniqueIdentifier().toString());
                return Optional.empty();
            }
            Corpse<? extends EntityCorpseDto> corpse = builtCorpse.orElseThrow();

            return Optional.of(assemble(dto, entityCorpseDto.entityUniqueIdentifier(), crimeLocation, corpse));

        } catch (Exception e) {
            StyledLog.warn(logger, "Investigations", "Error converting DTO to domain for " + dto.uniqueIdentifier().toString(), e);
            return Optional.empty();
        }
    }

    /**
     * The case, from its row and what was resolved for it: the victim with the exchange they died in,
     * the suspects the rule names, self-defence worked out again, the clues and the status.
     */
    private @NotNull MurderInvestigation assemble(@NotNull MurderInvestigationDto dto, @NotNull UUID victimUuid,
                                                  @NotNull Location crimeLocation, @NotNull Corpse<? extends EntityCorpseDto> corpse) {
        @SuppressWarnings("unchecked")
        Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

        // Worked out again from the attacks, not read back from the stored column.
        //
        // Whether a killing was self-defence used to be decided once, when the case opened, and
        // kept. The rule it was decided by was wrong - it read the first punch of the entire
        // fight, so in a brawl that opened with two strangers trading blows, two uninvolved
        // people decided the verdict. Fixing the rule repaired no existing case, because the
        // wrong answer was already in the database and the reload trusted it.
        //
        // The attacks it is derived from are loaded here anyway, so the column is now a cache of
        // this and not the source of truth. A rule change from here on reaches every case at the
        // next restart, old ones included.
        var rule = AttributionRules.from(lifecycleConfig);
        boolean selfDefence = SelfDefenceResolver.isSelfDefence(dto.fight(), victimUuid, rule);

        // The exchange this death was about, not the whole fight. Suspects were narrowed to the
        // hits that landed on this victim; the victim's own list was left as every hit in the
        // brawl, which is the same asymmetry that named bystanders in the first place.
        MurderVictim victim = new MurderVictimImp(
                victimUuid,
                crimeLocation,
                typedCorpse,
                dto.deathCause(),
                CaseAttribution.attacksInvolving(dto.fight(), victimUuid)
        );

        // Named the same way the case named them when it opened, off the stored attacks. Built
        // from the involved players instead, a reload widened the suspect list to everyone who
        // had so much as taken a hit in that fight - a case gained suspects overnight that no
        // detective had ever been shown.
        List<MurderPerpetrator> perpetrators = perpetratorsOf(dto, victimUuid, crimeLocation, rule);
        List<Clue<?>> clues = cluesOf(dto);
        InvestigationStatus status = statusOf(dto);
        Component title = Component.text(dto.titlePlainText());

        return new MurderInvestigationImp(
                dto.uniqueIdentifier(),
                victim,
                perpetrators,
                crimeLocation,
                title,
                status,
                selfDefence,
                clues,
                corpse,
                dto.fight(),
                dto.detectives(),
                dto.createdAt()
        );
    }

    /** Whoever the rule names, off the hits that landed on the victim inside the window. */
    private static @NotNull List<MurderPerpetrator> perpetratorsOf(@NotNull MurderInvestigationDto dto, @NotNull UUID victimUuid,
                                                                    @NotNull Location crimeLocation, @NotNull AttributionRule rule) {
        List<AttackDto> attacksOnVictim = CaseAttribution.attacksOnVictim(dto.fight(), victimUuid, rule);
        return CaseAttribution
                .resolvePerpetratorIds(attacksOnVictim, victimUuid, rule).stream()
                .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, attacksOnVictim))
                .toList();
    }

    /**
     * The case's item clues (the corpse is added by {@code MurderInvestigationImp} itself).
     * Per-clue tracing lived here, three lines per item across every case on the server. The totals
     * are reported once at the end of the load; only clues that fail to rebuild are still worth a line
     * of their own, because that is evidence lost from a real case.
     */
    private @NotNull List<Clue<?>> cluesOf(@NotNull MurderInvestigationDto dto) {
        List<Clue<?>> clues = new ArrayList<>();
        for (ClueDto clueDto : dto.clues()) {
            if (clueDto instanceof ItemClueDto itemDto) {
                buildItemClue(itemDto, dto.uniqueIdentifier()).ifPresentOrElse(
                        clues::add,
                        () -> StyledLog.warn(logger, "Investigations",
                                "Failed to build item clue from DTO " + itemDto.uniqueIdentifier().toString() + " of investigation "
                                        + dto.uniqueIdentifier().toString()));
            }
        }
        return clues;
    }

    /** The stored status, or {@code NOT_REPORTED} for one this version does not know. */
    private static @NotNull InvestigationStatus statusOf(@NotNull MurderInvestigationDto dto) {
        try {
            return InvestigationStatus.valueOf(dto.status());
        } catch (Exception e) {
            return InvestigationStatus.NOT_REPORTED;
        }
    }

    /**
     * Resolves the crime location from the lethal attack or corpse location.
     */
    private @NotNull Optional<Location> resolveLethalLocation(@NotNull MurderInvestigationDto dto, @NotNull UUID victimUniqueIdentifier) {
        // Scoped to this victim, and the last such hit rather than the first. Reading the first
        // lethal attack in the whole fight meant that when two people died in one brawl, the second
        // victim's crime scene was rebuilt on reload at the first victim's body - so the detective
        // searched a place where nothing had happened.
        // Fallback to corpse location
        return toLocation(LethalAttacks.lastLethalOn(dto.fight(), victimUniqueIdentifier)
                .map(AttackDto::location)
                .orElseGet(() -> dto.corpse().location()));
    }

    /**
     * Converts a LocationDto to a Bukkit Location.
     */
    private @NotNull Optional<Location> toLocation(@NotNull LocationDto locationDto) {
        return Optional.ofNullable(Bukkit.getWorld(locationDto.world()))
                .map(world -> new Location(world, locationDto.x(), locationDto.y(), locationDto.z()));
    }

    /**
     * Builds a Corpse from the DTO.
     * Must be called on the main thread.
     */
    private @NotNull Optional<Corpse<? extends EntityCorpseDto>> buildCorpseSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull Location location
    ) {
        if (dto.corpse() instanceof PlayerCorpseDto playerDto) {
            return buildPlayerCorpseSync(dto, playerDto, location).map(corpse -> corpse);
        } else if (dto.corpse() instanceof TameableCorpseDto tameableDto) {
            return buildTameableCorpse(dto, tameableDto, location).map(corpse -> corpse);
        }
        return Optional.empty();
    }



    /**
     * Builds a PlayerCorpse.
     * Must be called on the main thread.
     */
    private @NotNull Optional<Corpse<PlayerCorpseDto>> buildPlayerCorpseSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull PlayerCorpseDto playerDto,
            @NotNull Location location
    ) {
        try {
            // The name and skin the player died with. A corpse saved without a skin looks one up
            // later: at boot when its scene is put back, otherwise when something shows it.
            String name = playerDto.keyedDescribable().describable().namePlainText();

            return Optional.<Corpse<PlayerCorpseDto>>of(playerDto.skin()
                    .map(skin -> new PlayerCorpseImp(
                            dto.uniqueIdentifier(),
                            playerDto.entityUniqueIdentifier(),
                            playerDto.uniqueIdentifier(),
                            playerDto.timeOfDeath(),
                            location,
                            name,
                            skin,
                            this::recoverSkin,
                            plugin, npcManager))
                    .orElseGet(() -> new PlayerCorpseImp(
                            dto.uniqueIdentifier(),
                            playerDto.entityUniqueIdentifier(),
                            playerDto.uniqueIdentifier(),
                            playerDto.timeOfDeath(),
                            location,
                            name,
                            this::recoverSkin,
                            plugin, npcManager)));
        } catch (Exception e) {
            StyledLog.warn(logger, "Investigations", "Failed to build player corpse", e);
            return Optional.empty();
        }
    }



    /**
     * Builds a TameableCorpse from the DTO.
     */
    private @NotNull Optional<Corpse<TameableCorpseDto>> buildTameableCorpse(
            @NotNull MurderInvestigationDto dto,
            @NotNull TameableCorpseDto tameableDto,
            @NotNull Location location
    ) {
        try {
            Optional<DyeColor> collarColor = Optional.empty();
            if (!tameableDto.collarColor().equals("NONE")) {
                try {
                    collarColor = Optional.of(DyeColor.valueOf(tameableDto.collarColor()));
                } catch (IllegalArgumentException ignored) {
                }
            }

            // Parse entity type from string
            EntityType entityType;
            try {
                entityType = EntityType.valueOf(tameableDto.entityType());
            } catch (IllegalArgumentException e) {
                StyledLog.warn(logger, "Investigations", "Unknown entity type: " + tameableDto.entityType());
                return Optional.empty();
            }

            return Optional.<Corpse<TameableCorpseDto>>of(collarColor
                    .map(color -> new TameableCorpseImp(
                            entityType,
                            dto.uniqueIdentifier(),
                            tameableDto.tameableOwnerUniqueIdentifier(),
                            tameableDto.entityUniqueIdentifier(),
                            tameableDto.uniqueIdentifier(),
                            tameableDto.timeOfDeath(),
                            location,
                            Component.text(tameableDto.petSerializedComponentName()),
                            color,
                            plugin, npcManager))
                    .orElseGet(() -> new TameableCorpseImp(
                            entityType,
                            dto.uniqueIdentifier(),
                            tameableDto.tameableOwnerUniqueIdentifier(),
                            tameableDto.entityUniqueIdentifier(),
                            tameableDto.uniqueIdentifier(),
                            tameableDto.timeOfDeath(),
                            location,
                            Component.text(tameableDto.petSerializedComponentName()),
                            plugin, npcManager)));
        } catch (Exception e) {
            StyledLog.warn(logger, "Investigations", "Failed to build tameable corpse", e);
            return Optional.empty();
        }
    }

    /**
     * Builds an ItemClue from the DTO.
     */
    private @NotNull Optional<ItemClue> buildItemClue(@NotNull ItemClueDto dto, @NotNull UUID investigationUuid) {
        return toLocation(dto.location()).map(location -> new ItemClueImp(
                dto.uniqueIdentifier(),
                dto.clueOwnerUniqueIdentifier(),
                Component.text(dto.keyedDescribable().describable().namePlainText()),
                Component.text(dto.keyedDescribable().describable().descriptionPlainText()),
                dto.itemBytes(),
                location,
                investigationUuid
        ));
    }

    /**
     * Writes what of the case is new or changed since it was last stored, in one transaction, after
     * any save of the same case still running.
     */
    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto) {
        return saves.queue(dto.uniqueIdentifier(), () -> executeSaveWithRetry(dto, 0));
    }

    private @NotNull CompletableFuture<Void> executeSaveWithRetry(
            @NotNull MurderInvestigationDto dto,
            int retryCount
    ) {
        return writeChanges(dto)
                .handle((_, ex) -> {
                    if (ex == null) {
                        return CompletableFuture.<Void>completedFuture(null);
                    }

                    Throwable root = unwrapThrowable(ex);
                    if (retryCount < MAX_SAVE_RETRIES && isRetryableDatabaseFailure(root)) {
                        int nextRetry = retryCount + 1;
                        StyledLog.warn(logger, "Investigations", String.format(
                                "Retrying save for investigation %s (%d/%d) after transient DB error",
                                dto.uniqueIdentifier(),
                                nextRetry,
                                MAX_SAVE_RETRIES
                        ), root);

                        return database.after(SAVE_RETRY_DELAY)
                                .thenCompose(_ -> executeSaveWithRetry(dto, nextRetry));
                    }

                    return CompletableFuture.<Void>failedFuture(ex);
                })
                .thenCompose(f -> f);
    }

    private boolean isRetryableDatabaseFailure(@NotNull Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            // Check by explicit exception type first (most reliable)
            if (current instanceof SQLException sqlEx) {
                String sqlState = sqlEx.getSQLState();
                // SQLState class 08 = Connection exception (transient, retryable)
                if (sqlState != null && sqlState.startsWith("08")) {
                    return true;
                }
            }

            // Check class name as secondary fallback (less reliable but comprehensive)
            String className = current.getClass().getName();
            if (className.contains("CommunicationsException")
                    || className.contains("CJCommunicationsException")
                    || className.contains("SocketException")
                    || className.contains("TimeoutException")) {
                return true;
            }

            current = current.getCause();
        }
        return false;
    }

    private @NotNull Throwable unwrapThrowable(@NotNull Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current != current.getCause()) {
            current = current.getCause();
        }
        return current;
    }

    /**
     * Reads every module's rows and hands them to one builder per case. The base module's query
     * runs first, because its rows decide which cases there are; the other modules' queries then
     * run together on the database pool. Their rows are applied afterwards on one thread, in module
     * order, so no builder is written to by two threads and each ends exactly as a load of one
     * module after another leaves it.
     */
    public @NotNull CompletableFuture<Map<UUID, MurderInvestigationDtoBuilder>> loadBuildersAsync() {
        return loadBuilders(CaseScope.live());
    }

    /**
     * Reads one murder case off the database and builds it exactly as the boot builds it, voided or
     * not, for review. The case is not put into the game, and it is not remembered as stored: this
     * service saves only the cases it loaded at boot or registered since.
     *
     * @param caseId the case to read
     * @return the case, or empty when there is no murder case with this id or its rows are incomplete
     */
    public @NotNull CompletableFuture<Optional<MurderInvestigationDto>> loadOneDtoAsync(@NotNull UUID caseId) {
        return loadBuilders(CaseScope.one(caseId)).thenApply(builders -> {
            MurderInvestigationDtoBuilder builder = builders.get(caseId);
            if (builder == null) {
                return Optional.empty();
            }
            if (!builder.isComplete()) {
                StyledLog.warn(logger, "Investigations", "Incomplete investigation data for " + caseId);
                return Optional.empty();
            }
            return Optional.of(builder.build());
        });
    }

    /**
     * Runs one load of every module for the cases in scope: the base module first, the rest
     * together, their rows applied in module order on one thread.
     */
    private @NotNull CompletableFuture<Map<UUID, MurderInvestigationDtoBuilder>> loadBuilders(
            @NotNull CaseScope scope) {
        Map<UUID, MurderInvestigationDtoBuilder> builders = new ConcurrentHashMap<>();
        InvestigationSaveModule base = modules.getFirst();
        return read(base, scope)
                .thenCompose(cases -> {
                    cases.applyTo(builders);
                    List<InvestigationSaveModule> rest = modules.subList(1, modules.size());
                    List<CompletableFuture<InvestigationSaveModule.Loaded>> reads =
                            rest.stream().map(module -> read(module, scope)).toList();
                    return CompletableFuture.allOf(reads.toArray(new CompletableFuture<?>[0]))
                            .thenApply(_ -> {
                                for (CompletableFuture<InvestigationSaveModule.Loaded> read : reads) {
                                    read.join().applyTo(builders);
                                }
                                return builders;
                            });
                });
    }

    private @NotNull CompletableFuture<InvestigationSaveModule.Loaded> read(
            @NotNull InvestigationSaveModule module,
            @NotNull CaseScope scope) {
        return module.loadAsync(scope).exceptionally(ex -> {
            StyledLog.error(logger, "Investigations", String.format("Failed to load investigations in module %s", module.moduleName()), ex);
            throw new RuntimeException("Load failed in module: " + module.moduleName(), ex);
        });
    }

    /**
     * Writes what of the case is not yet stored, every module in module order - parent tables first,
     * for the foreign keys - in one transaction. What it wrote is recorded as stored only once the
     * transaction commits, so a save that fails, or a crash before the commit, leaves every row it
     * did not get to for the next save.
     */
    private @NotNull CompletableFuture<Void> writeChanges(@NotNull MurderInvestigationDto dto) {
        UUID id = dto.uniqueIdentifier();
        StoredCaseRows known = storedRows.get(id);
        StoredCaseRows written = known == null ? StoredCaseRows.none() : known.copy();

        return database
                .batchTransaction(session -> {
                    for (InvestigationSaveModule module : modules) {
                        module.save(session, dto, written);
                    }
                })
                .thenRun(() -> storedRows.put(id, written))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Investigations", "Failed to save investigation " + id, ex);
                    throw new RuntimeException("Save failed for investigation " + id, ex);
                });
    }

    /**
     * Gets the list of registered modules (for testing/debugging).
     */
    public @NotNull List<InvestigationSaveModule> modules() {
        return modules;
    }
}
