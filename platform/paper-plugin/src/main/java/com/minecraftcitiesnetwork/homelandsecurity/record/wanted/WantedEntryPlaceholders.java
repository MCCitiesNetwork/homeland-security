package com.minecraftcitiesnetwork.homelandsecurity.record.wanted;

import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationTitles;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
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
     * The note a charge is shown with: the victim an officer named, by their name as it is now.
     * <p>
     * An account that has never joined this server has no name to find here, and neither does one
     * whose profile is not cached. Then the name it was filed with is shown, which the point keeps
     * beside the account.
     */
    private static @NotNull String note(@NotNull WantedLevelHistoryEntryDto entry, @NotNull WantedEntryMenuSettings text) {
        String template = text.victimNoteText();
        String filed = entry.metadata().orElse("");
        if (entry.victimUniqueIdentifier().isEmpty() || template.isBlank()) {
            return MiniMessageUtil.valueOr(filed, text.noneText());
        }

        String name = PlayerNames.displayName(entry.victimUniqueIdentifier().orElseThrow());
        boolean named = !name.equals(PlayerNames.unknownName()) || filed.isBlank();
        return template.replace("%victim_name%", named ? name : filed);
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
            @NotNull RecordHost plugin,
            @NotNull CriminalRecord record,
            @NotNull String playerName,
            @NotNull WantedLevelHistoryEntryDto entry,
            @NotNull Map<String, String> resolvedActorNames
    ) {
        WantedEntryMenuSettings text = plugin.wantedEntryMenuConfig();
        int minutesPerUntimedPoint = WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.jailMenuConfigProvider().jailConfirmMenuConfig());
        Optional<UUID> caseId = entry.investigationUniqueIdentifier();
        WantedChargeLedger.ChargeOutcome outcome = WantedChargeLedger.outcomeOf(
                entry, record.wantedLevelHistory(), record.jailHistory());

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(entry.newWantedLevel()));
        placeholders.put("%previous_wanted_level%", String.valueOf(entry.previousWantedLevel()));
        placeholders.put("%date%", DisplayValues.since(entry.changedAtEpochMs()));
        placeholders.put("%filed%", DisplayValues.dateTime(entry.changedAtEpochMs()));
        placeholders.put("%points%", String.valueOf(entry.newWantedLevel() - entry.previousWantedLevel()));
        placeholders.put("%sentence%", DurationUtil.format(TimeUnit.MINUTES.toMillis(
                WantedChargeLedger.sentenceMinutesOf(entry, minutesPerUntimedPoint))));
        placeholders.put("%fine%", Cents.format(plugin.payoutService(), WantedChargeLedger.fineCentsOf(entry)));
        placeholders.put("%officer%", officer(entry, resolvedActorNames, text.noneText()));
        placeholders.put("%reason%", MiniMessageUtil.valueOr(entry.reason().orElse(""), text.noReasonText()));
        placeholders.put("%investigation%", caseId.map(id -> caseTitle(plugin, id, text)).orElse(text.noneText()));
        placeholders.put("%case_reference%", caseId.map(CaseReference::label).orElse(text.noneText()));
        placeholders.put("%metadata%", note(entry, text));

        // What the status line fills in. Blank where its outcome has nothing to say.
        Optional<WantedLevelHistoryEntryDto> by = outcome.by();
        placeholders.put("%when%", outcome.atEpochMs() > 0L ? DisplayValues.since(outcome.atEpochMs()) : "");
        placeholders.put("%by%", by.map(ending -> ending.actorIdentifier().map(id -> actor(id, resolvedActorNames)).orElse(text.noneText())).orElse(""));
        placeholders.put("%why%", by.map(ending -> MiniMessageUtil.valueOr(ending.reason().orElse(""), text.noReasonText())).orElse(""));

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
            @NotNull RecordHost plugin, @NotNull UUID caseId, @NotNull WantedEntryMenuSettings text) {
        return plugin.findInvestigationManager()
                .flatMap(manager -> manager.getInvestigation(caseId))
                .map(investigation -> InvestigationTitles.display(investigation.title()))
                .orElse(text.unknownCaseText());
    }

    private static @NotNull String actor(
            @NotNull String actorIdentifier, @NotNull Map<String, String> resolvedActorNames) {
        return PlayerNames.displayActor(actorIdentifier, resolvedActorNames);
    }

    /** Who filed a charge: their name, or the none text for a charge no actor filed. */
    static @NotNull String officer(@NotNull WantedLevelHistoryEntryDto entry, @NotNull Map<String, String> resolvedActorNames,
                                   @NotNull String none) {
        return entry.actorIdentifier().map(id -> actor(id, resolvedActorNames)).orElse(none);
    }
}
