package net.democracycraft.homelandSecurity.api.gameplay.roles;

import net.kyori.adventure.text.Component;

import java.util.concurrent.CompletableFuture;

public interface EntityRole extends Role{

    CompletableFuture<Component> getName();

}
