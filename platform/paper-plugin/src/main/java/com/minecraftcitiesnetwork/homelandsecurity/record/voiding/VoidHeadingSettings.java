package com.minecraftcitiesnetwork.homelandsecurity.record.voiding;

import org.jetbrains.annotations.NotNull;
import org.spongepowered.configurate.objectmapping.ConfigSerializable;
import org.spongepowered.configurate.objectmapping.meta.Required;
import org.spongepowered.configurate.objectmapping.meta.Setting;

import java.util.Map;

/**
 * The settings in {@code game-config/menu-config/investigation/void-headings.yml}, as Configurate reads
 * them: how every void screen names a void by its kind and case. What each setting does is written
 * above it in the file.
 */
@ConfigSerializable
public record VoidHeadingSettings(
        @Setting("kind-case-text") @Required @NotNull String kindCaseText,
        @Setting("kind-charge-text") @Required @NotNull String kindChargeText,
        @Setting("filed-by-hand-text") @Required @NotNull String filedByHandText
) {

    /**
     * {@code %kind%} and {@code %case_reference%} for a void.
     *
     * @param caseReference the case's reference, or {@link #filedByHandText()} for a charge filed by hand
     */
    public @NotNull Map<String, String> heading(@NotNull VoidKind kind, @NotNull String caseReference) {
        return heading(kind == VoidKind.CASE ? kindCaseText : kindChargeText, caseReference);
    }

    /** {@code %kind%} and {@code %case_reference%} for a screen that words the kind itself. */
    public @NotNull Map<String, String> heading(@NotNull String kindText, @NotNull String caseReference) {
        return Map.of("%kind%", kindText, "%case_reference%", caseReference);
    }
}
