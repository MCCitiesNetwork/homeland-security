package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.SuspectDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * What the investigation has on one suspect, opened from their row in the suspect list.
 * <p>
 * Read-only, and everything it shows arrives pre-bound as config placeholders: the suspect's attacks
 * are summarised by the list before this menu is built, so nothing here has to resolve a name or walk
 * the fight while a screen is on display.
 * <p>
 * Back is {@link MenuNavigator}'s problem, which is why this screen holds the suspect and nothing
 * else. It used to carry the plugin, the case, the manager, the victim's name and the list's page
 * and page size purely so it could rebuild the list it came from.
 */
@Dialog
public class SuspectDetailMenu extends HomelandSecurityMenu<SuspectDetailMenuConfig> implements NavigableMenu {

    private final @NotNull UUID suspectUniqueIdentifier;

    public SuspectDetailMenu(
            @NotNull UUID suspectUniqueIdentifier,
            @NotNull SuspectDetailMenuConfig config
    ) {
        super(config);
        this.suspectUniqueIdentifier = suspectUniqueIdentifier;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new SuspectDetailMenu(suspectUniqueIdentifier, config);
    }

    /**
     * The suspect's head, so a detective recognises who they are looking at without reading a name.
     */
    @DialogBody(id = "suspect_head", order = 1)
    public ItemDialogBody getSuspectHead() {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        head.editMeta(meta -> {
            if (meta instanceof SkullMeta skullMeta) {
                skullMeta.setPlayerProfile(Bukkit.createProfile(suspectUniqueIdentifier));
            }
        });

        return io.papermc.paper.registry.data.dialog.body.DialogBody.item(head)
                .width(32)
                .height(32)
                .showTooltip(false)
                .build();
    }

    @DialogBody(id = "suspect_detail", order = 2)
    public PlainMessageDialogBody getSuspectDetailBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                config.getSuspectDetail(), config.getSuspectDetailWidth()
        );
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
