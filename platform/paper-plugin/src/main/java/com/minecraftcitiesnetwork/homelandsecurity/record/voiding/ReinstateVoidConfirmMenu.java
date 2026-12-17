package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Asks once before a void is reinstated, listing the wanted entries that are filed again and, for a
 * case, what it comes back as: cold if its status needed a scene, as it was otherwise. Confirming goes through
 * {@link RecordVoider#reinstate}, which re-checks everything before it changes anything. Once it is
 * done, the Voided list shows what was filed again at the top.
 */
public class ReinstateVoidConfirmMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull RecordHost recordHost;

    private final @NotNull RecordVoider voider;
    private final @NotNull RecordVoid recordVoid;
    private final @NotNull List<VoidedCharge> charges;
    private final @NotNull ReinstateVoidConfirmMenuConfig text;
    /** What becomes of the case, worked out once its stored status was read; empty for a charge void. */
    private final @NotNull Component caseNote;

    private ReinstateVoidConfirmMenu(
            @NotNull RecordHost plugin,
            @NotNull RecordVoider voider,
            @NotNull RecordVoid recordVoid,
            @NotNull List<VoidedCharge> charges,
            @NotNull ReinstateVoidConfirmMenuConfig text,
            @NotNull Component caseNote
    ) {
        super(plugin);
        this.recordHost = plugin;
        this.voider = voider;
        this.recordVoid = recordVoid;
        this.charges = charges;
        this.text = text;
        this.caseNote = caseNote;
    }

    private static @NotNull ReinstateVoidConfirmMenuConfig textFor(@NotNull RecordHost plugin, @NotNull RecordVoid recordVoid) {
        return VoidReview.caseReference(recordVoid)
                .map(caseReference -> new ReinstateVoidConfirmMenuConfig(plugin.reinstateVoidConfirmMenuConfig(),
                        plugin.voidHeadingConfig(), recordVoid.kind(), caseReference))
                .orElseGet(() -> new ReinstateVoidConfirmMenuConfig(plugin.reinstateVoidConfirmMenuConfig(),
                        plugin.voidHeadingConfig(), recordVoid.kind()));
    }

    /**
     * Opens the confirmation on top of the void's review screen, once the case's stored status is
     * read, so it can say what the case comes back as.
     *
     * @param charges the void's snapshot charges, as its review screen read them
     */
    static void open(@NotNull RecordHost plugin, @NotNull RecordVoider voider, @NotNull Player viewer,
            @NotNull RecordVoid recordVoid, @NotNull List<VoidedCharge> charges) {
        MenuNavigator.show(plugin, viewer, MenuNavigator.Placement.ON_TOP, voider.statusBeforeVoid(recordVoid),
                status -> {
                    ReinstateVoidConfirmMenuConfig text = textFor(plugin, recordVoid);
                    Component caseNote = status.map(text::caseNote).orElseGet(text::caseNoteNotKnown);
                    return Opening.screen(new ReinstateVoidConfirmMenu(plugin, voider, recordVoid, charges, text, caseNote));
                });
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ReinstateVoidConfirmMenu(recordHost, voider, recordVoid, charges, text, caseNote);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        List<Component> lines = new ArrayList<>();
        for (VoidedCharge charge : charges) {
            lines.add(text.chargeLine(VoidReview.chargeValues(recordHost, charge), charge.reason().orElse("")));
        }
        return List.of(MenuDialogs.text(style, text.infoText(charges.size(), lines, caseNote)));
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
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player reviewer,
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
            return Outcome.ok(text.text(text.settings().voidReinstatedResult(),
                    Map.of("%charges%", String.valueOf(charges.size()))), VoidedListMenu.class);
        });
    }
}
