package net.democracycraft.homelandSecurity.internal.gameplay.duel;

import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import org.jetbrains.annotations.NotNull;

/**
 * Why a duel challenge could not be sent, accepted or declined.
 */
public enum DuelRefusal {

    /** The other player is not online. */
    OFFLINE(MessageKeys.DUEL_TARGET_OFFLINE, true),
    /** The player named themselves. */
    SELF(MessageKeys.DUEL_SELF, false),
    /** There is no open challenge from the other player. */
    NO_CHALLENGE(MessageKeys.DUEL_NO_CHALLENGE, true),
    /** The player asking is already in a duel. */
    ALREADY_DUELLING(MessageKeys.DUEL_ALREADY_DUELLING, false),
    /** The player asking is in a fight. */
    IN_COMBAT(MessageKeys.DUEL_IN_COMBAT, false),
    /** The other player is already in a duel. */
    OTHER_DUELLING(MessageKeys.DUEL_TARGET_DUELLING, true),
    /** The other player is in a fight. */
    OTHER_IN_COMBAT(MessageKeys.DUEL_TARGET_IN_COMBAT, true);

    private final @NotNull String messageKey;
    private final boolean aboutOther;

    DuelRefusal(@NotNull String messageKey, boolean aboutOther) {
        this.messageKey = messageKey;
        this.aboutOther = aboutOther;
    }

    /** The chat line for this refusal, which names a player as {@code <player>}. */
    public @NotNull String messageKey() {
        return messageKey;
    }

    /** Whether the player the refusal names is the other player rather than the one asking. */
    public boolean aboutOther() {
        return aboutOther;
    }
}
