package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.damage.AttackDto;
import net.democracycraft.homelandSecurity.api.data.damage.FightDto;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.AttackListMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListPage;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAttribution;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The attack log of a case: every hit with the victim on either end, each opening the hit.
 */
public class AttackListMenu extends ListScreen<AttackDto> implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull FightDto fight;
    private final @NotNull List<AttackDto> attacks;

    private @Nullable ScreenText<AttackListMenuSettings> text;

    public AttackListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull Player viewer,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.fight = investigation.getFight();
        // The exchange that killed this victim, not the whole fight. A fight can have swept up a
        // quarrel that was merely happening nearby, and a log that shows a detective two strangers
        // trading blows reads as evidence about this death.
        this.attacks = CaseAttribution.attacksInvolving(fight, investigation.getVictim().getUniqueIdentifier());
    }

    /**
     * This same list at another view, rebuilt against the fight as it stands now. Paging and coming
     * back from an attack both go through here.
     */
    @Override
    protected @NotNull ListScreen<AttackDto> at(@NotNull ListView view) {
        return new AttackListMenu(plugin, investigation, viewer, view);
    }

    @Override
    protected @NotNull Collection<AttackDto> items() {
        return attacks;
    }

    private @NotNull AttackListMenuSettings settings() {
        return plugin.getInvestigationMenuConfigProvider().getAttackListMenuConfig();
    }

    @Override
    protected @NotNull ScreenText<AttackListMenuSettings> text() {
        if (text == null) {
            text = new ScreenText<>(settings(), Map.of(
                    "%case_reference%", CaseReference.of(investigation.getUniqueIdentifier()),
                    "%fight_id%", CaseReference.of(fight.getFightUniqueIdentifier()),
                    "%attack_count%", String.valueOf(attacks.size()),
                    "%investigation_title%",
                    PlainTextComponentSerializer.plainText().serialize(investigation.getTitle())));
        }
        return text;
    }

    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(settings(), CaseScreens.titlePlaceholders(investigation)).title();
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text().text(text().settings().noAttacksMiniMessage());
    }

    @Override
    protected @Nullable Component countLine(@NotNull ListPage<AttackDto> page) {
        return text().text(text().settings().countMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull AttackDto attack) {
        Component label = text().text(
                MiniMessageUtil.composeTemplate(text().settings().attackEntryMiniMessage(),
                        AttackDetailMenus.attackBadges(attack)),
                AttackDetailMenus.attackPlaceholders(attack));
        // A hit with no detail screen would be a button that does nothing.
        if (!AttackDetailMenus.hasDetail(attack)) {
            return ListRow.text(label);
        }
        // Shared with the audit menu, so both open the same attack detail screen.
        return ListRow.button(label, (player, _) -> AttackDetailMenus.open(plugin, player, attack));
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
