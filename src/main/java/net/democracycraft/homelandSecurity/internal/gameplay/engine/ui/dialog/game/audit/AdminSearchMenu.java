package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.audit;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminInvestigationSearch;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearchResolution;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AdminSearches;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit.AdminSearchMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * The admin search input: a text field for a player (name or UUID) and a single-option cycle for
 * the search type, submitted by a Search button that runs the query and opens the results.
 */
@Dialog
public class AdminSearchMenu extends HomelandSecurityMenu<AdminSearchMenuConfig> {

    private static final String PLAYER_INPUT = "player";
    private static final String TYPE_INPUT = "type";
    private static final String RESOLUTION_INPUT = "resolution";

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull AdminInvestigationSearch initialType;
    private final @NotNull AdminSearchResolution initialResolution;

    public AdminSearchMenu(
            @NotNull AdminSearchMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull AdminInvestigationSearch initialType,
            @NotNull AdminSearchResolution initialResolution
    ) {
        super(config);
        this.plugin = plugin;
        this.initialType = initialType;
        this.initialResolution = initialResolution;
    }

    /** Opens the input screen with the given type and resolution pre-selected. */
    public static void open(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull AdminInvestigationSearch initialType,
            @NotNull AdminSearchResolution initialResolution
    ) {
        Map<String, String> placeholders = Map.of(
                "%type%", initialType.id(), "%resolution%", initialResolution.id(), "%query%", "");
        AdminSearchMenu menu = new AdminSearchMenu(
                new AdminSearchMenuConfig(plugin.getAdminSearchMenuConfig(), placeholders),
                plugin, initialType, initialResolution);

        io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
        if (dialog != null) {
            viewer.showDialog(dialog);
        }
    }

    @net.democracycraft.democracyLib.api.dialog.DialogInput(id = PLAYER_INPUT, order = 1)
    public DialogInput getPlayerInput() {
        return DialogInput.text(
                PLAYER_INPUT,
                config.getPlayerInputWidth(),
                config.getPlayerInputLabel(),
                true,
                "",
                config.getPlayerInputMaxLength(),
                null
        );
    }

    @net.democracycraft.democracyLib.api.dialog.DialogInput(id = TYPE_INPUT, order = 2)
    public DialogInput getTypeInput() {
        return DialogInput.singleOption(
                TYPE_INPUT,
                config.getTypeInputWidth(),
                List.of(
                        SingleOptionDialogInput.OptionEntry.create(
                                AdminInvestigationSearch.SUSPECT.id(), config.getTypeSuspectLabel(),
                                initialType == AdminInvestigationSearch.SUSPECT),
                        SingleOptionDialogInput.OptionEntry.create(
                                AdminInvestigationSearch.VICTIM.id(), config.getTypeVictimLabel(),
                                initialType == AdminInvestigationSearch.VICTIM),
                        SingleOptionDialogInput.OptionEntry.create(
                                AdminInvestigationSearch.DETECTIVE.id(), config.getTypeDetectiveLabel(),
                                initialType == AdminInvestigationSearch.DETECTIVE)
                ),
                config.getTypeInputLabel(),
                true
        );
    }

    @net.democracycraft.democracyLib.api.dialog.DialogInput(id = RESOLUTION_INPUT, order = 3)
    public DialogInput getResolutionInput() {
        return DialogInput.singleOption(
                RESOLUTION_INPUT,
                config.getResolutionInputWidth(),
                List.of(
                        SingleOptionDialogInput.OptionEntry.create(
                                AdminSearchResolution.DEFAULT.id(), config.getResolutionDefaultLabel(),
                                initialResolution == AdminSearchResolution.DEFAULT),
                        SingleOptionDialogInput.OptionEntry.create(
                                AdminSearchResolution.SELF_DEFENCE.id(), config.getResolutionSelfDefenceLabel(),
                                initialResolution == AdminSearchResolution.SELF_DEFENCE)
                ),
                config.getResolutionInputLabel(),
                true
        );
    }

    @DialogButton(id = "search", order = 1)
    public ActionButton.Builder getSearchButton() {
        return ActionButton.builder(config.getSearchButton())
                .width(config.getSearchButtonWidth())
                .action(DialogAction.customClick((response, audience) -> {
                    if (!(audience instanceof Player admin)) return;

                    String query = response.getText(PLAYER_INPUT);
                    String typeId = response.getText(TYPE_INPUT);
                    AdminInvestigationSearch type = AdminInvestigationSearch.fromId(typeId == null ? "" : typeId)
                            .orElse(initialType);
                    String resolutionId = response.getText(RESOLUTION_INPUT);
                    AdminSearchResolution resolution = AdminSearchResolution.fromId(resolutionId == null ? "" : resolutionId);

                    AdminSearches.run(plugin, admin, type, resolution, query == null ? "" : query.trim());
                }, ClickCallback.Options.builder().build()));
    }
}
