package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.record.WantedLevelHistoryEntryDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.InvestigationTitles;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditSource;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * The text of the audit entry menu: the list an officer opens off a jail or wanted entry to see the
 * cases it answers for, and their attacks, with a button that rotates between the two.
 * <p>
 * Adding an audit filter means adding a mode-button label and a row template to the settings, next to
 * the ones there - the menu itself needs no change.
 * <p>
 * Screen-wide placeholders: {@code %player_name%}.
 */
public class AuditEntryMenuConfig extends ScreenText<AuditEntryMenuSettings> {

    public AuditEntryMenuConfig(@NotNull AuditEntryMenuSettings settings, @NotNull Map<String, String> placeholders) {
        super(settings, placeholders);
    }

    /** The entry the audit was opened from, as the title's subject. */
    public @NotNull Component sourceSubject(@NotNull AuditSource source) {
        return text(switch (source.kind()) {
            case WANTED -> settings().titleSubject();
            case JAIL -> settings().jailTitleSubject();
        }, source.values());
    }

    /** One custom wanted charge row, its reason and worth bound as literal values. */
    public @NotNull Component customRow(@NotNull WantedLevelHistoryEntryDto charge) {
        Map<String, String> values = new HashMap<>();
        values.put("%reason%", MiniMessageUtil.valueOr(
                charge.reason() == null || charge.reason().isBlank() ? null : charge.reason(),
                settings().noReasonText()));
        values.put("%points%", String.valueOf(charge.newWantedLevel() - charge.previousWantedLevel()));
        values.put("%date%", DisplayValues.since(charge.changedAtEpochMs()));
        return text(settings().customRowMiniMessage(), values);
    }

    /** One attack row, its case name and the attack's facts bound as literal values. */
    public @NotNull Component attackRow(@NotNull AttackDto attack, @NotNull MurderInvestigation investigation) {
        Map<String, String> values = new HashMap<>();
        values.put("%title%", InvestigationTitles.display(investigation.getTitle()));
        values.put("%damage%", String.format("%.1f", attack.getDamage()));
        values.put("%attack_type%", attack.getClass().getSimpleName());
        return text(settings().attackRowMiniMessage(), values);
    }
}
