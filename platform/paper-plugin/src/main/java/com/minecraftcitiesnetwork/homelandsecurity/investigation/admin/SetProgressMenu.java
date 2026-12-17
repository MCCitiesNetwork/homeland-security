package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.Parsed;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.form.TypedAmounts;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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

    private static final @NotNull String PROGRESS_INPUT = "progress";

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull InvestigationHost investigationHost;

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull UUID detective;
    private final @NotNull String detectiveName;

    /** What is in the box. A refused number shows the form again with it, so the click keeps it here first. */
    private @NotNull String typed;

    private SetProgressMenu(@NotNull InvestigationHost plugin, @NotNull MurderInvestigation investigation,
                            @NotNull String victimName, @NotNull UUID detective, @NotNull String detectiveName,
                            @NotNull String typed) {
        super(plugin);
        this.investigationHost = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.detective = detective;
        this.detectiveName = detectiveName;
        this.typed = typed;
    }

    /** Opens the form on top of Case Admin, the box holding the detective's progress now. */
    static void open(@NotNull Player viewer, @NotNull InvestigationHost plugin,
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
        return new ScreenText<>(investigationHost.investigationMenuConfigProvider().setProgressMenuConfig(), placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new SetProgressMenu(investigationHost, investigation, victimName, detective, detectiveName, typed);
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        ScreenText<SetProgressMenuSettings> text = text();
        return List.of(MenuDialogs.text(style, text.text(text.settings().progressLine())));
    }

    @Override
    protected @NotNull List<? extends DialogInput> inputs(@NotNull DialogStyle style) {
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
        return CaseAdminMenu.access(investigationHost, player, investigation).adminTools();
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player admin,
                                                                @NotNull DialogResponseView response) {
        Optional<Outcome> stale = CaseAdminMenu.stale(investigationHost, admin, investigation, victimName);
        if (stale.isPresent()) {
            return stale.get().now();
        }
        ScreenText<SetProgressMenuSettings> text = text();
        SetProgressMenuSettings settings = text.settings();
        String read = MenuDialogs.typed(response, PROGRESS_INPUT, TypedAmounts.WHOLE_NUMBER_READ_LENGTH);
        // The box holds nine digits, so a tenth, which only a modified client sends, is refused and not shown back.
        typed = read.length() > TypedAmounts.MAX_WHOLE_NUMBER_DIGITS ? "" : read;
        Outcome outcome = switch (TypedAmounts.wholeNumber(read)) {
            case Parsed.Refused<Integer> _ -> Outcome.refused(StatusLine.error(text.text(settings.refusedStatus())));
            case Parsed.Ok<Integer>(Integer progress) -> {
                CaseAdministration.ProgressChange change =
                        new CaseAdministration(investigationHost).setProgress(investigation, detective, progress);
                yield Outcome.onto(change.onCase()
                        ? StatusLine.ok(text.text(settings.updatedResult(), Map.of(
                                "%from%", String.valueOf(change.from()),
                                "%to%", String.valueOf(change.to()))))
                        : StatusLine.error(text.text(settings.notOnCaseStatus())),
                        CaseAdminMenu.class::isInstance);
            }
        };
        return outcome.now();
    }
}
