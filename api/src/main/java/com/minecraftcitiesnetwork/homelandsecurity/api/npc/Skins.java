package com.minecraftcitiesnetwork.homelandsecurity.api.npc;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Every conversion between a skin and the places it is read from or written to. A skin is Paper's
 * own {@code textures} {@link ProfileProperty}, and here it is
 * either absent or a non-blank texture value with a signature that is null when there is none - never
 * a blank value standing for "no skin", and never an empty signature, which a profile would send as
 * a signature that does not verify.
 */
public final class Skins {

    /** The profile property a skin travels in. */
    public static final @NotNull String TEXTURES = "textures";

    private Skins() {
    }

    /** A skin with no signature, or none when {@code value} is blank. */
    public static @NotNull Optional<ProfileProperty> of(@NotNull String value) {
        if (value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new ProfileProperty(TEXTURES, value));
    }

    /** A skin, or none when {@code value} is blank; a blank {@code signature} is none. */
    public static @NotNull Optional<ProfileProperty> of(@NotNull String value, @NotNull String signature) {
        if (value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new ProfileProperty(TEXTURES, value, signature.isBlank() ? null : signature));
    }

    public static @NotNull Optional<ProfileProperty> of(@NotNull PlayerProfile profile) {
        return profile.getProperties().stream()
                .filter(property -> TEXTURES.equals(property.getName()))
                .findFirst()
                .flatMap(property -> property.getSignature() == null
                        ? of(property.getValue())
                        : of(property.getValue(), property.getSignature()));
    }

    public static @NotNull Optional<ProfileProperty> of(@NotNull UserProfile profile) {
        return profile.getTextureProperties().stream()
                .filter(property -> TEXTURES.equals(property.getName()))
                .findFirst()
                .flatMap(property -> property.getSignature() == null
                        ? of(property.getValue())
                        : of(property.getValue(), property.getSignature()));
    }

    public static @NotNull TextureProperty toTextureProperty(@NotNull ProfileProperty skin) {
        return new TextureProperty(TEXTURES, skin.getValue(), skin.getSignature());
    }
}
