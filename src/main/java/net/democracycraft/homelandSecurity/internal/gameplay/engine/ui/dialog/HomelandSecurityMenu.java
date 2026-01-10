package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog;

import net.democracycraft.democracyLib.api.dialog.DialogConfigProvider;
import net.democracycraft.democracyLib.api.dialog.factory.DialogConfig;

public abstract class HomelandSecurityMenu<MenuConfigType extends DialogConfig>{
    @DialogConfigProvider
    public final MenuConfigType config;

    protected HomelandSecurityMenu(MenuConfigType config) {
        this.config = config;
    }
}
