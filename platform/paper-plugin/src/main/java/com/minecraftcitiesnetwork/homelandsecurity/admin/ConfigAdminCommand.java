package com.minecraftcitiesnetwork.homelandsecurity.admin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandArguments;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandGates;
import com.minecraftcitiesnetwork.homelandsecurity.command.CommandRegistration;
import com.minecraftcitiesnetwork.homelandsecurity.command.ConfigNameArgument;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigInspector;
import com.minecraftcitiesnetwork.homelandsecurity.config.ConfigManager;
import com.minecraftcitiesnetwork.homelandsecurity.util.Failures;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import com.minecraftcitiesnetwork.homelandsecurity.text.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;


/**
 * {@code /hs admin config <config>} - inspects any registered configuration: YAML syntax check,
 * a preview of every key its type reads (absent keys flagged - the shipped value is in effect for
 * those), and the parsed MiniMessage render of every string value that carries tags.
 * Fully generic: the field list comes from the config registry, not from per-config code.
 * <p>
 * The field dump below is deliberately not templated in messages.yml: it is a developer's view of
 * whatever fields a config happens to declare, with hovers carrying the untruncated values, and it
 * has no fixed shape a template could describe.
 */
public final class ConfigAdminCommand {

    /** Raw string values longer than this are truncated in chat; the parsed preview stays full. */
    private static final int RAW_PREVIEW_LENGTH = 60;

    /** List fields print at most this many elements before summarizing the rest. */
    private static final int MAX_LIST_ELEMENTS = 10;

    private static final @NotNull String CONFIG = "config";

    private ConfigAdminCommand() {
    }

    public static void register(@NotNull CommandRegistration commands, @NotNull AdminHost plugin) {
        // The argument owns "is this a real config": the same registry drives both the suggestion
        // and the check, and an unknown name is refused with the line admin.config.unknown.
        ConfigNameArgument config = ConfigNameArgument.of(plugin);
        commands.admin().then(Commands.literal("config")
                .requires(CommandGates.anyOf(HomelandSecurityPermission.ADMIN_TOOLS))
                .then(config.node(CONFIG).executes(context -> execute(plugin, config, context))));
        commands.help("/hs admin config <config>", "Inspects a registered config: syntax, fields and parsed values",
                HomelandSecurityPermission.ADMIN_TOOLS);
    }

    private static int execute(
            @NotNull AdminHost plugin,
            @NotNull ConfigNameArgument config,
            @NotNull CommandContext<CommandSourceStack> context
    ) {
        CommandSender sender = CommandArguments.sender(context);
        Optional<String> resolved = config.resolveOrTell(context, CONFIG);
        if (resolved.isEmpty()) {
            return Command.SINGLE_SUCCESS;
        }
        String name = resolved.get();

        ConfigManager configManager;
        try {
            configManager = plugin.configManager();
        } catch (IllegalStateException notReady) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_NOT_REGISTERED);
            return Command.SINGLE_SUCCESS;
        }

        Optional<ConfigManager.RegisteredConfig> registered = configManager.getConfig(name);
        if (registered.isEmpty()) {
            // The argument accepted the name against the registry, so this only fires if the config
            // deregistered between completion and execution.
            Messages.send(sender, MessageKeys.ADMIN_CFG_UNKNOWN, Messages.value("config", name));
            return Command.SINGLE_SUCCESS;
        }

        new ConfigInspector(configManager.files()).inspectAsync(registered.get())
                .thenAccept(inspection -> plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(),
                        () -> render(sender, inspection)))
                .exceptionally(ex -> {
                    plugin.plugin().getServer().getScheduler().runTask(plugin.plugin(), () ->
                            Messages.send(sender, MessageKeys.ADMIN_CFG_INSPECT_FAILED, Messages.value("error", Failures.messageOf(ex))));
                    return null;
                });
        return Command.SINGLE_SUCCESS;
    }

    private static void render(@NotNull CommandSender sender, @NotNull ConfigInspector.ConfigInspection inspection) {
        Messages.send(sender, MessageKeys.ADMIN_CFG_HEADER, Messages.value("config", inspection.name()));
        Messages.send(sender, MessageKeys.ADMIN_CFG_FILE, Messages.value("file", inspection.filePath()));

        if (!inspection.fileExists()) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_FILE_MISSING);
        } else if (inspection.syntaxError().isPresent()) {
            String syntaxError = inspection.syntaxError().orElseThrow();
            // The hover carries the untruncated error, so the detail is a component rather than a
            // value and goes in as markup.
            Messages.send(sender, MessageKeys.ADMIN_CFG_SYNTAX_FAILED, Messages.markup("error",
                    Component.text(compact(syntaxError, 240), NamedTextColor.GRAY)
                            .hoverEvent(Component.text(syntaxError))));
        } else {
            Messages.send(sender, MessageKeys.ADMIN_CFG_SYNTAX_OK);
        }

        Messages.send(sender, MessageKeys.ADMIN_CFG_FIELDS_HEADER, Messages.value("count", String.valueOf(inspection.fields().size())));
        for (ConfigInspector.FieldReport field : inspection.fields()) {
            renderField(sender, field);
        }

        if (!inspection.unknownKeys().isEmpty()) {
            Messages.send(sender, MessageKeys.ADMIN_CFG_UNKNOWN_KEYS, Messages.value("keys", String.join(", ", inspection.unknownKeys())));
        }
    }

    private static void renderField(@NotNull CommandSender sender, @NotNull ConfigInspector.FieldReport field) {
        Component keyComponent = Component.text("  " + field.key(), NamedTextColor.AQUA);
        if (!field.comment().isBlank()) {
            keyComponent = keyComponent.hoverEvent(Component.text(field.comment(), NamedTextColor.GRAY));
        }

        Component keyAndType = keyComponent.append(Component.text(" [" + field.typeName() + "] ", NamedTextColor.DARK_GRAY));

        if (!field.present()) {
            sender.sendMessage(keyAndType
                    .append(Messages.withoutPrefix(MessageKeys.ADMIN_CONFIG_MISSING)
                            .hoverEvent(Messages.withoutPrefix(MessageKeys.ADMIN_CONFIG_MISSING_HOVER))));
            return;
        }

        Optional<Object> value = field.value();
        if (value.isPresent() && value.orElseThrow() instanceof List<?> list) {
            sender.sendMessage(keyAndType
                    .append(Messages.withoutPrefix(MessageKeys.ADMIN_CONFIG_LIST_SIZE, Messages.value("count", String.valueOf(list.size())))));

            int shown = 0;
            for (Object element : list) {
                if (shown++ >= MAX_LIST_ELEMENTS) {
                    sender.sendMessage(Messages.withoutPrefix(MessageKeys.ADMIN_CONFIG_LIST_MORE,
                            Messages.value("count", String.valueOf(list.size() - MAX_LIST_ELEMENTS))));
                    break;
                }
                sender.sendMessage(valueLine("    - ", String.valueOf(element)));
            }
            return;
        }

        if (value.isPresent() && value.orElseThrow() instanceof String string) {
            sender.sendMessage(keyAndType
                    .append(Component.text("\"" + compact(string, RAW_PREVIEW_LENGTH) + "\"", NamedTextColor.WHITE)
                            .hoverEvent(Component.text(string))));
            if (hasMiniMessageTags(string)) {
                sender.sendMessage(parsedLine(string));
            }
            return;
        }

        sender.sendMessage(keyAndType
                .append(Component.text(value.map(String::valueOf).orElse("null"), NamedTextColor.WHITE)));
    }

    /**
     * The label and the rendered value, dark grey wherever the value sets no colour of its own.
     * A colour on the label does not reach what is appended after it, so it is applied here.
     */
    static @NotNull Component parsedLine(@NotNull String raw) {
        return Messages.withoutPrefix(MessageKeys.ADMIN_CONFIG_PARSED_LABEL)
                .append(MiniMessageUtil.parseOrPlain(raw, Map.of()).colorIfAbsent(NamedTextColor.DARK_GRAY));
    }

    /**
     * A raw list element or string line, with its MiniMessage render appended when it carries tags.
     */
    private static @NotNull Component valueLine(@NotNull String prefix, @NotNull String raw) {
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
