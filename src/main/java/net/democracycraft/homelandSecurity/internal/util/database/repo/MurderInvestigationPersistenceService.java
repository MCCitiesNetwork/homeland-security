package net.democracycraft.homelandSecurity.internal.util.database.repo;

import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import java.util.function.Supplier;
import net.democracycraft.homelandSecurity.internal.data.config.investigation.InvestigationLifecycleConfig;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.democracyLib.api.data.SkinDto;
import net.democracycraft.democracyLib.api.database.MySQLManager;
import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.LocationDto;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.LethalAttacks;
import net.democracycraft.homelandSecurity.api.data.investigation.MurderInvestigationDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.ItemClueDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.EntityCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.PlayerCorpseDto;
import net.democracycraft.homelandSecurity.api.data.investigation.clues.corpse.TameableCorpseDto;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.AttributionRules;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.roles.perpetrator.MurderPerpetrator;
import net.democracycraft.homelandSecurity.api.gameplay.roles.victim.MurderVictim;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.MurderInvestigationImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.ItemClueImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.PlayerCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.clues.corpse.entity.TameableCorpseImp;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.perpetrator.MurderPerpetratorImp;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.SelfDefenceResolver;
import net.democracycraft.homelandSecurity.internal.gameplay.roles.victim.MurderVictimImp;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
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
    private static final long SAVE_RETRY_DELAY_MS = 300L;

    private final MySQLManager mysql;
    private final DatabaseBootstrap databaseBootstrap;
    private final Logger logger;
    private final HomelandSecurity plugin;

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
    private final List<InvestigationSaveModule> modules;

    /**
     * Read through on every case rather than held: {@code /hs reload} swaps the config instance, and
     * a rule captured at boot would go on deciding who gets arrested by the old numbers.
     */
    private final Supplier<InvestigationLifecycleConfig> lifecycleConfig;

    public MurderInvestigationPersistenceService(
            @NotNull MySQLManager mysql,
            @NotNull DatabaseBootstrap databaseBootstrap,
            @NotNull HomelandSecurity plugin
    ) {
        this.mysql = mysql;
        this.databaseBootstrap = databaseBootstrap;
        this.logger = plugin.getLogger();
        this.plugin = plugin;
        this.lifecycleConfig = plugin::getInvestigationLifecycleConfig;
        this.modules = List.of(
                new MurderInvestigationModule(),
                new MurderSubtypeModule(),
                new FightModule(),
                new AttacksModule(),
                new CorpseCluesModule(),
                new ItemCluesModule(),
                new DetectivesModule()
        );
    }

    @Override
    public @NotNull CompletableFuture<Void> loadAllAsync() {
        Map<UUID, MurderInvestigationDtoBuilder> builders = new ConcurrentHashMap<>();

        return executeLoadModulesSequentially(builders, 0)
                .thenCompose(ignored -> buildDtosFromBuilders(builders))
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE, "Failed to load investigations", ex);
                    return null;
                });
    }

    /**
     * Builds DTOs from the loaded builders and processes them.
     *
     * @param builders the map of investigation UUID to DTO builders
     * @return a future that completes when all investigations are loaded
     */
    private @NotNull CompletableFuture<Void> buildDtosFromBuilders(@NotNull Map<UUID, MurderInvestigationDtoBuilder> builders) {
        BuildResult buildResult = buildDtoList(builders);

        Map<UUID, String> playerNames = new ConcurrentHashMap<>();
        Map<UUID, SkinDto> playerSkins = new ConcurrentHashMap<>();

        return preloadMojangData(buildResult.dtos(), playerNames, playerSkins)
                .thenCompose(_ -> convertDtosOnMainThread(
                        buildResult.dtos(),
                        buildResult.failedCount(),
                        playerNames,
                        playerSkins
                ));
    }

    /**
     * Result of building DTOs from builders.
     */
    private record BuildResult(@NotNull List<MurderInvestigationDto> dtos, int failedCount) {}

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
                    dtos.add(builder.build());
                } catch (Exception e) {
                    logger.log(Level.WARNING,
                            "Failed to build investigation DTO for " + entry.getKey(), e);
                    failedBuild++;
                }
            } else {
                StyledLog.warn(plugin.getComponentLogger(), "Investigations", "Incomplete investigation data for " + entry.getKey());
                failedBuild++;
            }
        }

        return new BuildResult(dtos, failedBuild);
    }

    /**
     * Pre-loads Mojang data (names and skins) for all player corpses asynchronously.
     *
     * @param dtos the list of DTOs to process
     * @param playerNames map to populate with player names
     * @param playerSkins map to populate with player skins
     * @return a future that completes when all Mojang data is loaded
     */
    private @NotNull CompletableFuture<Void> preloadMojangData(
            @NotNull List<MurderInvestigationDto> dtos,
            @NotNull Map<UUID, String> playerNames,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        List<CompletableFuture<Void>> mojangFutures = new ArrayList<>();
        MojangService<HomelandSecurity> mojangService = plugin.getMojangService();

        for (MurderInvestigationDto dto : dtos) {
            if (dto.corpse() instanceof PlayerCorpseDto playerDto) {
                UUID playerUuid = playerDto.getEntityUniqueIdentifier();
                if (!playerNames.containsKey(playerUuid)) {
                    mojangFutures.add(
                            loadPlayerName(mojangService, playerUuid, playerNames)
                    );
                    mojangFutures.add(
                            loadPlayerSkin(mojangService, playerUuid, playerSkins)
                    );
                }
            }
        }

        return CompletableFuture.allOf(mojangFutures.toArray(new CompletableFuture[0]));
    }

    /**
     * Loads a player's name from the Mojang service.
     */
    private @NotNull CompletableFuture<Void> loadPlayerName(
            @NotNull MojangService<HomelandSecurity> mojangService,
            @NotNull UUID playerUuid,
            @NotNull Map<UUID, String> playerNames
    ) {
        return mojangService.getName(playerUuid)
                .thenAccept(name -> playerNames.put(playerUuid, name != null ? name : "Unknown"));
    }

    /**
     * Loads a player's skin from the Mojang service.
     */
    private @NotNull CompletableFuture<Void> loadPlayerSkin(
            @NotNull MojangService<HomelandSecurity> mojangService,
            @NotNull UUID playerUuid,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        return mojangService.getSkin(playerUuid)
                .thenAccept(skin -> playerSkins.put(playerUuid, skin != null ? skin : SkinDto.of("", "")));
    }

    /**
     * Converts DTOs to domain objects on the main thread.
     *
     * @param dtos the list of DTOs to convert
     * @param initialFailedCount the initial count of failed builds
     * @param playerNames pre-loaded player names by UUID
     * @param playerSkins pre-loaded player skins by UUID
     * @return a future that completes when all conversions are done
     */
    private @NotNull CompletableFuture<Void> convertDtosOnMainThread(
            @NotNull List<MurderInvestigationDto> dtos,
            int initialFailedCount,
            @NotNull Map<UUID, String> playerNames,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        Bukkit.getScheduler().runTask(plugin, () -> {
            LoadStats stats = convertAndRegisterInvestigations(dtos, initialFailedCount, playerNames, playerSkins);
            StyledLog.info(plugin.getComponentLogger(), "Investigations", String.format("Loaded %d investigations (%d failed)",
                    stats.loadedCount(), stats.failedCount()));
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
     * @param playerNames pre-loaded player names by UUID
     * @param playerSkins pre-loaded player skins by UUID
     * @return the loading statistics
     */
    @Contract("_,_,_,_ -> new")
    private @NotNull LoadStats convertAndRegisterInvestigations(
            @NotNull List<MurderInvestigationDto> dtos,
            int initialFailedCount,
            @NotNull Map<UUID, String> playerNames,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        int loadedCount = 0;
        int failedCount = initialFailedCount;

        for (MurderInvestigationDto dto : dtos) {
            try {
                MurderInvestigation investigation = toDomainSync(dto, playerNames, playerSkins);
                if (investigation != null) {
                    registerInvestigation(investigation);
                }
                loadedCount++;
            } catch (Exception e) {
                logger.log(Level.WARNING,
                        "Failed to convert DTO to domain for " + dto.uniqueIdentifier(), e);
                failedCount++;
            }
        }

        return new LoadStats(loadedCount, failedCount);
    }

    /**
     * Registers an investigation with the manager without re-persisting.
     *
     * @param investigation the investigation to register
     */
    private void registerInvestigation(@NotNull MurderInvestigation investigation) {
        plugin.getInvestigationManager()
                .addInvestigation(investigation, false);

        // Only statuses that require a scene get one at load; the enum is the single source of truth.
        if (investigation.getStatus().requiresActiveScene()) {
            plugin.getCrimeSceneManager()
                    .activateScene(investigation);
        }

        if(investigation.getStatus().equals(InvestigationStatus.REPORTED)){
            var reportDto = plugin
                    .getEmergencyManager()
                    .submitReport(investigation);

            reportDto.exceptionally(ex -> {
                StyledLog.error(plugin.getComponentLogger(), "Persistence", "Failed to submit emergency report for investigation " + investigation.getUniqueIdentifier() + ": " + ex.getMessage());
                return null;
            });
        }
    }

    /**
     * Converts a MurderInvestigationDto to a MurderInvestigation domain object.
     * <p>
     * This method must be called on the main thread since it spawns entities.
     * Player names and skins should be preloaded to avoid blocking.
     *
     * @param dto the DTO to convert
     * @param playerNames preloaded player names by UUID
     * @param playerSkins preloaded player skins by UUID
     * @return the domain object, or null if conversion fails
     */
    @Nullable
    private MurderInvestigation toDomainSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull Map<UUID, String> playerNames,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        try {
            // Validate corpse type
            if (!(dto.corpse() instanceof EntityCorpseDto entityCorpseDto)) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Unsupported corpse type for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .build()
                );
                return null;
            }

            // Resolve crime location
            Location crimeLocation = resolveLethalLocation(dto, entityCorpseDto.getEntityUniqueIdentifier());
            if (crimeLocation == null) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Could not resolve crime location for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .build()
                );
                return null;
            }

            // Build corpse using pre-loaded Mojang data
            Corpse<? extends EntityCorpseDto> corpse = buildCorpseSync(dto, crimeLocation, playerNames, playerSkins);
            if (corpse == null) {
                StyledLog.warn(plugin.getComponentLogger(),
                        Component.text()
                                .append(Component.text("Could not build corpse for investigation ", NamedTextColor.GRAY))
                                .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                .build()
                );
                return null;
            }

            @SuppressWarnings("unchecked")
            Corpse<EntityCorpseDto> typedCorpse = (Corpse<EntityCorpseDto>) corpse;

            // Build victim
            UUID victimUuid = entityCorpseDto.getEntityUniqueIdentifier();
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
            List<AttackDto> attacksOnVictim = CaseAttribution.attacksOnVictim(dto.fight(), victimUuid, rule);
            List<MurderPerpetrator> perpetrators = CaseAttribution
                    .resolvePerpetratorIds(attacksOnVictim, victimUuid, rule).stream()
                    .map(id -> (MurderPerpetrator) new MurderPerpetratorImp(id, crimeLocation, attacksOnVictim))
                    .toList();

            // Build clues (corpse is automatically added by MurderInvestigationImp)
            // Per-clue tracing lived here, three lines per item across every case on the server. The
            // totals are reported once at the end of the load; only clues that fail to rebuild are
            // still worth a line of their own, because that is evidence lost from a real case.
            List<Clue<?>> clues = new ArrayList<>();
            for (ClueDto clueDto : dto.clues()) {
                if (clueDto instanceof ItemClueDto itemDto) {
                    ItemClue itemClue = buildItemClue(itemDto, dto.uniqueIdentifier());
                    if (itemClue != null) {
                        clues.add(itemClue);
                    } else {
                        StyledLog.warn(plugin.getComponentLogger(),
                                Component.text()
                                        .append(Component.text("Failed to build item clue from DTO ", NamedTextColor.GRAY))
                                        .append(Component.text(itemDto.getUniqueIdentifier().toString(), NamedTextColor.RED))
                                        .append(Component.text(" of investigation ", NamedTextColor.GRAY))
                                        .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                                        .build()
                        );
                    }
                }
            }

            // Parse status
            InvestigationStatus status;
            try {
                status = InvestigationStatus.valueOf(dto.status());
            } catch (Exception e) {
                status = InvestigationStatus.NOT_REPORTED;
            }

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
                    dto.detectives()
            );

        } catch (Exception e) {
            StyledLog.warn(plugin.getComponentLogger(),
                    Component.text()
                            .append(Component.text("Error converting DTO to domain for ", NamedTextColor.RED))
                            .append(Component.text(dto.uniqueIdentifier().toString(), NamedTextColor.YELLOW))
                            .build(),
                    e
            );
            return null;
        }
    }

    /**
     * Resolves the crime location from the lethal attack or corpse location.
     */
    @Nullable
    private Location resolveLethalLocation(@NotNull MurderInvestigationDto dto, @NotNull UUID victimUniqueIdentifier) {
        // Scoped to this victim, and the last such hit rather than the first. Reading the first
        // lethal attack in the whole fight meant that when two people died in one brawl, the second
        // victim's crime scene was rebuilt on reload at the first victim's body - so the detective
        // searched a place where nothing had happened.
        AttackDto lethal = LethalAttacks.lastLethalOn(dto.fight(), victimUniqueIdentifier);
        if (lethal != null) {
            return toLocation(lethal.getLocation());
        }
        // Fallback to corpse location
        return toLocation(dto.corpse().location());
    }

    /**
     * Converts a LocationDto to a Bukkit Location.
     */
    @Nullable
    private Location toLocation(@NotNull LocationDto locationDto) {
        World world = Bukkit.getWorld(locationDto.world());
        if (world == null) {
            return null;
        }
        return new Location(world, locationDto.x(), locationDto.y(), locationDto.z());
    }

    /**
     * Builds a Corpse from the DTO using pre-loaded Mojang data.
     * Must be called on the main thread.
     */
    @Nullable
    private Corpse<? extends EntityCorpseDto> buildCorpseSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull Location location,
            @NotNull Map<UUID, String> playerNames,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        if (dto.corpse() instanceof PlayerCorpseDto playerDto) {
            return buildPlayerCorpseSync(dto, playerDto, location, playerNames, playerSkins);
        } else if (dto.corpse() instanceof TameableCorpseDto tameableDto) {
            return buildTameableCorpse(dto, tameableDto, location);
        }
        return null;
    }



    /**
     * Builds a PlayerCorpse using pre-loaded Mojang data.
     * Must be called on the main thread.
     */
    @Nullable
    private Corpse<PlayerCorpseDto> buildPlayerCorpseSync(
            @NotNull MurderInvestigationDto dto,
            @NotNull PlayerCorpseDto playerDto,
            @NotNull Location location,
            @NotNull Map<UUID, String> playerNames,
            @NotNull Map<UUID, SkinDto> playerSkins
    ) {
        try {
            UUID playerUuid = playerDto.getEntityUniqueIdentifier();

            // Use pre-loaded data
            String name = playerNames.getOrDefault(playerUuid, "Unknown");
            SkinDto skin = playerSkins.getOrDefault(playerUuid, SkinDto.of("", ""));

            return new PlayerCorpseImp(
                    dto.uniqueIdentifier(),
                    playerUuid,
                    playerDto.getUniqueIdentifier(),
                    playerDto.getTimeOfDeath(),
                    location,
                    name,
                    skin,
                    plugin
            );
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to build player corpse", e);
            return null;
        }
    }



    /**
     * Builds a TameableCorpse from the DTO.
     */
    @Nullable
    private Corpse<TameableCorpseDto> buildTameableCorpse(
            @NotNull MurderInvestigationDto dto,
            @NotNull TameableCorpseDto tameableDto,
            @NotNull Location location
    ) {
        try {
            DyeColor collarColor = null;
            tameableDto.getCollarColor();
            if (!tameableDto.getCollarColor().equals("NONE")) {
                try {
                    collarColor = DyeColor.valueOf(tameableDto.getCollarColor());
                } catch (IllegalArgumentException ignored) {
                }
            }

            // Parse entity type from string
            EntityType entityType;
            try {
                entityType = EntityType.valueOf(tameableDto.getEntityType());
            } catch (IllegalArgumentException e) {
                StyledLog.warn(plugin.getComponentLogger(), "Investigations", "Unknown entity type: " + tameableDto.getEntityType());
                return null;
            }

            return new TameableCorpseImp(
                    entityType,
                    dto.uniqueIdentifier(),
                    tameableDto.getTameableOwnerUniqueIdentifier(),
                    tameableDto.getEntityUniqueIdentifier(),
                    tameableDto.getUniqueIdentifier(),
                    tameableDto.getTimeOfDeath(),
                    location,
                    Component.text(tameableDto.getPetSerializedComponentName()),
                    collarColor,
                    plugin
            );
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to build tameable corpse", e);
            return null;
        }
    }

    /**
     * Builds an ItemClue from the DTO.
     */
    @Nullable
    private ItemClue buildItemClue(@NotNull ItemClueDto dto, @NotNull UUID investigationUuid) {
        Location location = toLocation(dto.location());
        if (location == null) return null;

        return new ItemClueImp(
                dto.getUniqueIdentifier(),
                dto.clueOwnerUniqueIdentifier(),
                Component.text(dto.keyedDescribable().describable().namePlainText()),
                Component.text(dto.keyedDescribable().describable().descriptionPlainText()),
                dto.itemBytes(),
                location,
                investigationUuid
        );
    }

    @Override
    public @NotNull CompletableFuture<Void> saveAsync(@NotNull MurderInvestigationDto dto) {
        return executeSaveWithRetry(dto, 0);
    }

    private @NotNull CompletableFuture<Void> executeSaveWithRetry(
            @NotNull MurderInvestigationDto dto,
            int retryCount
    ) {
        return executeSaveModulesSequentially(dto, 0)
                .handle((ignored, ex) -> {
                    if (ex == null) {
                        return CompletableFuture.<Void>completedFuture(null);
                    }

                    Throwable root = unwrapThrowable(ex);
                    if (retryCount < MAX_SAVE_RETRIES && isRetryableDatabaseFailure(root)) {
                        int nextRetry = retryCount + 1;
                        StyledLog.warn(plugin.getComponentLogger(), "Investigations", String.format(
                                "Retrying save for investigation %s (%d/%d) after transient DB error: %s",
                                dto.uniqueIdentifier(),
                                nextRetry,
                                MAX_SAVE_RETRIES,
                                root.getMessage()
                        ));

                        return CompletableFuture
                                .runAsync(() -> {}, CompletableFuture.delayedExecutor(SAVE_RETRY_DELAY_MS, TimeUnit.MILLISECONDS))
                                .thenCompose(v -> executeSaveWithRetry(dto, nextRetry));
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
     * Executes load modules sequentially.
     * The first module (BaseInvestigation) populates the builders map with investigation UUIDs,
     * then subsequent modules add their data to the existing builders.
     */
    private CompletableFuture<Void> executeLoadModulesSequentially(
            @NotNull Map<UUID, MurderInvestigationDtoBuilder> builders,
            int moduleIndex
    ) {
        if (moduleIndex >= modules.size()) {
            return CompletableFuture.completedFuture(null);
        }

        InvestigationSaveModule module = modules.get(moduleIndex);

        return module.loadAsync(builders, databaseBootstrap)
                .thenCompose(ignored -> executeLoadModulesSequentially(builders, moduleIndex + 1))
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE,
                            String.format("Failed to load investigations in module %s",
                                    module.getModuleName()),
                            ex);
                    throw new RuntimeException("Load failed in module: " + module.getModuleName(), ex);
                });
    }

    /**
     * Executes save modules sequentially to maintain FK integrity.
     * Uses recursive approach to chain CompletableFutures.
     */
    private CompletableFuture<Void> executeSaveModulesSequentially(
            @NotNull MurderInvestigationDto dto,
            int moduleIndex
    ) {
        if (moduleIndex >= modules.size()) {
            return CompletableFuture.completedFuture(null);
        }

        InvestigationSaveModule module = modules.get(moduleIndex);

        return module.saveAsync(dto, databaseBootstrap)
                .thenCompose(ignored -> executeSaveModulesSequentially(dto, moduleIndex + 1))
                .exceptionally(ex -> {
                    logger.log(Level.SEVERE,
                            String.format("Failed to save investigation %s in module %s",
                                    dto.uniqueIdentifier(), module.getModuleName()),
                            ex);
                    throw new RuntimeException("Save failed in module: " + module.getModuleName(), ex);
                });
    }

    /**
     * Gets the list of registered modules (for testing/debugging).
     */
    public @NotNull List<InvestigationSaveModule> getModules() {
        return modules;
    }
}
