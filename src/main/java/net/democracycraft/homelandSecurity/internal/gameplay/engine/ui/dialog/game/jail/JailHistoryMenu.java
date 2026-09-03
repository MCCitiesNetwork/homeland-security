package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.PlainMessageDialogBody;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.DialogButtonHandler;
import net.democracycraft.democracyLib.api.dialog.factory.DialogContext;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.data.record.JailHistoryDto;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailEntryMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.jail.JailHistoryMenuConfig;
import net.kyori.adventure.text.event.ClickCallback;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record.CriminalRecordMenu;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Menu that displays a paginated list of jail history events (jailed and released), newest first.
 * <p>
 * Opened only through {@link #open}: actor identifiers that are UUIDs are resolved to usernames
 * via the MojangService <em>before</em> the menu is built, so rendering is synchronous and never
 * blocks on a future. Non-UUID actors (system identifiers like {@code system:expiry}) are shown
 * as-is. Pagination rebuilds the menu through {@link #open} again — dialogs have no in-place
 * refresh.
 */
@Dialog
public class JailHistoryMenu extends HomelandSecurityMenu<JailHistoryMenuConfig> {

	private static final int ITEMS_PER_PAGE = 5;
	private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm");

	private final CriminalRecord criminalRecord;
	private final String playerName;
	private final List<JailHistoryDto> history;
	private final Map<String, String> resolvedActorNames;
	private final int currentPage;
	private final HomelandSecurity plugin;

	private JailHistoryMenu(
			@NotNull JailHistoryMenuConfig config,
			@NotNull CriminalRecord criminalRecord,
			@NotNull String playerName,
			@NotNull List<JailHistoryDto> history,
			@NotNull Map<String, String> resolvedActorNames,
			int currentPage,
			@NotNull HomelandSecurity plugin
	) {
		super(config);
		this.criminalRecord = criminalRecord;
		this.playerName = playerName;
		this.history = history;
		this.resolvedActorNames = resolvedActorNames;
		this.currentPage = currentPage;
		this.plugin = plugin;
	}

	/**
	 * Resolves the requested page's actor names asynchronously, then builds and shows the menu on
	 * the main thread.
	 */
	public static void open(
			@NotNull Player viewer,
			@NotNull HomelandSecurity plugin,
			@NotNull CriminalRecord criminalRecord,
			@NotNull String playerName,
			int page
	) {
		List<JailHistoryDto> history = new ArrayList<>(criminalRecord.getJailHistory());
		history.sort(Comparator.comparingLong(JailHistoryDto::eventAtEpochMs).reversed());

		int totalPages = Math.max(1, (int) Math.ceil((double) history.size() / ITEMS_PER_PAGE));
		int clampedPage = Math.clamp(page, 0, totalPages - 1);

		Map<String, String> resolvedActorNames = new ConcurrentHashMap<>();
		List<CompletableFuture<Void>> nameLookups = new ArrayList<>();

		for (JailHistoryDto entry : pageEntries(history, clampedPage)) {
			String actorIdentifier = entry.actorIdentifier();
			if (actorIdentifier == null || resolvedActorNames.containsKey(actorIdentifier)) {
				continue;
			}

			UUID actorUuid;
			try {
				actorUuid = UUID.fromString(actorIdentifier);
			} catch (IllegalArgumentException notAUuid) {
				continue; // system identifiers render as-is
			}

			nameLookups.add(plugin.getMojangService().getName(actorUuid)
					.thenAccept(name -> {
						if (name != null) {
							resolvedActorNames.put(actorIdentifier, name);
						}
					})
					.exceptionally(ex -> null)); // unresolved actors fall back to the raw identifier
		}

		CompletableFuture.allOf(nameLookups.toArray(new CompletableFuture[0]))
				.thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
					if (!viewer.isOnline()) {
						return;
					}

					Map<String, String> placeholders = new HashMap<>();
					placeholders.put("%player_name%", playerName);
					placeholders.put("%current_page%", String.valueOf(clampedPage + 1));
					placeholders.put("%total_pages%", String.valueOf(totalPages));

					JailHistoryMenuConfig config = new JailHistoryMenuConfig(
							plugin.getJailMenuConfigProvider().getJailHistoryMenuConfig(),
							placeholders
					);

					JailHistoryMenu menu = new JailHistoryMenu(
							config, criminalRecord, playerName, history,
							Map.copyOf(resolvedActorNames), clampedPage, plugin
					);

					io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(menu);
					if (dialog != null) {
						viewer.showDialog(dialog);
					}
				}));
	}

	private static @NotNull List<JailHistoryDto> pageEntries(@NotNull List<JailHistoryDto> history, int page) {
		int start = page * ITEMS_PER_PAGE;
		if (start >= history.size()) {
			return List.of();
		}
		return history.subList(start, Math.min(start + ITEMS_PER_PAGE, history.size()));
	}

	private int getTotalPages() {
		return Math.max(1, (int) Math.ceil((double) history.size() / ITEMS_PER_PAGE));
	}

	@DialogBody(id = "player_name", order = 1)
	public PlainMessageDialogBody getPlayerNameBody() {
		return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
				config.getPlayerName(), config.getPlayerNameWidth()
		);
	}

	@DialogBody(id = "page_info", order = 2)
	public PlainMessageDialogBody getPageInfoBody() {
		return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(
				config.getPageInfo(), config.getPageInfoWidth()
		);
	}

	@DialogButton(id = "jail_events", order = 1)
	public List<ActionButton> getJailEventButtons() {
		List<JailHistoryDto> entries = pageEntries(history, currentPage);

		if (entries.isEmpty()) {
			return List.of(
					ActionButton.builder(config.getNoJailHistoryMessage())
							.width(config.getJailEventWidth())
							.build()
			);
		}

		List<ActionButton> buttons = new ArrayList<>();
		for (JailHistoryDto entry : entries) {
			Map<String, String> eventPlaceholders = new HashMap<>();
			eventPlaceholders.put("%player_name%", playerName);
			eventPlaceholders.put("%event_type%", entry.eventType().getId());
			eventPlaceholders.put("%date%", DATE_FORMAT.format(new Date(entry.eventAtEpochMs())));
			// Read each nullable field once: re-calling the accessor after the null check leaves the
			// value unproven for the compiler and unboxing sentenceLengthMs would be a warning.
			String reason = entry.reason();
			String jailRegion = entry.jailRegionIdentifier();
			Long sentenceLengthMs = entry.sentenceLengthMs();

			eventPlaceholders.put("%actor%", displayActor(entry.actorIdentifier()));
			eventPlaceholders.put("%reason%", reason != null ? reason : "N/A");
			eventPlaceholders.put("%region%", jailRegion != null ? jailRegion : "N/A");
			eventPlaceholders.put("%sentence%", sentenceLengthMs != null
					? DurationUtil.format(sentenceLengthMs)
					: "N/A");
			eventPlaceholders.put("%remaining%", remainingDisplay(entry));

			// Rows are a button list, so each one carries its own built action: clicking opens the
			// detail view of that event, with all its data pre-bound as config placeholders.
			buttons.add(ActionButton.builder(config.getJailEvent(eventPlaceholders))
					.width(config.getJailEventWidth())
					.action(DialogAction.customClick((response, audience) -> {
						if (!(audience instanceof Player clicking)) return;
						openEntryDetail(clicking, entry, eventPlaceholders);
					}, ClickCallback.Options.builder().build()))
					.build());
		}

		return buttons;
	}

	private void openEntryDetail(
			@NotNull Player viewer,
			@NotNull JailHistoryDto entry,
			@NotNull Map<String, String> eventPlaceholders
	) {
		JailEntryMenuConfig entryConfig = new JailEntryMenuConfig(
				plugin.getJailMenuConfigProvider().getJailEntryMenuConfig(),
				eventPlaceholders
		);

		JailEntryMenu entryMenu = new JailEntryMenu(entryConfig, plugin, criminalRecord, playerName, currentPage, entry, viewer);
		io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(entryMenu);
		if (dialog != null) {
			viewer.showDialog(dialog);
		}
	}

	private @NotNull String displayActor(String actorIdentifier) {
		if (actorIdentifier == null) {
			return "N/A";
		}
		return PlayerNames.displayActor(actorIdentifier, resolvedActorNames.get(actorIdentifier));
	}

	/**
	 * Live remaining time of a JAIL entry: the formatted countdown while this row is the active
	 * sentence, and the word Finished once it is served, superseded or closed. RELEASE rows are
	 * always Finished.
	 */
	private @NotNull String remainingDisplay(@NotNull JailHistoryDto entry) {
		if (entry.eventType() != JailHistoryDto.JailHistoryType.JAIL) {
			return "Finished";
		}
		try {
			var jailingManager = plugin.getJailingManager();
			boolean isActiveRow = jailingManager.getActiveSentence(entry.criminalUniqueIdentifier())
					.map(row -> entry.changeUuid().equals(row.getChangeUuid()))
					.orElse(false);
			if (isActiveRow) {
				long remainingMs = jailingManager.getRemainingSentenceMs(entry.criminalUniqueIdentifier()).orElse(0L);
				if (remainingMs > 0) {
					return DurationUtil.format(remainingMs);
				}
			}
		} catch (IllegalStateException notReady) {
			return "N/A";
		}
		return "Finished";
	}

	@DialogButton(id = "previous_page", order = 2)
	public ActionButton.Builder getPreviousPageButton() {
		if (currentPage <= 0) {
			return null; // returning null hides the button
		}
		return ActionButton.builder(config.getPreviousPageButton())
				.width(config.getPreviousPageButtonWidth());
	}

	@DialogButtonHandler(buttonId = "previous_page")
	public void handlePreviousPage(@NotNull DialogContext context) {
		if (!(context.getAudience() instanceof Player player)) return;
		open(player, plugin, criminalRecord, playerName, currentPage - 1);
	}

	@DialogButton(id = "next_page", order = 3)
	public ActionButton.Builder getNextPageButton() {
		if (currentPage >= getTotalPages() - 1) {
			return null; // returning null hides the button
		}
		return ActionButton.builder(config.getNextPageButton())
				.width(config.getNextPageButtonWidth());
	}

	@DialogButtonHandler(buttonId = "next_page")
	public void handleNextPage(@NotNull DialogContext context) {
		if (!(context.getAudience() instanceof Player player)) return;
		open(player, plugin, criminalRecord, playerName, currentPage + 1);
	}

	@DialogButton(id = "back", order = 4)
	public ActionButton.Builder getBackButton() {
		return ActionButton.builder(config.getBackButton())
				.width(config.getBackButtonWidth());
	}

	@DialogButtonHandler(buttonId = "back")
	public void handleBack(@NotNull DialogContext context) {
		if (!(context.getAudience() instanceof Player player)) return;

		Map<String, String> placeholders = new HashMap<>();
		placeholders.put("%player_name%", playerName);
		placeholders.put("%created_at%", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(criminalRecord.getCreatedAtEpochMs())));
		placeholders.put("%wanted_level%", String.valueOf(criminalRecord.getWantedLevel()));
		placeholders.put("%involved_count%", String.valueOf(criminalRecord.getInvolvedInvestigations().size()));

		CriminalRecordMenuConfig recordConfig = new CriminalRecordMenuConfig(
				HomelandSecurityApi.getInstance().getCriminalRecordMenuConfig(), placeholders);

		CriminalRecordMenu recordMenu = new CriminalRecordMenu(criminalRecord, recordConfig, playerName, plugin);
		io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(recordMenu);
		if (dialog != null) {
			player.showDialog(dialog);
		}
	}
}
