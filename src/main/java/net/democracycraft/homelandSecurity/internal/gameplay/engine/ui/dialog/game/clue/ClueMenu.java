package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.clue;

import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.Clue;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.clue.ClueMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;

public abstract class ClueMenu<ClueType extends Clue<?>, ClueMenuConfigType extends ClueMenuConfig> extends HomelandSecurityMenu<ClueMenuConfigType> {

    protected final ClueType clue;

    protected ClueMenu(ClueType clue, ClueMenuConfigType config) {
        super(config);
        this.clue = clue;
    }

    @DialogBody(id = "clue_title", order = 1)
    public PlainMessageDialogBody getClueTitle(){
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getClueName(), config.getClueTitleWidth());
    }

    @DialogBody(id = "clue_description", order = 3) // leave room for display at order second
    public PlainMessageDialogBody getClueDescription(){
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getClueDescription(), config.getClueDescriptionWidth());
    }

}
