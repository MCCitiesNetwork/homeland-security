package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.AttackDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.fight.FightDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListPage;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListRow;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.list.ListView;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.attribution.CaseAttribution;

/**
 * The attack log of a case: every hit with the victim on either end, each opening the hit.
 */
public class AttackListMenu extends ListScreen<AttackDto> implements SingleCaseScreen {

    private final @NotNull InvestigationHost plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull FightDto fight;
    private final @NotNull List<AttackDto> attacks;

    private @Nullable ScreenText<AttackListMenuSettings> text;

    public AttackListMenu(
            @NotNull InvestigationHost plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull Player viewer,
            @NotNull ListView view
    ) {
        super(plugin::dialogStyle, viewer, view);
        this.plugin = plugin;
        this.investigation = investigation;
        this.fight = investigation.fight();
        // The exchange that killed this victim, not the whole fight. A fight can have swept up a
        // quarrel that was merely happening nearby, and a log that shows a detective two strangers
        // trading blows reads as evidence about this death.
        this.attacks = CaseAttribution.attacksInvolving(fight, investigation.victim().uniqueIdentifier());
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
        return plugin.investigationMenuConfigProvider().attackListMenuConfig();
    }

    @Override
    protected @NotNull ScreenText<AttackListMenuSettings> text() {
        if (text == null) {
            text = new ScreenText<>(settings(), Map.of(
                    "%case_reference%", CaseReference.of(investigation.uniqueIdentifier()),
                    "%fight_id%", CaseReference.of(fight.fightUniqueIdentifier()),
                    "%attack_count%", String.valueOf(attacks.size()),
                    "%investigation_title%",
                    PlainTextComponentSerializer.plainText().serialize(investigation.title())));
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
    protected @NotNull Optional<Component> countLine(@NotNull ListPage<AttackDto> page) {
        return Optional.of(text().text(text().settings().countMiniMessage()));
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
        return investigation.uniqueIdentifier();
    }
}
