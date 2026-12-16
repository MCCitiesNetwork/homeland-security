import { test, expect } from '@plugwright/runner';
import type { PlayerWrapper } from '@plugwright/runner';
import { firstWordsWhen } from '../lib/commands.js';
import { differences, snapshotKeyCount } from '../lib/snapshots.js';

/** How long /hs help is given to print its whole listing. */
const LISTING_MS = 2500;

/** The least of the checked-in listing a run must still print, so a listing that lost most of its lines fails. */
const LEAST_OF_SNAPSHOT = 0.9;

/** The first and the last line of the listing, which keep what else the bot hears out of it. */
const HEADER = 'POLICE » /hs commands';
const FOOTER = 'Run /hs help for this list again';

/** Every line /hs help prints, in order. The listing shows a sender only what they may run. */
async function helpLines(player: PlayerWrapper): Promise<Record<string, string>> {
  const lines: string[] = [];
  const onMessage = (message: { toString(): string }) => {
    lines.push(message.toString());
  };
  player.bot.on('message', onMessage);
  try {
    player.chat('/hs help');
    await new Promise(resolve => setTimeout(resolve, LISTING_MS));
  } finally {
    player.bot.removeListener('message', onMessage);
  }
  const first = lines.indexOf(HEADER);
  const last = lines.indexOf(FOOTER, first);
  if (first < 0 || last < 0) {
    throw new Error(`/hs help did not print "${HEADER}" and then "${FOOTER}". It printed: ${JSON.stringify(lines)}`);
  }
  const numbered: Record<string, string> = {};
  lines.slice(first, last + 1).forEach((line, index) => { numbered[String(index).padStart(3, '0')] = line; });
  return numbered;
}

test('/hs help lists for staff what it listed before', async ({ player }) => {
  await player.makeOp();
  // Becoming an operator takes a moment to reach the server's permission checks.
  const first = await firstWordsWhen(player.bot, ['hs'], words => (words['/hs'] ?? []).includes('admin'));
  expect(first.tree['/hs'] ?? []).toContain('admin');
  const lines = await helpLines(player);

  expect(Object.keys(lines).length).toBeGreaterThanOrEqual(Math.floor(snapshotKeyCount('command-help-staff') * LEAST_OF_SNAPSHOT));
  expect(differences('command-help-staff', lines).map(difference => difference.line)).toEqual([]);
});

test('/hs help lists for a player with no extra permissions what it listed before', async ({ player }) => {
  const lines = await helpLines(player);

  expect(Object.keys(lines).length).toBeGreaterThanOrEqual(Math.floor(snapshotKeyCount('command-help-player') * LEAST_OF_SNAPSHOT));
  expect(differences('command-help-player', lines).map(difference => difference.line)).toEqual([]);
});
