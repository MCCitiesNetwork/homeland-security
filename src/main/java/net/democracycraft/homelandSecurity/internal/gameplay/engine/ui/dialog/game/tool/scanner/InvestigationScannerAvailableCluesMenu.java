package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.tool.scanner;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import net.democracycraft.democracyLib.api.dialog.Dialog;
import net.democracycraft.democracyLib.api.dialog.DialogBody;
import net.democracycraft.democracyLib.api.dialog.DialogButton;
import net.democracycraft.democracyLib.api.dialog.factory.DialogFactory;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.HomelandSecurityApi;
import net.democracycraft.homelandSecurity.api.gameplay.investigation.clues.ItemClue;
import net.democracycraft.homelandSecurity.api.gameplay.tool.scanner.InvestigationScanner;
import net.democracycraft.homelandSecurity.api.service.InvestigationProgressManager;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.InvestigationScannerAvailableCluesMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.tool.scanner.ItemClueScannerMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.HomelandSecurityMenu;
import net.democracycraft.homelandSecurity.internal.util.namespace.HomelandSecurityNamespacedKey;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

@Dialog
public class InvestigationScannerAvailableCluesMenu extends HomelandSecurityMenu<InvestigationScannerAvailableCluesMenuConfig> {

    private final HomelandSecurity plugin;
    private final @NotNull InvestigationScanner scanner;
    private final @NotNull List<ResolvedClue> resolvedClues;
    private final @NotNull Set<UUID> scannedClueIds;

    private InvestigationScannerAvailableCluesMenu(
            @NotNull InvestigationScannerAvailableCluesMenuConfig config,
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationScanner scanner,
            @NotNull List<ResolvedClue> resolvedClues,
            @NotNull Set<UUID> scannedClueIds
    ) {
        super(config);
        this.plugin = plugin;
        this.scanner = scanner;
        this.resolvedClues = resolvedClues;
        this.scannedClueIds = scannedClueIds;
    }

    /**
     * Resolves the player's inventory clues, fetches their scan status asynchronously, and only
     * then builds and shows the menu on the main thread. This is the only way to open the menu:
     * button rendering stays synchronous over the precomputed set, so no progress future is ever
     * blocked on ({@code join()} on the main thread is forbidden).
     * <p>
     * A scan-status lookup that fails is treated as not-scanned, so a transient error never blocks
     * the whole clue list from rendering.
     */
    public static void open(
            @NotNull Player player,
            @NotNull HomelandSecurity plugin,
            @NotNull InvestigationScanner scanner
    ) {
        List<ResolvedClue> resolvedClues = resolveCluesFromInventory(plugin, player);
        InvestigationProgressManager progressManager = plugin.getInvestigationProgressManager();

        List<CompletableFuture<UUID>> scannedLookups = resolvedClues.stream()
                .map(resolved -> progressManager
                        .hasScannedClue(resolved.investigationId(), player.getUniqueId(), resolved.clue().getUniqueIdentifier())
                        .thenApply(scanned -> scanned ? resolved.clue().getUniqueIdentifier() : null)
                        .exceptionally(_ -> null))
                .toList();

        CompletableFuture.allOf(scannedLookups.toArray(new CompletableFuture[0]))
                .thenRun(() -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }

                    Set<UUID> scannedClueIds = new HashSet<>();
                    for (CompletableFuture<UUID> lookup : scannedLookups) {
                        UUID scannedId = lookup.getNow(null);
                        if (scannedId != null) {
                            scannedClueIds.add(scannedId);
                        }
                    }

                    io.papermc.paper.dialog.Dialog dialog = DialogFactory.create(
                            new InvestigationScannerAvailableCluesMenu(
                                    plugin.getInvestigationScannerAvailableCluesMenuConfig(),
                                    plugin,
                                    scanner,
                                    resolvedClues,
                                    scannedClueIds
                            )
                    );

                    if (dialog != null) {
                        player.showDialog(dialog);
                    }
                }));
    }

    /**
     * Resolves all ItemClues present in the player's inventory by reading PDC data.
     * Filters out items without both CLUE and INVESTIGATION keys.
     */
    private static @NotNull List<ResolvedClue> resolveCluesFromInventory(@NotNull HomelandSecurity plugin, @NotNull Player player) {
        var resolved = new ArrayList<ResolvedClue>();

        Stream.of(player.getInventory().getContents())
                .filter(Objects::nonNull)
                .filter(item -> item.getPersistentDataContainer().has(HomelandSecurityNamespacedKey.CLUE.getKey()))
                .forEach(item -> {
                    var pdc = item.getPersistentDataContainer();
                    var investigationStr = pdc.get(
                            HomelandSecurityNamespacedKey.INVESTIGATION.getKey(),
                            PersistentDataType.STRING
                    );
                    var clueStr = pdc.get(
                            HomelandSecurityNamespacedKey.CLUE.getKey(),
                            PersistentDataType.STRING
                    );

                    if (investigationStr == null || clueStr == null) return;

                    try {
                        var investigationId = UUID.fromString(investigationStr);
                        var investigation = plugin.getInvestigationManager().getInvestigation(investigationId);

                        if (investigation != null) {
                            investigation.getClueManager().getCluesByType(ItemClue.class).forEach(clue -> {
                                if (clue.getUniqueIdentifier().toString().equalsIgnoreCase(clueStr)) {
                                    resolved.add(new ResolvedClue(clue, investigationId));
                                }
                            });
                        }
                    } catch (IllegalArgumentException ignored) {
                    }
                });

        return resolved;
    }

    @DialogBody(id = "available_clues_title", order = 1)
    public io.papermc.paper.registry.data.dialog.body.DialogBody cluesMenuIntroduction() {
        return io.papermc.paper.registry.data.dialog.body.DialogBody.plainMessage(config.getCluesMenuIntroduction());
    }

    /**
     * Builds one button per ItemClue resolved when this menu was opened.
     * Clicking a button opens ItemClueScannerMenu for that specific clue.
     */
    @DialogButton(id = "clue_buttons", order = 2)
    public List<ActionButton> clueButtons() {
        var list = new ArrayList<ActionButton>();

        for (ResolvedClue resolvedClue : resolvedClues) {
            ItemClue itemClue = resolvedClue.clue();

            String clueName = PlainTextComponentSerializer.plainText()
                    .serialize(itemClue.getKeyedDescribable().getName());
            String clueDescription = PlainTextComponentSerializer.plainText()
                    .serialize(itemClue.getKeyedDescribable().getDescription());

            boolean alreadyScanned = scannedClueIds.contains(itemClue.getUniqueIdentifier());

            Component label = itemClue.getKeyedDescribable().getName();
            if (alreadyScanned) {
                label = label.color(TextColor.color(0x6B1E27))
                        .decorate(TextDecoration.STRIKETHROUGH);
            }

            ActionButton button = ActionButton.builder(label)
                    .action(DialogAction.customClick(
                            (_, audience) -> {
                                if (!(audience instanceof Player clickingPlayer)) return;

                                io.papermc.paper.dialog.Dialog clueDialog = DialogFactory.create(
                                        new ItemClueScannerMenu(
                                                itemClue,
                                                new ItemClueScannerMenuConfig(
                                                        HomelandSecurityApi.getInstance().getItemClueScannerMenuConfig(),
                                                        Map.of(
                                                                "%clue_name%", clueName,
                                                                "%clue_description%", clueDescription
                                                        )
                                                ),
                                                plugin,
                                                scanner
                                        )
                                );

                                if (clueDialog != null) {
                                    clickingPlayer.showDialog(clueDialog);
                                }
                            },
                            ClickCallback.Options.builder().build()
                    ))
                    .build();

            list.add(button);
        }

        return list;
    }

    private record ResolvedClue(@NotNull ItemClue clue, @NotNull UUID investigationId) {}
}
