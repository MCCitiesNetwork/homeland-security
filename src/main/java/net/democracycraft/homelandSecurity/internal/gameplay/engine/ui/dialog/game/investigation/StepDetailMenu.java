package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.InvestigationStep;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.step.StepInfo;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.StepDetailMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One step, in detail. The frame is this screen's config. The body is the step's own template from
 * the steps configuration, rendered with the step's {@link StepInfo}, which is how the visit step
 * shows the scene's coordinates and the analyze step the nearest scanner.
 */
public class StepDetailMenu implements SingleCaseScreen {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull InvestigationStep<MurderInvestigation> step;
    /** The screen is personal: built for one detective. */
    private final @NotNull Player detective;

    /**
     * The step's current data, asked for the first time the screen is drawn. A screen put back on the
     * trail is a new one, so it shows fresh distances.
     */
    private @Nullable Map<String, String> stepPlaceholders;
    private @Nullable ScreenText<StepDetailMenuSettings> text;

    private StepDetailMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationStep<MurderInvestigation> step,
            @NotNull Player detective
    ) {
        this.plugin = plugin;
        this.investigation = investigation;
        this.step = step;
        this.detective = detective;
    }

    /** Shows the detail for one step on top of the steps screen. */
    public static void open(
            @NotNull Player detective,
            @NotNull HomelandSecurity plugin,
            @NotNull MurderInvestigation investigation,
            @NotNull InvestigationStep<MurderInvestigation> step
    ) {
        MenuNavigator.open(detective, new StepDetailMenu(plugin, investigation, step, detective));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new StepDetailMenu(plugin, investigation, step, detective);
    }

    /** The title, bound with the case's and the step's own values, and not the step's live data. */
    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(settings(), stepBasics(CaseScreens.titlePlaceholders(investigation))).title();
    }

    private @NotNull StepDetailMenuSettings settings() {
        return plugin.getInvestigationMenuConfigProvider().getStepDetailMenuConfig();
    }

    private @NotNull Map<String, String> stepBasics(@NotNull Map<String, String> caseValues) {
        Map<String, String> values = new HashMap<>(caseValues);
        values.put("%step_name%", PlainTextComponentSerializer.plainText().serialize(step.getName()));
        values.put("%step_number%", String.valueOf(step.getOrder()));
        values.put("%total_steps%", String.valueOf(step.getTotalSteps()));
        return values;
    }

    private @NotNull Map<String, String> stepPlaceholders() {
        if (stepPlaceholders == null) {
            stepPlaceholders = step.getStepInfo(detective, investigation).placeholders();
        }
        return stepPlaceholders;
    }

    private @NotNull ScreenText<StepDetailMenuSettings> text() {
        if (text == null) {
            Map<String, String> values = stepBasics(investigation.getPlaceholders());
            values.putAll(stepPlaceholders());
            text = new ScreenText<>(settings(), values);
        }
        return text;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        ScreenText<StepDetailMenuSettings> text = text();
        DialogStyle current = plugin.getDialogStyle();
        Component info = plugin.getInvestigationStepsConfig().getStepMenuInfo(step.getStepKey(), stepPlaceholders());
        return MenuDialogs.screen(
                this, current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(MenuDialogs.text(current, step.getDescription()), MenuDialogs.text(current, info)),
                List.of(),
                List.of(),
                MenuDialogs.backExit(current, detective));
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
