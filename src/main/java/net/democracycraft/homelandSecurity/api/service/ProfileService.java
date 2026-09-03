package net.democracycraft.homelandSecurity.api.service;

import net.democracycraft.democracyLib.api.service.mojang.MojangService;
import net.democracycraft.homelandSecurity.HomelandSecurity;

/**
 * Profile resolution for every kind of account on the server: Java through Mojang, Bedrock
 * through Floodgate and the Geyser Global API - behind the exact {@link MojangService} surface,
 * so every existing caller resolves both without knowing the difference.
 * <p>
 * Resolution order per lookup: a Floodgate-format UUID (zero high bits, the Xbox XUID in the low
 * bits) resolves only through the Bedrock path - Mojang cannot know it; anything else resolves
 * only through Mojang - linked Bedrock accounts play under their Java UUID and belong there.
 * Names come back as prefix + gamertag, matching the in-game name; skins come back as the
 * Mojang-signed value and signature Geyser uploaded when the player joined. Everything stays
 * async and nullable-on-miss, and results land in the same cache the Mojang path uses.
 */
public interface ProfileService extends MojangService<HomelandSecurity> {
}
