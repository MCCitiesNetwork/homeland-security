package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.WantedEntryMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
import net.democracycraft.homelandSecurity.internal.service.Cents;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * What one wanted charge is shown with: its row on either wanted list, and the screen that row opens.
 * <p>
 * Built in one place so a row and the screen it opens cannot describe the same charge differently,
 * and so the audit, which opens the same screen, says what the lists say.
 *
 * @param placeholders runtime values, bound as unparsed text wherever they are shown
 * @param fragments    configured MiniMessage composed into a template before it is parsed: the
 *                     status line, so an operator can style it
 * @param outcome      how the charge stands
 */
public record WantedEntryPlaceholders(
        @NotNull Map<String, String> placeholders,
        @NotNull Map<String, String> fragments,
        @NotNull WantedChargeLedger.ChargeOutcome outcome
) {

    public WantedEntryPlaceholders {
        placeholders = withoutNulls(placeholders);
        fragments = withoutNulls(fragments);
    }

    /**
     * {@code values} with a null read as blank. A setting read from an operator's file can be null,
     * which bound text cannot be, so every screen that shows a charge gets the values already clean.
     */
    private static @NotNull Map<String, String> withoutNulls(@NotNull Map<String, String> values) {
        Map<String, String> clean = new HashMap<>(values);
        clean.replaceAll((_, value) -> value == null ? "" : value);
        return Collections.unmodifiableMap(clean);
    }

    /**
     * Everything one charge is shown with.
     *
     * @param plugin             the plugin
     * @param record             the record the charge is on, which says how it stands
     * @param playerName         whose record it is
     * @param entry              the charge
     * @param resolvedActorNames names already looked up for UUID actors; any missing falls back to the
     *                           local profile cache
     */
    public static @NotNull WantedEntryPlaceholders of(
            @NotNull HomelandSecurity plugin,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull Map<String, String> resolvedActorNames
    ) {
        WantedEntryMenuSettings text = plugin.getWantedEntryMenuConfig();
        int minutesPerUntimedPoint = WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig());
        UUID caseId = entry.investigationUniqueIdentifier();
        WantedChargeLedger.ChargeOutcome outcome = WantedChargeLedger.outcomeOf(
                entry, record.getWantedLevelHistory(), record.getJailHistory());

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(entry.newWantedLevel()));
        placeholders.put("%previous_wanted_level%", String.valueOf(entry.previousWantedLevel()));
        placeholders.put("%date%", DisplayValues.since(entry.changedAtEpochMs()));
        placeholders.put("%filed%", DisplayValues.dateTime(entry.changedAtEpochMs()));
        placeholders.put("%points%", String.valueOf(entry.newWantedLevel() - entry.previousWantedLevel()));
        placeholders.put("%sentence%", DurationUtil.format(TimeUnit.MINUTES.toMillis(
                WantedChargeLedger.sentenceMinutesOf(entry, minutesPerUntimedPoint))));
        placeholders.put("%fine%", Cents.format(plugin.getPayoutService(), WantedChargeLedger.fineCentsOf(entry)));
        placeholders.put("%officer%", actor(entry.actorIdentifier(), resolvedActorNames, text));
        placeholders.put("%reason%", MiniMessageUtil.valueOr(entry.reason(), text.noReasonText()));
        placeholders.put("%investigation%", caseTitle(plugin, caseId, text));
        placeholders.put("%case_reference%", caseId == null ? text.noneText() : CaseReference.of(caseId));
        // Printed as stored: the note carries its own label, so the screen does not need to know
        // what a given kind of entry chose to record there.
        placeholders.put("%metadata%", MiniMessageUtil.valueOr(entry.metadata(), text.noneText()));

        // What the status line fills in. Blank where its outcome has nothing to say.
        WantedLevelHistoryEntryDto by = outcome.by();
        placeholders.put("%when%", outcome.atEpochMs() > 0L ? DisplayValues.since(outcome.atEpochMs()) : "");
        placeholders.put("%by%", by == null ? "" : actor(by.actorIdentifier(), resolvedActorNames, text));
        placeholders.put("%why%", by == null ? "" : MiniMessageUtil.valueOr(by.reason(), text.noReasonText()));

        String status = switch (outcome.outcome()) {
            case OUTSTANDING -> text.statusOutstandingMiniMessage();
            case SERVED -> text.statusServedMiniMessage();
            case REMOVED -> text.statusRemovedMiniMessage();
            case CLEARED -> text.statusClearedMiniMessage();
        };

        Map<String, String> fragments = new HashMap<>();
        fragments.put("%status%", status);
        return new WantedEntryPlaceholders(placeholders, fragments, outcome);
    }

    /**
     * The linked case by title while it is on file. A case that is gone says so rather than repeating
     * the reference, which the screen already shows beside it.
     */
    private static @NotNull String caseTitle(
            @NotNull HomelandSecurity plugin, @Nullable UUID caseId, @NotNull WantedEntryMenuSettings text) {
        if (caseId == null) {
            return text.noneText();
        }
        return plugin.findInvestigationManager()
                .map(manager -> manager.getInvestigation(caseId))
                .map(investigation -> InvestigationTitles.display(investigation.getTitle()))
                .orElse(text.unknownCaseText());
    }

    private static @NotNull String actor(
            @Nullable String actorIdentifier, @NotNull Map<String, String> resolvedActorNames,
            @NotNull WantedEntryMenuSettings text) {
        if (actorIdentifier == null) {
            return text.noneText();
        }
        return PlayerNames.displayActor(actorIdentifier, resolvedActorNames.get(actorIdentifier));
    }
}
