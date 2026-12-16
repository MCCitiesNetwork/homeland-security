package com.minecraftcitiesnetwork.homelandsecurity.jail;

import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import org.jetbrains.annotations.NotNull;

/**
 * What a jailing would give a suspect now: the minutes their outstanding charges add up to, with
 * what an untimed point is worth read from the jail screen's settings as they are at that moment.
 */
public final class OutstandingSentence {

    private OutstandingSentence() {
    }

    /**
     * The minutes {@code record}'s outstanding charges add up to.
     *
     * @param record the suspect's criminal record
     * @param menus  where the jail screen's settings are read, each time
     * @return the minutes, never negative
     */
    public static long minutes(@NotNull CriminalRecord record, @NotNull JailMenuConfigProvider menus) {
        return WantedChargeLedger.outstandingSentenceMinutes(record,
                WantedChargeLedger.minutesPerUntimedPoint(menus::jailConfirmMenuConfig));
    }
}
