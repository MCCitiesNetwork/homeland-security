package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Dialog
public class JailListMenu extends HomelandSecurityMenu<JailListMenuConfig> {

    private final HomelandSecurity plugin;
    private final Player targetPlayer;
    private final List<Region> jailRegions;
    private final int currentPage;
    private final int itemsPerPage;

    public JailListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull List<Region> jailRegions,
            @NotNull JailListMenuConfig config,
            int currentPage,
            int itemsPerPage) {
        super(config);
        this.plugin = plugin;
        this.targetPlayer = targetPlayer;
        this.jailRegions = jailRegions;
        this.currentPage = Math.max(0, currentPage);
        this.itemsPerPage = itemsPerPage;
    }

    public JailListMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player targetPlayer,
            @NotNull List<Region> jailRegions,
            @NotNull JailListMenuConfig config) {
        this(plugin, targetPlayer, jailRegions, config, 0, 5);
    }

    private int getTotalPages() {
        return Math.max(1, (int) Math.ceil((double) jailRegions.size() / itemsPerPage));
    }

    private List<Region> getCurrentPageJails() {
        int start = currentPage * itemsPerPage;
        int end = Math.min(start + itemsPerPage, jailRegions.size());
        if (start >= jailRegions.size()) {
            return List.of();
        }
        return jailRegions.subList(start, end);
    }


    public Component getTitle() {
        return config.title();
    }

    @DialogButton(id = "page_info", order = 1)
    public ActionButton.Builder getPageInfoButton() {
        JailListMenuConfig pageConfig = new JailListMenuConfig(
                plugin.getJailMenuConfigProvider().getJailListMenuConfig(),
                Map.of(
                        "current_page", String.valueOf(currentPage + 1),
                        "total_pages", String.valueOf(getTotalPages())
                )
        );
        ActionButton.Builder builder = ActionButton.builder(pageConfig.getPageInfo());
        int w = config.getJailItemButtonWidth();
        if (w >= 1 && w <= 1024) {
            builder.width(w);
        }
        return builder;
    }

    @DialogButton(id = "jail_items", order = 2)
    public List<ActionButton> getJailButtons() {
        List<Region> pageItems = getCurrentPageJails();

        if (pageItems.isEmpty()) {
            ActionButton.Builder noJailsBuilder = ActionButton.builder(config.getNoJails());
            int w = config.getJailItemButtonWidth();
            if (w >= 1 && w <= 1024) noJailsBuilder.width(w);
            return List.of(noJailsBuilder.build());
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Region jail : pageItems) {
            String jailName = jail.getIdentifier();

            // Temporary config with placeholder
            JailListMenuConfig tempConfig = new JailListMenuConfig(
                    plugin.getJailMenuConfigProvider().getJailListMenuConfig(),
                    Map.of("jail_name", jailName)
            );

            ActionButton.Builder jailBtnBuilder = ActionButton.builder(tempConfig.getJailItemButton())
                    .action(io.papermc.paper.registry.data.dialog.action.DialogAction.customClick((response, audience) -> {
                        if (audience instanceof Player officer) {
                            openConfirmMenu(officer, jail);
                        }
                    }, ClickCallback.Options.builder().build()));
            int w = config.getJailItemButtonWidth();
            if (w >= 1 && w <= 1024) jailBtnBuilder.width(w);

            buttons.add(jailBtnBuilder.build());
        }

        return buttons;
    }

    @DialogButton(id = "prev_page", order = 3)
    public ActionButton.Builder getPrevPageButton() {
        if (currentPage <= 0) return null;
        return ActionButton.builder(config.getPreviousPageButton())
                .action(io.papermc.paper.registry.data.dialog.action.DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player player) {
                        JailListMenu newMenu = new JailListMenu(plugin, targetPlayer, jailRegions, config, currentPage - 1, itemsPerPage);
                        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(newMenu);
                        if (dialog != null) player.showDialog(dialog);
                    }
                }, ClickCallback.Options.builder().build()));
    }

    @DialogButton(id = "next_page", order = 4)
    public ActionButton.Builder getNextPageButton() {
        if (currentPage >= getTotalPages() - 1) return null;
        return ActionButton.builder(config.getNextPageButton())
                .action(io.papermc.paper.registry.data.dialog.action.DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player player) {
                        JailListMenu newMenu = new JailListMenu(plugin, targetPlayer, jailRegions, config, currentPage + 1, itemsPerPage);
                        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(newMenu);
                        if (dialog != null) player.showDialog(dialog);
                    }
                }, ClickCallback.Options.builder().build()));
    }

    private void openConfirmMenu(Player officer, Region jail) {
        JailConfirmMenuConfig confirmConfig = new JailConfirmMenuConfig(
                plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig(),
                Map.of("player", targetPlayer.getName(), "jail_name", jail.getIdentifier())
        );

        JailConfirmMenu confirmMenu = new JailConfirmMenu(plugin, targetPlayer, jail, confirmConfig);
        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(confirmMenu);
        if (dialog != null) {
            officer.showDialog(dialog);
        }
    }
}
