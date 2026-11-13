package net.democracycraft.homelandSecurity.internal.service;

import net.democracycraft.homelandSecurity.api.util.event.EventPublisher;
import net.democracycraft.homelandSecurity.internal.gameplay.event.DuelEndedEvent;
import net.democracycraft.homelandSecurity.internal.gameplay.event.DuelStartedEvent;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.data.config.game.DuelConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.Duel;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelRegistry;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Duels: two players agreeing to fight each other, so a kill between them opens no case.
 * <p>
 * Consent ({@link KillConsentManager}) is one player's, and covers anybody who kills them. A duel is
 * two players', and covers only the two of them: anybody else who joins in is judged as usual.
 * <p>
 * The rules are {@link DuelRegistry}'s; this is what tells players about them and runs the clock.
 * Held in memory only - a duel lasts minutes, and a restart kicks both players anyway.
 */
public class DuelManager implements Listener {

    private final @NotNull Server server;
    private final @NotNull Supplier<DuelConfig> config;
    private final @NotNull LongSupplier clock;
    private final @NotNull EventPublisher events;
    private final @NotNull DuelRegistry registry = new DuelRegistry();

    /**
     * @param config read through on every use: {@code /hs reload} swaps the instance
     * @param clock  milliseconds, the clock every duel's end is measured on
     */
    public DuelManager(
            @NotNull Server server,
            @NotNull Supplier<DuelConfig> config,
            @NotNull LongSupplier clock,
            @NotNull EventPublisher events) {
        this.server = Objects.requireNonNull(server, "server");
        this.config = Objects.requireNonNull(config, "config");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = Objects.requireNonNull(events, "events");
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
     * A player died. When the one who killed them was the other half of their duel, the duel ends if
     * the config says a death ends it - read as yes while the config is not loaded, because a duel
     * that quietly outlives a death is the direction that lets the next killing go uninvestigated.
     *
     * @param killer the player the death names as the killer, or null for none
     */
    public void playerDied(@NotNull UUID victim, @Nullable UUID killer) {
        if (killer == null || !registry.areDuelling(victim, killer)) {
            return;
        }

        boolean endOnDeath;
        try {
            endOnDeath = config.get().endOnDeath();
        } catch (IllegalStateException notLoadedYet) {
            endOnDeath = true;
        }
        if (endOnDeath) {
            registry.end(victim).ifPresent(duel -> {
                tellBoth(duel, MessageKeys.DUEL_ENDED_DEATH);
                events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.DEATH, victim));
            });
        }
    }

    /** Once a second: warn the duels about to end, and end the ones that ran out. */
    public void tick() {
        long now = clock.getAsLong();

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
            events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.TIME, null));
        }
    }

    /** A player who leaves takes their duel and their challenges with them. */
    @EventHandler
    public void onPlayerQuit(@NotNull PlayerQuitEvent event) {
        UUID leaving = event.getPlayer().getUniqueId();
        registry.forget(leaving).ifPresent(duel -> {
            tell(duel.opponentOf(leaving), MessageKeys.DUEL_ENDED_QUIT, named(leaving));
            events.publish(new DuelEndedEvent(duel, DuelEndedEvent.Cause.QUIT, leaving));
        });
    }

    private static @NotNull Component button(@NotNull String key, @NotNull String command) {
        return Messages.of(key).clickEvent(ClickEvent.runCommand(command));
    }

    private static @NotNull TagResolver named(@NotNull UUID player) {
        return Messages.value("player", PlayerNames.displayName(player));
    }

    /** Tells each duellist, naming the other as {@code <player>}. */
    private void tellBoth(@NotNull Duel duel, @NotNull String key, @NotNull TagResolver... values) {
        TagResolver shared = TagResolver.resolver(values);
        tell(duel.challenger(), key, named(duel.challenged()), shared);
        tell(duel.challenged(), key, named(duel.challenger()), shared);
    }

    private void tell(@NotNull UUID recipient, @NotNull String key, @NotNull TagResolver... values) {
        Player player = server.getPlayer(recipient);
        if (player != null) {
            Messages.send(player, key, values);
        }
    }
}
