package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.role.police.PoliceRole;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.SingleCaseScreen;
import com.minecraftcitiesnetwork.homelandsecurity.profile.PlayerTargetResolver;
import com.minecraftcitiesnetwork.homelandsecurity.record.CaseRecordEraser;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Case Admin: the staff tools for one case, opened from the case screen. It does what
 * {@code /hs admin investigation} does, through {@link CaseAdministration}: set the status, add and
 * remove detectives, show each detective's progress, and delete the case.
 * <p>
 * Every handler asks again whether the case is still in play, since it can change while the screen
 * sits open; who may use the screen and each node-gated button is the engine's to ask. A result lands
 * back here with a status line at the top.
 */
public class CaseAdminMenu implements SingleCaseScreen {

    private static final @NotNull String STATUS_INPUT = "status";
    private static final @NotNull String ADD_INPUT = "add_detective";

    private final @NotNull InvestigationHost plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull Player viewer;
    private final @Nullable CaseRecordEraser eraser;

    private CaseAdminMenu(@NotNull InvestigationHost plugin, @NotNull MurderInvestigation investigation,
                          @NotNull String victimName, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.investigation = investigation;
        this.victimName = victimName;
        this.eraser = plugin.findCaseRecordEraser().orElse(null);
    }

    /** Opens Case Admin on top of the case screen. */
    public static void open(@NotNull Player viewer, @NotNull InvestigationHost plugin,
                     @NotNull MurderInvestigation investigation, @NotNull String victimName) {
        MenuNavigator.open(viewer, new CaseAdminMenu(plugin, investigation, victimName, viewer));
    }

    /** What {@code viewer} may do on Case Admin for {@code investigation} now. */
    public static @NotNull CaseAdminAccess access(@NotNull InvestigationHost plugin, @NotNull Player viewer,
                                           @NotNull MurderInvestigation investigation) {
        return access(plugin, viewer, investigation, plugin.findCaseRecordEraser().isPresent());
    }

    private static @NotNull CaseAdminAccess access(@NotNull InvestigationHost plugin, @NotNull Player viewer,
                                                   @NotNull MurderInvestigation investigation,
                                                   boolean eraserReady) {
        return new CaseAdminAccess(
                HomelandSecurityPermission.ADMIN_TOOLS.has(viewer),
                HomelandSecurityPermission.INVESTIGATION_STATUS.has(viewer),
                plugin.findInvestigationManager()
                        .map(cases -> InvestigationScreens.mayChange(false, cases, investigation))
                        .orElse(false),
                eraserReady);
    }

    /** The case's reference and victim, which every Case Admin screen's text takes. */
    static @NotNull Map<String, String> placeholders(@NotNull MurderInvestigation investigation,
                                                     @NotNull String victimName) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%case_reference%", CaseReference.of(investigation.uniqueIdentifier()));
        placeholders.put("%victim_name%", victimName);
        return placeholders;
    }

    /**
     * Where a click lands when the case has left play: on Case Admin, saying so at the top, with
     * nothing left to press. Empty while the case is still live.
     */
    static @NotNull Optional<Outcome> stale(@NotNull InvestigationHost plugin, @NotNull Player viewer,
                                            @NotNull MurderInvestigation investigation, @NotNull String victimName) {
        if (access(plugin, viewer, investigation).caseLive()) {
            return Optional.empty();
        }
        CaseAdminMenuConfig text = text(plugin, investigation, victimName);
        return Optional.of(Outcome.error(text.text(text.settings().caseGoneMiniMessage()),
                CaseAdminMenu.class));
    }

    /**
     * Ends a click on a Case Admin screen that is not a confirmation when the case has left play: Case
     * Admin says so at the top. Who may click is the screen's {@code permitted}.
     *
     * @return true when the click was refused
     */
    static boolean staleClick(@NotNull InvestigationHost plugin, @NotNull Player admin,
                              @NotNull MurderInvestigation investigation, @NotNull String victimName) {
        Optional<Outcome> stale = stale(plugin, admin, investigation, victimName);
        stale.ifPresent(outcome -> MenuNavigator.completeOnto(admin, outcome.status(), outcome.match()));
        return stale.isPresent();
    }

    /** Lost the admin node while the screen sat open: the dialog closes. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return access(plugin, player, investigation).adminTools();
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    private static @NotNull CaseAdminMenuConfig text(@NotNull InvestigationHost plugin,
                                                     @NotNull MurderInvestigation investigation,
                                                     @NotNull String victimName) {
        return new CaseAdminMenuConfig(plugin.investigationMenuConfigProvider().caseAdminMenuConfig(),
                placeholders(investigation, victimName));
    }

    private @NotNull CaseAdminMenuConfig text() {
        return text(plugin, investigation, victimName);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new CaseAdminMenu(plugin, investigation, victimName, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text().title();
    }

    /** The inputs and buttons depend on what the viewer may do. */
    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        CaseAdminMenuConfig text = text();
        DialogStyle current = plugin.dialogStyle();
        CaseAdminAccess access = access(plugin, viewer, investigation, eraser != null);
        Map<UUID, String> names = detectiveNames();
        List<PoliceRole> detectives = detectivesByName(names);

        List<DialogBody> body = body(text, current, names, detectives);
        List<MenuButton> buttons = buttons(text, current, access, names, detectives);

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                body,
                List.of(
                        access.maySetStatus() ? statusInput(text, current) : MenuDialogs.noInput(),
                        access.mayManageDetectives() ? addInput(text, current) : MenuDialogs.noInput()),
                buttons,
                MenuDialogs.backExit(current, viewer));
    }

    /** The status, the detective count and a line for each detective with their progress. */
    private @NotNull List<DialogBody> body(@NotNull CaseAdminMenuConfig text, @NotNull DialogStyle current,
                                           @NotNull Map<UUID, String> names, @NotNull List<PoliceRole> detectives) {
        CaseAdminMenuSettings settings = text.settings();
        List<DialogBody> body = new ArrayList<>();
        body.add(MenuDialogs.text(current, text.status(DisplayValues.statusComponent(investigation.status()))));
        body.add(MenuDialogs.text(current, text.text(settings.detectivesMiniMessage(),
                Map.of("%detective_count%", String.valueOf(detectives.size())))));
        if (detectives.isEmpty()) {
            body.add(MenuDialogs.text(current, text.text(settings.noDetectivesMiniMessage())));
        }
        for (PoliceRole detective : detectives) {
            UUID id = detective.uniqueIdentifier();
            body.add(MenuDialogs.text(current, text.text(settings.detectiveLineMiniMessage(), Map.of(
                    "%detective_name%", names.get(id),
                    "%progress%", String.valueOf(investigation.getDetectiveProgress(id))))));
        }
        return body;
    }

    /**
     * What this viewer may do to the case, in the shared order: the screens to open, the actions, the
     * setting, then what cannot be undone.
     */
    private @NotNull List<MenuButton> buttons(@NotNull CaseAdminMenuConfig text, @NotNull DialogStyle current,
                                              @NotNull CaseAdminAccess access, @NotNull Map<UUID, String> names,
                                              @NotNull List<PoliceRole> detectives) {
        CaseAdminMenuSettings settings = text.settings();
        List<MenuButton> buttons = new ArrayList<>();
        if (access.mayHandOutClues()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.cluesLabel(),
                    Map.of("%clue_count%", String.valueOf(CaseAdministration.itemClues(investigation).size()))),
                    (player, _) -> openClues(player)));
        }
        if (access.maySetProgress()) {
            buttons.addAll(perDetective(detectives, names, (id, name) -> MenuDialogs.button(current, ButtonRole.OPEN,
                    text.text(settings.setProgressLabel(), Map.of("%detective_name%", name)),
                    (player, _) -> openSetProgress(player, id, name))));
        }
        if (access.mayManageDetectives()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.ACTION, text.text(settings.addDetectiveLabel()),
                    this::addDetective));
        }
        if (access.maySetStatus()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.SETTING, text.text(settings.saveStatusLabel()),
                    viewer, HomelandSecurityPermission.INVESTIGATION_STATUS::has, this::saveStatus));
        }
        if (access.mayManageDetectives()) {
            buttons.addAll(perDetective(detectives, names, (id, name) -> MenuDialogs.button(current, ButtonRole.IRREVERSIBLE,
                    text.text(settings.removeDetectiveLabel(), Map.of("%detective_name%", name)),
                    (player, _) -> openRemove(player, id, name))));
        }
        if (access.mayDelete()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.IRREVERSIBLE, text.text(settings.deleteLabel()),
                    (player, _) -> openDelete(player)));
        }
        return buttons;
    }

    /** One button for each detective, in the list's order, from their id and name. */
    private static @NotNull List<MenuButton> perDetective(@NotNull List<PoliceRole> detectives, @NotNull Map<UUID, String> names,
                                                          @NotNull BiFunction<UUID, String, MenuButton> button) {
        return detectives.stream()
                .map(PoliceRole::uniqueIdentifier)
                .map(id -> button.apply(id, nameOf(names, id)))
                .toList();
    }

    /** Each detective's display name, looked up once for the render. */
    private @NotNull Map<UUID, String> detectiveNames() {
        Map<UUID, String> names = new HashMap<>();
        for (PoliceRole detective : investigation.detectives()) {
            UUID id = detective.uniqueIdentifier();
            names.put(id, PlayerNames.displayName(id));
        }
        return names;
    }

    private static @NotNull String nameOf(@NotNull Map<UUID, String> names, @NotNull UUID id) {
        return Objects.requireNonNull(names.get(id), "Every detective's name was looked up.");
    }

    private @NotNull List<PoliceRole> detectivesByName(@NotNull Map<UUID, String> names) {
        List<PoliceRole> detectives = new ArrayList<>(investigation.detectives());
        detectives.sort(Comparator.comparing((PoliceRole detective) ->
                nameOf(names, detective.uniqueIdentifier()).toLowerCase(Locale.ROOT)));
        return detectives;
    }

    private @NotNull DialogInput statusInput(@NotNull CaseAdminMenuConfig text, @NotNull DialogStyle current) {
        List<SingleOptionDialogInput.OptionEntry> options = new ArrayList<>();
        for (InvestigationStatus each : InvestigationStatus.values()) {
            options.add(SingleOptionDialogInput.OptionEntry.create(optionId(each),
                    DisplayValues.statusComponent(each), each == investigation.status()));
        }
        return DialogInput.singleOption(STATUS_INPUT, current.bodyWidth(), options,
                text.text(text.settings().statusInputLabel()), true);
    }

    private @NotNull DialogInput addInput(@NotNull CaseAdminMenuConfig text, @NotNull DialogStyle current) {
        return MenuDialogs.textBox(current, ADD_INPUT, text.text(text.settings().addDetectiveInputLabel()),
                "", text.settings().addDetectiveInputMaxLength());
    }

    private static @NotNull String optionId(@NotNull InvestigationStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    private void land(@NotNull Player admin, @NotNull StatusLine line) {
        MenuNavigator.completeOnto(admin, line, CaseAdminMenu.class::isInstance);
    }

    /** Sets the chosen status, as {@code /hs admin investigation status} does. */
    private void saveStatus(@NotNull Player admin, @NotNull DialogResponseView response) {
        if (staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        Optional<InvestigationStatus> newStatus = MenuDialogs.chosen(response, STATUS_INPUT,
                List.of(InvestigationStatus.values()), CaseAdminMenu::optionId);
        if (newStatus.isEmpty()) {
            MenuNavigator.refresh(admin);
            return;
        }
        new CaseAdministration(plugin).setStatus(investigation, newStatus.get());
        land(admin, StatusLine.ok(text().statusSaved(DisplayValues.statusComponent(newStatus.get()))));
    }

    /**
     * Adds the typed player as a detective, as {@code /hs admin investigation detective add} does.
     * The name is looked up off the main thread, so the case is checked again once it is back; Case
     * Admin shown again asks who may see it.
     */
    private void addDetective(@NotNull Player admin, @NotNull DialogResponseView response) {
        if (staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        String typed = MenuDialogs.typed(response, ADD_INPUT, text().settings().addDetectiveInputMaxLength());
        if (typed.isEmpty()) {
            CaseAdminMenuConfig text = text();
            land(admin, StatusLine.error(text.text(text.settings().missingNameMiniMessage())));
            return;
        }
        MenuNavigator.show(plugin, admin, MenuNavigator.Placement.REPLACE,
                PlayerTargetResolver.resolve(plugin::accountLookups, plugin::homelandDatabase, typed),
                target -> {
                    Optional<Outcome> stale = stale(plugin, admin, investigation, victimName);
                    if (stale.isPresent()) {
                        return Opening.refused(stale.get().status());
                    }
                    CaseAdminMenuConfig text = text();
                    return target.map(found -> {
                        Map<String, String> named = Map.of("%detective_name%",
                                PlayerNames.displayName(found.uniqueIdentifier(), found.name()));
                        CaseAdministration.DetectiveChange change =
                                new CaseAdministration(plugin).addDetective(investigation, found.uniqueIdentifier());
                        return Opening.screen(reopen(), change == CaseAdministration.DetectiveChange.ALREADY_ON_CASE
                                ? StatusLine.error(text.text(text.settings().alreadyOnCaseMiniMessage(), named))
                                : StatusLine.ok(text.text(text.settings().detectiveAddedMiniMessage(), named)));
                    }).orElseGet(() -> Opening.refused(StatusLine.error(text.text(
                            text.settings().playerNotFoundMiniMessage(), Map.of("%typed_name%", typed)))));
                });
    }

    private void openClues(@NotNull Player admin) {
        if (staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        CaseAdminCluesMenu.open(admin, plugin, investigation, victimName);
    }

    private void openSetProgress(@NotNull Player admin, @NotNull UUID detective, @NotNull String detectiveName) {
        if (staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        if (!investigation.isDetective(detective)) {
            MenuNavigator.refresh(admin);
            return;
        }
        SetProgressMenu.open(admin, plugin, investigation, victimName, detective, detectiveName);
    }

    private void openRemove(@NotNull Player admin, @NotNull UUID detective, @NotNull String detectiveName) {
        if (staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        MenuNavigator.open(admin, new RemoveDetectiveConfirmMenu(plugin, investigation, victimName, detective,
                detectiveName));
    }

    /**
     * Works out what deleting takes off the records, the preview {@code /hs admin investigation delete}
     * prints, then opens the confirmation. The preview reads the records off the main thread.
     */
    private void openDelete(@NotNull Player admin) {
        if (staleClick(plugin, admin, investigation, victimName)) {
            return;
        }
        if (eraser == null) {
            MenuNavigator.refresh(admin);
            return;
        }
        MenuNavigator.show(plugin, admin, MenuNavigator.Placement.ON_TOP,
                eraser.preview(investigation).<PreviewRead>handle((preview, failure) -> failure == null
                        ? new Previewed(preview) : new PreviewFailed(failure)), read -> switch (read) {
                    case PreviewFailed failed -> {
                        CaseAdminMenuConfig text = text();
                        yield Opening.refused(StatusLine.error(text.text(text.settings().previewFailedMiniMessage(),
                                Map.of("%error%", Failures.messageOf(failed.failure())))));
                    }
                    case Previewed previewed ->
                            Opening.screen(new DeleteCaseConfirmMenu(plugin, investigation, victimName, previewed.preview()));
                });
    }

    /** The eraser's preview, or why it could not be worked out. */
    private sealed interface PreviewRead permits Previewed, PreviewFailed {
    }

    /** The eraser worked the preview out. */
    private record Previewed(@NotNull CaseRecordEraser.Preview preview) implements PreviewRead {
    }

    /** The preview could not be worked out. */
    private record PreviewFailed(@NotNull Throwable failure) implements PreviewRead {
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.uniqueIdentifier();
    }
}
