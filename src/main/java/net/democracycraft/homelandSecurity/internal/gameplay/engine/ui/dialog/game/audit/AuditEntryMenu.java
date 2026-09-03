package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditContext;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditFilter;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AuditEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The audit list off a jail or wanted entry: the cases the entry answers for, seen through
 * whichever {@link AuditFilter} is active, with a button that rotates the lens.
 * <p>
 * The related investigations are resolved once and carried, so rotating modes and paging never
 * re-query - the mode only changes how the same set is rendered. A {@link NavigableMenu} on the
 * trail: opening a case pushes onto it, so the case's Back returns here. The audit's own Back
 * leaves the trail and runs the origin action, which rebuilds the entry it was opened from.
 */
@Dialog
public class AuditEntryMenu extends HomelandSecurityMenu<AuditEntryMenuConfig> implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull String sourceLabel;
    private final @NotNull AuditContext context;
    private final @NotNull AuditFilter filter;
    private final int currentPage;
    private final @NotNull Runnable backAction;

    private final @NotNull List<AuditRow> rows;

    private AuditEntryMenu(
            @NotNull AuditEntryMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull String sourceLabel,
            @NotNull AuditContext context,
            @NotNull AuditFilter filter,
            int currentPage,
            @NotNull Runnable backAction
    ) {
        super(config);
        this.plugin = plugin;
        this.sourceLabel = sourceLabel;
        this.context = context;
        this.filter = filter;
        this.currentPage = currentPage;
        this.backAction = backAction;
        this.rows = filter.rows(plugin, context, config);
    }

    /** Opens the audit menu as the start of a fresh navigation trail. */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull String sourceLabel,
            @NotNull AuditContext context,
            @NotNull AuditFilter filter,
            int page,
            @NotNull Runnable backAction
    ) {
        MenuNavigator.openRoot(viewer, build(plugin, sourceLabel, context, filter, page, backAction));
    }

    private static @NotNull AuditEntryMenu build(
            @NotNull HomelandSecurity plugin,
            @NotNull String sourceLabel,
            @NotNull AuditContext context,
            @NotNull AuditFilter filter,
            int page,
            @NotNull Runnable backAction
    ) {
        // The row count depends on the filter, so total pages is computed from a first build, then
        // the clamped page is baked into the placeholders of the returned one.
        AuditEntryMenuConfig sizing = new AuditEntryMenuConfig(plugin.getAuditEntryMenuConfig(), Map.of());
        int rowCount = filter.rows(plugin, context, sizing).size();
        int total = Math.max(1, (int) Math.ceil((double) rowCount / sizing.getItemsPerPage()));
        int clamped = Math.clamp(page, 0, total - 1);

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%source%", sourceLabel);
        placeholders.put("%current_page%", String.valueOf(clamped + 1));
        placeholders.put("%total_pages%", String.valueOf(total));

        return new AuditEntryMenu(
                new AuditEntryMenuConfig(plugin.getAuditEntryMenuConfig(), placeholders),
                plugin, sourceLabel, context, filter, clamped, backAction);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return build(plugin, sourceLabel, context, filter, currentPage, backAction);
    }

    private int totalPages() {
        return Math.max(1, (int) Math.ceil((double) rows.size() / config.getItemsPerPage()));
    }

    /**
     * The notice a jailing with no charges of any kind shows: it answers for nothing on the
     * wanted ledger, which for a jailing can only mean a direct staff jailing. Absent when there
     * is anything to audit, so a normal audit is not captioned.
     */
    @DialogBody(id = "empty_notice", order = 0)
    public PlainMessageDialogBody getEmptyNoticeBody() {
        if (!context.investigations().isEmpty() || !context.customEntries().isEmpty()) {
            return null;
        }
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getEmptyNotice(), config.getRowWidth());
    }

    @DialogBody(id = "page_info", order = 1)
    public PlainMessageDialogBody getPageInfoBody() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody
                .plainMessage(config.getPageInfo(), config.getPageInfoWidth());
    }

    @DialogButton(id = "mode_toggle", order = 1)
    public ActionButton.Builder getModeToggleButton() {
        return ActionButton.builder(filter.modeButtonLabel(config))
                .width(config.getModeButtonWidth());
    }

    @DialogButtonHandler(buttonId = "mode_toggle")
    public void handleModeToggle(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        // Rotating the lens starts at the first page: the mode changes what the rows are.
        MenuNavigator.replace(player, build(plugin, sourceLabel, this.context, filter.next(), 0, backAction));
    }

    @DialogButton(id = "result_rows", order = 2)
    public List<ActionButton> getResultRows() {
        if (rows.isEmpty()) {
            return List.of(ActionButton.builder(config.getNoResults()).width(config.getRowWidth()).build());
        }

        int start = currentPage * config.getItemsPerPage();
        int end = Math.min(start + config.getItemsPerPage(), rows.size());

        List<ActionButton> buttons = new ArrayList<>();
        for (AuditRow row : rows.subList(start, end)) {
            buttons.add(ActionButton.builder(row.label())
                    .width(row.width())
                    .action(DialogAction.customClick((response, audience) -> {
                        if (audience instanceof Player player) {
                            row.onClick().accept(player);
                        }
                    }, ClickCallback.Options.builder().build()))
                    .build());
        }
        return buttons;
    }

    @DialogButton(id = "previous_page", order = 3)
    public ActionButton.Builder getPreviousPageButton() {
        if (currentPage <= 0) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getPreviousPageButton()).width(config.getPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        MenuNavigator.replace(player, build(plugin, sourceLabel, this.context, filter, currentPage - 1, backAction));
    }

    @DialogButton(id = "next_page", order = 4)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= totalPages() - 1) {
            return null; // returning null hides the button
        }
        return ActionButton.builder(config.getNextPageButton()).width(config.getPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        MenuNavigator.replace(player, build(plugin, sourceLabel, this.context, filter, currentPage + 1, backAction));
    }

    @DialogButton(id = "back", order = 5)
    public ActionButton.Builder getBackButton() {
        return ActionButton.builder(config.getBackButton()).width(config.getBackButtonWidth());
    }

    @DialogButtonHandler(buttonId = "back")
    public void handleBack(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;
        // The entry this was opened from lives in the record flow, not the trail; leave the trail
        // and rebuild it.
        MenuNavigator.forget(player);
        backAction.run();
    }
}
