package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue;

import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.OwnedClue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.OwnedClueMenuConfig;

import java.util.Map;

public abstract class OwnedClueMenu<OwnedClueType extends OwnedClue<?>,OwnedClueMenuConfigType extends OwnedClueMenuConfig> extends ClueMenu<OwnedClueType, OwnedClueMenuConfigType> {

    protected OwnedClueMenu(OwnedClueType clue, OwnedClueMenuConfigType config) {
        super(clue, config);
    }

    @DialogBody(id = "owner_info", order = 4)
    public PlainMessageDialogBody getOwnerInfo(){
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getOwnerInfo(
                Map.of() // TODO
        ));
    }
}
