package com.minecraftcitiesnetwork.homelandsecurity.command;

import com.minecraftcitiesnetwork.homelandsecurity.fine.FineHost;
import com.minecraftcitiesnetwork.homelandsecurity.home.HomeHost;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHost;
import com.minecraftcitiesnetwork.homelandsecurity.replay.ReplayHost;
import com.minecraftcitiesnetwork.homelandsecurity.tool.ToolHost;

/**
 * What the whole command tree asks of the plugin that hosts it.
 * <p>
 * {@link HomelandSecurityCommands} hands the plugin to the commands of every feature, and no
 * feature hands it back, so this is every feature's host and asks for nothing of its own. Home's
 * host already reaches the admin, duel, emergency, investigation, record and settings ones.
 */
public interface CommandTreeHost extends HomeHost, FineHost, JailHost, ReplayHost, ToolHost {
}
