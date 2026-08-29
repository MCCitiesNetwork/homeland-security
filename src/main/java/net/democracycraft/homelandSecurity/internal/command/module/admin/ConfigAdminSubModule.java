package net.democracycraft.homelandSecurity.internal.command.module.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.module.SubModule;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigInspector;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigManager;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;

/**
 * {@code /hs admin config <config>} - inspects any registered configuration: YAML syntax check,
 * a preview of every declared field (missing keys flagged, since they load silently as
 * null/0/false), and the parsed MiniMessage render of every string value that carries tags.
 * Fully generic: the field list comes from the config registry, not from per-config code.
 */
public class ConfigAdminSubModule implements SubModule {

    /** Raw string values longer than this are truncated in chat; the parsed preview stays full. */
    private static final int RAW_PREVIEW_LENGTH = 60;

    /** List fields print at most this many elements before summarizing the rest. */
    private static final int MAX_LIST_ELEMENTS = 10;

    private final HomelandSecurity plugin;

    public ConfigAdminSubModule(@NotNull HomelandSecurity plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getName() {
        return "config";
    }

    @Override
    public @NotNull Component getDescription() {
        return Component.text("Inspects a registered config: syntax, fields and parsed values");
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public @NotNull String getPermission() {
        return HomelandSecurityPermission.ADMIN_TOOLS.getPermission();
    }

    @Override
    public @NotNull List<@NotNull String> getCompletions(@NotNull CommandSender sender, @NotNull String[] args) {
        if (args.length != 1) {
            return List.of();
        }

        String partial = args[0].toLowerCase();
        return configManager().getConfigNames().stream()
                .filter(name -> name.toLowerCase().startsWith(partial))
                .toList();
    }

    @Override
    public boolean execute(@NotNull CommandSender sender, @NotNull String[] args) {
        ConfigManager configManager;
        try {
            configManager = plugin.getConfigManager();
        } catch (IllegalStateException notReady) {
            sender.sendMessage(Component.text("Configs are not registered yet, try again in a moment.", NamedTextColor.RED));
            return true;
        }

        var registered = configManager.getConfig(args[0]);
        if (registered.isEmpty()) {
            sender.sendMessage(Component.text("Unknown config: " + args[0] + ". Use tab completion to list the "
                    + configManager.getConfigNames().size() + " registered configs.", NamedTextColor.RED));
            return true;
        }

        new ConfigInspector(plugin).inspectAsync(registered.get())
                .thenAccept(inspection -> plugin.getServer().getScheduler().runTask(plugin,
                        () -> render(sender, inspection)))
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            sender.sendMessage(Component.text("Failed to inspect config: " + ex.getMessage(), NamedTextColor.RED)));
                    return null;
                });
        return true;
    }

    private @NotNull ConfigManager configManager() {
        try {
            return plugin.getConfigManager();
        } catch (IllegalStateException notReady) {
            return new ConfigManager(plugin); // empty registry: completions simply offer nothing
        }
    }

    private void render(@NotNull CommandSender sender, @NotNull ConfigInspector.ConfigInspection inspection) {
        sender.sendMessage(Component.text()
                .append(Component.text("=== Config: ", NamedTextColor.GOLD))
                .append(Component.text(inspection.name(), NamedTextColor.YELLOW))
                .append(Component.text(" ===", NamedTextColor.GOLD))
                .build());
        sender.sendMessage(Component.text("File: " + inspection.filePath(), NamedTextColor.GRAY));

        if (!inspection.fileExists()) {
            sender.sendMessage(Component.text("The file does not exist yet - it is created with defaults on the next load. "
                    + "Every field below will load as null/0/false.", NamedTextColor.YELLOW));
        } else if (inspection.syntaxError() != null) {
            sender.sendMessage(Component.text()
                    .append(Component.text("Syntax: FAILED - ", NamedTextColor.RED))
                    .append(Component.text(compact(inspection.syntaxError(), 240), NamedTextColor.GRAY)
                            .hoverEvent(Component.text(inspection.syntaxError())))
                    .build());
        } else {
            sender.sendMessage(Component.text("Syntax: OK", NamedTextColor.GREEN));
        }

        if (!inspection.fieldMetadataAvailable()) {
            sender.sendMessage(Component.text("Field metadata could not be resolved for this config; showing the raw file keys instead.", NamedTextColor.YELLOW));
        }

        sender.sendMessage(Component.text("Fields (" + inspection.fields().size() + "):", NamedTextColor.GOLD));
        for (ConfigInspector.FieldReport field : inspection.fields()) {
            renderField(sender, field);
        }

        if (!inspection.unknownKeys().isEmpty()) {
            sender.sendMessage(Component.text("Unknown keys (present in the file but read by no field): "
                    + String.join(", ", inspection.unknownKeys()), NamedTextColor.YELLOW));
        }
    }

    private void renderField(@NotNull CommandSender sender, @NotNull ConfigInspector.FieldReport field) {
        Component keyComponent = Component.text("  " + field.key(), NamedTextColor.AQUA);
        if (!field.comment().isBlank()) {
            keyComponent = keyComponent.hoverEvent(Component.text(field.comment(), NamedTextColor.GRAY));
        }

        if (!field.present()) {
            sender.sendMessage(keyComponent
                    .append(Component.text(" [" + field.typeName() + "] ", NamedTextColor.DARK_GRAY))
                    .append(Component.text("MISSING", NamedTextColor.RED)
                            .hoverEvent(Component.text("Absent keys load silently: null for objects, 0/false for primitives.", NamedTextColor.GRAY))));
            return;
        }

        Object value = field.value();
        if (value instanceof List<?> list) {
            sender.sendMessage(keyComponent
                    .append(Component.text(" [" + field.typeName() + "] ", NamedTextColor.DARK_GRAY))
                    .append(Component.text(list.size() + " element(s)", NamedTextColor.WHITE)));

            int shown = 0;
            for (Object element : list) {
                if (shown++ >= MAX_LIST_ELEMENTS) {
                    sender.sendMessage(Component.text("    ... and " + (list.size() - MAX_LIST_ELEMENTS) + " more", NamedTextColor.DARK_GRAY));
                    break;
                }
                sender.sendMessage(valueLine("    - ", String.valueOf(element)));
            }
            return;
        }

        if (value instanceof String string) {
            sender.sendMessage(keyComponent
                    .append(Component.text(" [" + field.typeName() + "] ", NamedTextColor.DARK_GRAY))
                    .append(Component.text("\"" + compact(string, RAW_PREVIEW_LENGTH) + "\"", NamedTextColor.WHITE)
                            .hoverEvent(Component.text(string))));
            if (hasMiniMessageTags(string)) {
                sender.sendMessage(Component.text("    parsed: ", NamedTextColor.DARK_GRAY)
                        .append(MiniMessageUtil.parseOrPlain(string, Map.of())));
            }
            return;
        }

        sender.sendMessage(keyComponent
                .append(Component.text(" [" + field.typeName() + "] ", NamedTextColor.DARK_GRAY))
                .append(Component.text(String.valueOf(value), NamedTextColor.WHITE)));
    }

    /**
     * A raw list element or string line, with its MiniMessage render appended when it carries tags.
     */
    private @NotNull Component valueLine(@NotNull String prefix, @NotNull String raw) {
        Component line = Component.text(prefix, NamedTextColor.DARK_GRAY)
                .append(Component.text("\"" + compact(raw, RAW_PREVIEW_LENGTH) + "\"", NamedTextColor.WHITE)
                        .hoverEvent(Component.text(raw)));
        if (hasMiniMessageTags(raw)) {
            line = line.append(Component.text(" -> ", NamedTextColor.DARK_GRAY))
                    .append(MiniMessageUtil.parseOrPlain(raw, Map.of()));
        }
        return line;
    }

    private static boolean hasMiniMessageTags(@NotNull String raw) {
        return raw.indexOf('<') >= 0;
    }

    private static @NotNull String compact(@NotNull String text, int maxLength) {
        String flat = text.replace('\n', ' ').replace("\r", "");
        return flat.length() <= maxLength ? flat : flat.substring(0, maxLength) + "...";
    }
}
