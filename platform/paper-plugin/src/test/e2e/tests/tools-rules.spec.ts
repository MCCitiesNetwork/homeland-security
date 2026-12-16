import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { entityOf } from '../lib/combat.js';
import { roomyPoint, settled, standAt } from '../lib/combat-hazards.js';
import { serverAt } from '../lib/jail.js';
import { chatLine, settle, wait, watch } from '../lib/world.js';
import { armWith, cuff, effectLevel, rightClick, uncuff, useInAir } from '../lib/tools.js';

type Console = { execute(command: string): Promise<string> };

/**
 * What using the tools for real showed the plugin had wrong, each fixed since: a tool named by its
 * key, handcuffs and pepper spray that anybody could use, a prisoner who could cuff the officer
 * back, and a prisoner told nothing when the cuffs came off.
 */

type Bot = PlayerWrapper;

async function sideBySide(server: Console, a: Bot, b: Bot): Promise<{ x: number; z: number }> {
  const at = roomyPoint();
  await standAt(server, a, at.x, 100, at.z);
  await standAt(server, b, at.x + 1, 100, at.z);
  await settled(a);
  await settled(b);
  return at;
}

test('the cooldown line names the taser by its name, not its key', async ({ player, server, createPlayer }) => {
  const target = await createPlayer();
  const so = watch(player.bot);
  await armWith(server, player, 'taser');
  await sideBySide(server, player, target);
  await useInAir(player);
  await wait(600);
  await useInAir(player);
  // name-mini-message in taser-config.yml is "<yellow>Taser</yellow>".
  expect(await chatLine(so, /cooldown/)).toMatch(/^POLICE » Taser is on cooldown for \d+s\.$/);
});

test('a player who is not an officer cannot cuff anybody with handcuffs', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  const sp = watch(player.bot), sv = watch(victim.bot);
  await armWith(server, player, 'handcuffs', false);
  const at = await sideBySide(server, player, victim);
  await rightClick(player, victim);
  await settle();
  expect(sp.chat.filter(line => /Cuffed/.test(line))).toEqual([]);
  expect(sv.actionBars.filter(line => /Cuffed by/.test(line))).toEqual([]);
  await server.execute(`tp ${victim.username} ${at.x} 100 ${at.z + 5}`);
  await wait(600);
  const now = await serverAt(server, victim.username);
  expect(Math.abs(now.z - (at.z + 5))).toBeLessThan(1);
});

test('a player who is not an officer cannot pepper-spray anybody', async ({ player, server, createPlayer }) => {
  const victim = await createPlayer();
  await armWith(server, player, 'pepper_spray', false);
  await sideBySide(server, player, victim);
  const them = await entityOf(player.bot, victim);
  await player.bot.lookAt(them.position.offset(0, 1.2, 0), true);
  await useInAir(player);
  await settle();
  expect(effectLevel(victim.bot, 'blindness')).toBe(0);
});

test('a cuffed player cannot cuff the officer holding him', async ({ player, server, createPlayer }) => {
  const officer = await createPlayer();
  const so = watch(officer.bot), sp = watch(player.bot);
  await sideBySide(server, officer, player);
  await armWith(server, officer, 'handcuffs');
  await armWith(server, player, 'handcuffs');
  await cuff(officer, player, so);
  await wait(600);
  await rightClick(player, officer);
  await settle();
  expect(sp.chat.filter(line => /^POLICE » Cuffed/.test(line))).toEqual([]);
  expect(so.actionBars.filter(line => /Cuffed by/.test(line))).toEqual([]);
});

test('a prisoner is told when the officer takes his cuffs off', async ({ player, server, createPlayer }) => {
  const officer = await createPlayer();
  const so = watch(officer.bot), sp = watch(player.bot);
  await sideBySide(server, officer, player);
  await armWith(server, officer, 'handcuffs');
  await cuff(officer, player, so);
  await uncuff(officer, player, so);
  // Cuffs that run out say "You're no longer handcuffed."; cuffs taken off say nothing at all.
  await chatLine(sp, /no longer handcuffed|uncuffed|released/i, 3000);
});
