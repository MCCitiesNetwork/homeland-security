package com.minecraftcitiesnetwork.homelandsecurity.investigation.admin;

import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.MurderInvestigation;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.InvestigationHost;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Asks before a detective is taken off a case from Case Admin, then does what
 * {@code /hs admin investigation detective <case> remove <player>} does. It lands back on Case Admin
 * with what happened at the top.
 */
public class RemoveDetectiveConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull InvestigationHost investigationHost;

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull UUID detective;
    private final @NotNull String detectiveName;

    RemoveDetectiveConfirmMenu(@NotNull InvestigationHost plugin, @NotNull MurderInvestigation investigation,
                               @NotNull String victimName, @NotNull UUID detective, @NotNull String detectiveName) {
        super(plugin);
        this.investigationHost = plugin;
        this.investigation = investigation;
        this.victimName = victimName;
        this.detective = detective;
        this.detectiveName = detectiveName;
    }

    /** Read as it is now, since {@code /hs reload} swaps the settings. */
    @Override
    protected @NotNull RemoveDetectiveConfirmMenuConfig text() {
        Map<String, String> placeholders = CaseAdminMenu.placeholders(investigation, victimName);
        placeholders.put("%detective_name%", detectiveName);
        return new RemoveDetectiveConfirmMenuConfig(
                investigationHost.investigationMenuConfigProvider().removeDetectiveConfirmMenuConfig(), placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new RemoveDetectiveConfirmMenu(investigationHost, investigation, victimName, detective, detectiveName);
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        boolean lastDetective = investigation.isDetective(detective)
                && CaseAdministration.releasesWhenEmptied(investigation.detectives().size() - 1,
                investigation.status());
        return List.of(MenuDialogs.text(style,
                text().infoText(investigation.getDetectiveProgress(detective), lastDetective)));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        RemoveDetectiveConfirmMenuConfig text = text();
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
        RemoveDetectiveConfirmMenuConfig text = text();
        RemoveDetectiveConfirmMenuSettings settings = text.settings();
        StatusLine line = switch (new CaseAdministration(investigationHost).removeDetective(investigation, detective)) {
            case REMOVED_NONE_LEFT -> StatusLine.ok(text.text(settings.removedNoneLeftStatusMiniMessage()));
            case NOT_ON_CASE -> StatusLine.error(text.text(settings.notOnCaseMiniMessage()));
            default -> StatusLine.ok(text.text(settings.removedStatusMiniMessage()));
        };
        return Outcome.onto(line, CaseAdminMenu.class::isInstance).now();
    }
}
