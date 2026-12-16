package com.minecraftcitiesnetwork.homelandsecurity.record.audit;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationRows;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.detail.AttackDetailMenus;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The lenses an audit menu rotates between: given the same {@link AuditContext}, each turns it
 * into a different list of rows, and every row opens an existing screen rather than reporting into
 * chat. The button cycles {@link #next()} through them.
 * <p>
 * Modular by construction: a new audit dimension is a new constant here plus its two config keys
 * (a mode-button label and a row template). The menu never changes - it renders whatever rows the
 * current filter returns and paginates them.
 */
public enum AuditFilter {

    /** The related cases; a click opens the investigation. */
    INVESTIGATION {
        @Override
        public @NotNull List<ListRow> rows(
                @NotNull RecordHost plugin,
                @NotNull AuditContext context,
                @NotNull AuditEntryMenuConfig config
        ) {
            List<ListRow> rows = new ArrayList<>();
            for (Investigation<?, ?> investigation : context.investigations()) {
                UUID caseId = investigation.uniqueIdentifier();
                rows.add(ListRow.button(
                        InvestigationRows.label(config.settings().investigationRowMiniMessage(), investigation),
                        // Pushed onto the trail the audit menu opened, so the case's Back returns
                        // to the audit list.
                        (player, _) -> CaseScreens.openById(player, plugin.investigationHost(), caseId, context.playerName(),
                                viewer -> AuditEntryMenu.mayAudit(viewer, context.record()))));
            }
            return rows;
        }

        @Override
        public @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config) {
            return config.text(config.settings().modeInvestigationLabel());
        }
    },

    /** The attacks of the related cases; a click opens the attack's detail screen. */
    ATTACK {
        @Override
        public @NotNull List<ListRow> rows(
                @NotNull RecordHost plugin,
                @NotNull AuditContext context,
                @NotNull AuditEntryMenuConfig config
        ) {
            List<ListRow> rows = new ArrayList<>();
            for (Investigation<?, ?> investigation : context.investigations()) {
                if (!(investigation instanceof MurderInvestigation murder)) {
                    continue; // only murder cases carry a fight; other case types add their own filters
                }
                rows.addAll(attackRows(plugin, murder, config));
            }
            return rows;
        }

        /** A row for each attack of the case's exchange that has a detail screen to open. */
        private @NotNull List<ListRow> attackRows(@NotNull RecordHost plugin, @NotNull MurderInvestigation murder,
                                                  @NotNull AuditEntryMenuConfig config) {
            UUID victimId = murder.victim().uniqueIdentifier();
            // Only attacks with a detail menu are listed - a row that opens nothing is a
            // dead button under a dialog.
            return CaseAttribution.attacksInvolving(murder.fight(), victimId).stream()
                    .filter(AttackDetailMenus::hasDetail)
                    .map(attack -> ListRow.button(
                            config.attackRow(attack, murder),
                            (player, _) -> AttackDetailMenus.open(plugin.investigationHost(), player, attack)))
                    .toList();
        }

        @Override
        public @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config) {
            return config.text(config.settings().modeAttackLabel());
        }
    },

    /** The custom wanted charges - manual /wanted create and admin entries; a click opens the charge. */
    CUSTOM {
        @Override
        public @NotNull List<ListRow> rows(
                @NotNull RecordHost plugin,
                @NotNull AuditContext context,
                @NotNull AuditEntryMenuConfig config
        ) {
            List<ListRow> rows = new ArrayList<>();
            for (WantedLevelHistoryEntryDto charge : context.customEntries()) {
                rows.add(ListRow.button(
                        config.customRow(charge),
                        (player, _) -> CustomChargeMenus.open(plugin, player, context.record(), context.playerName(), charge)));
            }
            return rows;
        }

        @Override
        public @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config) {
            return config.text(config.settings().modeCustomLabel());
        }
    };

    /** The rows this lens produces for the audit context. */
    public abstract @NotNull List<ListRow> rows(
            @NotNull RecordHost plugin,
            @NotNull AuditContext context,
            @NotNull AuditEntryMenuConfig config
    );

    /** The label the mode-toggle button shows while this lens is active. */
    public abstract @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config);

    /** The next lens in the rotation, wrapping around. */
    public @NotNull AuditFilter next() {
        AuditFilter[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
