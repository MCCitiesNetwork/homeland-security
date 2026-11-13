package net.democracycraft.homelandSecurity.internal.util.npc;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Every conversion between a skin and the places it is read from or written to. A skin is Paper's
 * own {@code textures} {@link ProfileProperty}, and here it is
 * either null or a non-blank texture value with a signature that is null when there is none - never
 * a blank value standing for "no skin", and never an empty signature, which a profile would send as
 * a signature that does not verify.
 */
public final class Skins {

    /** The profile property a skin travels in. */
    public static final String TEXTURES = "textures";

    private Skins() {
    }

    public static @Nullable ProfileProperty of(@Nullable String value, @Nullable String signature) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return new ProfileProperty(TEXTURES, value, signature == null || signature.isBlank() ? null : signature);
    }

    public static @Nullable ProfileProperty of(@NotNull PlayerProfile profile) {
        return profile.getProperties().stream()
                .filter(property -> TEXTURES.equals(property.getName()))
                .findFirst()
                .map(property -> of(property.getValue(), property.getSignature()))
                .orElse(null);
    }

    public static @Nullable ProfileProperty of(@NotNull UserProfile profile) {
        return profile.getTextureProperties().stream()
                .filter(property -> TEXTURES.equals(property.getName()))
                .findFirst()
                .map(property -> of(property.getValue(), property.getSignature()))
                .orElse(null);
    }

    public static @NotNull TextureProperty toTextureProperty(@NotNull ProfileProperty skin) {
        return new TextureProperty(TEXTURES, skin.getValue(), skin.getSignature());
    }
}
