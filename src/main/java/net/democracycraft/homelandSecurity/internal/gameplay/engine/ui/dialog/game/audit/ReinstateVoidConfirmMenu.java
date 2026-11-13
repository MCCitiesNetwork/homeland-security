package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.ReinstateVoidConfirmMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoid;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.RecordVoider;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidReplies;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidRules;
import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidedCharge;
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
 * Asks once before a void is reinstated, listing the wanted entries that are filed again and, for a
 * case, that it comes back cold if its status needed a scene. Confirming goes through
 * {@link RecordVoider#reinstate}, which re-checks everything before it changes anything. Once it is
 * done, the Voided list shows what was filed again at the top.
 */
public class ReinstateVoidConfirmMenu extends ConfirmScreen {

    private final @NotNull RecordVoider voider;
    private final @NotNull RecordVoid recordVoid;
    private final @NotNull List<VoidedCharge> charges;
    private final @NotNull ReinstateVoidConfirmMenuConfig text;

    private ReinstateVoidConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull RecordVoider voider,
            @NotNull RecordVoid recordVoid,
            @NotNull List<VoidedCharge> charges
    ) {
        super(plugin);
        this.voider = voider;
        this.recordVoid = recordVoid;
        this.charges = charges;
        this.text = new ReinstateVoidConfirmMenuConfig(plugin.getReinstateVoidConfirmMenuConfig(), plugin.getVoidHeadingConfig(), recordVoid.kind(),
                VoidReview.caseReference(recordVoid));
    }

    /**
     * Opens the confirmation on top of the void's review screen.
     *
     * @param charges the void's snapshot charges, as its review screen read them
     */
    static void open(@NotNull HomelandSecurity plugin, @NotNull RecordVoider voider, @NotNull Player viewer,
            @NotNull RecordVoid recordVoid, @NotNull List<VoidedCharge> charges) {
        MenuNavigator.open(viewer, new ReinstateVoidConfirmMenu(plugin, voider, recordVoid, charges));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ReinstateVoidConfirmMenu(plugin, voider, recordVoid, charges);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        Component lines = null;
        for (VoidedCharge charge : charges) {
            Component line = text.chargeLine(VoidReview.chargeValues(plugin, charge), charge.reason());
            lines = lines == null ? line : lines.append(line);
        }
        return List.of(MenuDialogs.text(style, text.infoText(charges.size(), lines)));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmLabel());
    }

    /** The nodes can be taken away while this sat on screen. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return VoidedListMenu.PERMISSION.has(player);
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player reviewer,
            @NotNull DialogResponseView response) {
        UUID voidUuid = recordVoid.voidUuid();

        // Another reviewer can have reinstated or deleted the void while this sat on screen.
        Optional<Outcome> stale = VoidReview.stale(voider, voidUuid, VoidRules.ReviewAction.REINSTATE);
        if (stale.isPresent()) {
            return stale.get().now();
        }

        // The voider completes on the main thread. A failure is said at the top of the void's screen;
        // success lands on the Voided list.
        return voider.reinstate(reviewer, voidUuid).handle((_, failure) -> {
            if (failure != null) {
                return Outcome.done(StatusLine.error(VoidReplies.failureText(failure)));
            }
            return Outcome.ok(text.text(text.settings().reinstatedStatus(),
                    Map.of("%charges%", String.valueOf(charges.size()))), VoidedListMenu.class);
        });
    }
}
