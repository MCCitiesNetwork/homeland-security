package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.api.gameplay.corpse.Corpse;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationCorpseClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.CorpseClueMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Detail view of a single corpse clue, opened by clicking a row in
 * {@link MurderInvestigationClueListMenu}. Title, description, owner info and the corpse head
 * display are inherited from {@link CorpseClueMenu}; this menu only adds a Back button.
 * <p>
 * Back hands off to {@link MenuNavigator} instead of rebuilding the list itself, which is why this
 * screen no longer has to be handed the plugin, the manager, the list's own config and the page it
 * was opened from - arguments that existed solely to reconstruct its parent.
 *
 * @param <CorpseType> the corpse clue being displayed
 */
@Dialog
public class InvestigationCorpseClueMenu<CorpseType extends Corpse<?>>
        extends CorpseClueMenu<CorpseType, InvestigationCorpseClueMenuConfig>
        implements NavigableMenu {

    public InvestigationCorpseClueMenu(
            @NotNull CorpseType clue,
            @NotNull InvestigationCorpseClueMenuConfig config,
            @NotNull MurderInvestigation investigation
    ) {
        super(clue, config, investigation);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new InvestigationCorpseClueMenu<>(clue, config, investigation);
    }

    @DialogButton(id = "back", order = 1)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        MenuNavigator.back(player);
    }
}
