package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.StepInfo;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.StepDetailMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * One step, in detail. The modular screen of the step system: the frame (title, widths, back) is
 * this menu's config, but the info body is the step's own template from the steps configuration,
 * rendered with the step's {@link StepInfo} - which is how the visit step shows the scene's
 * coordinates and the analyze step the nearest scanner, without this class knowing either exists.
 */
@Dialog
public class StepDetailMenu extends HomelandSecurityMenu<StepDetailMenuConfig> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull InvestigationManager investigationManager;
    private final @NotNull String victimName;
    private final @NotNull InvestigationStep<MurderInvestigation> step;

    /** The screen is personal - built for one detective, like the investigation menu itself. */
    private final @NotNull Player detective;

    private StepDetailMenu(
            @NotNull StepDetailMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            @NotNull InvestigationStep<MurderInvestigation> step,
            @NotNull Player detective
    ) {
        super(config);
        this.plugin = plugin;
        this.investigation = investigation;
        this.investigationManager = investigationManager;
        this.victimName = victimName;
        this.step = step;
        this.detective = detective;
    }

    /**
     * Builds and shows the detail for one step. The step's info is computed here, once, and bound
     * into the config as placeholders - the dialog renders synchronously from then on.
     */
    public static void open(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationManager investigationManager,
            @NotNull String victimName,
            @NotNull InvestigationStep<MurderInvestigation> step
    ) {
        StepInfo info = step.getStepInfo(detective, investigation);

        StepDetailMenuConfig config = new StepDetailMenuConfig(
                plugin.getInvestigationMenuConfigProvider().getStepDetailMenuConfig(),
                info.placeholders()
        );

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(
                new StepDetailMenu(config, plugin, investigation, investigationManager, victimName, step, detective));

        if (dialog != null) {
            detective.showDialog(dialog);
        }
    }

    @DialogBody(id = "step_description", order = 1)
    public PlainMessageDialogBody getStepDescription() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(step.getDescription(), config.getDescriptionWidth());
    }

    /**
     * The modular part: the step's own info template, filled with its current data. Recomputed on
     * every render for the detective the screen belongs to, so a reopened screen shows fresh
     * distances.
     */
    @DialogBody(id = "step_info", order = 2)
    public PlainMessageDialogBody getStepInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                plugin.getInvestigationStepsConfig().getStepMenuInfo(
                        step.getStepKey(),
                        step.getStepInfo(detective, investigation).placeholders()),
                config.getInfoWidth()
        );
    }

    @DialogButton(id = "back", order = 1)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton())
                .width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player detective)) return;
        InvestigationStepsMenu.open(detective, plugin, investigation, investigationManager, victimName);
    }
}
