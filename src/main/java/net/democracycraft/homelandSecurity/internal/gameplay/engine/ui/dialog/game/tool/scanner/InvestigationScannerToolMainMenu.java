package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.api.service.dto.InvestigationProgressSessionDto;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.ToolMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.InventoryClues;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.EvidenceAnalysisRun;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.Nullable;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.TimeUnit;

@Dialog
public class InvestigationScannerToolMainMenu extends ToolMenu<InvestigationScanner, InvestigationScannerMainMenuConfig> {

    private final InvestigationManager investigationManager;
    private final HomelandSecurity plugin;

    /**
     * Whose evidence the body lists, or null when the menu is built for nobody in particular.
     * <p>
     * The scanner used to build one dialog at startup and show it to everyone, which was fine while
     * the screen said the same thing to all of them. It cannot list what somebody is carrying and
     * stay shared, so the bench builds a screen per detective who uses it.
     */
    private final @Nullable Player viewer;

    public InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull InvestigationScannerMainMenuConfig config,
            @NotNull InvestigationManager investigationManager,
            @NotNull HomelandSecurity plugin,
            @Nullable Player viewer
    ) {
        super(tool, config);
        this.investigationManager = investigationManager;
        this.plugin = plugin;
        this.viewer = viewer;
    }

    /**
     * What the detective is carrying, listed on the screen itself.
     * <p>
     * This was a button opening a list of the same thing. The list was read and then left - there
     * was nothing to do in it that the analyse button here does not do to all of it at once - so it
     * is one screen now instead of two.
     */
    @DialogBody(id = "carried_evidence", order = 2)
    public io.papermc.paper.registry.data.dialog.body.DialogBody carriedEvidence() {
        List<InventoryClues.Carried> carried =
                viewer == null ? List.of() : InventoryClues.carriedBy(plugin, viewer);

        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
                carried.isEmpty() ? config.carriedEvidenceNone() : evidenceList(carried),
                config.carriedEvidenceWidth());
    }

    /** Header, then one line per piece, each naming the case it belongs to. */
    private @NotNull Component evidenceList(@NotNull List<InventoryClues.Carried> carried) {
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();

        Component list = Component.empty();
        Component header = config.carriedEvidenceHeader(carried.size());
        if (header != null) {
            list = list.append(header);
        }

        for (InventoryClues.Carried piece : carried) {
            list = list.append(Component.newline()).append(config.carriedEvidenceLine(
                    plainText.serialize(piece.clue().getKeyedDescribable().getName()),
                    caseNameOf(piece.investigationId())));
        }
        return list;
    }

    /** The case a piece belongs to, by title, falling back to its reference. */
    private @NotNull String caseNameOf(@NotNull UUID investigationId) {
        Investigation<?, ?> investigation = investigationManager.getInvestigation(investigationId);

        return investigation == null
                ? CaseReference.of(investigationId)
                : PlainTextComponentSerializer.plainText().serialize(investigation.getTitle());
    }

    /**
     * The batch action: everything carried, analysed in one run.
     * <p>
     * Deliberately carries no count. The scanner caches one dialog and shows it to everyone who
     * uses the bench, so a number baked in when it was built would be somebody else's. The handler
     * reads the inventory at the moment of the click, which is the only time it is true anyway.
     */
    @DialogButton(id = "analyse_evidence", order = 0)
    ActionButton.Builder analyseEvidenceButton() {
        return ActionButton.builder(config.analyseButtonText())
                .width(config.analyseButtonWidth());
    }

    /**
     * The way out.
     * <p>
     * A screen whose only button commits an action is a screen a detective cannot look at and think
     * better of. Escape closes a dialog too, but a button is the visible answer to "how do I leave",
     * and every other screen in the plugin offers one.
     */
    @DialogButton(id = "close", order = 10)
    ActionButton.Builder closeButton() {
        return ActionButton.builder(config.closeButtonText()).width(config.closeButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    void onCloseClicked(@NotNull DialogContext context) {
        if (context.getAudience() instanceof Player player) {
            player.closeDialog();
        }
    }

    @DialogButtonHandler(buttonId = "analyse_evidence")
    void onAnalyseEvidenceClicked(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        List<InventoryClues.Carried> batch = InventoryClues.carriedBy(plugin, player);

        // The screen closes either way, and what happened is said in chat. A result used to open
        // another dialog on top of this one, which meant reading it and then dismissing two screens
        // to get back to the bench.
        player.closeDialog();

        if (batch.isEmpty()) {
            Messages.send(player, MessageKeys.SCANNER_NOTHING_CARRIED);
            return;
        }

        EvidenceAnalysisRun.start(plugin, player, batch, plugin.getScannerAnalysisConfig(),
                outcomes -> player.sendMessage(summarise(outcomes)));
    }

    /**
     * One line per case, so a batch spanning several investigations reads as several results.
     */
    private @NotNull Component summarise(@NotNull Map<UUID, EvidenceAnalysisRun.Outcome> outcomes) {
        if (outcomes.isEmpty()) {
            return Messages.of(MessageKeys.SCANNER_NOTHING_CARRIED);
        }

        Component summary = Component.empty();
        boolean first = true;
        for (EvidenceAnalysisRun.Outcome outcome : outcomes.values()) {
            if (!first) {
                summary = summary.append(Component.newline());
            }
            first = false;
            summary = summary.append(Messages.of(MessageKeys.SCANNER_RESULT_CASE_LINE,
                    Messages.value("case", outcome.caseName()),
                    Messages.value("scanned", String.valueOf(outcome.scanned())),
                    Messages.value("points", String.valueOf(outcome.points())),
                    Messages.value("known", String.valueOf(outcome.alreadyKnown()))));

            // A refusal count on its own is not actionable; say what the bench objected to.
            if (outcome.refused() > 0) {
                summary = summary.append(Component.newline())
                        .append(refusalLine(outcome.refused(), outcome.refusedBecause()));
            }
        }
        return summary;
    }

    private @NotNull Component refusalLine(
            int refused, @Nullable InvestigationAccessHelper.ProgressEligibility because) {
        TagResolver count = Messages.value("refused", String.valueOf(refused));
        if (because == InvestigationAccessHelper.ProgressEligibility.CASE_CLOSED) {
            return Messages.of(MessageKeys.SCANNER_REFUSED_CASE_CLOSED, count);
        }
        if (because == InvestigationAccessHelper.ProgressEligibility.NOT_A_DETECTIVE) {
            return Messages.of(MessageKeys.SCANNER_REFUSED_NOT_DETECTIVE, count);
        }
        return Messages.of(MessageKeys.SCANNER_REFUSED_UNKNOWN, count);
    }

}