package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Read-only detail view of a single jail history event, opened by clicking a row in
 * {@link JailHistoryMenu}. All event data arrives pre-bound as placeholders in the config
 * (the actor already resolved by the history menu), so the menu itself only handles navigation:
 * Back rebuilds the history menu on the page the entry was opened from.
 */
@Dialog
public class JailEntryMenu extends HomelandSecurityMenu<JailEntryMenuConfig> {

	private final HomelandSecurity plugin;
	private final CriminalRecord criminalRecord;
	private final String playerName;
	private final int returnPage;

	public JailEntryMenu(
			@NotNull JailEntryMenuConfig config,
			@NotNull HomelandSecurity plugin,
			@NotNull CriminalRecord criminalRecord,
			@NotNull String playerName,
			int returnPage
	) {
		super(config);
		this.plugin = plugin;
		this.criminalRecord = criminalRecord;
		this.playerName = playerName;
		this.returnPage = returnPage;
	}

	@DialogBody(id = "entry_detail", order = 1)
	public PlainMessageDialogBody getEntryDetailBody() {
		return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
				config.getEntryDetail(), config.getEntryDetailWidth()
		);
	}

	@DialogButton(id = "back", order = 1)
	public ActionButton.Builder getBackButton() {
		return ActionButton.builder(config.getBackButton())
				.width(config.getBackButtonWidth());
	}

	@DialogButtonHandler(buttonId = "back")
	public void handleBack(@NotNull DialogContext context) {
		if (!(context.getAudience() instanceof Player player)) return;

		JailHistoryMenu.open(player, plugin, criminalRecord, playerName, returnPage);
	}
}
