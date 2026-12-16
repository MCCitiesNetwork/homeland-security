import { test, expect } from '@plugwright/runner';
import { follow, labels, open } from '../lib/files.js';
import {
    OFFICER, bars, compassUntil, expected, place, restoreTrackingConfig, setTrackingConfig, trackFromFile,
} from '../lib/tracking.js';
import { grant, revoke, wait } from '../lib/world.js';

/**
 * What tracking for real showed the plugin had wrong, each fixed since: Track offered for somebody
 * offline, a broken compass that still sent what it hid, and a tracking line left empty in the file
 * that did not switch tracking off.
 */

test('the wanted points screen does not offer Track for a player who is offline', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  const name = target.username;
  await grant(server, player.username, ...OFFICER);
  cleanup(() => revoke(server, player.username, ...OFFICER));
  await server.execute(`hs admin wanted ${name} add 1 5 0 Gone offline ${name}`);
  cleanup(async () => { await server.execute(`hs admin wanted ${name} clear`); });
  target.bot.quit();
  await wait(1500);

  const file = await open(player, `/hs player ${name}`);
  // The file leaves Track out for an offline player, as PlayerFileActions.applies says.
  expect(labels(file)).not.toContain('Track');
  const points = await follow(player, file, 'Wanted Points');
  // CLAUDE.md: leave out a button whose action does not apply. Here it leads to a confirmation
  // whose only button answers "is offline and cannot be tracked".
  expect(labels(points)).not.toContain(`Track ${name}`);
});

test('a broken compass does not send the officer the distance it hides', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await grant(server, player.username, ...OFFICER);
  cleanup(async () => { player.chat('/hs track cancel'); await revoke(server, player.username, ...OFFICER); });
  await place(server, player, target, 0);
  const officerBars = bars(player.bot);
  await trackFromFile(player, target.username);
  await compassUntil(officerBars, 'a whole compass', (_, bar) => !bar.obfuscated);

  target.bot.setControlState('sneak', true);
  await compassUntil(officerBars, 'a broken compass', (_, bar) => bar.obfuscated);
  const broken = [...officerBars].reverse().find(bar => bar.obfuscated)!;
  const truth = await expected(server, player.username, target.username);
  target.bot.setControlState('sneak', false);
  // Obfuscation is drawn by the client. The packet still carries the real heading and distance,
  // so a modified client reads exactly what sneaking is meant to hide.
  expect(broken.hidden).not.toContain(`${truth.distance}m`);
});

test('with the tracking bar left empty, as the config says to switch tracking off, no Track is offered', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await grant(server, player.username, ...OFFICER);
  cleanup(async () => { player.chat('/hs track cancel'); await revoke(server, player.username, ...OFFICER); });
  const original = await setTrackingConfig(server, { 'actionbar-minimessage': "''" });
  cleanup(() => restoreTrackingConfig(server, original));
  const file = await open(player, `/hs player ${target.username}`);
  // player-tracking-config.yml: "Leave empty to disable tracking entirely."
  expect(labels(file)).not.toContain('Track');
});

test('with the tracking bar left empty, a sneaking target shows the officer no bar either', async ({ player, server, createPlayer, cleanup }) => {
  const target = await createPlayer();
  await grant(server, player.username, ...OFFICER);
  cleanup(async () => { player.chat('/hs track cancel'); await revoke(server, player.username, ...OFFICER); });
  await place(server, player, target, 0);
  // A track begun while tracking was on, and then switched off under it.
  const landed = await trackFromFile(player, target.username);
  expect(landed.body[0]).toBe(`✔ Tracking ${target.username}.`);
  const original = await setTrackingConfig(server, { 'actionbar-minimessage': "''" });
  cleanup(() => restoreTrackingConfig(server, original));
  await wait(600);
  const officerBars = bars(player.bot);
  await wait(1000);
  expect(officerBars.filter(bar => /Tracking/.test(bar.text))).toEqual([]);

  target.bot.setControlState('sneak', true);
  await wait(2000);
  target.bot.setControlState('sneak', false);
  // Switched off means no bar at all, the broken one included.
  expect(officerBars.filter(bar => /Tracking/.test(bar.text))).toEqual([]);
});
