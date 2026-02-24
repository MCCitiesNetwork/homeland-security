package net.democracycraft.homelandSecurity.internal.gameplay.roles.police;

import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * Implementation of {@link PoliceRole} representing a detective assigned to an investigation.
 * <p>
 * This class stores the detective's unique identifier and their progress on the investigation.
 * Progress is mutable to allow updates as the detective works on the case.
 */
public class DetectiveRoleImp implements PoliceRole {

    private final UUID uniqueIdentifier;
    private int progress;

    /**
     * Creates a new detective role with the specified UUID and initial progress.
     *
     * @param uniqueIdentifier the detective's UUID
     * @param progress the initial progress value
     */
    public DetectiveRoleImp(@NotNull UUID uniqueIdentifier, int progress) {
        this.uniqueIdentifier = Objects.requireNonNull(uniqueIdentifier, "uniqueIdentifier");
        this.progress = progress;
    }

    /**
     * Creates a new detective role with the specified UUID and zero progress.
     *
     * @param uniqueIdentifier the detective's UUID
     */
    public DetectiveRoleImp(@NotNull UUID uniqueIdentifier) {
        this(uniqueIdentifier, 0);
    }

    @Override
    public @NotNull UUID getUniqueIdentifier() {
        return uniqueIdentifier;
    }

    @Override
    public int getProgress() {
        return progress;
    }

    /**
     * Sets the detective's progress on the investigation.
     *
     * @param progress the new progress value
     */
    public void setProgress(int progress) {
        this.progress = progress;
    }

    /**
     * Increments the detective's progress by the specified amount.
     *
     * @param amount the amount to add to progress
     */
    public void addProgress(int amount) {
        this.progress += amount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DetectiveRoleImp that)) return false;
        return uniqueIdentifier.equals(that.uniqueIdentifier);
    }

    @Override
    public int hashCode() {
        return uniqueIdentifier.hashCode();
    }

    @Override
    public String toString() {
        return "DetectiveRoleImp{" +
                "uniqueIdentifier=" + uniqueIdentifier +
                ", progress=" + progress +
                '}';
    }
}
