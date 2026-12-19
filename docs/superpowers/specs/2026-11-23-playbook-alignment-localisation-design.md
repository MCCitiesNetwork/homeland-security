# Playbook alignment, stage 4: localisation

## Goal

Hold player-facing text to the playbook's `localisation` skill. Most of it was already true here;
this stage closes what was not, and names what is left.

## Where it stood

| Rule | Before this stage |
|---|---|
| Messages live in `messages.yml`, in a `MessageContainer` | True. `Messages` wraps plugin-infrastructure's container |
| One constant per key in `MessageKeys` | True. 381 constants, used at every call site |
| A test holds the constants and the shipped file to each other, both ways | No test |
| Runtime values go through `value`, components through `markup` | True |
| A click is attached in Java, never written in the file | One line carried `<click:run_command:...>` with a `%case%` placeholder |
| The file's header documents the colour vocabulary | No header |
| No player-facing sentence in Java | 16 sentences, each a fallback for a blank config line or part of `/hs admin config` |
| The bundled file fills the gaps in the operator's, in memory | True since stage 3 |
| The plugin owns one `final` container, handed to each class | `Messages` is a class of static methods over a static container |

## What changed

- **`MessageKeysTest`.** Every constant has a line and every line has a constant. Each walk
  asserts it found more than 300 keys, so a broken walk cannot pass by finding nothing.
- **The click left the file.** `emergency-claim.open-link` held the link's click and a `%case%`
  placeholder filled before parsing. It is replaced by `emergency-claim.open-label`, which holds
  the label only; `CaseClaim` attaches `ClickEvent.runCommand`. A new key and not an edit, because
  a changed line under an old key never reaches a server that already has the file.
- **A vocabulary header** on `messages.yml`: what each colour means, when a line carries
  `<prefix>`, and that a value in angle brackets is filled as plain text.
- **16 sentences moved out of Java** into 16 new keys: the fallbacks for bail, the handcuffs, the
  help listing and the sentence command, and the worded parts of `/hs admin config`. One of them
  had become false: it told staff a missing key "is written into the file at the next reload".

## What is set aside, and why

- **`Messages` stays static.** The playbook has the plugin own one container and pass it through
  constructors. `Messages` is called from about 600 places, most of them in the dialogs and the
  commands, which still take the whole plugin. Injecting the container is the same work as
  finishing stage 2 part D there and is done with it. The container is already one object,
  reloaded in place.
- **The `game-config/` templates keep `%name%` placeholders and `MiniMessageUtil`.** These 121
  files are config, each line documented where it is used, and every value is bound unparsed. They
  meet the reasons behind the rule: no text in Java, and nothing a player typed can become markup.
  Moving them to `<name>` tags would rename every placeholder in every operator's files.
- **One click remains in a config file**: `open-case-link-minimessage` in
  `detective-notifications-config.yml`, substituted into another template before parsing. It is
  part of that template system and goes with it.
- **Console lines are still built as components** in about 100 places and flattened to text by
  `StyledLog`. Nobody reads them as components any more; they become plain strings when stage 2
  part D reaches those classes.
- **Names of things** (`Corpse`, `Replay camera`, the replay component descriptions) are
  `Describable` values declared in Java. They are the plugin's vocabulary for its own objects and
  are shown through config templates that an operator can reword around them.

## Testing

`MessageKeysTest` is the guard. The moved sentences render through the shipped file, which
`MessageKeysTest` ties to their constants. The click is a live-server check: claim a case from an
emergency call and click the link.

## Known limitations

- The click on the claim message was not exercised on a server in this stage.
- An operator who had reworded `emergency-claim.open-link` gets the shipped label under the new
  key and must reword it again.
