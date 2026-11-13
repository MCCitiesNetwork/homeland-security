package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.DeleteVoidedCaseConfirmMenuSettings;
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
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Asks once before a voided case is deleted outright, saying it cannot be undone. Confirming goes
 * through {@link RecordVoider#deleteVoidedCase}, which re-checks everything before it deletes. Once
 * it is done, the Voided list says so at the top.
 */
public class DeleteVoidedCaseConfirmMenu extends ConfirmScreen {

    private final @NotNull RecordVoider voider;
    private final @NotNull RecordVoid recordVoid;
    private final int charges;
    private final @NotNull ScreenText<DeleteVoidedCaseConfirmMenuSettings> text;

    private DeleteVoidedCaseConfirmMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull RecordVoider voider,
            @NotNull RecordVoid recordVoid,
            int charges
    ) {
        super(plugin);
        this.voider = voider;
        this.recordVoid = recordVoid;
        this.charges = charges;
        Map<String, String> placeholders = new HashMap<>();
        String caseReference = VoidReview.caseReference(recordVoid);
        placeholders.put("%case_reference%", caseReference == null ? "" : caseReference);
        placeholders.put("%charges%", String.valueOf(charges));
        this.text = new ScreenText<>(plugin.getDeleteVoidedCaseConfirmMenuConfig(), placeholders);
    }

    /**
     * Opens the confirmation on top of the void's review screen.
     *
     * @param charges how many wanted entries the void took off
     */
    static void open(@NotNull HomelandSecurity plugin, @NotNull RecordVoider voider, @NotNull Player viewer,
            @NotNull RecordVoid recordVoid, int charges) {
        MenuNavigator.open(viewer, new DeleteVoidedCaseConfirmMenu(plugin, voider, recordVoid, charges));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DeleteVoidedCaseConfirmMenu(plugin, voider, recordVoid, charges);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.text(style, text.text(text.settings().infoTextMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.IRREVERSIBLE;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().confirmLabel());
    }

    /** The nodes can be taken away while this sat on screen. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return VoidedListMenu.PERMISSION.has(player) && HomelandSecurityPermission.ADMIN_TOOLS.has(player);
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player admin,
            @NotNull DialogResponseView response) {
        UUID voidUuid = recordVoid.voidUuid();

        // Another reviewer can have reinstated or deleted the void while this sat on screen.
        Optional<Outcome> stale = VoidReview.stale(voider, voidUuid, VoidRules.ReviewAction.DELETE_CASE);
        if (stale.isPresent()) {
            return stale.get().now();
        }

        // The voider completes on the main thread. A failure is said at the top of the void's screen;
        // success lands on the Voided list.
        return voider.deleteVoidedCase(voidUuid).handle((_, failure) -> {
            if (failure != null) {
                return Outcome.done(StatusLine.error(VoidReplies.failureText(failure)));
            }
            return Outcome.ok(text.text(text.settings().deletedStatus()), VoidedListMenu.class);
        });
    }
}
