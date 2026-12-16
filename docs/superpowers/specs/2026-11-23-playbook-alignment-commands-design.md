# Playbook alignment, stage 5: commands

## Goal

Move the commands from Incendo Cloud to Paper's Brigadier API, as the playbook's `commands` skill
asks, without changing what any command does.

## Decisions already made

- **Brigadier.** No command needs a flag. The one that had one, `/hs admin wanted add --fine`, now
  takes the fine as a required number before the reason. The network's other plugins follow the
  same split: Realty uses Cloud because its commands take flags; PlayerNotifications and
  plugin-infrastructure use Brigadier.
- **Permission nodes stay as they are.** The playbook names command nodes
  `<plugin>.command.<sub>`. The 42 nodes here gate features: `homelandsecurity.detective` covers a
  screen, a listener and a command alike. Renaming them would mislabel them. This rule is set
  aside.

## What holds the behaviour still

The live-server snapshots, recorded on Cloud before any command moved:

- every word tab completion offers under all eight root commands, for staff and for a player;
- what 58 commands do when run, for both;
- every line `/hs help` prints, for both.

A difference after the move is either a bug or a change listed in this document.

## Shape

- **One class per command family**, `public final class XCommand` with a private constructor and
  `public static void register(CommandRegistration commands, HomelandSecurity plugin)`. Handlers
  are static methods returning `Command.SINGLE_SUCCESS`. The class holds no state.
- **`CommandRegistration`** is where every class puts its branch. Almost everything is under one
  root, `/homelandsecurity` with its alias `/hs`, and some forty classes each add a word or two
  under it. Brigadier merges branches that start with the same word, so no class knows about the
  others. The playbook has each root command's class return its node from `create(...)`; with one
  root shared by forty classes, they add to it instead.
- **Help is said beside the branch.** Brigadier keeps no description and writes an optional
  argument as two paths, so each class gives `CommandRegistration` one line per command: its usage
  as typed, what it does, and the permissions that show it. `/hs help` prints those lines, sorted,
  to whoever may run each.
- **Shared words are hidden when nothing under them can be run.** `/hs admin` fronts eleven
  commands with their own permissions, and Brigadier gives a node one requirement.
  `CommandTrees.hideUnusable` rebuilds the tree so a word that runs nothing itself is usable only
  while something under it is. Without it `admin` is offered to every player.
- **An optional argument is two branches** that run one handler, which asks `CommandArguments`
  whether the argument is there.
- **An argument that depends on who is asking is a string, resolved when the command runs.**
  Brigadier parses without the sender. `InvestigationArgument` and `ConfigNameArgument` complete
  and resolve from one object, so what completes is what resolves, and tell the sender when the
  word names nothing.
- **Registration** is through `LifecycleEvents.COMMANDS`. `paper-plugin.yml` still has no
  `commands:` block.

Cloud leaves the build: its dependency, its catalog entry and its relocation.

## Conventions that apply

`commands`, `localisation` (every reply is a key), `code-style`, `testing` and
`live-server-testing`.

## What is set aside from the playbook

- **Sealed outcomes.** The skill has each command's rule return a sealed result consumed by an
  exhaustive switch. The handlers here were moved, not redesigned: they call the managers and
  reply as they did. Giving each a sealed result is a change to 85 handlers' logic and belongs
  with constructor injection for the commands, when each handler is opened anyway.
- **The whole plugin is still passed in.** A command opens screens, and screens take the plugin
  until the dialogs are rewired.

## Known limitations

- **Wording of malformed input changes.** Cloud wrote its own lines for a bad argument; the server
  now writes its own. The differences are listed in the commit that updates the snapshots.
- **The bots cannot check a command that needs a player to stand somewhere**, such as surrendering
  in a processing room. Those stay on the manual checklist.
