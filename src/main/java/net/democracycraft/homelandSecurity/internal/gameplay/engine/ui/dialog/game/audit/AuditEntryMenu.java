package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditContext;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditFilter;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditSource;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AuditEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListRow;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.list.ListView;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The audit list off a jail or wanted entry: the cases the entry answers for, seen through
 * whichever {@link AuditFilter} is active, with a button that rotates the lens.
 * <p>
 * The related investigations are resolved once and carried, so rotating modes and paging never
 * re-query - the mode only changes how the same set is rendered. It opens on top of the entry
 * screen, so its Back returns there, and opening a case pushes onto the trail, so the case's Back
 * returns here.
 */
public class AuditEntryMenu extends ListScreen<ListRow> {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull AuditSource source;
    private final @NotNull AuditContext context;
    private final @NotNull AuditFilter filter;
    private final @NotNull AuditEntryMenuConfig text;

    private AuditEntryMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AuditSource source,
            @NotNull AuditContext context,
            @NotNull AuditFilter filter,
            @NotNull ListView view
    ) {
        super(plugin::getDialogStyle, viewer, view);
        this.plugin = plugin;
        this.source = source;
        this.context = context;
        this.filter = filter;
        this.text = new AuditEntryMenuConfig(plugin.getAuditEntryMenuConfig(),
                Map.of("%player_name%", context.playerName()));
    }

    /** Opens the audit on its first page, on top of the screen the viewer is on. */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AuditSource source,
            @NotNull AuditContext context,
            @NotNull AuditFilter filter
    ) {
        MenuNavigator.open(viewer, new AuditEntryMenu(plugin, viewer, source, context, filter, ListView.FIRST));
    }

    @Override
    protected @NotNull Collection<ListRow> items() {
        return filter.rows(plugin, context, text);
    }

    @Override
    protected @NotNull ListScreen<ListRow> at(@NotNull ListView view) {
        return new AuditEntryMenu(plugin, viewer, source, context, filter, view);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }


    /** The entry's Audit button's rule: the audit permission, on a record the viewer may read. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return mayAudit(player, context.record());
    }

    /** Whether {@code player} may audit {@code record}: the audit permission, and the record's own rule. */
    public static boolean mayAudit(@NotNull Player player, @NotNull CriminalRecord record) {
        return HomelandSecurityPermission.AUDIT.has(player)
                && CriminalRecordMenu.mayRead(player, record.getOwnerUniqueIdentifier());
    }

    @Override
    public @NotNull Component subject() {
        return text.sourceSubject(source);
    }

    @Override
    protected @NotNull Component emptyLine() {
        return text.text(text.settings().noResultsMiniMessage());
    }

    @Override
    protected @NotNull ListRow row(@NotNull ListRow row) {
        return row;
    }

    /**
     * The notice a jailing with no charges of any kind shows: it answers for nothing on the wanted
     * ledger, which for a jailing can only mean a direct staff jailing. Absent when there is
     * anything to audit, so a normal audit is not captioned.
     */
    @Override
    protected @NotNull List<DialogBody> header(@NotNull DialogStyle style) {
        if (!context.investigations().isEmpty() || !context.customEntries().isEmpty()) {
            return List.of();
        }
        return List.of(MenuDialogs.text(style, text.text(text.settings().emptyNoticeMiniMessage())));
    }

    /** Rotating the lens starts at the first page: the mode changes what the rows are. */
    @Override
    protected @NotNull List<MenuButton> buttonsBelow(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.button(style, ButtonRole.SETTING, filter.modeButtonLabel(text), null,
                (player, _) -> MenuNavigator.replace(player,
                        new AuditEntryMenu(plugin, player, source, context, filter.next(), ListView.FIRST))));
    }
}
