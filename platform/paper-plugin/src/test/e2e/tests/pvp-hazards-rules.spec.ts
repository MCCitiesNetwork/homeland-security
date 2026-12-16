import { test, expect } from '@plugwright/runner';
import { give, rested } from '../lib/combat.js';
import { casesInFile } from '../lib/files.js';
import { casesAbout, casesAboutUntil, wait } from '../lib/world.js';
import { clear, deathOf, roomyPoint, settled, standAt, strikeFacing } from '../lib/combat-hazards.js';

/**
 * What a real hazard death showed the plugin had wrong, fixed since: a death took the fight with it,
 * and with it what the dead player had done to everybody else.
 */

test('a player who beat somebody to their last heart and then died is still named when a husk finishes the victim', async ({ player, server, createPlayer }) => {
  const beater = await createPlayer();
  const victim = await createPlayer();
  const at = roomyPoint();
  try {
    await standAt(server, beater, at.x - 1, 100, at.z);
    await standAt(server, victim, at.x + 1, 100, at.z);
    await settled(victim);
    await give(server, beater, 'minecraft:iron_sword');
    for (let blow = 0; blow < 3; blow++) {
      await rested();
      await strikeFacing(beater, victim);
    }
    expect(victim.bot.health).toBe(2);
    // The beater's own death, by the console: nobody is named for it, and it opens no case.
    await server.execute(`kill ${beater.username}`);
    await wait(500);
    expect(casesAbout(beater.username)).toBe(0);
    const dead = deathOf(victim);
    await server.execute(`summon minecraft:husk ${at.x + 2.5} 100 ${at.z + 0.5} {Tags:["findinghusk"]}`);
    await dead;
    await casesAboutUntil(victim.username, 1);
    await player.makeOp();
    await wait(400);
    expect(await casesInFile(player, beater.username)).toEqual([`${victim.username} Murder | Suspect`]);
  } finally {
    await server.execute('kill @e[type=minecraft:husk,tag=findinghusk]');
    await clear(server, at);
  }
});
