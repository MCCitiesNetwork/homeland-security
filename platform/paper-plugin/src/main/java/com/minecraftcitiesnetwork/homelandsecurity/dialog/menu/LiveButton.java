package com.minecraftcitiesnetwork.homelandsecurity.dialog.menu;

import io.papermc.paper.registry.data.dialog.ActionButton;
import org.jetbrains.annotations.NotNull;

/** A button that is drawn and does something: its label and width, and what a click runs. */
final class LiveButton implements MenuButton {

    private final @NotNull ActionButton.Builder builder;
    private final @NotNull ClickHandler handler;

    LiveButton(@NotNull ActionButton.Builder builder, @NotNull ClickHandler handler) {
        this.builder = builder;
        this.handler = handler;
    }

    @NotNull ActionButton.Builder builder() {
        return builder;
    }

    /** What a click runs. */
    @NotNull ClickHandler handler() {
        return handler;
    }
}
