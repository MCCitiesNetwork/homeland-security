package com.minecraftcitiesnetwork.homelandsecurity.jail.escape;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import java.util.logging.Logger;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelChange;
import org.bukkit.plugin.Plugin;
import java.util.function.Supplier;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.PermissionService;
import com.minecraftcitiesnetwork.homelandsecurity.permission.PermissionsSettings;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PlayerRecordManager;
import com.minecraftcitiesnetwork.homelandsecurity.database.HomelandDatabase;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.FugitiveManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.jail.JailingManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.StyledLog;
import com.minecraftcitiesnetwork.homelandsecurity.text.ComponentUtil;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailingSettings;

public class FugitiveManagerImp implements FugitiveManager {

    /**
     * Who files the escape charge and the time it adds. Read back by
     * {@code CaseRecordErasure} to find the escape of a jailing being erased, so both ends name it
     * from here.
     */
    public static final @NotNull String ESCAPE_ACTOR = PlayerNames.SYSTEM_ACTOR_PREFIX + "fugitive";

    private final @NotNull JailingManager jailingManager;
    private final @NotNull List<FugitiveStatusEntity> fugitiveStatus;
    private final @NotNull Plugin plugin;
    private final @NotNull Logger logger;
    private final @NotNull Supplier<PlayerRecordManager> playerRecordManager;
    private final @NotNull Supplier<PermissionsSettings> permissionsConfig;
    private final @NotNull Supplier<PermissionService> permissionService;
    private final @NotNull Supplier<JailingSettings> jailingConfig;
    private final @NotNull EventPublisher events;
    private final @NotNull FugitiveStatusModule fugitiveStatusModule;
    private final @NotNull TimeAtLarge timeAtLarge = new TimeAtLarge(System::currentTimeMillis);

    /** Running grace countdowns of prisoners currently outside their jail, keyed by player. */
    private final @NotNull Map<UUID, FugitiveGraceCountdown> graceCountdowns = new ConcurrentHashMap<>();

    /**
     * @param jailingManager the jailing manager containing this fugitiveManager
     * @param plugin its database must be open already
     */
    public FugitiveManagerImp(
            @NotNull JailingManager jailingManager,
            @NotNull Plugin plugin,
            @NotNull Logger logger,
            @NotNull Supplier<HomelandDatabase> homelandDatabase,
            @NotNull Supplier<PlayerRecordManager> playerRecordManager,
            @NotNull Supplier<PermissionsSettings> permissionsConfig,
            @NotNull Supplier<PermissionService> permissionService,
            @NotNull Supplier<JailingSettings> jailingConfig,
            @NotNull EventPublisher events
    ) {
        this.jailingManager = jailingManager;
        this.plugin = plugin;
        this.logger = logger;
        this.playerRecordManager = playerRecordManager;
        this.permissionsConfig = permissionsConfig;
        this.permissionService = permissionService;
        this.jailingConfig = jailingConfig;
        this.events = events;
        // Both structures are touched from the main thread and from DB-completion threads, so they
        // must be concurrent; Bukkit-facing decisions still hop to the main thread at the call sites.
        this.fugitiveStatus = new CopyOnWriteArrayList<>();
        this.fugitiveStatusModule = new FugitiveStatusModule(homelandDatabase.get());
    }

    private @NotNull Optional<FugitiveStatusEntity> getCachedStatus(@NotNull UUID playerUniqueIdentifier) {
        return this.fugitiveStatus.stream()
                .filter(status -> status.playerUniqueIdentifier().equals(playerUniqueIdentifier))
                .findFirst();
    }

    @Override
    public @NotNull Collection<Player> scanFugitives() {
        this.plugin.getServer()
                .getOnlinePlayers()
                .forEach(this::scanFugitive);

        return this.fugitiveStatus.stream()
                .map(status -> this.plugin.getServer().getPlayer(status.playerUniqueIdentifier()))
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public void addFugitive(@NotNull Player player) {
        this.cacheFugitive(player);
    }

    @Override
    public void removeFugitive(@NotNull Player player) {
        this.fugitiveStatus.removeIf(status -> status.playerUniqueIdentifier().equals(player.getUniqueId()));
        // Logged off: the count stops here and picks up from the saved total when they return.
        this.timeAtLarge.stop(player.getUniqueId());
    }

    /**
     * Upserts the local runtime cache with a fresh entry started from now (public API / manual call).
     */
    private void cacheFugitive(@NotNull Player player) {
        if (this.getCachedStatus(player.getUniqueId()).isPresent()) {
            return;
        }

        this.timeAtLarge.start(player.getUniqueId(), 0L);
        this.fugitiveStatus.add(new FugitiveStatusEntity(
                player.getUniqueId(),
                0L,
                true
        ));
    }

    /**
     * Upserts the local runtime cache from the row returned by {@link #updateStatus(Player)}: the
     * persisted value is used as-is so the cache never drifts from the database.
     */
    private void cacheFugitive(@NotNull Player player, @NotNull FugitiveStatusEntity knownStatus) {
        if (this.getCachedStatus(player.getUniqueId()).isPresent()) {
            return;
        }

        this.fugitiveStatus.add(knownStatus);
        // Carries on from what earlier sessions of this escape counted.
        this.timeAtLarge.start(player.getUniqueId(), knownStatus.timeAsFugitive());
    }

    /**
     * A player should <em>become</em> a fugitive while jailed and outside every jail region.
     * This only decides flagging: walking back inside does not un-flag — the status is sticky
     * until recapture ({@link #clearFugitive(Player)}).
     */
    private boolean shouldBeFugitive(@NotNull Player player) {
        return this.jailingManager.isJailed(player.getUniqueId())
                && !this.jailingManager.isInJailRegion(player);
    }

    @Override
    public boolean scanFugitive(@NotNull Player player) {
        if (!player.isOnline()) {
            return this.isFugitive(player);
        }

        var shouldBeFugitive = this.shouldBeFugitive(player);
        var wasFugitive = this.isFugitive(player);

        if (!shouldBeFugitive) {
            // Back inside (or no longer jailed) before the grace ran out: the escape never happened.
            this.cancelGraceCountdown(player.getUniqueId());
        }

        if (shouldBeFugitive && !wasFugitive) {
            int graceSeconds = this.fugitiveGraceSeconds();
            if (graceSeconds <= 0) {
                this.flagFugitiveNow(player);
            } else {
                this.startGraceCountdown(player, graceSeconds);
            }
        } else if (wasFugitive) {
            // Still a fugitive (inside or outside the region): keep the time ledger ticking.
            this.updateStatus(player).exceptionally(ex -> {
                StyledLog.error(logger, "Jail", "Failed to checkpoint fugitive ledger of " + player.getName(), ex);
                return null;
            });
        }

        return shouldBeFugitive || wasFugitive;
    }

    /**
     * The immediate flagging: persist, cache, and stop the sentence clock. This is the single act
     * every path converges on - instantly when no grace is configured, or when a grace countdown
     * runs out with the prisoner still outside.
     */
    private void flagFugitiveNow(@NotNull Player player) {
        this.updateStatus(player).thenAccept(status ->
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    if (status.isFugitive()) {
                        boolean alreadyCached = this.getCachedStatus(player.getUniqueId()).isPresent();
                        this.cacheFugitive(player, status);
                        this.jailingManager.pauseSentence(player.getUniqueId());

                        if (!alreadyCached) {
                            // Charged, grouped and told here and nowhere else, at the moment the
                            // flag actually lands - stepping outside only starts the countdown,
                            // which is not being marked.
                            this.fileEscapeCharge(player);
                            this.applyFugitiveGroups(player.getUniqueId(), true);
                            this.events.publish(new PlayerEscapedEvent(player,
                                    this.jailingManager.getRemainingSentenceMs(player.getUniqueId()).orElse(0L)));

                            if (player.isOnline()) {
                                Messages.send(player, MessageKeys.JAIL_MARKED_FUGITIVE,
                                        Messages.markup("face", ComponentUtil.faceSlot(player)));
                            }
                        }
                    }
                })
        ).exceptionally(ex -> {
            // A swallowed failure here means the escapee is never flagged nor paused.
            StyledLog.error(logger, "Jail", "Failed to flag " + player.getName() + " as fugitive", ex);
            return null;
        });
    }

    /**
     * Starts the countdown for a prisoner who just stepped outside. Idempotent: while one is
     * already running for this player, further scans (region events, teleport scans) leave it be.
     */
    private void startGraceCountdown(@NotNull Player player, int graceSeconds) {
        this.graceCountdowns.computeIfAbsent(player.getUniqueId(), playerId -> {
            FugitiveGraceCountdown countdown = new FugitiveGraceCountdown(playerId, graceSeconds);
            countdown.runTaskTimer(this.plugin, 0L, 20L);
            return countdown;
        });
    }

    private void cancelGraceCountdown(@NotNull UUID playerUniqueIdentifier) {
        FugitiveGraceCountdown countdown = this.graceCountdowns.remove(playerUniqueIdentifier);
        if (countdown == null) {
            return;
        }
        countdown.cancelQuietly();

        Player player = this.plugin.getServer().getPlayer(playerUniqueIdentifier);
        if (player != null && player.isOnline()) {
            player.sendActionBar(Component.empty());
        }
    }

    /**
     * Files the escape on their record, once, the moment the flag first lands.
     * <p>
     * The charge is only a flag: it says they are wanted and what for, and carries no time. What
     * the escape costs in time is the time they spend at large, which nobody knows until they are
     * caught - so the recapture adds it to the sentence they ran from ({@link #endEscape}).
     */
    private void fileEscapeCharge(@NotNull Player player) {
        String reason = this.fugitiveWantedReason();

        int levels = this.escapeWantedLevels();
        long fineCents = this.escapeFineCents();

        playerRecordManager.get()
                .getOrCreateCriminalRecord(player.getUniqueId())
                // recordWantedLevelChange fires a synchronous Bukkit event, so main thread; an
                // uncached record completes this future on a DB thread.
                .thenAccept(record -> this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    // Zero minutes: the recapture adds the time at large to the sentence itself,
                    // so this charge must not add any more.
                    record.recordWantedLevelChange(WantedLevelChange.of(ESCAPE_ACTOR, levels)
                            .reason(reason).sentenceMinutes(0).fineCents(fineCents).build());
                    this.playerRecordManager.get().saveCriminalRecord(record)
                            .exceptionally(ex -> {
                                StyledLog.error(logger, "Jail", "Failed to persist the escape wanted charge of " + player.getName(), ex);
                                return null;
                            });
                }))
                .exceptionally(ex -> {
                    StyledLog.error(logger, "Jail", "Failed to file the escape wanted charge of " + player.getName(), ex);
                    return null;
                });
    }

    /**
     * How wanted an escape makes somebody. A flag, not an amount of time - what it costs them is
     * already on their sentence.
     */
    private int escapeWantedLevels() {
        return jailingConfig().map(JailingSettings::fugitiveWantedLevels).orElse(1);
    }

    /** What the escape charge is fined, levied at recapture. */
    private long escapeFineCents() {
        return jailingConfig().map(JailingSettings::fugitiveWantedFineCents).orElse(0L);
    }

    private @NotNull String fugitiveWantedReason() {
        return jailingConfig().map(JailingSettings::fugitiveWantedReason).orElse("Escaped custody");
    }

    /**
     * Adds or removes the configured fugitive permission groups, best effort and offline-capable:
     * on when the flag first lands, off when it clears - recapture or release.
     */
    private void applyFugitiveGroups(@NotNull UUID playerUniqueIdentifier, boolean nowFugitive) {
        List<String> groups;
        try {
            groups = permissionsConfig.get().fugitiveGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (groups.isEmpty()) {
            return;
        }

        if (nowFugitive) {
            permissionService.get().addToGroups(playerUniqueIdentifier, groups);
        } else {
            permissionService.get().removeFromGroups(playerUniqueIdentifier, groups);
        }
    }

    private @NotNull Optional<JailingSettings> jailingConfig() {
        try {
            return Optional.of(jailingConfig.get());
        } catch (IllegalStateException notLoadedYet) {
            return Optional.empty();
        }
    }

    private int fugitiveGraceSeconds() {
        // No config yet -> instant flagging, the behavior the guards fail closed to everywhere.
        return jailingConfig().map(JailingSettings::fugitiveGraceSeconds).orElse(0);
    }

    /**
     * The per-second grace countdown of one escaping prisoner.
     * <p>
     * Ends one of three ways: they step back inside (canceled, nothing happened), the timer runs
     * out with them still outside (flagged fugitive), or they disconnect - which deliberately does
     * not flag: a jailed non-fugitive is delivered back to their facility's teleport point by the
     * join listener, so logging out mid-countdown just puts them back in their cell.
     * <p>
     * Sound design: one configured sound at the start and at each third of the countdown, and a
     * fourth one on each of the last 5 seconds.
     */
    private final class FugitiveGraceCountdown extends BukkitRunnable {

        private static final int FINAL_WARNING_SECONDS = 5;

        private final @NotNull UUID playerUniqueIdentifier;
        private final int totalSeconds;
        private int elapsedSeconds;

        private FugitiveGraceCountdown(@NotNull UUID playerUniqueIdentifier, int totalSeconds) {
            this.playerUniqueIdentifier = playerUniqueIdentifier;
            this.totalSeconds = totalSeconds;
        }

        @Override
        public void run() {
            Player player = plugin.getServer().getPlayer(this.playerUniqueIdentifier);
            if (player == null || !player.isOnline()) {
                // Disconnected mid-grace: never flagged, and their next login teleports them back
                // to their sentenced facility (jailed and not fugitive).
                cancelGraceCountdown(this.playerUniqueIdentifier);
                return;
            }

            if (!jailingManager.isJailed(this.playerUniqueIdentifier)
                    || jailingManager.isInJailRegion(player)) {
                cancelGraceCountdown(this.playerUniqueIdentifier);
                return;
            }

            int remaining = this.totalSeconds - this.elapsedSeconds;
            if (remaining <= 0) {
                cancelGraceCountdown(this.playerUniqueIdentifier);
                flagFugitiveNow(player);
                return;
            }

            jailingConfig().ifPresent(config -> {
                this.sendCountdownBar(player, config, remaining);
                this.playCountdownSound(player, config, remaining);
            });

            this.elapsedSeconds++;
        }

        private void sendCountdownBar(@NotNull Player player, @NotNull JailingSettings config, int remaining) {
            config.getFugitiveGraceActionBar(Map.of(
                    "%seconds%", String.valueOf(remaining),
                    "%total%", String.valueOf(this.totalSeconds)
            )).ifPresent(player::sendActionBar);
        }

        private void playCountdownSound(@NotNull Player player, @NotNull JailingSettings config, int remaining) {
            if (remaining <= FINAL_WARNING_SECONDS) {
                if (config.playsFugitiveGraceFinalSound()) {
                    playGraceSound(player, config.fugitiveGraceFinalSoundKey());
                }
            } else if (this.elapsedSeconds == 0) {
                if (config.playsFugitiveGraceSoundFirst()) {
                    playGraceSound(player, config.fugitiveGraceSoundFirstKey());
                }
            } else if (this.elapsedSeconds == this.totalSeconds / 3) {
                if (config.playsFugitiveGraceSoundSecond()) {
                    playGraceSound(player, config.fugitiveGraceSoundSecondKey());
                }
            } else if (this.elapsedSeconds == (2 * this.totalSeconds) / 3 && config.playsFugitiveGraceSoundThird()) {
                playGraceSound(player, config.fugitiveGraceSoundThirdKey());
            }
        }

        private void playGraceSound(@NotNull Player player, @NotNull Key soundKey) {
            player.playSound(Sound.sound(soundKey, Sound.Source.MASTER, 1.0f, 1.0f));
        }

        private void cancelQuietly() {
            try {
                this.cancel();
            } catch (IllegalStateException notScheduled) {
                // Already cancelled or never scheduled; nothing to stop.
            }
        }
    }

    @Override
    public boolean isFugitive(@NotNull Player player) {
        return this.getCachedStatus(player.getUniqueId())
                .map(FugitiveStatusEntity::isFugitive)
                .orElse(false);
    }

    @Override
    public @NotNull CompletableFuture<Boolean> restoreFugitive(@NotNull Player player) {
        return fugitiveStatusModule.getOrCreateFugitiveStatus(player.getUniqueId())
                .thenApply(status -> {
                    if (status.isFugitive()) {
                        this.plugin.getServer().getScheduler().runTask(this.plugin,
                                () -> this.cacheFugitive(player, status));
                    }
                    return status.isFugitive();
                });
    }

    @Override
    public @NotNull OptionalLong getTimeAtLargeMs(@NotNull UUID playerUniqueIdentifier) {
        return this.timeAtLarge.current(playerUniqueIdentifier);
    }

    /**
     * Clears fugitive status for real — cache and persistence. Called by every release through
     * {@code JailingManagerImp#releaseSentence}. A recapture calls {@link #endEscape} instead,
     * because it needs the time at large as well.
     */
    @Override
    public @NotNull CompletableFuture<Void> clearFugitive(@NotNull Player player) {
        return this.clearFugitive(player.getUniqueId());
    }

    @Override
    public @NotNull CompletableFuture<Void> clearFugitive(@NotNull UUID playerUniqueIdentifier) {
        this.timeAtLarge.stop(playerUniqueIdentifier);
        this.fugitiveStatus.removeIf(status -> status.playerUniqueIdentifier().equals(playerUniqueIdentifier));
        // A pending grace countdown makes no sense for someone no longer escapable from anything.
        this.cancelGraceCountdown(playerUniqueIdentifier);

        // Unconditional, like the rest of this clear: removing groups a player never had is a
        // no-op, and gating on the cache would strand the groups of a fugitive cleared offline.
        this.applyFugitiveGroups(playerUniqueIdentifier, false);

        // The count goes back to zero, so a later escape is charged for itself alone.
        return fugitiveStatusModule.updateFugitiveStatus(
                new FugitiveStatusEntity(playerUniqueIdentifier, 0L, false));
    }

    /**
     * Ends the escape: reads how long they were at large, then clears the flag as
     * {@link #clearFugitive(UUID)} does. The player stops being a fugitive at once; only the saved
     * row waits on the database.
     *
     * @return the time at large this escape ran up, counted while they were online
     */
    public @NotNull CompletableFuture<Long> endEscape(@NotNull UUID playerUniqueIdentifier) {
        // Read before the clear stops the count.
        OptionalLong counted = this.timeAtLarge.current(playerUniqueIdentifier);
        CompletableFuture<Long> atLargeMs = counted.isPresent()
                ? CompletableFuture.completedFuture(counted.getAsLong())
                : fugitiveStatusModule.getOrCreateFugitiveStatus(playerUniqueIdentifier)
                        .thenApply(FugitiveManagerImp::savedTimeAtLargeMs);

        CompletableFuture<Void> cleared = this.clearFugitive(playerUniqueIdentifier);
        return atLargeMs.thenCombine(cleared, (ms, _) -> ms);
    }

    /**
     * The time at large a saved row holds, for a fugitive who is not being counted in memory -
     * offline, so the row is exact: it was brought up to date when they logged off. A row that is
     * not fugitive holds nothing for this escape; rows written before the count was reset at
     * recapture still carry every earlier escape's total.
     */
    private static long savedTimeAtLargeMs(@NotNull FugitiveStatusEntity status) {
        return status.isFugitive() ? status.timeAsFugitive() : 0L;
    }

    /**
     * Persists the fugitive status, only ever escalating the flag: once fugitive, the persisted
     * flag stays true until {@link #clearFugitive(Player)}. Non-fugitives are left untouched.
     */
    public @NotNull CompletableFuture<FugitiveStatusEntity> updateStatus(@NotNull Player player) {
        UUID playerUniqueIdentifier = player.getUniqueId();
        // Taken now, not when the database answers, so the saved count is the count at this moment.
        OptionalLong counted = this.timeAtLarge.checkpoint(playerUniqueIdentifier);
        if (counted.isPresent()) {
            // Only a fugitive is counted, so there is nothing to read first.
            return this.saveFugitive(playerUniqueIdentifier, counted.getAsLong());
        }

        var shouldBeFugitive = this.shouldBeFugitive(player);
        return fugitiveStatusModule.getOrCreateFugitiveStatus(playerUniqueIdentifier)
                .thenCompose(status -> status.isFugitive() || shouldBeFugitive
                        // A fresh escape being flagged starts at zero.
                        ? this.saveFugitive(playerUniqueIdentifier, savedTimeAtLargeMs(status))
                        : CompletableFuture.completedFuture(status));
    }

    private @NotNull CompletableFuture<FugitiveStatusEntity> saveFugitive(@NotNull UUID playerUniqueIdentifier, long atLargeMs) {
        var newStatus = new FugitiveStatusEntity(playerUniqueIdentifier, atLargeMs, true);
        return fugitiveStatusModule.updateFugitiveStatus(newStatus).thenApply(_ -> newStatus);
    }
}
