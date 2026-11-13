package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.InvestigationStatus;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.gameplay.roles.police.PoliceRole;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseAdminMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.CaseAdminMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen.Outcome;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.investigation.CaseAdministration;
import net.democracycraft.homelandSecurity.internal.gameplay.record.CaseRecordEraser;
import net.democracycraft.homelandSecurity.internal.util.Failures;
import net.democracycraft.homelandSecurity.internal.util.PlayerTargetResolver;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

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

    private static final String STATUS_INPUT = "status";
    private static final String ADD_INPUT = "add_detective";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull Player viewer;
    private final @Nullable CaseRecordEraser eraser;

    private CaseAdminMenu(@NotNull HomelandSecurity plugin, @NotNull MurderInvestigation investigation,
                          @NotNull String victimName, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.investigation = investigation;
        this.victimName = victimName;
        this.eraser = plugin.findCaseRecordEraser().orElse(null);
    }

    /** Opens Case Admin on top of the case screen. */
    static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                     @NotNull MurderInvestigation investigation, @NotNull String victimName) {
        MenuNavigator.open(viewer, new CaseAdminMenu(plugin, investigation, victimName, viewer));
    }

    /** What {@code viewer} may do on Case Admin for {@code investigation} now. */
    static @NotNull CaseAdminAccess access(@NotNull HomelandSecurity plugin, @NotNull Player viewer,
                                           @NotNull MurderInvestigation investigation) {
        return access(plugin, viewer, investigation, plugin.findCaseRecordEraser().isPresent());
    }

    private static @NotNull CaseAdminAccess access(@NotNull HomelandSecurity plugin, @NotNull Player viewer,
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
        placeholders.put("%case_reference%", CaseReference.of(investigation.getUniqueIdentifier()));
        placeholders.put("%victim_name%", victimName);
        return placeholders;
    }

    /**
     * Where a click lands when the case has left play: on Case Admin, saying so at the top, with
     * nothing left to press. Empty while the case is still live.
     */
    static @NotNull Optional<Outcome> stale(@NotNull HomelandSecurity plugin, @NotNull Player viewer,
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
    static boolean staleClick(@NotNull HomelandSecurity plugin, @NotNull Player admin,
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
    private static @NotNull CaseAdminMenuConfig text(@NotNull HomelandSecurity plugin,
                                                     @NotNull MurderInvestigation investigation,
                                                     @NotNull String victimName) {
        return new CaseAdminMenuConfig(plugin.getInvestigationMenuConfigProvider().getCaseAdminMenuConfig(),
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
    public @NotNull Dialog render(@Nullable StatusLine status) {
        CaseAdminMenuConfig text = text();
        CaseAdminMenuSettings settings = text.settings();
        DialogStyle current = plugin.getDialogStyle();
        CaseAdminAccess access = access(plugin, viewer, investigation, eraser != null);
        Map<UUID, String> names = detectiveNames();
        List<PoliceRole> detectives = detectivesByName(names);

        List<DialogBody> body = new ArrayList<>();
        body.add(MenuDialogs.text(current, text.status(DisplayValues.statusComponent(investigation.getStatus()))));
        body.add(MenuDialogs.text(current, text.text(settings.detectivesMiniMessage(),
                Map.of("%detective_count%", String.valueOf(detectives.size())))));
        if (detectives.isEmpty()) {
            body.add(MenuDialogs.text(current, text.text(settings.noDetectivesMiniMessage())));
        }
        for (PoliceRole detective : detectives) {
            UUID id = detective.getUniqueIdentifier();
            body.add(MenuDialogs.text(current, text.text(settings.detectiveLineMiniMessage(), Map.of(
                    "%detective_name%", names.get(id),
                    "%progress%", String.valueOf(investigation.getDetectiveProgress(id))))));
        }

        List<MenuButton> buttons = new ArrayList<>();
        if (access.mayHandOutClues()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.cluesLabel(),
                    Map.of("%clue_count%", String.valueOf(CaseAdministration.itemClues(investigation).size()))),
                    null, (player, _) -> openClues(player)));
        }
        if (access.maySetProgress()) {
            for (PoliceRole detective : detectives) {
                UUID id = detective.getUniqueIdentifier();
                String name = names.get(id);
                buttons.add(MenuDialogs.button(current, ButtonRole.OPEN,
                        text.text(settings.setProgressLabel(), Map.of("%detective_name%", name)), null,
                        (player, _) -> openSetProgress(player, id, name)));
            }
        }
        if (access.mayManageDetectives()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.ACTION, text.text(settings.addDetectiveLabel()), null,
                    this::addDetective));
        }
        if (access.maySetStatus()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.SETTING, text.text(settings.saveStatusLabel()), null,
                    viewer, HomelandSecurityPermission.INVESTIGATION_STATUS::has, this::saveStatus));
        }
        if (access.mayManageDetectives()) {
            for (PoliceRole detective : detectives) {
                UUID id = detective.getUniqueIdentifier();
                String name = names.get(id);
                buttons.add(MenuDialogs.button(current, ButtonRole.IRREVERSIBLE,
                        text.text(settings.removeDetectiveLabel(), Map.of("%detective_name%", name)), null,
                        (player, _) -> openRemove(player, id, name)));
            }
        }
        if (access.mayDelete()) {
            buttons.add(MenuDialogs.button(current, ButtonRole.IRREVERSIBLE, text.text(settings.deleteLabel()), null,
                    (player, _) -> openDelete(player)));
        }

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                body,
                Arrays.asList(
                        access.maySetStatus() ? statusInput(text, current) : null,
                        access.mayManageDetectives() ? addInput(text, current) : null),
                buttons,
                MenuDialogs.backExit(current, viewer));
    }

    /** Each detective's display name, looked up once for the render. */
    private @NotNull Map<UUID, String> detectiveNames() {
        Map<UUID, String> names = new HashMap<>();
        for (PoliceRole detective : investigation.getDetectives()) {
            UUID id = detective.getUniqueIdentifier();
            names.put(id, PlayerNames.displayName(id));
        }
        return names;
    }

    private @NotNull List<PoliceRole> detectivesByName(@NotNull Map<UUID, String> names) {
        List<PoliceRole> detectives = new ArrayList<>(investigation.getDetectives());
        detectives.sort(Comparator.comparing((PoliceRole detective) ->
                names.get(detective.getUniqueIdentifier()).toLowerCase(Locale.ROOT)));
        return detectives;
    }

    private @NotNull DialogInput statusInput(@NotNull CaseAdminMenuConfig text, @NotNull DialogStyle current) {
        List<SingleOptionDialogInput.OptionEntry> options = new ArrayList<>();
        for (InvestigationStatus each : InvestigationStatus.values()) {
            options.add(SingleOptionDialogInput.OptionEntry.create(optionId(each),
                    DisplayValues.statusComponent(each), each == investigation.getStatus()));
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
        String chosen = response.getText(STATUS_INPUT);
        Optional<InvestigationStatus> newStatus = Arrays.stream(InvestigationStatus.values())
                .filter(each -> optionId(each).equals(chosen))
                .findFirst();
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
        String typed = MenuDialogs.typed(response, ADD_INPUT);
        if (typed.isEmpty()) {
            CaseAdminMenuConfig text = text();
            land(admin, StatusLine.error(text.text(text.settings().missingNameMiniMessage())));
            return;
        }
        MenuNavigator.show(plugin, admin, MenuNavigator.Placement.REPLACE, PlayerTargetResolver.resolve(plugin, typed),
                target -> {
                    Optional<Outcome> stale = stale(plugin, admin, investigation, victimName);
                    if (stale.isPresent()) {
                        return Opening.refused(stale.get().status());
                    }
                    CaseAdminMenuConfig text = text();
                    if (target == null) {
                        return Opening.refused(StatusLine.error(text.text(text.settings().playerNotFoundMiniMessage(),
                                Map.of("%typed_name%", typed))));
                    }
                    Map<String, String> named = Map.of("%detective_name%",
                            PlayerNames.displayName(target.uniqueIdentifier(), target.name()));
                    CaseAdministration.DetectiveChange change =
                            new CaseAdministration(plugin).addDetective(investigation, target.uniqueIdentifier());
                    return Opening.screen(reopen(), change == CaseAdministration.DetectiveChange.ALREADY_ON_CASE
                            ? StatusLine.error(text.text(text.settings().alreadyOnCaseMiniMessage(), named))
                            : StatusLine.ok(text.text(text.settings().detectiveAddedMiniMessage(), named)));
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
                eraser.preview(investigation).handle(PreviewRead::new), read -> {
                    if (read.failure() != null) {
                        CaseAdminMenuConfig text = text();
                        return Opening.refused(StatusLine.error(text.text(text.settings().previewFailedMiniMessage(),
                                Map.of("%error%", Failures.messageOf(read.failure())))));
                    }
                    return Opening.screen(new DeleteCaseConfirmMenu(plugin, investigation, victimName, read.preview()));
                });
    }

    /** The eraser's preview, or why it could not be worked out. */
    private record PreviewRead(@Nullable CaseRecordEraser.Preview preview, @Nullable Throwable failure) {
    }

    @Override
    public @NotNull UUID caseId() {
        return investigation.getUniqueIdentifier();
    }
}
