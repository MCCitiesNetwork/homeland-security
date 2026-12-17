package com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.data.LocationDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.data.TimestampDto;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.Serial;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Base implementation for {@link AttackDto} providing common fields and behavior.
 * <p>
 * Immutable but for one field: whether this hit was the one the victim died to. Nothing at the
 * moment of the hit can answer that - the event has not finished resolving, and a totem or a later
 * handler can still save them - so the death sets it afterwards through {@link #markLethal()}.
 * Subtypes add specific metadata (e.g., weapon, projectile).
 */
public abstract class RecordedAttack implements AttackDto {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull UUID uniqueIdentifier;
    private final @NotNull TimestampDto timestamp;
    private final @NotNull UUID victimUniqueIdentifier;
    private final @NotNull LocationDto location;
    private final boolean wasHit;
    private final double damage;
    /**
     * Set when the victim actually dies, by {@code KillingBlows}, and never at damage time. This and
     * the three marks below are volatile: they are set on the main thread, and the audit reads them
     * from a thread of its own.
     */
    private volatile boolean wasLethal;

    /**
     * Who answers for this attack, who it was on, and why it was lawful: set once, by the
     * recorder as it writes the attack or by the load as it reads it. Until then
     * {@code answeringVictim} is null, and the attack answers for itself the way one always did.
     * Once set, a null {@code answeringAttacker} is nobody.
     */
    private volatile @Nullable UUID answeringAttacker;
    private volatile @Nullable UUID answeringVictim;
    private volatile @NotNull Lawfulness lawfulness = Lawfulness.CRIME;

    /**
     * Which life of its answerer the harm was begun in, and which life of whoever's side it is on it
     * lands on; set together by the recorder as it writes the attack, or by the load as it reads it.
     * Null until then.
     */
    private @Nullable Integer attackerLife;
    private @Nullable Integer victimSideLife;

    protected RecordedAttack(
            @NotNull UUID uniqueIdentifier,
            @NotNull TimestampDto timestamp,
            @NotNull UUID victimUniqueIdentifier,
            @NotNull LocationDto location,
            boolean wasHit,
            double damage,
            boolean wasLethal
    ) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp");
        this.victimUniqueIdentifier = Objects.requireNonNull(victimUniqueIdentifier, "victimUniqueIdentifier");
        this.location = Objects.requireNonNull(location, "location");
        this.wasHit = wasHit;
        this.damage = damage;
        this.wasLethal = wasLethal;
    }

    /**
     * Records that this hit is the one the victim died to.
     * <p>
     * The one thing about an attack that its own damage event cannot answer, which is why this is a
     * setter on an otherwise immutable object rather than a constructor argument. Called from the
     * death and nowhere else - see {@code KillingBlows} for why.
     */
    public void markLethal() {
        this.wasLethal = true;
    }

    /**
     * Records who answers for this attack, who it was on and why it was lawful, or that it was a crime.
     * <p>
     * A setter on an otherwise immutable object, for the reason {@link #markLethal()} is one: these
     * are known only where the attack is recorded, with the entities there to ask, and every kind of
     * attack is built through a factory that knows nothing of them. A pet can die or change hands
     * afterwards and a duel can end, so the attack is the only place they are kept.
     */
    public void answers(@NotNull UUID answeringAttacker, @NotNull UUID answeringVictim, @NotNull Lawfulness lawfulness) {
        this.answeringAttacker = Objects.requireNonNull(answeringAttacker, "answeringAttacker");
        this.answeringVictim = Objects.requireNonNull(answeringVictim, "answeringVictim");
        this.lawfulness = Objects.requireNonNull(lawfulness, "lawfulness");
    }

    /** As {@link #answers}, for an attack nobody answers for: a creature's, a fall of their own. */
    public void answeredByNobody(@NotNull UUID answeringVictim, @NotNull Lawfulness lawfulness) {
        this.answeringAttacker = null;
        this.answeringVictim = Objects.requireNonNull(answeringVictim, "answeringVictim");
        this.lawfulness = Objects.requireNonNull(lawfulness, "lawfulness");
    }

    /**
     * Records which life of each side this attack is of: the life of whoever answers for it that its
     * harm was begun in, and the life of whoever's side it is on that it lands on. Known only as it is
     * recorded: who has died since the harm was begun, and whether a pet's owner is dead right then.
     * The two are set together, so an attack holds both or neither.
     *
     * @param attackerLife   0 or more
     * @param victimSideLife 0 or more
     */
    public void inLives(int attackerLife, int victimSideLife) {
        if (attackerLife < 0 || victimSideLife < 0) {
            throw new IllegalArgumentException("A life is 0 or more, not " + attackerLife + " and " + victimSideLife);
        }
        this.attackerLife = attackerLife;
        this.victimSideLife = victimSideLife;
    }

    @Override
    public @NotNull OptionalInt attackerLife() {
        Integer life = attackerLife;
        return life == null ? OptionalInt.empty() : OptionalInt.of(life);
    }

    @Override
    public @NotNull OptionalInt victimSideLife() {
        Integer life = victimSideLife;
        return life == null ? OptionalInt.empty() : OptionalInt.of(life);
    }

    /** Whether {@link #answers} was ever called: false for an attack recorded before it was kept. */
    public boolean hasAnswers() {
        return answeringVictim != null;
    }

    @Override
    public @NotNull Optional<UUID> answeringAttacker() {
        return answeringVictim != null ? Optional.ofNullable(answeringAttacker) : AttackDto.super.answeringAttacker();
    }

    @Override
    public @NotNull UUID answeringVictim() {
        return answeringVictim != null ? answeringVictim : victimUniqueIdentifier;
    }

    @Override
    public @NotNull Lawfulness lawfulness() {
        return lawfulness;
    }

    @Override
    public @NotNull UUID uniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public @NotNull TimestampDto timestamp() {
        return timestamp;
    }

    @Override
    public @NotNull UUID victimUniqueIdentifier() {
        return victimUniqueIdentifier;
    }

    @Override
    public @NotNull LocationDto location() {
        return location;
    }

    @Override
    public boolean wasHit() {
        return wasHit;
    }

    @Override
    public double damage() {
        return damage;
    }

    @Override
    public boolean wasLethal() {
        return wasLethal;
    }
}
