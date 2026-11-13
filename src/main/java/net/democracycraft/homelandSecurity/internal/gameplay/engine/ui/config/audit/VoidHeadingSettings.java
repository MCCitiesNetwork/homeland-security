package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.audit;

import net.democracycraft.homelandSecurity.internal.gameplay.record.voiding.VoidKind;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.Map;

/**
 * The settings in {@code game-config/menu-config/investigation/void-headings.yml}, as Configurate reads
 * them: how every void screen names a void by its kind and case. What each setting does is written
 * above it in the file.
 */
@ConfigSerializable
public record VoidHeadingSettings(
        @Setting("kind-case-text") String kindCaseText,
        @Setting("kind-charge-text") String kindChargeText,
        @Setting("filed-by-hand-text") String filedByHandText
) {

    /**
     * What stands for {@code %case_reference%}.
     *
     * @param caseReference the case's reference, or null for a charge filed by hand
     */
    public @NotNull String caseReference(@Nullable String caseReference) {
        return caseReference == null ? filedByHandText : caseReference;
    }

    /** {@code %kind%} and {@code %case_reference%} for a void. */
    public @NotNull Map<String, String> heading(@NotNull VoidKind kind, @Nullable String caseReference) {
        return heading(kind == VoidKind.CASE ? kindCaseText : kindChargeText, caseReference);
    }

    /** {@code %kind%} and {@code %case_reference%} for a screen that words the kind itself. */
    public @NotNull Map<String, String> heading(@NotNull String kindText, @Nullable String caseReference) {
        return Map.of("%kind%", kindText, "%case_reference%", caseReference(caseReference));
    }
}
