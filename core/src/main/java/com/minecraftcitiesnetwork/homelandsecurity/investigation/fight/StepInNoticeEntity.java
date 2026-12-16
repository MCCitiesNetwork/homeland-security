package com.minecraftcitiesnetwork.homelandsecurity.investigation.fight;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.StepInNotice;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * One row of {@code StepInNotice}: a bystander told, in the fight a case was opened from, that
 * they may defend somebody the attacker had opened on.
 * <p>
 * {@code attackerLife}, {@code victimLife} and {@code bystanderLife} are the life of each of the
 * three it was told in. All three are null on a row written before they were kept. They are public
 * for MyBatis only; everything else reads {@link #notice}, or asks {@link #hasUnreadableLives}.
 */
public record StepInNoticeEntity(
        @NotNull UUID investigationUuid,
        @NotNull UUID attackerUuid,
        @NotNull UUID victimUuid,
        @NotNull UUID bystanderUuid,
        long toldAtEpochMs,
        @Nullable Integer attackerLife,
        @Nullable Integer victimLife,
        @Nullable Integer bystanderLife
) {

    /** The row as a notice from its fight. */
    public static @NotNull StepInNoticeEntity of(@NotNull UUID investigation, @NotNull StepInNotice notice) {
        return new StepInNoticeEntity(investigation, notice.attacker(), notice.victim(), notice.bystander(), notice.toldAtEpochMs(),
                notice.lives().map(StepInNotice.Lives::attackerLife).orElse(null),
                notice.lives().map(StepInNotice.Lives::victimLife).orElse(null),
                notice.lives().map(StepInNotice.Lives::bystanderLife).orElse(null));
    }

    /**
     * The notice the row holds. Its lives are read only when all three are there and none is below
     * zero; otherwise it is read as stored before lives were kept, and costs only itself
     * ({@link #hasUnreadableLives}).
     */
    public @NotNull StepInNotice notice() {
        return new StepInNotice(attackerUuid, victimUuid, bystanderUuid, toldAtEpochMs, lives());
    }

    private @NotNull Optional<StepInNotice.Lives> lives() {
        if (attackerLife == null || victimLife == null || bystanderLife == null || hasUnreadableLives()) {
            return Optional.empty();
        }
        return Optional.of(new StepInNotice.Lives(attackerLife, victimLife, bystanderLife));
    }

    /** Whether the row holds some of its lives and not all, or one below zero. */
    public boolean hasUnreadableLives() {
        long held = Stream.of(attackerLife, victimLife, bystanderLife).filter(Objects::nonNull).count();
        boolean belowZero = Stream.of(attackerLife, victimLife, bystanderLife).anyMatch(life -> life != null && life < 0);
        return held != 0 && held != 3 || belowZero;
    }
}
