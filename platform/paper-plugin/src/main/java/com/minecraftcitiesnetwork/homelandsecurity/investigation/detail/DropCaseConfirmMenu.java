package com.minecraftcitiesnetwork.homelandsecurity.investigation.detail;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationStatus;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseScreens;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationScreens;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before a detective hands their case back. Dropping loses their progress on it, and it was
 * one press on a button drawn like Void and Delete, which both ask first.
 */
public class DropCaseConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull InvestigationHost investigationHost;

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull Map<String, String> casePlaceholders;

    /**
     * @param casePlaceholders the case screen's own, from {@link InvestigationScreens#casePlaceholders}
     */
    DropCaseConfirmMenu(@NotNull InvestigationHost plugin, @NotNull MurderInvestigation investigation,
                        @NotNull Map<String, String> casePlaceholders) {
        super(plugin);
        this.investigationHost = plugin;
        this.investigation = investigation;
        this.casePlaceholders = casePlaceholders;
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull ScreenText<DropCaseConfirmMenuSettings> text() {
        return new ScreenText<>(investigationHost.investigationMenuConfigProvider().dropCaseConfirmMenuConfig(), casePlaceholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DropCaseConfirmMenu(investigationHost, investigation, casePlaceholders);
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, infoLine()));
    }

    /** What dropping does, with how many detectives on the case lose it. Not private, so a test can read it. */
    @NotNull Component infoLine() {
        ScreenText<DropCaseConfirmMenuSettings> text = text();
        Map<String, String> extra = Map.of("%detective_count%", String.valueOf(investigation.detectives().size()));
        return text.text(text.settings().infoTextMiniMessage(), extra);
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        ScreenText<DropCaseConfirmMenuSettings> text = text();
        return text.text(text.settings().confirmLabel());
    }

    /**
     * Only a detective on an open case that is still in play can hand it back.
     *
     * @param openedForReview true for a case screen opened read-only, which changes nothing
     */
    static boolean mayDrop(boolean openedForReview, @NotNull InvestigationHost plugin,
                           @NotNull MurderInvestigation investigation, @NotNull Player detective) {
        return InvestigationScreens.mayChange(openedForReview, plugin.investigationManager(), investigation)
                && investigation.status() == InvestigationStatus.OPEN
                && investigation.isDetective(detective.getUniqueId());
    }

    private boolean mayDrop(@NotNull Player detective) {
        return mayDrop(false, investigationHost, investigation, detective);
    }

    @Override
    protected boolean canAct(@NotNull Player viewer) {
        return mayDrop(viewer);
    }

    /** One line for every way {@link #mayDrop} can be false, since each is a change made while this sat open. */
    @Override
    protected @NotNull Optional<Component> whyNot(@NotNull Player viewer) {
        ScreenText<DropCaseConfirmMenuSettings> text = text();
        return Optional.of(text.text(text.settings().unavailableStatusMiniMessage()));
    }

    private @NotNull StatusLine staleStatus() {
        return InvestigationScreens.staleStatus(investigationHost.investigationMenuConfigProvider(), casePlaceholders);
    }

    @Override
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player detective, @NotNull DialogResponseView response) {
        // The case can have been taken away, solved, gone cold or voided while this sat on screen.
        if (!mayDrop(detective)) {
            return Outcome.done(staleStatus()).now();
        }
        ScreenText<DropCaseConfirmMenuSettings> text = text();
        Component dropped = text.text(text.settings().droppedStatusMiniMessage());
        // Every detective on the case loses it, and each is told this reason, so it names nobody.
        // The case is dropped when the release returns; what follows it logs its own failure.
        investigationHost.investigationLifecycleService()
                .releaseToReported(investigation, investigationHost.detectiveNotificationConfig().droppedReason());
        return CaseScreens.afterLeaving(detective, investigationHost, investigation.uniqueIdentifier(),
                StatusLine.ok(dropped)).now();
    }
}
