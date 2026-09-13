package net.democracycraft.homelandSecurity.internal.gameplay.jail;

import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.PlayerEscapedEvent;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.jail.FugitiveManager;
import net.democracycraft.homelandSecurity.api.gameplay.jail.JailingManager;
import net.democracycraft.homelandSecurity.internal.data.config.game.JailingConfig;
import net.democracycraft.homelandSecurity.internal.util.StyledLog;
import net.democracycraft.homelandSecurity.internal.util.component.ComponentUtil;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.database.DatabaseBootstrap;
import net.democracycraft.homelandSecurity.internal.util.database.entity.tables.FugitiveStatusDao;
import net.democracycraft.homelandSecurity.internal.util.database.repo.modules.FugitiveStatusModule;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class FugitiveManagerImp implements FugitiveManager {

    /**
     * Who files the escape charge and the time it adds. Read back by
     * {@code CaseRecordErasure} to find the escape of a jailing being erased, so both ends name it
     * from here.
     */
    public static final String ESCAPE_ACTOR = "system:fugitive";

    private final @NotNull JailingManager jailingManager;
    private final @NotNull List<FugitiveStatusDao> fugitiveStatus;
    private final @NotNull HomelandSecurity plugin;
    private final @NotNull EventPublisher events;
    private final @NotNull FugitiveStatusModule fugitiveStatusModule;
    private final @NotNull Map<UUID, Long> lastTimeCheck;

    /** Running grace countdowns of prisoners currently outside their jail, keyed by player. */
    private final @NotNull Map<UUID, FugitiveGraceCountdown> graceCountdowns = new ConcurrentHashMap<>();

    /**
     * @param jailingManager the jailing manager containing this fugitiveManager
     * @param plugin {@link DatabaseBootstrap} must be initialized first
     */
    public FugitiveManagerImp(@NotNull JailingManager jailingManager, @NotNull HomelandSecurity plugin, @NotNull EventPublisher events) {
        this.jailingManager = jailingManager;
        this.plugin = plugin;
        this.events = events;
        // Both structures are touched from the main thread and from DB-completion threads, so they
        // must be concurrent; Bukkit-facing decisions still hop to the main thread at the call sites.
        this.fugitiveStatus = new CopyOnWriteArrayList<>();
        this.fugitiveStatusModule = new FugitiveStatusModule(
                this.plugin.getDatabaseBootstrap().getFugitiveStatusDaoRepository());
        this.lastTimeCheck = new ConcurrentHashMap<>();
    }

    private @NotNull Optional<FugitiveStatusDao> getCachedStatus(@NotNull UUID playerUniqueIdentifier) {
        return this.fugitiveStatus.stream()
                .filter(status -> status.getPlayerUniqueIdentifier().equals(playerUniqueIdentifier))
                .findFirst();
    }

    /**
     * Single point where timeAsFugitive is advanced. Must be called on every
     * scan while a player is (or is about to stop being) a fugitive, not only
     * on transitions, otherwise elapsed time between transitions is lost.
     */
    private long tickTimeAsFugitive(@NotNull UUID playerUniqueIdentifier, long baseTimeAsFugitive) {
        var now = System.currentTimeMillis();
        var lastCheckedAt = this.lastTimeCheck.put(playerUniqueIdentifier, now);

        if (lastCheckedAt == null) {
            return baseTimeAsFugitive;
        }

        return baseTimeAsFugitive + (now - lastCheckedAt);
    }

    @Override
    public @NotNull Collection<Player> scanFugitives() {
        this.plugin.getServer()
                .getOnlinePlayers()
                .forEach(this::scanFugitive);

        return this.fugitiveStatus.stream()
                .map(status -> this.plugin.getServer().getPlayer(status.getPlayerUniqueIdentifier()))
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public void addFugitive(@NotNull Player player) {
        this.cacheFugitive(player, null);
    }

    @Override
    public void removeFugitive(@NotNull Player player) {
        this.fugitiveStatus.removeIf(status -> status.getPlayerUniqueIdentifier().equals(player.getUniqueId()));
        this.lastTimeCheck.remove(player.getUniqueId());
    }

    /**
     * Upserts the local runtime cache. When {@code knownStatus} is null (public
     * API / manual call) a fresh entry is started from now. When called with the
     * DAO returned by {@link #updateStatus(Player)}, the persisted value is used
     * as-is so the cache never drifts from the database.
     */
    private void cacheFugitive(@NotNull Player player, @Nullable FugitiveStatusDao knownStatus) {
        if (this.getCachedStatus(player.getUniqueId()).isPresent()) {
            return;
        }

        if (knownStatus != null) {
            this.fugitiveStatus.add(knownStatus);
            // Seed the ledger checkpoint: without it, at-large time between this restore and the
            // first scan was silently uncounted.
            this.lastTimeCheck.putIfAbsent(player.getUniqueId(), System.currentTimeMillis());
            return;
        }

        this.lastTimeCheck.put(player.getUniqueId(), System.currentTimeMillis());
        this.fugitiveStatus.add(FugitiveStatusModule.buildStatusEntry(
                player.getUniqueId(),
                0L,
                true
        ));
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
                StyledLog.error(plugin.getComponentLogger(), "Jail",
                        "Failed to checkpoint fugitive ledger of " + player.getName() + ": " + ex.getMessage());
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
            StyledLog.error(plugin.getComponentLogger(), "Jail",
                    "Failed to flag " + player.getName() + " as fugitive: " + ex.getMessage());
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
     * Charges the escape itself, once, the moment the flag first lands: in time on the sentence
     * they ran from, and in wanted levels on their record.
     * <p>
     * The time goes on the sentence rather than being carried as wanted levels and converted back
     * at the next arrest. That round trip is why a recapture used to hand down a <em>new</em>
     * sentence - and a new sentence takes a second set of belongings off a prisoner whose first set
     * is still in the property room, which is how somebody walks out having lost everything they
     * were arrested with. Kept here, the sentence survives the escape and a recapture resumes it.
     * <p>
     * The wanted charge is now only a flag: it says they are wanted and what for, and sizes
     * nothing.
     */
    private void fileEscapeCharge(@NotNull Player player) {
        // Read after pauseSentence: pausing advances the clock, so this is the exact time owed.
        long remainingMs = this.jailingManager.getRemainingSentenceMs(player.getUniqueId()).orElse(0L);
        String reason = this.fugitiveWantedReason();

        long penaltyMs = this.escapePenaltyMs(remainingMs);
        if (penaltyMs > 0L) {
            this.jailingManager.adjustSentence(player.getUniqueId(), JailingManager.SentenceAdjustment.ADD,
                            penaltyMs, ESCAPE_ACTOR, reason)
                    .exceptionally(ex -> {
                        StyledLog.error(plugin.getComponentLogger(), "Jail",
                                "Failed to add the escape penalty to the sentence of " + player.getName() + ": " + ex.getMessage());
                        return null;
                    });
        }

        int levels = this.escapeWantedLevels();

        this.plugin.getPlayerRecordManager()
                .getOrCreateCriminalRecord(player.getUniqueId())
                // recordWantedLevelChange fires a synchronous Bukkit event, so main thread; an
                // uncached record completes this future on a DB thread.
                .thenAccept(record -> this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    // Zero minutes: the escape's time already went onto the sentence above, and a
                    // recapture resumes that sentence rather than adding this charge up again.
                    record.recordWantedLevelChange(ESCAPE_ACTOR, reason, null, levels, null, 0);
                    this.plugin.getPlayerRecordManager().saveCriminalRecord(record)
                            .exceptionally(ex -> {
                                StyledLog.error(plugin.getComponentLogger(), "Jail",
                                        "Failed to persist the escape wanted charge of " + player.getName() + ": " + ex.getMessage());
                                return null;
                            });
                }))
                .exceptionally(ex -> {
                    StyledLog.error(plugin.getComponentLogger(), "Jail",
                            "Failed to file the escape wanted charge of " + player.getName() + ": " + ex.getMessage());
                    return null;
                });
    }

    /**
     * What escaping adds to the sentence: the configured multiplier applied to the time still owed,
     * minus the time itself, since that is already on the row. A multiplier of 1.5 on eight minutes
     * owed adds four, leaving twelve to serve. Anything at or below 1.0 adds nothing.
     */
    private long escapePenaltyMs(long remainingMs) {
        JailingConfig config = this.jailingConfig();
        double multiplier = config == null ? 1.0D : config.getFugitiveWantedSentenceMultiplier();
        if (multiplier <= 1.0D || remainingMs <= 0L) {
            return 0L;
        }
        return Math.round(remainingMs * (multiplier - 1.0D));
    }

    /**
     * How wanted an escape makes somebody. A flag, not an amount of time - what it costs them is
     * already on their sentence.
     */
    private int escapeWantedLevels() {
        JailingConfig config = this.jailingConfig();
        return config == null ? 1 : config.getFugitiveWantedLevels();
    }

    private @NotNull String fugitiveWantedReason() {
        JailingConfig config = this.jailingConfig();
        return config == null ? "Escaped custody" : config.getFugitiveWantedReason();
    }

    /**
     * Adds or removes the configured fugitive permission groups, best effort and offline-capable:
     * on when the flag first lands, off when it clears - recapture or release.
     */
    private void applyFugitiveGroups(@NotNull UUID playerUniqueIdentifier, boolean nowFugitive) {
        List<String> groups;
        try {
            groups = this.plugin.getPermissionsConfig().getFugitiveGroups();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (groups.isEmpty()) {
            return;
        }

        if (nowFugitive) {
            this.plugin.getPermissionService().addToGroups(playerUniqueIdentifier, groups);
        } else {
            this.plugin.getPermissionService().removeFromGroups(playerUniqueIdentifier, groups);
        }
    }

    private @Nullable JailingConfig jailingConfig() {
        try {
            return this.plugin.getJailingConfig();
        } catch (IllegalStateException notLoadedYet) {
            return null;
        }
    }

    private int fugitiveGraceSeconds() {
        JailingConfig config = this.jailingConfig();
        // No config yet -> instant flagging, the behavior the guards fail closed to everywhere.
        return config == null ? 0 : config.getFugitiveGraceSeconds();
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

            JailingConfig config = jailingConfig();
            if (config != null) {
                this.sendCountdownBar(player, config, remaining);
                this.playCountdownSound(player, config, remaining);
            }

            this.elapsedSeconds++;
        }

        private void sendCountdownBar(@NotNull Player player, @NotNull JailingConfig config, int remaining) {
            Component bar = config.getFugitiveGraceActionBar(Map.of(
                    "%seconds%", String.valueOf(remaining),
                    "%total%", String.valueOf(this.totalSeconds)
            ));
            if (bar != null) {
                player.sendActionBar(bar);
            }
        }

        private void playCountdownSound(@NotNull Player player, @NotNull JailingConfig config, int remaining) {
            Key soundKey;
            if (remaining <= FINAL_WARNING_SECONDS) {
                soundKey = config.getFugitiveGraceFinalSound();
            } else if (this.elapsedSeconds == 0) {
                soundKey = config.getFugitiveGraceSoundFirst();
            } else if (this.elapsedSeconds == this.totalSeconds / 3) {
                soundKey = config.getFugitiveGraceSoundSecond();
            } else if (this.elapsedSeconds == (2 * this.totalSeconds) / 3) {
                soundKey = config.getFugitiveGraceSoundThird();
            } else {
                soundKey = null;
            }

            if (soundKey != null) {
                player.playSound(Sound.sound(soundKey, Sound.Source.MASTER, 1.0f, 1.0f));
            }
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
                .map(FugitiveStatusDao::isFugitive)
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

    /**
     * Clears fugitive status for real — cache and persistence. Called by the recapture paths
     * ({@code JailingManagerImp#jailPlayer}'s fugitive branch, the death-respawn recapture in
     * {@code JailEscapeListener}) and by every release through
     * {@code JailingManagerImp#releaseSentence}. The accumulated {@code timeAsFugitive} ledger is
     * preserved.
     */
    @Override
    public @NotNull CompletableFuture<Void> clearFugitive(@NotNull Player player) {
        return this.clearFugitive(player.getUniqueId());
    }

    @Override
    public @NotNull CompletableFuture<Void> clearFugitive(@NotNull UUID playerUniqueIdentifier) {
        this.fugitiveStatus.removeIf(status -> status.getPlayerUniqueIdentifier().equals(playerUniqueIdentifier));
        this.lastTimeCheck.remove(playerUniqueIdentifier);
        // A pending grace countdown makes no sense for someone no longer escapable from anything.
        this.cancelGraceCountdown(playerUniqueIdentifier);

        // Unconditional, like the rest of this clear: removing groups a player never had is a
        // no-op, and gating on the cache would strand the groups of a fugitive cleared offline.
        this.applyFugitiveGroups(playerUniqueIdentifier, false);

        return fugitiveStatusModule.getOrCreateFugitiveStatus(playerUniqueIdentifier)
                .thenCompose(status -> fugitiveStatusModule.updateFugitiveStatus(
                        FugitiveStatusModule.buildStatusEntry(
                                playerUniqueIdentifier,
                                status.getTimeAsFugitive(),
                                false
                        )))
                .thenApply(_ -> null);
    }

    /**
     * Persists the fugitive status, only ever escalating the flag: once fugitive, the persisted
     * flag stays true until {@link #clearFugitive(Player)}. Non-fugitives are left untouched.
     */
    public @NotNull CompletableFuture<FugitiveStatusDao> updateStatus(@NotNull Player player) {
        var shouldBeFugitive = this.shouldBeFugitive(player);

        return fugitiveStatusModule.getOrCreateFugitiveStatus(player.getUniqueId())
                .thenCompose(status -> {
                    boolean fugitive = status.isFugitive() || shouldBeFugitive;
                    if (!fugitive) {
                        return CompletableFuture.completedFuture(status);
                    }

                    var newStatus = FugitiveStatusModule.buildStatusEntry(
                            player.getUniqueId(),
                            this.tickTimeAsFugitive(player.getUniqueId(), status.getTimeAsFugitive()),
                            true
                    );

                    return fugitiveStatusModule.updateFugitiveStatus(newStatus)
                            .thenApply(_ -> newStatus);
                });
    }
}