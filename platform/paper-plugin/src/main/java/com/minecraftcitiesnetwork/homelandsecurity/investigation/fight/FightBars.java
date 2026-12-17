package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackerAttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.duel.Duel;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelManager;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationLifecycleSettings;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRule;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.AttributionRules;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.SelfDefenceResolver;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.StepInWindow;
import com.minecraftcitiesnetwork.homelandsecurity.text.ActionBarAlert;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Server;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * A bar at the top of each player's screen while they are in a fight or a duel, or may step in to
 * defend somebody nearby, and a flashing line above the hotbar when it ends.
 * <p>
 * Pulled once a second on the main thread, from what the fights and the duels already say, and never
 * pushed by the code that opens or ends one: a fight ends by the clock with nothing to tell anybody,
 * and a duel ends in six ways, so asking is the one path that cannot miss an end. A boss bar and not
 * the action bar, which a chat line, a clue or a flash already use and which the client fades after
 * three seconds. One bar a player is kept and updated in place, so the client sees no flicker.
 */
public final class FightBars {

    private static final long ONE_SECOND_MS = 1000L;

    private enum Shown { FIGHT, DUEL, STEP_IN }

    /** A notice a live fight holds, with the fight. */
    private record Told(@NotNull FightDto fight, @NotNull StepInNotice notice) {}

    /** A step-in a bar shows, with its two sides named off the fight that told it. */
    private record StepIn(@NotNull StepInWindow window, @NotNull String victim, @NotNull String attacker) {}

    /**
     * A bar and the connection it was shown to. The server shows a bar to one connection: a player who
     * logs out and back in between two ticks is a new {@link Player}, never shown the old bar.
     */
    private record Drawn(@NotNull Player to, @NotNull BossBar bar) { }

    private final @NotNull Server server;
    private final @NotNull Supplier<FightManager> fights;
    private final @NotNull Supplier<FightLimits> limits;
    private final @NotNull Supplier<DuelManager> duels;
    private final @NotNull Supplier<InvestigationLifecycleSettings> lifecycle;
    private final @NotNull Supplier<DuelSettings> duelSettings;
    private final @NotNull ActionBarAlert alerts;
    private final @NotNull LongSupplier clock;
    private final @NotNull PlayerLives lives;

    private final @NotNull Map<UUID, Drawn> bars = new HashMap<>();
    private final @NotNull Map<UUID, Shown> shown = new HashMap<>();
    /** The step-in each player's bar last showed, to name in the line that flashes when it ends. */
    private final @NotNull Map<UUID, StepIn> steppingIn = new HashMap<>();

    /**
     * @param clock only the time left that a bar shows is measured on it; whether a fight is still open
     *              is read by the routing, off the system clock
     * @param lives the life each player is in, which a step-in is judged in
     */
    public FightBars(
            @NotNull Server server,
            @NotNull Supplier<FightManager> fights,
            @NotNull Supplier<FightLimits> limits,
            @NotNull Supplier<DuelManager> duels,
            @NotNull Supplier<InvestigationLifecycleSettings> lifecycle,
            @NotNull Supplier<DuelSettings> duelSettings,
            @NotNull ActionBarAlert alerts,
            @NotNull LongSupplier clock,
            @NotNull PlayerLives lives) {
        this.server = Objects.requireNonNull(server, "server");
        this.fights = Objects.requireNonNull(fights, "fights");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.duels = Objects.requireNonNull(duels, "duels");
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        this.duelSettings = Objects.requireNonNull(duelSettings, "duelSettings");
        this.alerts = Objects.requireNonNull(alerts, "alerts");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.lives = Objects.requireNonNull(lives, "lives");
    }

    /** Once a second, on the main thread. */
    public void tick() {
        forgetTheOffline();
        Map<UUID, List<Told>> told = toldBystanders();
        server.getOnlinePlayers().forEach(player -> tick(player, told.getOrDefault(player.getUniqueId(), List.of())));
    }

    /** Takes every bar down, for shutdown. */
    public void hideAll() {
        bars.values().forEach(drawn -> drawn.to().hideBossBar(drawn.bar()));
        bars.clear();
        shown.clear();
        steppingIn.clear();
    }

    private void tick(@NotNull Player player, @NotNull List<Told> told) {
        UUID id = player.getUniqueId();
        Shown before = shown.get(id);
        Shown now = show(player, told).orElse(null);
        if (now == null) {
            hide(player);
            shown.remove(id);
        } else {
            shown.put(id, now);
        }
        if (before != Shown.DUEL && now != Shown.DUEL) {
            // Not duelling, and not just out of a duel: a mark an interruption left that this bar never
            // saw - the duel ended before a bar showed it, or they were away when it ended - would
            // swallow the end of their next duel.
            duels.get().takeFlashed(id);
        }
        if (before == Shown.DUEL && now != Shown.DUEL) {
            flashEnd(player, Shown.DUEL);
        } else if (before == Shown.FIGHT && now == null) {
            flashEnd(player, Shown.FIGHT);
        } else if (before == Shown.STEP_IN && now == null) {
            // Gone to nothing when its time ran out: too late. Gone to a fight: they stepped in, and the
            // fight bar says so. Gone to nothing before its time: the attacker died, at their hand or
            // somebody else's, and there is nobody left to stop.
            long at = asAHitsTime(clock.getAsLong());
            Optional.ofNullable(steppingIn.get(id))
                    .filter(stepIn -> stepIn.window().untilMs() <= at)
                    .ifPresent(stepIn -> flashTooLate(player, stepIn));
        }
        if (now != Shown.STEP_IN) {
            steppingIn.remove(id);
        }
    }

    private @NotNull Optional<Shown> show(@NotNull Player player, @NotNull List<Told> told) {
        UUID id = player.getUniqueId();
        Optional<Duel> duel = duels.get().duelOf(id);
        if (duel.isPresent() && duelSettings.get().duelBar()) {
            long left = duels.get().remainingMillis(duel.get());
            long length = Math.max(1L, duels.get().durationMillis());
            Component name = Messages.withoutPrefix(MessageKeys.DUEL_BAR_LINE,
                    Messages.value("player", PlayerNames.displayName(duel.get().opponentOf(id))),
                    Messages.value("time", DurationUtil.format(left)));
            draw(player, name, left / (float) length, BossBar.Color.RED);
            return Optional.of(Shown.DUEL);
        }
        if (lifecycle.get().fightBar()) {
            Optional<CombatState.Fighting> fighting = CombatState.fighting(fights.get(), limits, server, id);
            if (fighting.isPresent()) {
                long window = Math.max(1L, limits.get().inactivityWindowMillis());
                long left = Math.max(0L, fighting.get().lastActivityAtEpochMs() + window - clock.getAsLong());
                String names = fighting.get().opponents().stream().map(PlayerNames::displayName).sorted().collect(Collectors.joining(", "));
                Component name = Messages.withoutPrefix(MessageKeys.FIGHT_BAR_LINE,
                        Messages.value("players", names),
                        Messages.value("time", DurationUtil.format(roundedUp(left))));
                draw(player, name, left / (float) window, BossBar.Color.YELLOW);
                return Optional.of(Shown.FIGHT);
            }
            Optional<StepIn> stepIn = stepInWindow(id, told);
            if (stepIn.isPresent()) {
                drawStepIn(player, stepIn.get());
                return Optional.of(Shown.STEP_IN);
            }
        }
        return Optional.empty();
    }

    /**
     * Every notice the live fights hold, by the bystander it was told to: read once a tick for
     * everybody, not once for each player.
     */
    private @NotNull Map<UUID, List<Told>> toldBystanders() {
        Map<UUID, List<Told>> told = new HashMap<>();
        fights.get().fights().forEach(fight -> fight.stepInNotices().forEach(notice ->
                told.computeIfAbsent(notice.bystander(), _ -> new ArrayList<>()).add(new Told(fight, notice))));
        return told;
    }

    /**
     * The step-in of this player's that lasts longest, while any lasts: the rule's own answer to
     * whether a first blow of theirs on the attacker now would be defence.
     */
    private @NotNull Optional<StepIn> stepInWindow(@NotNull UUID id, @NotNull List<Told> told) {
        if (told.isEmpty()) {
            return Optional.empty();
        }
        AttributionRule rule = AttributionRules.from(lifecycle);
        long now = asAHitsTime(clock.getAsLong());
        int life = lives.life(id);
        return told.stream()
                .flatMap(each -> SelfDefenceResolver.stepInWindow(each.fight(), each.notice(), life, now, rule).stream()
                        .map(window -> Map.entry(each.fight(), window)))
                .filter(found -> found.getValue().untilMs() > now)
                .max(Comparator.comparingLong(found -> found.getValue().untilMs()))
                .map(found -> new StepIn(found.getValue(),
                        label(found.getKey(), found.getValue().defended()), label(found.getKey(), found.getValue().attacker())));
    }

    /**
     * How one side of a step-in is named: the player, or a pet as its owner's, by who the fight's hits
     * say answers for it; a pet no longer in the world by its owner's name.
     */
    private @NotNull String label(@NotNull FightDto fight, @NotNull UUID there) {
        UUID answering = fight.attacks().stream()
                .flatMap(attack -> answererOf(attack, there).stream())
                .findFirst()
                .orElse(there);
        String owner = PlayerNames.displayName(answering);
        if (answering.equals(there)) {
            return owner;
        }
        // A pet that has died, or whose chunk has unloaded, is named by its owner alone, who answers for it.
        Entity pet = server.getEntity(there);
        return pet == null ? owner : PlainTextComponentSerializer.plainText().serialize(Messages.withoutPrefix(MessageKeys.FIGHT_PET_LABEL,
                Messages.value("owner", owner), Messages.value("pet", pet.getName())));
    }

    /** Who answers for {@code there} on this hit, when it is on either end of it. */
    private static @NotNull Optional<UUID> answererOf(@NotNull AttackDto attack, @NotNull UUID there) {
        if (there.equals(attack.victimUniqueIdentifier())) {
            return Optional.of(attack.answeringVictim());
        }
        return attack instanceof AttackerAttackDto byAnAttacker && there.equals(byAnAttacker.attackerUniqueIdentifier())
                ? attack.answeringAttacker()
                : Optional.empty();
    }

    private void drawStepIn(@NotNull Player player, @NotNull StepIn stepIn) {
        StepInWindow window = stepIn.window();
        AttributionRule rule = AttributionRules.from(lifecycle);
        long left = window.untilMs() - asAHitsTime(clock.getAsLong());
        long length = Math.max(1L, window.defendedDied() ? rule.stepInGraceMs() : rule.windowMs());
        Component name = Messages.withoutPrefix(window.defendedDied() ? MessageKeys.FIGHT_STEP_IN_GRACE_BAR : MessageKeys.FIGHT_STEP_IN_BAR,
                Messages.value("victim", stepIn.victim()),
                Messages.value("attacker", stepIn.attacker()),
                Messages.value("time", DurationUtil.format(roundedUp(left))));
        draw(player, name, left / (float) length, BossBar.Color.GREEN);
        steppingIn.put(player.getUniqueId(), stepIn);
    }

    private void flashTooLate(@NotNull Player player, @NotNull StepIn stepIn) {
        TagResolver victim = Messages.value("victim", stepIn.victim());
        TagResolver attacker = Messages.value("attacker", stepIn.attacker());
        alerts.flash(player, Messages.withoutPrefix(MessageKeys.FIGHT_STEP_IN_OVER_LINE, victim, attacker),
                Messages.withoutPrefix(MessageKeys.FIGHT_STEP_IN_OVER_FLASH_LINE, victim, attacker));
    }

    /**
     * A moment as a hit's time is kept: the wall clock where the server runs, read as UTC, which is
     * how {@link TimestampDto#now()} stamps a hit.
     */
    private static long asAHitsTime(long epochMs) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault()).toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private void draw(@NotNull Player player, @NotNull Component name, float progress, @NotNull BossBar.Color color) {
        float clamped = Math.max(0.0F, Math.min(1.0F, progress));
        Drawn existing = bars.get(player.getUniqueId());
        if (existing == null || existing.to() != player) {
            BossBar bar = BossBar.bossBar(name, clamped, color, BossBar.Overlay.PROGRESS);
            bars.put(player.getUniqueId(), new Drawn(player, bar));
            player.showBossBar(bar);
            return;
        }
        existing.bar().name(name).progress(clamped).color(color);
    }

    private void hide(@NotNull Player player) {
        Drawn drawn = bars.remove(player.getUniqueId());
        if (drawn != null) {
            drawn.to().hideBossBar(drawn.bar());
        }
    }

    private void flashEnd(@NotNull Player player, @NotNull Shown ended) {
        if (ended == Shown.DUEL) {
            // An interrupted duel flashed its own end line, and says so once.
            if (!duels.get().takeFlashed(player.getUniqueId())) {
                alerts.flash(player, Messages.withoutPrefix(MessageKeys.DUEL_OVER_LINE),
                        Messages.withoutPrefix(MessageKeys.DUEL_OVER_FLASH_LINE));
            }
            return;
        }
        alerts.flash(player, Messages.withoutPrefix(MessageKeys.FIGHT_OVER_LINE),
                Messages.withoutPrefix(MessageKeys.FIGHT_OVER_FLASH_LINE));
    }

    private void forgetTheOffline() {
        shown.keySet().removeIf(id -> server.getPlayer(id) == null);
        steppingIn.keySet().removeIf(id -> server.getPlayer(id) == null);
        bars.keySet().removeIf(id -> server.getPlayer(id) == null);
    }

    private static long roundedUp(long millis) {
        return (millis + ONE_SECOND_MS - 1L) / ONE_SECOND_MS * ONE_SECOND_MS;
    }
}
