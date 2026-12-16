import type { Bot } from 'mineflayer';
import nbt from 'prismarine-nbt';
import { plainText } from './world.js';

/** A click a chat component carries: what it does and what it runs or opens. */
export interface Click { action: string; value: string }

/** One chat line as the client received it, with the clicks its parts carry. */
export interface Line { text: string; clicks: Click[]; json: unknown }

/** What a bot was sent that `watch` does not keep: chat components, titles and sounds. */
export interface Perceived {
    lines: Line[];
    titles: string[];
    subtitles: string[];
    /** Sound keys such as minecraft:block.note_block.pling, with the volume and pitch they were sent at. */
    sounds: { key: string; volume: number; pitch: number }[];
    stop(): void;
}

/** Every click event inside a simplified text component, however deep. */
function clicksIn(node: unknown): Click[] {
    if (Array.isArray(node)) return node.flatMap(clicksIn);
    if (typeof node !== 'object' || node === null) return [];
    const fields = node as Record<string, unknown>;
    const own = fields.click_event ?? fields.clickEvent;
    const click = typeof own === 'object' && own !== null ? own as Record<string, unknown> : undefined;
    const here: Click[] = click ? [{ action: String(click.action), value: String(click.command ?? click.url ?? click.value ?? click.page ?? '') }] : [];
    return [...here, ...Object.values(fields).flatMap(clicksIn)];
}

/**
 * The key of a sound the server sent: written out when it was sent in full, and otherwise by its
 * number. The number is one less than the id the bot's data lists the sound under, which counts from
 * one because the protocol spends zero on "written out".
 */
function soundKey(bot: Bot, packet: Record<string, unknown>): string {
    const sound = packet.sound as Record<string, unknown> | undefined;
    if (!sound) return '';
    const data = sound.data as Record<string, unknown> | undefined;
    if (data && typeof data.soundName === 'string') return data.soundName;
    const id = Number(sound.soundId);
    const registry = bot.registry as unknown as { sounds?: Record<number, { name: string }> };
    const name = registry.sounds?.[id + 1]?.name;
    return name ? `minecraft:${name}` : `#${id}`;
}

/** Starts recording what a bot is sent, beside `watch`: chat with its clicks, titles and sounds. */
export function perceive(bot: Bot): Perceived {
    const got: Perceived = { lines: [], titles: [], subtitles: [], sounds: [], stop: () => undefined };
    const onChat = (packet: Record<string, unknown>) => {
        if (packet.isActionBar) return;
        const json = nbt.simplify(packet.content as nbt.NBT);
        got.lines.push({ text: plainText(json), clicks: clicksIn(json), json });
    };
    const onTitle = (packet: Record<string, unknown>) => { got.titles.push(plainText(nbt.simplify(packet.text as nbt.NBT))); };
    const onSubtitle = (packet: Record<string, unknown>) => { got.subtitles.push(plainText(nbt.simplify(packet.text as nbt.NBT))); };
    const onSound = (packet: Record<string, unknown>) => {
        got.sounds.push({ key: soundKey(bot, packet), volume: Number(packet.volume), pitch: Number(packet.pitch) });
    };
    bot._client.on('system_chat', onChat);
    bot._client.on('set_title_text', onTitle);
    bot._client.on('set_title_subtitle', onSubtitle);
    bot._client.on('sound_effect', onSound);
    got.stop = () => {
        bot._client.removeListener('system_chat', onChat);
        bot._client.removeListener('set_title_text', onTitle);
        bot._client.removeListener('set_title_subtitle', onSubtitle);
        bot._client.removeListener('sound_effect', onSound);
    };
    return got;
}
