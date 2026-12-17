import { test, expect } from '@plugwright/runner';
import { readFileSync } from 'node:fs';
import { createServer, type Server } from 'node:http';
import type { AddressInfo } from 'node:net';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { open } from '../lib/files.js';
import { jail } from '../lib/jail.js';
import { restoreConfig, setConfig } from '../lib/tools.js';
import { chatLine, until, wait, watch } from '../lib/world.js';

/**
 * Discord webhooks. The plugin posts only to a URL that is a Discord webhook (https, discord.com), and
 * a test must never post to Discord. The test server alone is started with
 * -Dhomelandsecurity.webhooks.allowLoopback=true, which also lets it post to a receiver on 127.0.0.1,
 * so what a channel would get is read here; any other URL is still refused with the fix.
 */

const LOG = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..', 'generated', 'local', 'run', 'logs', 'latest.log');

/** A receiver on this machine's loopback only, on a port the system picks, and every post it gets. */
async function receiver(): Promise<{ server: Server; port: number; posts: string[] }> {
  const posts: string[] = [];
  const server = createServer((request, response) => {
    const body: Buffer[] = [];
    request.on('data', chunk => body.push(Buffer.from(chunk)));
    request.on('end', () => { posts.push(Buffer.concat(body).toString()); response.writeHead(204).end(); });
  });
  await new Promise<void>(done => server.listen(0, '127.0.0.1', done));
  return { server, port: (server.address() as AddressInfo).port, posts };
}

test('a webhook whose URL is not a Discord one is refused with the fix, nothing is posted to it, and the server carries on', async ({ player, server, createPlayer, cleanup }) => {
  const local = await receiver();
  cleanup(() => new Promise<void>(done => local.server.close(() => done())));
  // localhost names the same receiver, and is still not 127.0.0.1: only Discord and that exact address pass.
  const url = `http://localhost:${local.port}/api/webhooks/123456789012345678/AbCdEf`;
  const original = await setConfig(server, 'notification-config/discord-webhooks-config.yml',
    { webhooks: `{local: {url: '${url}', events: [player-jailed, player-released]}}` });
  cleanup(() => restoreConfig(server, 'notification-config/discord-webhooks-config.yml', original));
  await until('the refusal in the console', () => /webhook 'local' has a url that is not a Discord webhook URL, so it is skipped\. Copy the URL from Channel Settings/.test(readFileSync(LOG, 'utf8')), undefined, 8000);
  // A webhook URL is a secret: the console says which webhook, and never what its URL was.
  expect(readFileSync(LOG, 'utf8')).not.toContain('AbCdEf');

  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  await jail(player, crook, '10m', `Posted ${crook.username}`);
  player.chat(`/hs admin release ${crook.username} Done`);
  await chatLine(watch(player.bot), /Released .* and waived/);
  await wait(3000);

  expect(local.posts).toEqual([]);
  // And the server still answers a player's command.
  expect((await open(player, '/hs me')).title).toBe(`MY STATUS » ${player.username}`);
});

/** A value as the plugin writes it into a post: Discord's Markdown characters escaped with a backslash. */
function escaped(text: string): string {
  return text.replace(/[\\*_~`|>#[\]()]/g, character => `\\${character}`);
}

test('a jailing and a release are posted to the channel as Discord shows them, with what a player typed kept from becoming Markdown or a mention', async ({ player, server, createPlayer, cleanup }) => {
  const local = await receiver();
  cleanup(() => new Promise<void>(done => local.server.close(() => done())));
  const url = `http://127.0.0.1:${local.port}/api/webhooks/123456789012345678/AbCdEf`;
  const original = await setConfig(server, 'notification-config/discord-webhooks-config.yml',
    { webhooks: `{local: {url: '${url}', events: [player-jailed, player-released]}}` });
  cleanup(() => restoreConfig(server, 'notification-config/discord-webhooks-config.yml', original));
  await wait(1500);

  const crook = await createPlayer();
  await player.makeOp();
  await wait(400);
  const reason = `Loud *shouting* @everyone ${crook.username}`;
  await jail(player, crook, '10m', reason);
  await until('the arrest posted', () => local.posts.length >= 1, undefined, 8000);
  player.chat(`/hs admin release ${crook.username} Done`);
  await until('the release posted', () => local.posts.length >= 2, undefined, 8000);

  const [arrest, release] = local.posts.map(post => JSON.parse(post));
  expect(arrest.embeds[0].title).toBe('Arrest');
  expect(arrest.embeds[0].description).toContain(`**${escaped(crook.username)}** was jailed in **e2ejail**`);
  expect(arrest.embeds[0].description).toContain(`Charge: ${escaped(reason)}`);
  expect(arrest.embeds[0].description).toContain(`Officer: ${escaped(player.username)}`);
  expect(arrest.allowed_mentions).toEqual({ parse: [] });
  expect(release.embeds[0].title).toBe('Release');
  expect(release.embeds[0].description).toContain(`**${escaped(crook.username)}** was released from **e2ejail**.`);
  expect(release.allowed_mentions).toEqual({ parse: [] });
  await wait(1500);
  expect(local.posts.length).toBe(2);
});
