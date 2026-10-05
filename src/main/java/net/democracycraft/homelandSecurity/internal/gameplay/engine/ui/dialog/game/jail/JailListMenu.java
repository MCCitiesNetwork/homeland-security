package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.engine.management.Region;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailListMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.RecaptureSentence;
import net.democracycraft.homelandSecurity.internal.gameplay.jail.WantedChargeLedger;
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
            int itemsPerPage
    ) {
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
            @NotNull JailListMenuConfig config
    ) {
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

    @DialogBody(id = "page_info", order = 1)
    public io.papermc.paper.registry.data.dialog.body.DialogBody getPageInfoButton() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getPageInfo(Map.of(
                "%current_page%", String.valueOf(currentPage + 1),
                "%total_pages%", String.valueOf(getTotalPages())
        )), config.getPageInfoWidth());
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

            ActionButton.Builder jailBtnBuilder = ActionButton.builder(config.getJailItemButton(  Map.of("%jail_name%", jailName)))
                    .action(DialogAction.customClick((_, audience) -> {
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
        return ActionButton.builder(config.getPreviousPageButton(Map.of()))
                .width(config.getPreviousPageButtonWidth())
                .action(DialogAction.customClick((_, audience) -> {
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
        return ActionButton.builder(config.getNextPageButton(Map.of()))
                .width(config.getNextPageButtonWidth())
                .action(DialogAction.customClick((_, audience) -> {
                    if (audience instanceof Player player) {
                        JailListMenu newMenu = new JailListMenu(plugin, targetPlayer, jailRegions, config, currentPage + 1, itemsPerPage);
                        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(newMenu);
                        if (dialog != null) player.showDialog(dialog);
                    }
                }, ClickCallback.Options.builder().build()));
    }

    /**
     * Opens the jailing dialog, with the target's criminal record resolved first.
     * <p>
     * The lookup happens here rather than inside the dialog because the record is what both
     * pre-filled fields are derived from - the suggested reason and the suggested sentence - and a
     * dialog renders synchronously, so anything it shows has to exist before it is built.
     */
    private void openConfirmMenu(@NotNull Player officer, @NotNull Region jail) {
        plugin.getPlayerRecordManager().getOrCreateCriminalRecord(targetPlayer.getUniqueId())
                .thenAccept(record -> plugin.getServer().getScheduler().runTask(plugin,
                        () -> showConfirmMenu(officer, jail, record.getWantedLevel(), chargedMinutes(record),
                                plugin.getJailingManager().getOutstandingWantedReasons(record))))
                .exceptionally(_ -> {
                    // A record that will not load must not block an arrest: the officer still gets
                    // the dialog, only without the suggestions.
                    plugin.getServer().getScheduler().runTask(plugin,
                            () -> showConfirmMenu(officer, jail, 0, 0L, List.of()));
                    return null;
                });
    }

    /** The minutes the target's outstanding charges add up to: the sentence the dialog suggests. */
    private long chargedMinutes(@NotNull CriminalRecord record) {
        return WantedChargeLedger.outstandingSentenceMinutes(record, WantedChargeLedger.minutesPerUntimedPoint(
                () -> plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig()));
    }

    private void showConfirmMenu(
            @NotNull Player officer,
            @NotNull Region jail,
            int wantedLevel,
            long chargedMinutes,
            @NotNull List<String> outstandingReasons
    ) {
        if (!officer.isOnline()) {
            return;
        }

        var generatedConfig = plugin.getJailMenuConfigProvider().getJailConfirmMenuConfig();

        JailConfirmMenuConfig confirmConfig = new JailConfirmMenuConfig(
                generatedConfig,
                Map.of(
                        "%player_name%",
                        targetPlayer.getName(),
                        "%jail_name%",
                        jail.getIdentifier(),
                        "%wanted_level%",
                        String.valueOf(wantedLevel),
                        "%wanted_reasons%",
                        JailConfirmMenuConfig.formatWantedReasons(generatedConfig, outstandingReasons)
                )
        );

        RecaptureSentence recaptureSentence = RecaptureSentence.of(plugin.getJailingManager(), targetPlayer).orElse(null);
        JailConfirmMenu confirmMenu = new JailConfirmMenu(plugin, targetPlayer, jail, chargedMinutes, recaptureSentence,
                confirmConfig);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(confirmMenu);

        if (dialog != null) {
            officer.showDialog(dialog);
        }
    }

    /**
     * The way out. A screen a player can open must be one they can leave without knowing that
     * escape works, and every list here is something an officer may open to look at and think
     * better of.
     */
    @DialogButton(id = "close", order = 10)
    public @NotNull ActionButton.Builder closeButton() {
        return ActionButton.builder(config.closeButtonText()).width(config.closeButtonWidth());
    }

    @DialogButtonHandler(buttonId = "close")
    public void handleClose(@NotNull DialogContext context) {
        if (context.getAudience() instanceof Player player) {
            player.closeDialog();
        }
    }
}
