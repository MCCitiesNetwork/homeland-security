package net.democracycraft.homelandSecurity.api.data.skin;

import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import net.democracycraft.homelandSecurity.api.data.Dto;

public interface SkinDto extends Dto {
    String name();

    String value();

    String signature();

    default TextureProperty asProperty(){
        return new TextureProperty(name(), value(), signature());
    }

}
