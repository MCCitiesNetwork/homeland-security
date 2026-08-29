package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.investigation;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.InvestigationManager;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.Investigation;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.MurderInvestigation;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.InvestigationListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.investigation.MurderInvestigationMenuConfig;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Menu that displays a paginated list of all investigations.
 * Allows navigation between pages, selection of individual investigations, and search functionality.
 */
@Dialog
public class InvestigationListMenu extends InvestigationMenu<Investigation<?, ?>, InvestigationListMenuConfig> {
    private final HomelandSecurity plugin;
    private final InvestigationManager investigationManager;
    private final List<Investigation<?, ?>> investigations;
    private final int currentPage;
    private final int itemsPerPage;
    private final @Nullable String searchQuery;

    private final @NotNull Player viewer;

    public InvestigationListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationManager investigationManager,
            @NotNull InvestigationListMenuConfig config,
            int currentPage,
            int itemsPerPage,
            @Nullable String searchQuery,
            @NotNull Player viewer
    ) {
        super(null, config);
        this.plugin = plugin;
        this.investigationManager = investigationManager;
        this.currentPage = currentPage;
        this.itemsPerPage = itemsPerPage;
        this.searchQuery = searchQuery;
        this.viewer = viewer;

        // Visibility is filtered here, at list-building, not per row while rendering: the page
        // count and the slicing have to see the same list the viewer does, or pages come out
        // empty while next still advances.
        List<Investigation<?, ?>> visibleInvestigations = investigationManager.getInvestigations().stream()
                .filter(investigation -> isVisibleTo(investigation, viewer))
                .toList();

        if (searchQuery != null && !searchQuery.isBlank()) {
            String lowerQuery = searchQuery.toLowerCase();
            this.investigations = visibleInvestigations.stream()
                    .filter(inv -> {
                        String title = PlainTextComponentSerializer.plainText().serialize(inv.getTitle());
                        return title.toLowerCase().contains(lowerQuery);
                    })
                    .toList();
        } else {
            this.investigations = visibleInvestigations;
        }
    }

    /**
     * Whether this viewer's list contains an investigation.
     * <p>
     * The list shows only your own casework: a detective sees the ongoing cases they are assigned
     * to, and nothing else - not even other open cases. Unassigned cases are claimed through the
     * emergency reports menu, not from here. A finished case - solved or cold - is history, not
     * work, and disappears from the list even for its detectives; it stays readable through the
     * record menus, which is where history lives. Override permission sees everything, closed
     * included, because staff review is exactly what that permission exists for.
     */
    private static boolean isVisibleTo(@NotNull Investigation<?, ?> investigation, @NotNull Player viewer) {
        if (HomelandSecurityPermission.INVESTIGATION_OVERRIDE.has(viewer)) {
            return true;
        }
        if (investigation.getStatus().isClosed()) {
            return false;
        }
        return investigation.isDetective(viewer.getUniqueId());
    }

    public InvestigationListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationManager investigationManager,
            @NotNull InvestigationListMenuConfig config,
            @NotNull Player viewer
    ) {
        this(plugin, investigationManager, config, 0, 5, null, viewer);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) investigations.size() / itemsPerPage));
    }

    private List<Investigation<?, ?>> getCurrentPageInvestigations() {
        int start = this.currentPage * this.itemsPerPage;
        int end = Math.min(start + this.itemsPerPage, this.investigations.size());
        if (start >= this.investigations.size()) {
            return List.of();
        }
        return this.investigations.subList(start, end);
    }

    @DialogButton(id = "previous_page", order = 1)
    public ActionButton.Builder getPreviousPageButton() {
        return ActionButton.builder(this.config.getPreviousPageButton())
                .width(this.config.getPreviousPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "previous_page")
    public void handlePreviousPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (this.currentPage > 0) {
            InvestigationListMenu previousPageMenu = new InvestigationListMenu(
                    this.plugin,
                    this.investigationManager,
                    this.config,
                    this.currentPage - 1,
                    this.itemsPerPage,
                    this.searchQuery,
                    this.viewer
            );
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(previousPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the first page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "next_page", order = 2)
    public ActionButton.Builder getNextPageButton() {
        return ActionButton.builder(this.config.getNextPageButton())
                .width(this.config.getNextPageButtonWidth());
    }

    @DialogButtonHandler(buttonId = "next_page")
    public void handleNextPage(@NotNull DialogContext context) {
        if (!(context.getAudience() instanceof Player player)) return;

        if (this.currentPage < getTotalPages() - 1) {
            InvestigationListMenu nextPageMenu = new InvestigationListMenu(
                    this.plugin,
                    this.investigationManager,
                    this.config,
                    this.currentPage + 1,
                    this.itemsPerPage,
                    this.searchQuery,
                    this.viewer
            );
            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(nextPageMenu);
            if (dialog != null) {
                player.showDialog(dialog);
            }
        } else {
            player.sendMessage(Component.text("You are on the last page.").color(NamedTextColor.RED));
        }
    }

    @DialogButton(id = "investigation_items", order = 3)
    public List<ActionButton> getInvestigationButtons() {
        List<Investigation<?, ?>> pageItems = getCurrentPageInvestigations();

        if (pageItems.isEmpty()) {
            return List.of(
                    ActionButton.builder(this.config.getNoInvestigationsMessage())
                            .width(this.config.getInvestigationItemButtonWidth())
                            .build()
            );
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Investigation<?, ?> inv : pageItems) {
            // Visibility was decided when the list was built; every row here is meant to be seen.
            String title = summarizeTitle(PlainTextComponentSerializer.plainText().serialize(inv.getTitle()));
            String status = inv.getStatus().name();

            Component buttonLabel = Component.text()
                    .append(Component.text(title, NamedTextColor.YELLOW))
                    .append(Component.text(" [" + status + "]", NamedTextColor.GRAY))
                    .build();

            Investigation<?, ?> capturedInv = inv;

            buttons.add(
                    ActionButton.builder(buttonLabel)
                            .width(this.config.getInvestigationItemButtonWidth())
                            .action(DialogAction.customClick((_, audience) -> {
                                if (audience instanceof Player player) {
                                    openInvestigationDetail(player, capturedInv);
                                }
                            }, ClickCallback.Options.builder().build()))
                            .build()
            );
        }

        return buttons;
    }

    /**
     * Shortens a row label to what identifies the case: the victim (and case counter), without the
     * configured title boilerplate around it.
     * <p>
     * Titles are built from the default-murder-title template with the victim substituted for
     * {@code %player%}, plus an optional case counter. Rendering the template with nothing
     * substituted yields the exact literal text around the marker, so stripping is precise for any
     * configured wording - no guessing at words. A title that does not match the template (renamed
     * by hand, or the config changed since) is shown whole. Only this list shortens; the
     * investigation title placeholder everywhere else stays the full title.
     */
    private @NotNull String summarizeTitle(@NotNull String title) {
        String template;
        try {
            template = PlainTextComponentSerializer.plainText().serialize(
                    plugin.getClueCollector().getClueCollectorConfig().getDefaultMurderTitle(Map.of()));
        } catch (IllegalStateException configNotReady) {
            return title;
        }

        int markerAt = template.indexOf("%player%");
        if (markerAt < 0) {
            return title;
        }

        String prefix = template.substring(0, markerAt);
        String suffix = template.substring(markerAt + "%player%".length());

        if (!title.startsWith(prefix)) {
            return title;
        }
        String shortened = title.substring(prefix.length());

        // The case counter is appended after the whole template, so the template suffix sits
        // between the victim and the counter: prefix + victim + suffix [+ counter].
        if (!suffix.isEmpty()) {
            int suffixAt = shortened.lastIndexOf(suffix);
            if (suffixAt >= 0) {
                shortened = shortened.substring(0, suffixAt) + shortened.substring(suffixAt + suffix.length());
            }
        }

        String trimmed = shortened.trim();
        return trimmed.isEmpty() ? title : trimmed;
    }

    private void openInvestigationDetail(@NotNull Player player, @NotNull Investigation<?, ?> investigation) {
        Map<String, String> placeholders = investigation.getPlaceholders();

        if(investigation instanceof MurderInvestigation murderInvestigation){
            var config = plugin.getInvestigationMenuConfigProvider().getMurderInvestigationDetailMenuConfig();

            plugin.getMojangService().getName(investigation.getVictim().getUniqueIdentifier()).thenAccept(
                    name -> {

                        placeholders.put("%victim_name%", name != null ? name : "Unknown");

                        if (name == null) {
                            return;
                        }

                        plugin.getServer().getScheduler().runTask(plugin, () -> {
                            var dialogReference = new MurderInvestigationMenu(
                                    plugin,
                                    murderInvestigation,
                                    new MurderInvestigationMenuConfig(config, placeholders),
                                    investigationManager,
                                    name,
                                    player
                            );

                            io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(dialogReference);
                            if (dialog != null) {
                                player.showDialog(dialog);
                            }

                        });
                    }
            );
        }
    }
}

