package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config;

import org.jetbrains.annotations.NotNull;

/**
 * What every screen's settings record holds: the two parts of its title. A record with
 * {@code @Setting("title-area") String titleArea} and {@code @Setting("title-subject") String titleSubject}
 * components implements this without a body.
 */
public interface ScreenSettings {

    /** The area part of the title, such as {@code 'CASE %case_reference%'} (MiniMessage). */
    @NotNull String titleArea();

    /** The subject part of the title, which the screen above names on its Back button (MiniMessage). */
    @NotNull String titleSubject();
}
