package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.progress.InvestigationAccessHelper;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.api.util.CaseReference;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerMainMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.EvidenceAnalysisRun;
import net.democracycraft.homelandSecurity.internal.gameplay.tool.scanner.InventoryClues;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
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
    private final @NotNull HomelandSecurity plugin;

    /**
     * Whose evidence the body lists, or null when the menu is built for nobody in particular.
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
            @NotNull HomelandSecurity plugin,
            @Nullable Player viewer
    ) {
        this(tool, new ScreenText<>(plugin.getInvestigationScannerMainMenuConfig(), placeholders),
                investigationManager, plugin, viewer);
    }

    private InvestigationScannerToolMainMenu(
            @NotNull InvestigationScanner tool,
            @NotNull ScreenText<InvestigationScannerMainMenuSettings> text,
            @NotNull InvestigationManager investigationManager,
            @NotNull HomelandSecurity plugin,
            @Nullable Player viewer
    ) {
        this.tool = tool;
        this.text = text;
        this.investigationManager = investigationManager;
        this.plugin = plugin;
        this.viewer = viewer;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle style = plugin.getDialogStyle();
        List<InventoryClues.Carried> carried =
                viewer == null ? List.of() : InventoryClues.carriedBy(plugin, viewer);
        return MenuDialogs.screen(
                this,
                style,
                Breadcrumb.title(style, text.area(), text.title()),
                status,
                Arrays.asList(
                        MenuDialogs.text(style, tool.getName()),
                        MenuDialogs.text(style, carried.isEmpty()
                                ? text.text(text.settings().carriedEvidenceNoneMiniMessage())
                                : evidenceList(carried)),
                        MenuDialogs.text(style, tool.getDescription())),
                List.of(),
                Arrays.asList(analyseEvidenceButton(style, carried)),
                exitButton(style));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new InvestigationScannerToolMainMenu(tool, text, investigationManager, plugin, viewer);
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
        String header = settings.carriedEvidenceHeaderMiniMessage();
        if (header != null && !header.isBlank()) {
            list = list.append(text.text(header, Map.of("%count%", String.valueOf(carried.size()))));
        }

        for (InventoryClues.Carried piece : carried) {
            list = list.append(Component.newline()).append(text.text(settings.carriedEvidenceLineMiniMessage(), Map.of(
                    "%clue_name%", plainText.serialize(piece.clue().getKeyedDescribable().getName()),
                    "%case%", caseNameOf(piece.investigationId()))));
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
     * The batch action: everything carried, analysed in one run. Left out when nothing carried is
     * evidence. It carries no count: the handler reads the inventory again at the click.
     */
    private @Nullable MenuButton analyseEvidenceButton(@NotNull DialogStyle style,
                                                       @NotNull List<InventoryClues.Carried> carried) {
        if (carried.isEmpty()) {
            return null;
        }
        return MenuDialogs.button(style, ButtonRole.ACTION, text.text(text.settings().analyseLabel()), null,
                (player, _) -> analyse(player));
    }

    /** Back, or Close on a screen built for nobody in particular. */
    private @NotNull MenuButton exitButton(@NotNull DialogStyle style) {
        return viewer == null
                ? MenuDialogs.exit(style, style.closeLabel(), (player, _) -> MenuNavigator.back(player))
                : MenuDialogs.backExit(style, viewer);
    }

    private void analyse(@NotNull Player player) {
        List<InventoryClues.Carried> batch = InventoryClues.carriedBy(plugin, player);
        if (batch.isEmpty()) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().nothingCarriedStatus())));
            return;
        }

        // The bench works while the detective waits beside it, so the screen closes and the result
        // is said in chat when the run ends.
        player.closeDialog();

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