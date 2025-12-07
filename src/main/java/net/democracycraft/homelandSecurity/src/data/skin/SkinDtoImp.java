package net.democracycraft.homelandSecurity.src.data.skin;


import net.democracycraft.homelandSecurity.api.data.skin.SkinDto;
import org.jetbrains.annotations.Nullable;

public record SkinDtoImp(String name, String value, @Nullable String signature) implements SkinDto {
}