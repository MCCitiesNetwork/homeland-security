package net.democracycraft.homelandSecurity.internal.util.minimessage;

import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Renders the plugin's configured MiniMessage templates.
 *
 * <h2>Runtime values are never parsed as markup</h2>
 * A {@code %placeholder%} used to be substituted into the template as text, and the result parsed.
 * Anything that reached a placeholder was therefore markup: a name, a reason, an error string. The
 * shape that makes that dangerous is not exotic - text is authored by a player, stored, and later
 * rendered to somebody else. A stored {@code <click:run_command:'/op evil'>} then runs as whoever
 * clicks it.
 * <p>
 * Substitution now binds each value to a MiniMessage tag through
 * {@link Placeholder#unparsed(String, String)}, so a value is inserted as literal text and its
 * contents are never interpreted. The template keeps the {@code %key%} syntax the config files are
 * written in; the rewrite to a tag happens here.
 * <p>
 * Getting markup into a slot is deliberately a separate, named decision:
 * {@link #composeTemplate(String, Map)} for a configured fragment going into a configured template,
 * and {@link #markup(String, ComponentLike)} for an already-built component. Both take
 * plugin-authored input only. There is deliberately no "substitute this string and parse it"
 * helper, because that is the original hole with extra steps.
 */
public final class MiniMessageUtil {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    /**
     * Binds {@code <prefix>} to the plugin's shared prefix, so a chat line written in a
     * {@code game-config/} file carries the same identity as one written in {@code messages.yml}.
     * <p>
     * Resolved lazily, on the tag rather than on the parse: the vast majority of templates through
     * here are menu titles, item names and action bars, which never want a prefix and must not pay
     * for one - an action bar re-renders several times a second.
     */
    private static final TagResolver PREFIX = TagResolver.resolver(
            "prefix", (_, _) -> Tag.selfClosingInserting(Messages.prefix()));

    /** Adventure's own rule for a tag name; a key that cannot be one is handled without a tag. */
    private static final Pattern TAG_NAME = Pattern.compile("[a-z0-9_-]+");

    private MiniMessageUtil() {
    }

    /**
     * Parses a template that carries no runtime values. Falls back to plain text if it will not
     * parse, and to an empty component if it is null.
     */
    public static @NotNull Component parseOrPlain(@Nullable String text) {
        if (text == null) {
            return Component.empty();
        }
        try {
            return MINI_MESSAGE.deserialize(text, PREFIX);
        } catch (Throwable parseError) {
            return Component.text(text);
        }
    }

    /**
     * Renders a template, binding every {@code %key%} in the map as literal text.
     *
     * @param template     a plugin-authored template, usually straight from a config file
     * @param placeholders the runtime values; markup inside a value is <em>not</em> interpreted
     * @return the rendered component, plain text if the template will not parse, empty if null
     */
    public static @NotNull Component parseOrPlain(@Nullable String template, @Nullable Map<String, String> placeholders) {
        return parseOrPlain(template, placeholders, Map.of());
    }

    /**
     * Renders a template, binding every {@code %key%} in {@code placeholders} as literal text and
     * every {@code %key%} in {@code slots} to an already-built component, as
     * {@link #markup(String, ComponentLike)} binds it.
     *
     * @param template     a plugin-authored template, usually straight from a config file
     * @param placeholders the runtime values; markup inside a value is <em>not</em> interpreted
     * @param slots        plugin-built components, such as lines rendered from other templates
     * @return the rendered component, plain text if the template will not parse, empty if null
     */
    public static @NotNull Component parseOrPlain(
            @Nullable String template,
            @Nullable Map<String, String> placeholders,
            @NotNull Map<String, ? extends ComponentLike> slots
    ) {
        if (template == null) {
            return Component.empty();
        }
        if ((placeholders == null || placeholders.isEmpty()) && slots.isEmpty()) {
            return parseOrPlain(template);
        }

        String rewritten = template;
        List<TagResolver> resolvers = new ArrayList<>();

        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String token = entry.getKey();
                String text = entry.getValue() == null ? "" : entry.getValue();
                String tagName = tagNameFor(token);

                if (tagName == null) {
                    // No usable tag name, so there is no resolver to bind. Escaping keeps the value
                    // inert rather than falling back to the substitution this class exists to remove.
                    rewritten = rewritten.replace(token, MINI_MESSAGE.escapeTags(text));
                    continue;
                }

                rewritten = rewritten.replace(token, '<' + tagName + '>');
                resolvers.add(Placeholder.unparsed(tagName, text));
            }
        }

        for (Map.Entry<String, ? extends ComponentLike> slot : slots.entrySet()) {
            String tagName = tagNameFor(slot.getKey());
            if (tagName == null) {
                // A slot is plugin-built, so a bad key is a mistake in the code: leave the token as written.
                continue;
            }
            rewritten = rewritten.replace(slot.getKey(), '<' + tagName + '>');
            resolvers.add(Placeholder.component(tagName, slot.getValue()));
        }

        return render(rewritten, TagResolver.resolver(resolvers));
    }

    /**
     * A chat line from a template, or empty when the template is blank: a blank chat template is how
     * an operator switches that line off.
     */
    public static @NotNull Optional<Component> chat(@Nullable String template, @Nullable Map<String, String> placeholders) {
        return chat(template, placeholders, Map.of());
    }

    /**
     * A chat line from a template, or empty when the template is blank, with {@code slots} bound as
     * {@link #parseOrPlain(String, Map, Map)} binds them.
     *
     * @param template     a plugin-authored template; blank switches the line off
     * @param placeholders the runtime values; markup inside a value is <em>not</em> interpreted
     * @param slots        plugin-built components, such as lines rendered from other templates
     */
    public static @NotNull Optional<Component> chat(
            @Nullable String template,
            @Nullable Map<String, String> placeholders,
            @NotNull Map<String, ? extends ComponentLike> slots
    ) {
        if (template == null || template.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(parseOrPlain(template, placeholders, slots));
    }

    /**
     * The value, or the configured fallback text in its place when the value is null or blank - a
     * charge filed with no reason, say. A null fallback reads as empty.
     */
    public static @NotNull String valueOr(@Nullable String value, @Nullable String fallback) {
        if (value != null && !value.isBlank()) {
            return value;
        }
        return fallback == null ? "" : fallback;
    }

    /**
     * Renders a template against resolvers built with {@link #value(String, String)} and
     * {@link #markup(String, ComponentLike)}.
     */
    public static @NotNull Component render(@Nullable String template, @NotNull TagResolver... resolvers) {
        if (template == null) {
            return Component.empty();
        }
        // Prefix first: with a resolver array MiniMessage lets a later entry win, so a caller can
        // still bind its own <prefix> for one message without changing what everything else sees.
        TagResolver[] combined = new TagResolver[resolvers.length + 1];
        combined[0] = PREFIX;
        System.arraycopy(resolvers, 0, combined, 1, resolvers.length);
        try {
            return MINI_MESSAGE.deserialize(template, combined);
        } catch (Throwable parseError) {
            return Component.text(template);
        }
    }

    /**
     * Binds {@code <name>} to literal text. The right choice for anything that did not come out of
     * a config file: names, reasons, amounts, ids, error text.
     */
    public static @NotNull TagResolver value(@NotNull String name, @Nullable String text) {
        return Placeholder.unparsed(name, text == null ? "" : text);
    }

    /**
     * Binds {@code <name>} to an already-built component. The only sanctioned way to get formatting
     * into a slot: a component is structured data, so nothing inside it is re-parsed.
     */
    public static @NotNull TagResolver markup(@NotNull String name, @NotNull ComponentLike component) {
        return Placeholder.component(name, component);
    }

    /**
     * Substitutes configured fragments into a configured template, before either is parsed, so that
     * a fragment's own markup survives into the result.
     * <p>
     * <strong>Both sides must be plugin-authored.</strong> This is for a config value going into a
     * config template - a lethal-hit badge into an attack row, a clue's reveal line into its row.
     * A runtime value passed here is parsed as markup, which is exactly what
     * {@link #parseOrPlain(String, Map)} exists to prevent.
     *
     * @return the composed template, still unparsed
     */
    public static @NotNull String composeTemplate(@Nullable String template, @NotNull Map<String, String> fragments) {
        if (template == null) {
            return "";
        }
        String composed = template;
        for (Map.Entry<String, String> fragment : fragments.entrySet()) {
            composed = composed.replace(fragment.getKey(), fragment.getValue() == null ? "" : fragment.getValue());
        }
        return composed;
    }

    private static @Nullable String tagNameFor(@NotNull String token) {
        if (token.length() < 3 || token.charAt(0) != '%' || token.charAt(token.length() - 1) != '%') {
            return null;
        }
        String name = token.substring(1, token.length() - 1);

        return TAG_NAME.matcher(name).matches() ? name : null;
    }
}
