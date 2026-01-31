package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue;

import io.papermc.paper.registry.data.dialog.body.ItemDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.ItemClueMenuConfig;

public abstract class ItemClueMenu<ItemClueType extends ItemClue, ItemClueMenuConfigType extends ItemClueMenuConfig> extends OwnedClueMenu<ItemClueType, ItemClueMenuConfigType> {

    public ItemClueMenu(ItemClueType clue, ItemClueMenuConfigType config) {
        super(clue, config);
    }

    @DialogBody(id = "item_clue_display", order = 2)
    public ItemDialogBody getItemClueDisplay() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .item(clue.getItem())
                .height(config.itemClueDisplayHeight())
                .width(config.itemClueDisplayWidth())
                .showDecorations(true)
                .showTooltip(true)
                .build();
    }
}
