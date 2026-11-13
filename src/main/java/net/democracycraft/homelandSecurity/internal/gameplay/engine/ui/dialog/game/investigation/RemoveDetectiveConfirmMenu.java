package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.RemoveDetectiveConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.RemoveDetectiveConfirmMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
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
 * Asks before a detective is taken off a case from Case Admin, then does what
 * {@code /hs admin investigation detective <case> remove <player>} does. It lands back on Case Admin
 * with what happened at the top.
 */
public class RemoveDetectiveConfirmMenu extends ConfirmScreen {

    private final @NotNull MurderInvestigation investigation;
    private final @NotNull String victimName;
    private final @NotNull UUID detective;
    private final @NotNull String detectiveName;

    RemoveDetectiveConfirmMenu(@NotNull HomelandSecurity plugin, @NotNull MurderInvestigation investigation,
                               @NotNull String victimName, @NotNull UUID detective, @NotNull String detectiveName) {
        super(plugin);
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
                plugin.getInvestigationMenuConfigProvider().getRemoveDetectiveConfirmMenuConfig(), placeholders);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new RemoveDetectiveConfirmMenu(plugin, investigation, victimName, detective, detectiveName);
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        boolean lastDetective = investigation.isDetective(detective)
                && CaseAdministration.releasesWhenEmptied(investigation.getDetectives().size() - 1,
                investigation.getStatus());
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
        return CaseAdminMenu.access(plugin, player, investigation).adminTools();
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player admin,
                                                                @NotNull DialogResponseView response) {
        Optional<Outcome> stale = CaseAdminMenu.stale(plugin, admin, investigation, victimName);
        if (stale.isPresent()) {
            return stale.get().now();
        }
        RemoveDetectiveConfirmMenuConfig text = text();
        RemoveDetectiveConfirmMenuSettings settings = text.settings();
        StatusLine line = switch (new CaseAdministration(plugin).removeDetective(investigation, detective)) {
            case REMOVED_NONE_LEFT -> StatusLine.ok(text.text(settings.removedNoneLeftStatusMiniMessage()));
            case NOT_ON_CASE -> StatusLine.error(text.text(settings.notOnCaseMiniMessage()));
            default -> StatusLine.ok(text.text(settings.removedStatusMiniMessage()));
        };
        return Outcome.onto(line, CaseAdminMenu.class::isInstance).now();
    }
}
