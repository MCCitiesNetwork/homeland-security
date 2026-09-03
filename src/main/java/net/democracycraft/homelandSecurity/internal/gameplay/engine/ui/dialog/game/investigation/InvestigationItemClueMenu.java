package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationItemClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue.ItemClueMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Detail view of a single item clue, opened by clicking a row in
 * {@link MurderInvestigationClueListMenu}. Title, description, owner info and the item display are
 * inherited from {@link ItemClueMenu}; this menu only adds a Back button.
 * <p>
 * Back hands off to {@link MenuNavigator} instead of rebuilding the list itself, which is why this
 * screen no longer has to be handed the plugin, the case, the manager, the list's own config and
 * the page it was opened from - five arguments that existed solely to reconstruct its parent.
 */
@Dialog
public class InvestigationItemClueMenu extends ItemClueMenu<ItemClue, InvestigationItemClueMenuConfig>
        implements NavigableMenu {

    public InvestigationItemClueMenu(
            @NotNull ItemClue clue,
            @NotNull InvestigationItemClueMenuConfig config
    ) {
        super(clue, config);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new InvestigationItemClueMenu(clue, config);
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
