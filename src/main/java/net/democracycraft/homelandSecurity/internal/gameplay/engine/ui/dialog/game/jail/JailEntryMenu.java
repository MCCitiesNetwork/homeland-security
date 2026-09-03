package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.audit.AuditEntryMenus;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
	private final @NotNull JailHistoryDto entry;
	private final @NotNull Player viewer;

	public JailEntryMenu(
			@NotNull JailEntryMenuConfig config,
			@NotNull HomelandSecurity plugin,
			@NotNull CriminalRecord criminalRecord,
			@NotNull String playerName,
			int returnPage,
			@NotNull JailHistoryDto entry,
			@NotNull Player viewer
	) {
		super(config);
		this.plugin = plugin;
		this.criminalRecord = criminalRecord;
		this.playerName = playerName;
		this.returnPage = returnPage;
		this.entry = entry;
		this.viewer = viewer;
	}

	@DialogBody(id = "entry_detail", order = 1)
	public PlainMessageDialogBody getEntryDetailBody() {
		return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
				config.getEntryDetail(), config.getEntryDetailWidth()
		);
	}

	/**
	 * The audit search off this jailing: the cases it answered for, back to the previous jailing.
	 * Only for the audit permission - the return-null-to-hide contract for an action that does
	 * not apply to this viewer.
	 */
	@DialogButton(id = "audit", order = 1)
	public @Nullable ActionButton.Builder getAuditButton() {
		if (!HomelandSecurityPermission.AUDIT.has(viewer)) {
			return null;
		}
		return ActionButton.builder(config.getAuditButton())
				.width(config.getAuditButtonWidth());
	}

	@DialogButtonHandler(buttonId = "audit")
	public void handleAudit(@NotNull DialogContext context) {
		if (!(context.getAudience() instanceof Player player)) return;
		if (!HomelandSecurityPermission.AUDIT.has(player)) return;

		AuditEntryMenus.openForJailEntry(plugin, player, criminalRecord, playerName, entry,
				() -> JailHistoryMenu.open(player, plugin, criminalRecord, playerName, returnPage));
	}

	@DialogButton(id = "back", order = 2)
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
