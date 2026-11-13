package net.democracycraft.homelandSecurity.internal.gameplay.record.voiding;

import org.jetbrains.annotations.NotNull;

import java.io.Serial;
import java.util.Objects;

/**
 * A void, or an action on one, refused before it changed anything. The future it fails says why.
 */
public final class VoidRefusedException extends IllegalStateException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final @NotNull VoidRefusal refusal;

    public VoidRefusedException(@NotNull VoidRefusal refusal) {
        super(Objects.requireNonNull(refusal, "refusal").description());
        this.refusal = refusal;
    }

    public @NotNull VoidRefusal refusal() {
        return refusal;
    }
}
