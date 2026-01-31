package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;

/**
 * Base menu for investigation-related dialogs.
 * Provides common UI elements for displaying investigation information.
 *
 * @param <InvestigationType> the type of investigation being displayed
 * @param <InvestigationMenuConfigType> the configuration type for this menu
 */
public abstract class InvestigationMenu<
        InvestigationType extends Investigation<?, ?>,
        InvestigationMenuConfigType extends InvestigationMenuConfig
> extends HomelandSecurityMenu<InvestigationMenuConfigType> {

    protected final InvestigationType investigation;

    protected InvestigationMenu(InvestigationType investigation, InvestigationMenuConfigType config) {
        super(config);
        this.investigation = investigation;
    }

    @DialogBody(id = "investigation_title", order = 1)
    public PlainMessageDialogBody getInvestigationTitle() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInvestigationName(), config.getInvestigationTitleWidth());
    }

    @DialogBody(id = "investigation_description", order = 2)
    public PlainMessageDialogBody getInvestigationDescription() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInvestigationDescription(), config.getInvestigationDescriptionWidth());
    }

    @DialogBody(id = "investigation_status", order = 3)
    public PlainMessageDialogBody getInvestigationStatus() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getInvestigationStatus());
    }

    /**
     * @return the investigation being displayed in this menu
     */
    public InvestigationType getInvestigation() {
        return investigation;
    }
}

