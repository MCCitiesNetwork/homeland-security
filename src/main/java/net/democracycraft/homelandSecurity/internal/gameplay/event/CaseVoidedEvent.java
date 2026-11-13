package net.democracycraft.homelandSecurity.internal.gameplay.event;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * DHS has voided a case: it is out of gameplay and its charges are off the records, or are to be
 * cleared again when the eraser failed. Names no suspect, so a public channel can take it.
 */
public class CaseVoidedEvent extends Event {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final @NotNull UUID caseId;
    private final @NotNull UUID voidedBy;
    private final @NotNull String reason;
    private final int chargesErased;

    /**
     * @param caseId        the case voided
     * @param voidedBy      who voided it
     * @param reason        why, as they typed it
     * @param chargesErased how many charges the void took off the records
     */
    public CaseVoidedEvent(@NotNull UUID caseId, @NotNull UUID voidedBy, @NotNull String reason, int chargesErased) {
        this.caseId = Objects.requireNonNull(caseId, "caseId");
        this.voidedBy = Objects.requireNonNull(voidedBy, "voidedBy");
        this.reason = Objects.requireNonNull(reason, "reason");
        this.chargesErased = chargesErased;
    }

    public @NotNull UUID getCaseId() {
        return caseId;
    }

    public @NotNull UUID getVoidedBy() {
        return voidedBy;
    }

    public @NotNull String getReason() {
        return reason;
    }

    public int getChargesErased() {
        return chargesErased;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
