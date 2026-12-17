package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.EventPublisher;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.JudgedHits;
import com.minecraftcitiesnetwork.homelandsecurity.settings.KillConsentManager;
import com.minecraftcitiesnetwork.homelandsecurity.text.ActionBarAlert;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Duels: two players agreeing to fight each other, so a kill between them opens no case.
 * <p>
 * Consent ({@link KillConsentManager}) is one player's, and covers anybody who kills them. A duel is
 * two players', and covers only the two of them: anybody else who joins in is judged as usual, and
 * ends it ({@link #judged}).
 * <p>
 * The rules are {@link DuelRegistry}'s; this is what tells players about them and runs the clock.
 * Held in memory only - a duel lasts minutes, and a restart kicks both players anyway.
 */
public final class DuelManager implements JudgedHits {

    private final @NotNull Server server;
    private final @NotNull Supplier<DuelSettings> config;
    private final @NotNull LongSupplier clock;
    private final @NotNull EventPublisher events;
    private final @NotNull ActionBarAlert alerts;
    private final @NotNull DuelRegistry registry = new DuelRegistry();

    /** What each duellist of an interrupted duel may still do to the other, under the one who may. */
    private final @NotNull Map<UUID, Pardon> pardons = new HashMap<>();

    /** Players an interruption flashed its own end line to, until the duel bars take the mark. */
    private final @NotNull Set<UUID> flashed = new HashSet<>();

    /** Hits one duellist may still land on the other after their duel was interrupted. */
    private static final class Pardon {
        private final @NotNull UUID opponent;
        private final long untilMs;
        private int hitsLeft;

        private Pardon(@NotNull UUID opponent, long untilMs, int hitsLeft) {
            this.opponent = opponent;
            this.untilMs = untilMs;
            this.hitsLeft = hitsLeft;
        }
    }

    /**
     * @param config read through on every use: {@code /hs reload} swaps the instance
     * @param clock  milliseconds, the clock every duel's end is measured on
     * @param alerts shows the two duellists and the outsider that a duel was interrupted
     */
    public DuelManager(
            @NotNull Server server,
            @NotNull Supplier<DuelSettings> config,
            @NotNull LongSupplier clock,
            @NotNull EventPublisher events,
            @NotNull ActionBarAlert alerts) {
        this.server = Objects.requireNonNull(server, "server");
        this.config = Objects.requireNonNull(config, "config");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = Objects.requireNonNull(events, "events");
        this.alerts = Objects.requireNonNull(alerts, "alerts");
    }

    /**
     * Whether a hit by one on the other is covered by a duel: they are duelling, or their duel was
     * interrupted a moment ago and the attacker still has a pardoned hit left. What {@code CrimeScope}
     * asks. Asking uses nothing up; a pardoned hit is counted when it is recorded ({@link #judged}).
     */
    public boolean coveredByDuel(@NotNull UUID victim, @NotNull UUID attacker) {
        return registry.areDuelling(victim, attacker) || pardoned(attacker, victim);
    }

    private boolean pardoned(@NotNull UUID attacker, @NotNull UUID victim) {
        Pardon pardon = pardons.get(attacker);
        return pardon != null && pardon.opponent.equals(victim) && pardon.hitsLeft > 0 && clock.getAsLong() <= pardon.untilMs;
    }

    /**
     * A hit somebody answers for was recorded. A crime with a duellist on one side and somebody
     * outside their duel on the other ends the duel, whichever of them dealt it: the duel was two
     * players agreeing to fight each other, and with a third in it one of them is no longer in the
     * fight they agreed to. Two players could otherwise agree to kill a third, have one of them duel
     * the victim, and leave that one free of any charge while the other helped.
     * <p>
     * The recorder has already judged this hit, so it is a crime in the record whatever happens here.
     * A lawful hit ends nothing - one between the two, or on somebody who consented - and a hit
     * nobody answers for never reaches here.
     */
    @Override
    public void judged(@NotNull UUID answeringAttacker, @NotNull UUID answeringVictim, boolean lawful) {
        if (lawful) {
            Pardon pardon = pardons.get(answeringAttacker);
            if (pardon != null && pardon.opponent.equals(answeringVictim) && --pardon.hitsLeft <= 0) {
                pardons.remove(answeringAttacker);
            }
            return;
        }
        if (registry.areDuelling(answeringAttacker, answeringVictim)) {
            return;
        }
        interrupted(answeringAttacker, answeringVictim, answeringAttacker);
        interrupted(answeringVictim, answeringAttacker, answeringAttacker);
    }

    /**
     * Ends this duellist's duel, if they are in one, because of a hit between them and an outsider.
     * Both duellists then have a short grace against each other: a swing already on its way when the
     * duel ended is not a crime.
     *
     * @param attacker who dealt the hit, the duellist or the outsider
     */
    private void interrupted(@NotNull UUID duellist, @NotNull UUID outsider, @NotNull UUID attacker) {
        DuelSettings settings;
        try {
            settings = config.get();
        } catch (IllegalStateException notLoadedYet) {
            return;
        }
        if (!settings.endWhenInterrupted()) {
            return;
        }
        registry.end(duellist).ifPresent(duel -> {
            long graceMs = settings.interruptedGraceMillis();
            int graceHits = settings.interruptedGraceHits();
            if (graceMs > 0L && graceHits > 0) {
                long until = clock.getAsLong() + graceMs;
                pardons.put(duel.challenger(), new Pardon(duel.challenged(), until, graceHits));
                pardons.put(duel.challenged(), new Pardon(duel.challenger(), until, graceHits));
            }

            tellBoth(duel, MessageKeys.DUEL_INTERRUPTED, named("other", outsider));
            tell(outsider, MessageKeys.DUEL_INTERRUPTED_OUTSIDER,
                    named("first", duel.challenger()), named("second", duel.challenged()));
            for (UUID told : new UUID[] {duel.challenger(), duel.challenged(), outsider}) {
                Player player = server.getPlayer(told);
                if (player != null) {
                    flashed.add(told);
                    alerts.flash(player, Messages.withoutPrefix(MessageKeys.DUEL_INTERRUPTED_BAR),
                            Messages.withoutPrefix(MessageKeys.DUEL_INTERRUPTED_BAR_FLASH));
                }
            }
            events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.INTERRUPTED, attacker));
        });
    }

    /**
     * Whether an interruption flashed this player its own end line, taking the mark. The duel bars ask
     * before flashing the end of a duel, so the interrupted one is not covered by a second line. Only
     * they clear it, never {@link #tick}, so the order the two timers run in does not matter.
     */
    public boolean takeFlashed(@NotNull UUID player) {
        return flashed.remove(player);
    }

    /** Whether a duel ends when either duellist dies (`end-on-death`); as shipped before the config has loaded. */
    public boolean endsOnDeath() {
        try {
            return config.get().endOnDeath();
        } catch (IllegalStateException notLoadedYet) {
            return true;
        }
    }

    public boolean areDuelling(@NotNull UUID first, @NotNull UUID second) {
        return registry.areDuelling(first, second);
    }

    public @NotNull Optional<Duel> duelOf(@NotNull UUID player) {
        return registry.duelOf(player);
    }

    public boolean hasChallenge(@NotNull UUID challenger, @NotNull UUID challenged) {
        return registry.hasChallenge(challenger, challenged, clock.getAsLong());
    }

    /** How long an open challenge has left before it lapses, or zero when there is none. */
    public long challengeRemainingMillis(@NotNull UUID challenger, @NotNull UUID challenged) {
        long now = clock.getAsLong();
        return Math.max(0L, registry.challengeExpiresAtMs(challenger, challenged, now).orElse(now) - now);
    }

    /** The duel's length as the config sets it now. */
    public long durationMillis() {
        return config.get().durationMillis();
    }

    /** How long a challenge waits for an answer, as the config sets it now. */
    public long requestExpiryMillis() {
        return config.get().requestExpiryMillis();
    }

    public long remainingMillis(@NotNull Duel duel) {
        return Math.max(0L, duel.endsAtMs() - clock.getAsLong());
    }

    /** Sends a challenge, with buttons to answer it. The caller has already checked it may be sent. */
    public void challenge(@NotNull Player challenger, @NotNull Player challenged) {
        long expiry = config.get().requestExpiryMillis();
        registry.challenge(challenger.getUniqueId(), challenged.getUniqueId(), clock.getAsLong() + expiry);

        TagResolver time = Messages.value("time", DurationUtil.format(expiry));
        Messages.send(challenger, MessageKeys.DUEL_CHALLENGE_SENT, named(challenged.getUniqueId()), time);

        // The command is built as a click event, never composed into MiniMessage: the name in it is
        // the player's own, and markup is only ever parsed from what the plugin wrote.
        Messages.send(challenged, MessageKeys.DUEL_CHALLENGE_RECEIVED,
                named(challenger.getUniqueId()),
                time,
                Messages.markup("view", button(MessageKeys.DUEL_VIEW_BUTTON, "/duel view " + challenger.getName())),
                Messages.markup("accept", button(MessageKeys.DUEL_ACCEPT_BUTTON, "/duel accept " + challenger.getName())),
                Messages.markup("decline", button(MessageKeys.DUEL_DECLINE_BUTTON, "/duel decline " + challenger.getName())));
    }

    /** Starts the duel a challenge asked for. The caller has already checked there is one to accept. */
    public void accept(@NotNull Player challenged, @NotNull Player challenger) {
        long now = clock.getAsLong();
        long duration = config.get().durationMillis();

        registry.accept(challenged.getUniqueId(), challenger.getUniqueId(), now, now + duration)
                .ifPresent(duel -> {
                    tellBoth(duel, MessageKeys.DUEL_STARTED, Messages.value("time", DurationUtil.format(duration)));
                    events.publish(new DuelStartedEvent(duel, duration));
                });
    }

    /** @return whether there was a challenge to decline */
    public boolean decline(@NotNull Player challenged, @NotNull Player challenger) {
        if (!registry.decline(challenged.getUniqueId(), challenger.getUniqueId())) {
            return false;
        }
        Messages.send(challenged, MessageKeys.DUEL_DECLINED, named(challenger.getUniqueId()));
        Messages.send(challenger, MessageKeys.DUEL_DECLINED_BY, named(challenged.getUniqueId()));
        return true;
    }

    /** Ends a duel at one player's request. The caller has already checked they are in one. */
    public void end(@NotNull Player player) {
        registry.end(player.getUniqueId()).ifPresent(duel -> {
            UUID opponent = duel.opponentOf(player.getUniqueId());
            tell(player.getUniqueId(), MessageKeys.DUEL_ENDED_BY_YOU, named(opponent));
            tell(opponent, MessageKeys.DUEL_ENDED_BY, named(player.getUniqueId()));
            events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.ENDED, player.getUniqueId()));
        });
    }

    /**
     * A player died. When they were in a duel it ends, whoever or whatever killed them, if the config
     * says a death ends it - read as yes while the config is not loaded, because a duel that quietly
     * outlives a death is the direction that lets the next killing go uninvestigated.
     * <p>
     * It used to end only when the death named the other duellist as the killer. A death nobody
     * could be named for - the tail of a burn, lava, a fall of their own, drowning - left the duel
     * running, and the survivor free to kill them again after the respawn with no case.
     *
     * @param killer who answers for the death. It only chooses what the two are told: a death the
     *               other duellist dealt opened no case, and any other may have
     */
    public void playerDied(@NotNull UUID victim, @NotNull UUID killer) {
        died(victim, killer::equals);
    }

    /** {@link #playerDied(UUID, UUID)} for a death nobody answers for. */
    public void playerDied(@NotNull UUID victim) {
        died(victim, _ -> false);
    }

    private void died(@NotNull UUID victim, @NotNull Predicate<UUID> dealtBy) {
        forgetPardons(victim);
        Optional<Duel> theirs = registry.duelOf(victim);
        if (theirs.isEmpty()) {
            return;
        }
        boolean byTheOther = dealtBy.test(theirs.get().opponentOf(victim));

        if (endsOnDeath()) {
            registry.end(victim).ifPresent(duel -> {
                tellBoth(duel, byTheOther ? MessageKeys.DUEL_ENDED_DEATH : MessageKeys.DUEL_ENDED_DIED);
                events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.DEATH, victim));
            });
        }
    }

    /** Once a second: warn the duels about to end, and end the ones that ran out. */
    public void tick() {
        long now = clock.getAsLong();
        pardons.values().removeIf(pardon -> pardon.untilMs < now);

        long warning;
        try {
            warning = config.get().endingWarningMillis();
        } catch (IllegalStateException notLoadedYet) {
            warning = 0L;
        }

        for (Duel duel : registry.dueForWarning(now, warning)) {
            tellBoth(duel, MessageKeys.DUEL_ENDING_SOON, Messages.value("time", DurationUtil.format(duel.endsAtMs() - now)));
        }
        for (Duel duel : registry.expire(now)) {
            tellBoth(duel, MessageKeys.DUEL_ENDED_TIME);
            events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.TIME));
        }
    }

    /** A player who leaves takes their duel and their challenges with them. */
    void playerQuit(@NotNull UUID leaving) {
        forgetPardons(leaving);
        registry.forget(leaving).ifPresent(duel -> {
            tell(duel.opponentOf(leaving), MessageKeys.DUEL_ENDED_QUIT, named(leaving));
            events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.QUIT, leaving));
        });
    }

    private static @NotNull Component button(@NotNull String key, @NotNull String command) {
        return Messages.of(key).clickEvent(ClickEvent.runCommand(command));
    }

    /** Drops what was left of an interrupted duel's grace, both ways: one of the two died or left. */
    private void forgetPardons(@NotNull UUID player) {
        Pardon theirs = pardons.remove(player);
        if (theirs != null) {
            pardons.remove(theirs.opponent);
        }
    }

    private static @NotNull TagResolver named(@NotNull UUID player) {
        return named("player", player);
    }

    private static @NotNull TagResolver named(@NotNull String as, @NotNull UUID player) {
        return Messages.value(as, PlayerNames.displayName(player));
    }

    /** Tells each duellist, naming the other as {@code <player>}. */
    private void tellBoth(@NotNull Duel duel, @NotNull String key, TagResolver @NotNull ... values) {
        TagResolver shared = TagResolver.resolver(values);
        tell(duel.challenger(), key, named(duel.challenged()), shared);
        tell(duel.challenged(), key, named(duel.challenger()), shared);
    }

    private void tell(@NotNull UUID recipient, @NotNull String key, TagResolver @NotNull ... values) {
        Player player = server.getPlayer(recipient);
        if (player != null) {
            Messages.send(player, key, values);
        }
    }
}
