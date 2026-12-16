import type { Bot } from 'mineflayer';

/**
 * The gap between two requests. The server answers one tab completion a tick and drops any other
 * that arrives in the same tick, without a word. Two ticks and a bit, so that a slow tick still
 * holds only one request.
 */
const PACE_MS = 120;

/** How long to go on listening after the last request, for the slowest answer. */
const SETTLE_MS = 600;

/** More suggestions than this at one place are values, not subcommands. */
const MANY_VALUES = 30;

/** The levels below a start that are walked: with the start's own words, the longest path is 8 words. */
const PATH_WORDS = 8;

/**
 * A value that names something another test made, and so depends on what ran before: a case or a
 * report by its reference, a full id, or another bot. A bot's name is {@code pw_} and four hex digits,
 * as the runner makes it, or the name that cannot repeat that legacy-client gives it instead:
 * {@code pw_}, the run and a count. Another bot online at the same time is in the server's list of
 * players. None of these is recorded or walked; this bot's own name is, as {@code <player>}.
 */
const LEFT_BEHIND = /^(?:[0-9A-F]{4}-[0-9A-F]{4}|pw_[0-9a-z]{4}(?:_[0-9a-z]+)?|[0-9a-f]{8}-[0-9a-f-]{27})$/;

/** What the server answers to a tab completion: the matches after the numbered request. */
interface TabComplete {
    transactionId: number;
    matches: Array<{ match: string }>;
}

/** One suggestion: what to type to follow it, and what is recorded for it. */
interface Word {
    typed: string;
    shown: string;
}

/** A place in the tree: what is typed to reach it, and its name in the snapshot. */
export interface Node {
    typed: string;
    label: string;
}

let nextTransaction = 1000;

const pause = (ms: number) => new Promise(resolve => setTimeout(resolve, ms));

/**
 * What the server suggests after each of {@code texts}, as it sent them. Nothing suggested is an
 * empty list.
 *
 * The server answers a request with no suggestions by not answering at all, so every request
 * carries its own number and an answer is matched to it; one that never comes is "nothing".
 * Requests go out one at a time with a gap between them, because the server drops the ones that
 * arrive too close together and that would read as "nothing" too.
 */
export async function completionsFor(bot: Bot, texts: string[]): Promise<Map<string, string[]>> {
    const client = bot._client;
    const asked = new Map<number, string>();
    const answers = new Map<string, string[]>(texts.map(text => [text, []]));
    const onAnswer = (packet: TabComplete) => {
        const text = asked.get(packet.transactionId);
        if (text !== undefined) {
            answers.set(text, packet.matches.map(entry => entry.match));
        }
    };
    client.on('tab_complete', onAnswer);
    try {
        for (const text of texts) {
            const transactionId = nextTransaction++;
            asked.set(transactionId, text);
            client.write('tab_complete', { transactionId, text });
            await pause(PACE_MS);
        }
        await pause(SETTLE_MS);
    } finally {
        client.removeListener('tab_complete', onAnswer);
    }
    return answers;
}

/**
 * The suggestions as they are recorded, in the order they are recorded: this bot's own name written
 * {@code <player>} since it is new each run, what another test left behind left out, and the list
 * sorted after that, so where the name falls does not depend on what it happens to be.
 */
function words(bot: Bot, suggested: string[]): Word[] {
    return suggested
        .filter(word => word === bot.username || !LEFT_BEHIND.test(word))
        .map(word => ({ typed: word, shown: word === bot.username ? '<player>' : word }))
        .sort((a, b) => (a.shown < b.shown ? -1 : a.shown > b.shown ? 1 : 0));
}

/** What the server suggests after {@code text}, as it is recorded. */
export async function completions(bot: Bot, text: string): Promise<string[]> {
    const suggested = (await completionsFor(bot, [text])).get(text) ?? [];
    return words(bot, suggested).map(word => word.shown);
}

/**
 * Every path the server will complete under {@code starts}, asked a level at a time. A start is
 * what has been typed so far, such as {@code /hs admin}. A suggestion that is this bot's own name is
 * recorded as {@code <player>} but is still walked, so that what follows a player argument is covered.
 *
 * A long list is a list of values, such as every config's name, and one walk of each would be a
 * hundred requests. What follows one follows them all, so only the first is walked, and the tree
 * says so under a key of its own ({@link notWalkedKey}): what was skipped is in the snapshot.
 */
export async function commandTree(bot: Bot, starts: Node[], maxDepth = 7): Promise<Record<string, string[]>> {
    const tree: Record<string, string[]> = {};
    let level = starts;
    for (let depth = 1; depth <= maxDepth && level.length > 0; depth++) {
        const found = await completionsFor(bot, level.map(node => node.typed + ' '));
        const answered = level
            .map(node => ({ node, suggestions: words(bot, found.get(node.typed + ' ') ?? []) }))
            .filter(entry => entry.suggestions.length > 0);
        Object.assign(tree, levelEntries(answered));
        level = answered.flatMap(({ node, suggestions }) => walked(suggestions).map(word => childOf(node, word)));
    }
    return tree;
}

/** What one level of the walk adds to the tree: each node's words, and a mark under each long list. */
function levelEntries(answered: { node: Node; suggestions: Word[] }[]): Record<string, string[]> {
    return Object.fromEntries([
        ...answered.map(({ node, suggestions }) => [node.label, suggestions.map(word => word.shown)]),
        ...answered.filter(entry => entry.suggestions.length > MANY_VALUES)
            .map(({ node, suggestions }) => [notWalkedKey(node, suggestions.length), []]),
    ]);
}

/** The suggestions of a long list that are walked: the first. */
function walked(suggestions: Word[]): Word[] {
    return suggestions.length > MANY_VALUES ? suggestions.slice(0, 1) : suggestions;
}

/** Where the tree records that the values of a long list were not walked, with no words under it. */
function notWalkedKey(node: Node, count: number): string {
    return `${node.label} [${count - 1} values not walked, only the first is]`;
}

function childOf(node: Node, word: Word): Node {
    return { typed: `${node.typed} ${word.typed}`, label: `${node.label} ${word.shown}` };
}

/** The first words under each root: {@code /hs admin}, {@code /hs bail}, {@code /cases} and so on. */
export async function firstWords(bot: Bot, roots: string[]): Promise<{ tree: Record<string, string[]>; starts: Node[] }> {
    const found = await completionsFor(bot, roots.map(root => `/${root} `));
    const answered = roots
        .map(root => ({ root, suggestions: words(bot, found.get(`/${root} `) ?? []) }))
        .filter(entry => entry.suggestions.length > 0);
    const tree: Record<string, string[]> = {};
    for (const { root, suggestions } of answered) tree[`/${root}`] = suggestions.map(word => word.shown);
    const starts = answered.flatMap(({ root, suggestions }) => suggestions.map(word => childOf({ typed: `/${root}`, label: `/${root}` }, word)));
    return { tree, starts };
}

/**
 * Walks again the parts of {@code tree} that {@code keys} fall under, and puts what it finds in
 * place of what was there. The server drops a tab completion now and then when a tick runs long,
 * and a dropped one reads as "nothing here". Asking a second time tells that from a real change:
 * a real change is still there.
 */
export async function walkAgain(bot: Bot, tree: Record<string, string[]>, keys: string[]): Promise<void> {
    // The first two words: the root and the subcommand under it.
    const starts = [...new Set(keys.map(key => key.split(' ').slice(0, 2).join(' ')))];
    const under = (key: string) => starts.some(start => key === start || key.startsWith(start + ' '));
    for (const key of Object.keys(tree).filter(under)) delete tree[key];
    // A start of one word has one more level to walk than a start of two, to reach the same depth.
    const wordCounts = [...new Set(starts.map(start => start.split(' ').length))];
    for (const count of wordCounts) {
        const nodes = starts
            .filter(start => start.split(' ').length === count)
            .map(start => ({ typed: start.split('<player>').join(bot.username), label: start }));
        Object.assign(tree, await commandTree(bot, nodes, PATH_WORDS - count));
    }
}

/**
 * Walks {@code tree} a second time, all of it, and names the keys where the second walk found
 * something else. A completion the server dropped reads as "nothing here" and, recorded as a
 * snapshot, would stay that way; two walks that agree are not both wrong in the same place.
 */
export async function keysThatDisagree(bot: Bot, tree: Record<string, string[]>): Promise<string[]> {
    const again: Record<string, string[]> = structuredClone(tree);
    await walkAgain(bot, again, Object.keys(again));
    return [...new Set([...Object.keys(tree), ...Object.keys(again)])]
        .filter(key => JSON.stringify(tree[key]) !== JSON.stringify(again[key]))
        .sort();
}

/**
 * The first words under each root, asked again until {@code ready} accepts them or the attempts run
 * out. Becoming an operator makes the server send the command list again, a moment later, so
 * the words that follow it are not there at once.
 */
export async function firstWordsWhen(
    bot: Bot,
    roots: string[],
    ready: (tree: Record<string, string[]>) => boolean,
    attempts = 8,
): Promise<{ tree: Record<string, string[]>; starts: Node[] }> {
    const first = await firstWords(bot, roots);
    if (ready(first.tree) || attempts <= 1) return first;
    await pause(PACE_MS * 4);
    return firstWordsWhen(bot, roots, ready, attempts - 1);
}
