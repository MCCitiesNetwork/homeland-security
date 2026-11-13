package net.democracycraft.homelandSecurity.internal.util;

import org.jetbrains.annotations.NotNull;

import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/**
 * Reading what went wrong out of a failed future. A future wraps the failure in a
 * {@link CompletionException}, and a chain of futures can wrap it more than once.
 */
public final class Failures {

    private Failures() {
    }

    /** The failure a future's wrapping hides: the first cause that is not a completion or execution wrapper. */
    public static @NotNull Throwable unwrap(@NotNull Throwable failure) {
        Throwable cause = failure;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    /**
     * What went wrong, in a few words, for an {@code <error>} or {@code %error%} placeholder: the
     * unwrapped failure's message, or its type's name when it carries none, as a timeout does.
     */
    public static @NotNull String messageOf(@NotNull Throwable failure) {
        Throwable cause = unwrap(failure);
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}
