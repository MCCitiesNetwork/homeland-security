package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.InvestigationRows;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AuditEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.AttackDetailMenus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation.InvestigationScreens;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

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
        public @NotNull List<AuditRow> rows(
                @NotNull HomelandSecurity plugin,
                @NotNull AuditContext context,
                @NotNull AuditEntryMenuConfig config
        ) {
            List<AuditRow> rows = new ArrayList<>();
            for (Investigation<?, ?> investigation : context.investigations()) {
                rows.add(new AuditRow(
                        InvestigationRows.label(config.getInvestigationRowMiniMessage(), investigation),
                        config.getRowWidth(),
                        // Pushed onto the trail the audit menu opened, so the case's Back returns
                        // to the audit list.
                        player -> InvestigationScreens.open(player, plugin, investigation, false)));
            }
            return rows;
        }

        @Override
        public @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config) {
            return config.getModeInvestigationLabel();
        }
    },

    /** The attacks of the related cases; a click opens the attack's detail screen. */
    ATTACK {
        @Override
        public @NotNull List<AuditRow> rows(
                @NotNull HomelandSecurity plugin,
                @NotNull AuditContext context,
                @NotNull AuditEntryMenuConfig config
        ) {
            List<AuditRow> rows = new ArrayList<>();
            for (Investigation<?, ?> investigation : context.investigations()) {
                if (!(investigation instanceof MurderInvestigation murder)) {
                    continue; // only murder cases carry a fight; other case types add their own filters
                }
                var victimId = murder.getVictim().getUniqueIdentifier();
                for (AttackDto attack : CaseAttribution.attacksInvolving(murder.getFight(), victimId)) {
                    // Only attacks with a detail menu are listed - a row that opens nothing is a
                    // dead button under a dialog.
                    if (!AttackDetailMenus.hasDetail(attack)) {
                        continue;
                    }
                    rows.add(new AuditRow(
                            config.getAttackRow(attack, murder),
                            config.getRowWidth(),
                            player -> AttackDetailMenus.open(plugin, player, attack)));
                }
            }
            return rows;
        }

        @Override
        public @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config) {
            return config.getModeAttackLabel();
        }
    },

    /** The custom wanted charges - manual /wanted create and admin entries; a click opens the charge. */
    CUSTOM {
        @Override
        public @NotNull List<AuditRow> rows(
                @NotNull HomelandSecurity plugin,
                @NotNull AuditContext context,
                @NotNull AuditEntryMenuConfig config
        ) {
            List<AuditRow> rows = new ArrayList<>();
            for (WantedLevelHistoryEntryDto charge : context.customEntries()) {
                rows.add(new AuditRow(
                        config.getCustomRow(charge),
                        config.getRowWidth(),
                        player -> CustomChargeMenus.open(plugin, player, context.record(), context.playerName(), charge)));
            }
            return rows;
        }

        @Override
        public @NotNull Component modeButtonLabel(@NotNull AuditEntryMenuConfig config) {
            return config.getModeCustomLabel();
        }
    };

    /** The rows this lens produces for the audit context. */
    public abstract @NotNull List<AuditRow> rows(
            @NotNull HomelandSecurity plugin,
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
