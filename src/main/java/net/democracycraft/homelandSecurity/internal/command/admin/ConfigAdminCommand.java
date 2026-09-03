package net.democracycraft.homelandSecurity.internal.command.admin;

import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.command.HomelandSecurityCommandBean;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigInspector;
import net.democracycraft.homelandSecurity.internal.data.config.ConfigManager;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.Command;
import org.incendo.cloud.context.CommandContext;
import org.incendo.cloud.description.Description;
import org.incendo.cloud.paper.util.sender.Source;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import static net.democracycraft.homelandSecurity.internal.command.parser.ConfigNameParser.configNameParser;

/**
 * {@code /hs admin config <config>} - inspects any registered configuration: YAML syntax check,
 * a preview of every declared field (missing keys flagged, since they load silently as
 * null/0/false), and the parsed MiniMessage render of every string value that carries tags.
 * Fully generic: the field list comes from the config registry, not from per-config code.
 * <p>
 * The field dump below is deliberately not templated in messages.yml: it is a developer's view of
 * whatever fields a config happens to declare, with hovers carrying the untruncated values, and it
 * has no fixed shape a template could describe.
 */
public record ConfigAdminCommand(@NotNull HomelandSecurity plugin) implements HomelandSecurityCommandBean.Single {

    /** Raw string values longer than this are truncated in chat; the parsed preview stays full. */
    private static final int RAW_PREVIEW_LENGTH = 60;

    /** List fields print at most this many elements before summarizing the rest. */
    private static final int MAX_LIST_ELEMENTS = 10;

    private static final String CONFIG = "config";

    public ConfigAdminCommand {
        Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public @NotNull Command<? extends Source> command(@NotNull Command.Builder<Source> builder) {
        return builder
                .literal("admin")
                .literal("config")
                .commandDescription(Description.of(
                        "Inspects a registered config: syntax, fields and parsed values"))
                .permission(HomelandSecurityPermission.ADMIN_TOOLS.getPermission())
                // The parser owns "is this a real config": an unknown name never reaches the
                // handler, and the same registry drives both the suggestion and the check.
                .required(CONFIG, configNameParser(plugin))
                .handler(this::execute)
                .build();
    }

    private void execute(@NotNull CommandContext<Source> context) {
        CommandSender sender = context.sender().source();
        String name = context.get(CONFIG);

        ConfigManager configManager;
        try {
            configManager = plugin.getConfigManager();
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_NOT_REGISTERED);
            return;
        }

        Optional<ConfigManager.RegisteredConfig> registered = configManager.getConfig(name);
        if (registered.isEmpty()) {
            // The parser accepted the name against the registry, so this only fires if the config
            // deregistered between completion and execution.
            Messages.send(sender, MessageKeys.ADMIN_CFG_UNKNOWN, Messages.value("config", name));
            return;
        }

        new ConfigInspector(plugin).inspectAsync(registered.get())
                .thenAccept(inspection -> plugin.getServer().getScheduler().runTask(plugin,
                        () -> render(sender, inspection)))
                .exceptionally(ex -> {
                    plugin.getServer().getScheduler().runTask(plugin, () ->
                            Messages.send(sender, MessageKeys.ADMIN_CFG_INSPECT_FAILED, Messages.value("error", ex.getMessage())));
                    return null;
                });
    }

    private void render(@NotNull CommandSender sender, @NotNull ConfigInspector.ConfigInspection inspection) {
        Messages.send(sender, MessageKeys.ADMIN_CFG_HEADER, Messages.value("config", inspection.name()));
        Messages.send(sender, MessageKeys.ADMIN_CFG_FILE, Messages.value("file", inspection.filePath()));

        if (!inspection.fileExists()) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_FILE_MISSING);
        } else if (inspection.syntaxError() != null) {
            // The hover carries the untruncated error, so the detail is a component rather than a
            // value and goes in as markup.
            Messages.send(sender, MessageKeys.ADMIN_CFG_SYNTAX_FAILED, Messages.markup("error",
                    Component.text(compact(inspection.syntaxError(), 240), NamedTextColor.GRAY)
                            .hoverEvent(Component.text(inspection.syntaxError()))));
        } else {
            Messages.send(sender, MessageKeys.ADMIN_CFG_SYNTAX_OK);
        }

        if (!inspection.fieldMetadataAvailable()) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_NO_FIELD_METADATA);
        }

        Messages.send(sender, MessageKeys.ADMIN_CFG_FIELDS_HEADER, Messages.value("count", String.valueOf(inspection.fields().size())));
        for (ConfigInspector.FieldReport field : inspection.fields()) {
            renderField(sender, field);
        }

        if (!inspection.unknownKeys().isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_UNKNOWN_KEYS, Messages.value("keys", String.join(", ", inspection.unknownKeys())));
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
