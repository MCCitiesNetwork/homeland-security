package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record;

import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.util.minimessage.MiniMessageUtil;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

/**
 * The text of the Outstanding debts list, whose row carries a marker styled apart from its values.
 */
public class OutstandingDebtsMenuConfig extends ScreenText<OutstandingDebtsMenuSettings> {

    public OutstandingDebtsMenuConfig(@NotNull OutstandingDebtsMenuSettings settings) {
        super(settings, Map.of());
    }

    /**
     * One row.
     *
     * @param values     {@code %player_name%}, {@code %government%}, {@code %left%}, {@code %fine%} and
     *                   {@code %date%}
     * @param inProgress whether a payment toward the debt is in progress
     */
    public @NotNull Component row(@NotNull Map<String, String> values, boolean inProgress) {
        Component marker = inProgress ? text(settings().inProgressMarker()) : Component.empty();
        return MiniMessageUtil.parseOrPlain(settings().rowMiniMessage(), values, Map.of("%in_progress%", marker));
    }

    /** Stands in for {@code %government%} when Treasury has no name for the account. */
    public @NotNull String unnamedGovernmentText() {
        return MiniMessageUtil.valueOr(settings().unnamedGovernmentText(), "");
    }
}
