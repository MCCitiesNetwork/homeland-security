package com.minecraftcitiesnetwork.homelandsecurity.tool.scanner;

import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;
import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.progress.InvestigationAccessHelper;
import com.minecraftcitiesnetwork.homelandsecurity.api.tool.scanner.InvestigationScanner;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.CaseReference;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The scanner bench screen: what the detective carries, and a button that analyses all of it.
 * Analysing closes the screen, and the result is said in chat when the bench finishes.
 */
public class InvestigationScannerToolMainMenu implements NavigableMenu {

    private final @NotNull InvestigationScanner tool;
    private final @NotNull ScreenText<InvestigationScannerMainMenuSettings> text;
    private final @NotNull InvestigationManager investigationManager;
    private final @NotNull ToolHost plugin;

    /**
     * Whose evidence the body lists; null when the menu is built for nobody in particular.
     * <p>
     * The scanner used to build one dialog at startup and show it to everyone, which was fine while
     * the screen said the same thing to all of them. It cannot list what somebody is carrying and
     * stay shared, so the bench builds a screen per detective who uses it.
     */
    private final @Nullable Player viewer;

    /**
     * @param placeholders the values the screen's text binds, keyed with their percent signs
     */
    public InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull Map<String, String> placeholders,
            @NotNull InvestigationManager investigationManager,
            @NotNull ToolHost plugin,
            @NotNull Player viewer
    ) {
        this(tool, new ScreenText<>(plugin.investigationScannerMainMenuConfig(), placeholders),
                investigationManager, plugin, viewer);
    }

    /** The screen for nobody in particular, with no evidence listed. */
    public InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull Map<String, String> placeholders,
            @NotNull InvestigationManager investigationManager,
            @NotNull ToolHost plugin
    ) {
        this(tool, new ScreenText<>(plugin.investigationScannerMainMenuConfig(), placeholders),
                investigationManager, plugin);
    }

    private InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull ScreenText<InvestigationScannerMainMenuSettings> text,
            @NotNull InvestigationManager investigationManager,
            @NotNull ToolHost plugin,
            @NotNull Player viewer
    ) {
        this.tool = tool;
        this.text = text;
        this.investigationManager = investigationManager;
        this.plugin = plugin;
        this.viewer = viewer;
    }

    private InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull ScreenText<InvestigationScannerMainMenuSettings> text,
            @NotNull InvestigationManager investigationManager,
            @NotNull ToolHost plugin
    ) {
        this.tool = tool;
        this.text = text;
        this.investigationManager = investigationManager;
        this.plugin = plugin;
        this.viewer = null;
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle style = plugin.dialogStyle();
        List<InventoryClues.Carried> carried =
                viewer == null ? List.of() : InventoryClues.carriedBy(plugin::investigationManager, viewer);
        return MenuDialogs.screen(
                this,
                style,
                Breadcrumb.title(style, text.area(), text.title()),
                status,
                List.of(
                        MenuDialogs.text(style, tool.name()),
                        MenuDialogs.text(style, carried.isEmpty()
                                ? text.text(text.settings().carriedEvidenceNoneMiniMessage())
                                : evidenceList(carried)),
                        MenuDialogs.text(style, tool.description())),
                List.of(),
                List.of(analyseEvidenceButton(style, carried)),
                exitButton(style));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return viewer == null
                ? new InvestigationScannerToolMainMenu(tool, text, investigationManager, plugin)
                : new InvestigationScannerToolMainMenu(tool, text, investigationManager, plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    /**
     * What the detective is carrying, listed on the screen itself: the header, unless it is blank,
     * then one line per piece, each naming the case it belongs to.
     */
    private @NotNull Component evidenceList(@NotNull List<InventoryClues.Carried> carried) {
        PlainTextComponentSerializer plainText = PlainTextComponentSerializer.plainText();
        InvestigationScannerMainMenuSettings settings = text.settings();

        Component list = Component.empty();
        String header = settings.carriedEvidenceHeaderLine();
        if (header != null && !header.isBlank()) {
            list = list.append(text.text(header, Map.of("%count%", String.valueOf(carried.size()))));
        }

        for (InventoryClues.Carried piece : carried) {
            list = list.append(Component.newline()).append(text.text(settings.carriedEvidenceLineMiniMessage(), Map.of(
                    "%clue_name%", plainText.serialize(piece.clue().keyedDescribable().name()),
                    "%case%", caseNameOf(piece.investigationId()))));
        }
        return list;
    }

    /** The case a piece belongs to, by title, falling back to its reference. */
    private @NotNull String caseNameOf(@NotNull UUID investigationId) {
        return investigationManager.getInvestigation(investigationId)
                .map(investigation -> PlainTextComponentSerializer.plainText().serialize(investigation.title()))
                .orElseGet(() -> CaseReference.of(investigationId));
    }

    /**
     * The batch action: everything carried, analysed in one run. Left out when nothing carried is
     * evidence. It carries no count: the handler reads the inventory again at the click.
     */
    private @NotNull MenuButton analyseEvidenceButton(@NotNull DialogStyle style,
                                                       @NotNull List<InventoryClues.Carried> carried) {
        if (carried.isEmpty()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().analyseLabel()),
                (player, _) -> analyse(player));
    }

    /** Back, or Close on a screen built for nobody in particular. */
    private @NotNull MenuButton exitButton(@NotNull DialogStyle style) {
        return viewer == null
                ? MenuDialogs.exit(style, style.closeLabel(), (player, _) -> MenuNavigator.back(player))
                : MenuDialogs.backExit(style, viewer);
    }

    private void analyse(@NotNull Player player) {
        List<InventoryClues.Carried> batch = InventoryClues.carriedBy(plugin::investigationManager, player);
        if (batch.isEmpty()) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().nothingCarriedStatus())));
            return;
        }

        // The bench works while the detective waits beside it, so the screen closes and the result
        // is said in chat when the run ends.
        player.closeDialog();

        EvidenceAnalysisRun.start(plugin.plugin(), plugin::investigationAccessHelper, plugin::investigationManager, player, batch,
                plugin.scannerAnalysisConfig(),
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
                        .append(outcome.refusedBecause()
                                .map(because -> refusalLine(outcome.refused(), because))
                                .orElseGet(() -> refusalLine(outcome.refused())));
            }
        }
        return summary;
    }

    private @NotNull Component refusalLine(int refused) {
        return Messages.of(MessageKeys.SCANNER_REFUSED_UNKNOWN, Messages.value("refused", String.valueOf(refused)));
    }

    private @NotNull Component refusalLine(int refused, @NotNull InvestigationAccessHelper.ProgressEligibility because) {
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