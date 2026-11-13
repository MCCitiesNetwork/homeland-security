package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.SetProgressMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.Parsed;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.form.TypedAmounts;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAdministration;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Sets one detective's progress points on a case, as
 * {@code /hs admin investigation progress <case> <player> set <amount>} does. A box that is not a
 * whole number of 0 or more shows the form again, with what was typed and a red line. Once set, the
 * player lands on Case Admin with the change at the top.
 */
public class SetProgressMenu extends ConfirmScreen {

    private static final String PROGRESS_INPUT = "progress";

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull UUID detective;
    private final @NotNull String detectiveName;

    /** What is in the box. A refused number shows the form again with it, so the click keeps it here first. */
    private @NotNull String typed;

    private SetProgressMenu(@NotNull HomelandSecurity plugin, @NotNull MurderInvestigation investigation,
                            @NotNull String victimName, @NotNull UUID detective, @NotNull String detectiveName,
                            @NotNull String typed) {
        super(plugin);
        this.investigation = investigation;
        this.victimName = victimName;
        this.detective = detective;
        this.detectiveName = detectiveName;
        this.typed = typed;
    }

    /** Opens the form on top of Case Admin, the box holding the detective's progress now. */
    static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                     @NotNull MurderInvestigation investigation, @NotNull String victimName,
                     @NotNull UUID detective, @NotNull String detectiveName) {
        MenuNavigator.open(viewer, new SetProgressMenu(plugin, investigation, victimName, detective, detectiveName,
                String.valueOf(investigation.getDetectiveProgress(detective))));
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings and the progress moves. */
    @Override
    protected @NotNull ScreenText<SetProgressMenuSettings> text() {
        Map<String, String> placeholders = CaseAdminMenu.placeholders(investigation, victimName);
        placeholders.put("%detective_name%", detectiveName);
        placeholders.put("%progress%", String.valueOf(investigation.getDetectiveProgress(detective)));
        return new ScreenText<>(plugin.getInvestigationMenuConfigProvider().getSetProgressMenuConfig(), placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new SetProgressMenu(plugin, investigation, victimName, detective, detectiveName, typed);
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        ScreenText<SetProgressMenuSettings> text = text();
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())));
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        ScreenText<SetProgressMenuSettings> text = text();
        return List.of(MenuDialogs.textBox(style, PROGRESS_INPUT,
                text.text(text.settings().progressInputLabel()), typed, TypedAmounts.MAX_WHOLE_NUMBER_DIGITS));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        ScreenText<SetProgressMenuSettings> text = text();
        return text.text(text.settings().confirmLabel());
    }

    /** Lost the admin node while the screen sat open: the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return CaseAdminMenu.access(plugin, player, investigation).adminTools();
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player admin,
                                                                @NotNull DialogResponseView response) {
        Optional<Outcome> stale = CaseAdminMenu.stale(plugin, admin, investigation, victimName);
        if (stale.isPresent()) {
            return stale.get().now();
        }
        ScreenText<SetProgressMenuSettings> text = text();
        SetProgressMenuSettings settings = text.settings();
        String box = response.getText(PROGRESS_INPUT);
        typed = box == null ? "" : box;
        Outcome outcome = switch (TypedAmounts.wholeNumber(typed)) {
            case Parsed.Refused<Integer> _ -> Outcome.refused(StatusLine.error(text.text(settings.refusedStatus())));
            case Parsed.Ok<Integer>(Integer progress) -> {
                CaseAdministration.ProgressChange change =
                        new CaseAdministration(plugin).setProgress(investigation, detective, progress);
                yield Outcome.onto(change.onCase()
                        ? StatusLine.ok(text.text(settings.updatedStatus(), Map.of(
                                "%from%", String.valueOf(change.from()),
                                "%to%", String.valueOf(change.to()))))
                        : StatusLine.error(text.text(settings.notOnCaseStatus())),
                        CaseAdminMenu.class::isInstance);
            }
        };
        return outcome.now();
    }
}
