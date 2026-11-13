package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * The text of one screen: its settings, with the screen's placeholders bound.
 * <p>
 * A screen reads any template as {@code text.text(text.settings().someKey())}. Extend this only for
 * text that needs more than one template and its placeholders, such as a line picked by a switch.
 * A subclass keeps no copy of the placeholders: {@link #text(String, Map, Map)} binds them with
 * whatever the line adds.
 *
 * @param <S> the settings record the text is read from
 */
public class ScreenText<S extends ScreenSettings> {

    private final @NotNull S settings;
    private final @NotNull Map<String, String> placeholders;

    /**
     * @param placeholders the values to bind, keyed with their percent signs ({@code "%name%"});
     *                     each is bound as unparsed text, so it can never become markup
     */
    public ScreenText(@NotNull S settings, @NotNull Map<String, String> placeholders) {
        this.settings = settings;
        this.placeholders = Map.copyOf(placeholders);
    }

    /** The settings the text is read from. */
    public final @NotNull S settings() {
        return settings;
    }

    /** A template from the settings, with this screen's placeholders bound. */
    public final @NotNull Component text(@NotNull String template) {
        return MiniMessageUtil.parseOrPlain(template, placeholders);
    }

    /** A template from the settings, with this screen's placeholders and {@code extra} bound. */
    public final @NotNull Component text(@NotNull String template, @NotNull Map<String, String> extra) {
        return text(template, extra, Map.of());
    }

    /**
     * A template from the settings, with this screen's placeholders and {@code extra} bound as text
     * and {@code tags} bound as components. For a value that carries its own style, such as a
     * status in its configured colour or a line rendered from another template.
     */
    public final @NotNull Component text(@NotNull String template, @NotNull Map<String, String> extra,
                                         @NotNull Map<String, ? extends ComponentLike> tags) {
        Map<String, String> all = new HashMap<>(placeholders);
        all.putAll(extra);
        return MiniMessageUtil.parseOrPlain(template, all, tags);
    }

    /** The area part of the title. */
    public final @NotNull Component area() {
        return text(settings.titleArea());
    }

    /** The subject part of the title. A screen's {@code subject()} returns this. */
    public final @NotNull Component title() {
        return text(settings.titleSubject());
    }
}
