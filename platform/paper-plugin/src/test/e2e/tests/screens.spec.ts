import { test, expect, describe } from '@plugwright/runner';
import { Crawl, Screen } from '../lib/crawl.js';
import { differences, snapshotKeyCount } from '../lib/snapshots.js';
import type { Difference } from '../lib/snapshots.js';
import { chatLine, dbValue, gather, hit, wait, watch } from '../lib/world.js';

/**
 * Walks every screen a player can reach and holds each one to the rules every screen follows: a
 * title of "AREA » Subject", a way out, Back named after the screen under it and landing there, no
 * two buttons alike, no button that does nothing, and nothing leaked into the text - a raw id, an
 * unfilled placeholder, markup, the word null.
 *
 * The walk presses only what opens a screen. What it finds is held against a snapshot, so a
 * screen that gains or loses a button shows up as a difference to read.
 */

/** How long one test may spend walking. A test is stopped at thirty seconds. */
const STEP_MS = 21_000;
const PARTS = 14;

/**
 * A walk that reached fewer screens than this share of its snapshot's stopped short: a root that
 * opened nothing, or a crawl cut off. Other specs change what a list holds, which moves a few
 * screens, never most. Without a floor an empty walk would hold every rule and match nothing.
 */
const LEAST_OF_SNAPSHOT = 0.8;

/** Goes on with each crawl in turn until the deadline, so the next part carries on where this stopped. */
async function advanceUntil(crawls: Crawl[], deadline: number): Promise<void> {
  for (const crawl of crawls.filter(each => !each.finished)) {
    if (Date.now() >= deadline) return;
    await crawl.advance(deadline - Date.now());
  }
}

const names: Record<string, string> = {};

/**
 * Whether this spec had the server to itself. Which screens can be reached, and what a list holds,
 * depends on the cases and records other specs left behind. Run by itself (-PtestFiles=screens)
 * the snapshot is held exactly. After other specs, a screen that is in the snapshot and reads
 * differently is a difference, and so is a title in the snapshot that no screen reached has. A
 * screen is known by its title and its buttons, and other specs leave rows behind, so a list or Home
 * reached with more rows, or a count other than one, is the same screen under another key: it is let
 * through, as is a screen that is not in the snapshot at all. This spec makes its own wanted player
 * and murder, so every title the snapshot holds comes from them and is reached whatever ran before.
 *
 * It is measured once, by whichever suite runs first, and the other suite keeps that answer: the
 * first suite's own murder would otherwise make the second look as if other specs had run.
 */
let alone: boolean | undefined;

/** The title a screen's key starts with, before the buttons that other specs' rows change. */
const titleOf = (key: string) => key.split(' | ')[0];
const anonymise = (text: string) => {
  let out = text;
  for (const [name, role] of Object.entries(names)) out = out.split(name).join(`<${role}>`);
  return out
    .replace(/\b[0-9A-F]{4}-[0-9A-F]{4}\b/g, '<case>')
    // A count is whatever the specs before this one left behind.
    .replace(/\(\d+\)/g, '(n)')
    // So is what waits on Home: unclaimed reports and voids to review.
    .replace(/· \d+ (waiting|to review)/g, '· <n> $1')
    .replace(/\bjust now\b|\b\d+[smhd]( \d+[smhd])* ago\b/g, '<when>')
    .replace(/\b\d{1,2}\/\d{1,2}\/\d{4}( \d{1,2}:\d{2}(:\d{2})?)?\b/g, '<date>')
    .replace(/\b\d+[hms]( \d+[ms])*\b/g, '<time>');
};

const describeScreen = (screen: Screen) => ({
  buttons: screen.buttons.map(b => `${b.label} [${b.role}]`),
  exit: screen.exit,
  inputs: screen.inputs,
});

function crawlSuite(label: string, roots: (name: Record<string, string>) => string[], staff: boolean) {
  describe.serial(`${label} screens`, () => {
    const crawls: Crawl[] = [];

    test(`a server with a wanted player and a reported murder, for ${label}`, async ({ player, server, createPlayer }) => {
      alone ??= dbValue('SELECT COUNT(*) FROM Investigation') === '0';
      const crook = await createPlayer({ as: 'crook' });
      const victim = await createPlayer({ as: 'victim' });
      names[player.username] = staff ? 'staff' : 'player';
      names[crook.username] = 'crook';
      names[victim.username] = 'victim';
      await server.execute(`hs admin wanted ${crook.username} add 3 5 100 Armed robbery`);
      const seen = watch(victim.bot);
      await gather(server, [crook.username, victim.username]);
      await hit(server, crook.username, victim.username, 3);
      await hit(server, crook.username, victim.username, 100);
      await chatLine(seen, /You were killed/);
      await wait(800);
      victim.chat('/911');
      await chatLine(seen, /You reported .+'s corpse\. Detectives have been notified/);
      seen.stop();
      if (staff) {
        await player.makeOp();
        await wait(500);
      }
      for (const root of roots(Object.fromEntries(Object.entries(names).map(([name, role]) => [role, name])))) {
        crawls.push(new Crawl(player, root, anonymise));
      }
    });

    // These parts assert nothing: each only walks for its share of the time. The two tests after
    // them hold what the walk found, and that it finished.
    for (let part = 1; part <= PARTS; part++) {
      test(`walks the screens ${label} can reach, part ${part}`, () => advanceUntil(crawls, Date.now() + STEP_MS));
    }

    test(`every screen ${label} can reach follows the rules of a screen`, async () => {
      expect(crawls.filter(crawl => !crawl.finished).length).toBe(0);
      expect([...new Set(crawls.flatMap(crawl => crawl.problems))]).toEqual([]);
    });

    test(`${label} reaches the screens it reached before`, async () => {
      const screens: Record<string, unknown> = Object.fromEntries(
        crawls.flatMap(crawl => [...crawl.screens].map(([key, screen]) => [key, describeScreen(screen)])));
      expect(Object.keys(screens).length).toBeGreaterThanOrEqual(Math.floor(snapshotKeyCount(`screens-${label}`) * LEAST_OF_SNAPSHOT));
      const titles = new Set(Object.keys(screens).map(titleOf));
      const missed = (difference: Difference) => difference.line.startsWith('changed:')
        || (difference.line.startsWith('gone:') && !titles.has(titleOf(difference.key)));
      expect(differences(`screens-${label}`, screens).filter(difference => alone || missed(difference)).map(difference => difference.line)).toEqual([]);
    });
  });
}

crawlSuite('staff', name => [
  '/hs', '/cases', '/hs search', '/hs voided', '/hs wanted', '/hs debts', '/hs calls', '/hs duel', '/hs settings', '/hs me',
  `/hs player ${name.crook}`, `/hs record criminal ${name.crook}`, `/hs record police ${name.staff}`,
  `/hs wanted create ${name.crook}`, `/hs admin jail ${name.crook}`,
], true);

crawlSuite('player', () => ['/hs', '/hs me', '/hs settings', '/hs debt', '/hs duel', '/hs record criminal'], false);
