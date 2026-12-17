# Consent, Thorns, and fight timers

## Goal

Stop charging players for defending themselves when they had consent on, stop charging Thorns as
the wearer's attack, and make it impossible to miss when a fight or a duel is going on and when it
ends.

## Why

An audit of production on 2026-12-16 (read-only) compared every DHS void with the fight the plugin
recorded:

- **Consent.** A hit on a player who consented to being killed is stored as lawful, and
  `SelfDefenceResolver` skips every lawful hit when it asks who struck first. So when the consenting
  player hit back, they read as the one who started it, and got a wanted point. 22 voids, and 120
  solved-case points still on records, all filed since V9 (2026-11-21), when hits began to be
  marked lawful. The same skip means no fight starts: the attacker is never told "You started a
  fight", the consenting player is never told they may defend themselves, and no bystander is told
  they may step in.
- **Thorns.** Production (schema V9) stores Thorns as a sword swing by the wearer; master stores it
  as a `THORNS` entity attack the wearer answers for. Either way the wearer is charged for their
  armour answering a hit. 5 voids, and 21 points still on records.

## Decisions

### A hit says why it was no crime

`Attack.lawful` (a boolean, V9) becomes `Attack.lawfulness`, one of:

| Value | Meaning | Starts a fight? |
|---|---|---|
| `CRIME` | a crime as it landed | yes |
| `DUEL` | between two duellists, or in the grace after a duel was interrupted | **no** |
| `CONSENT` | the victim had consented to being killed | yes |
| `PLACE` | the victim was in a world or region that makes no case | yes |
| `UNKNOWN` | lawful, stored before the reason was kept | inferred, below |
| NULL | stored before V9 | as `CRIME`, as today |

A hit that is no crime is still nobody's to answer for: blame, the kill credit and the share are
unchanged (`CaseAttribution.answerableFor`). What changes is only whether it **opens an exchange**:
who struck first, whether a fight has started, who is told, and whether a pet's fight carries on.

**Why consent and place count and a duel does not.** Consent and place protect the attacker from a
case; they do not make the victim the aggressor when they answer. A duel is a fight both agreed to,
and a blow struck inside it must not later read as the opening blow of a killing after it ended
(CLAUDE.md, Attribution).

**Why a stored reason and not a guess.** Guessing from the pattern ("lawful one way only is
consent") is wrong for a duel where only one duellist landed hits: after the duel ends, the other
kills them and is cleared. That is a plannable murder. The reason is known when the hit lands, so it
is stored.

**When two reasons hold** (a consenting player in a duel), `DUEL` wins: it is the stricter one.

### Old rows: `UNKNOWN`

Rows from V9 to V12 say only that a hit was lawful. For those, and only those, the reason is
inferred per pair of players within one fight: a lawful hit from A on B is a duel hit when a lawful
hit from B on A is also in the fight (a duel is two-sided), and consent otherwise. The known wrong
answer is the case above (a one-sided duel); for old rows it is the only information there is, and
DHS already voided the one such case found (89A6-7720, "Duel bug").

### Thorns is nobody's

Thorns damage is recorded as harm nobody answers for, as a fall of the victim's own is: an
`EntityAttackDto` named `THORNS`, answered by nobody, lawfulness `CRIME`, never a fight's opening.
A death from Thorns alone therefore names nobody and opens no case; a death that somebody else
beat them to and Thorns finished still names that somebody by their share.

**Why not "written nowhere"** (the rule for the same player on both sides): written nowhere, the
death would read as the attacker's own and open no case even when another player did most of the
harm.

A stored `THORNS` row from master before this change names the wearer as answering; the rules read
every `THORNS` attack as nobody's whatever it stores. Production's older rows store Thorns as a
`WeaponAttackDto` of the wearer and cannot be told apart from a swing; those are cleaned up by hand
or by the audit (below).

### Fight and duel timers

A **boss bar** at the top of the screen, for every player in a fight or a duel, updated once a
second on the main thread:

- **Fight:** `IN A FIGHT with Steve, Alex · 0:47`. The bar's fill is the time left before the fight
  ends on its own (`fight-inactivity-timeout-seconds` since the last hit), so it drains between hits
  and refills on each one. Who is "in a fight" is `CombatState`, the rule that already decides it.
- **Duel:** `DUEL with Steve · 3:42 left · a kill is not a crime`, the fill draining to the end of
  the duel. It replaces the fight bar while the duel lasts.
- **End:** for every way a fight or duel ends, the bar goes and a flashing line above the hotbar
  (`FlashingActionBar`, which interruptions already use) says `FIGHT OVER` or
  `DUEL OVER · a kill is a crime again`, with the chat line as today.

**Why a boss bar.** The line above the hotbar already carries the detective step bar, the clue
search, the processing guide, handcuffs, evidence analysis and notifications; a timer there would
overwrite them and be overwritten. The one-off end flash stays there, where interruptions already
flash.

Both bars can be switched off: `fight-bar` in `investigation-lifecycle.yml` and `duel-bar` in
`duel-config.yml`, each shipped `true`, with a comment.

### After a death

The rule stays: a death starts the dead player fresh. Two lines make it known:

- **To each survivor** still in an exchange with them when they die: `Steve died. Your fight with
  them is over. If they come back, killing them before they attack you is a crime.`
- **To the dead player when they respawn**, naming who they were fighting: `Your fight with Alex is
  over. If you attack them again, you start a new one.`

**Why not carry the fight over a death.** It would only change the case where the survivor strikes
first when the other comes back, and makes that a free kill on somebody who may have stopped.

### Stepping in

A bystander told "Steve attacked Alex near you. You can step in..." had no way to see when that
offer ended, and three things went wrong around it (found on production on 2026-12-16):

- A bystander who struck the attacker 8 seconds after the victim died was charged: the attack was
  over, so nobody was being defended.
- A bystander who stepped in in time was told in red "You started a fight with Steve".
- Between the attacker and the bystander, the bystander struck first. So the attacker was told they
  may defend themselves, other bystanders were told they may defend the attacker, and an attacker
  who killed the bystander was cleared as defending themselves.

Four changes, on branch `fairplay/5-step-in`:

1. **A bar for the bystander.** While a told bystander may still step in, they see a bar: `Defend
   Alex from Steve: 0:24`, counting down to the end of the attack (the fight window after the
   attacker's last blow on Alex). Once Alex dies at Steve's hand the bar reads `Alex died. You can
   still stop Steve: 0:09`. When the offer ends, the bar goes and a flashing line says `Defending
   Alex is over` / `Attacking Steve now is a crime`. The bar shows only while the rule itself would
   clear them: it asks the judgement in advance, as the notice does. A fight bar or a duel bar takes
   its place while they have one.
2. **A grace after the death.** A told bystander's first blow on the attacker still counts as
   stepping in for `step-in-grace-seconds` (in `investigation-lifecycle.yml`, shipped 10, 0 for none)
   after the attacker killed the person they were defending, when that killing was a crime. It is
   judged at the bystander's first blow, like every step-in: a Fire Aspect blow in time whose burn
   kills the attacker later is in time. The grace is no longer than the fight window, since the
   exchange it extends ends there. Stepping in after the victim died at somebody else's hand, or by
   a fall nobody caused, still defends nobody.
3. **The attacker is not cleared for killing a bystander who stepped in.** "The deceased struck
   first" no longer clears a participant when the deceased's first blow on them was itself a
   step-in against them: a told bystander, defending somebody the participant had struck first.
   The same holds wherever the rule asks who struck first: a bystander is not told they may defend
   the attacker, and stepping in for the attacker defends nobody. A chain of step-ins is followed
   back: somebody who stepped in for a third player is not the attacker of whoever then stepped in
   against them.
4. **The lines tell the truth.** The bystander's first blow tells them `You stepped in to defend
   Alex from Steve` instead of `You started a fight`; the attacker is told `Bob stepped in to defend
   Alex from you. Fighting back is not self-defence.`; nobody nearby is told they may step in.

**Why a grace at all.** Without one, the offer ends the instant the victim dies, often before a
bystander can reach the attacker, and a player who did exactly what the notice invited is charged.
The cost is that killing a murderer within 10 seconds of the murder is legal, but only for the
players nearby who were told, who were not fighting either side.

**Points already filed.** A wanted point keeps the step-in grace it was filed under (V14), as it
keeps the window, the share and the step-in setting. A point filed before V14 carries none, and is
judged by the grace as it stands, as a point that carries no rule is judged by the rule as it
stands.

### The audit joins split cases

Before 2.0.0 the jar closed a fight at every death. A case filed then holds only the hits after the
last death before it, so the hits that decide it can sit in the case of the death before. Two
shapes were found on production on 2026-12-16:

- **A step-in that came just too late.** The notice and the defended player's death are in the
  defended player's case; the bystander's blows and the attacker's death are in the attacker's. A
  first count found 53 unvoided points of this shape (301D-BDBA is one).
- **Harm left behind.** A player opened on another and killed them; the victim's burn, arrow or
  fall, begun before they died, then killed the opener. The opening blow is in the first case, the
  burn in the second, which reads the burn's author as the one who struck first. A first count found
  22 unvoided points of this shape.

On a copy of production taken 2026-12-16 the audit clears 54 points this way: 37 of the 53, 11 of the
22, and 6 the first counts missed, each read by hand. The 16 of the 53 it keeps fail a check: the
attacker struck first, the bystander was fighting before they were told, no notice or no death by the
attacker, a blow in the death's second. Of the 11 it keeps, 4 have their first
blows in one second, 5 are a player who came back and attacked again, which 2.0.0 charges too, and 2
hold blows from before the death.

`/hs admin audit` gives each point the single-case judge still holds a second look, only when the
case's killing blow carries no lives (a case stored before 2.0.0). The second look reads the case
together with its **neighbours**: every other loaded case whose death landed no later than this
case's killing blow and no more than a rule's reach before its first hit (the longer of its window
and its grace, for every rule a point in the case is judged by), and that shares a player with it. One level: a neighbour's own neighbours are not read. It can only clear a point,
and clears it on either of two checks, each held to what is firm:

1. **Stepping in.** A neighbour holds a notice telling the charged player that this case's deceased
   was attacking the neighbour's deceased; the notice was told before that death; the deceased dealt
   that death's killing blow, and struck the defended first in that case; the charged player and the
   defended traded no blows; the deceased did not strike the charged player before the charged
   player's first blow, in either case; the charged player struck the deceased in no exchange between
   the two still going at that first blow, walked back across every neighbour to a lull longer than
   the window or the deceased's death before, as the live rule starts that exchange (the charged
   player's own death ends nothing), since a step-in is a first blow and not one more in a fight; the charged player has no death on record from the notice's
   second to their first blow's; and that first blow landed after the defended's death and
   within the point's grace of it, counted in whole seconds: a gap equal to the grace clears, as the
   live rule clears it, and a blow in the same second as the death does not. Never under a rule that
   does not count defending somebody else. A notice's time is on the real clock and is
   read on the hits' clock (local wall-clock time as UTC) to compare.
   Or the charged player's first blow on the deceased landed in the neighbour, in a second after the
   deceased's first blow on the defended and before the defended's death, with no blow of the
   deceased's on them before it, and their fight went on into this case with no lull longer than the
   window: a step-in in time that the split cut in two.
2. **Harm left behind.** The charged player is the neighbour's deceased, killed by this case's
   deceased; this case's deceased struck them first in that case, in an earlier second than the
   charged player's first blow on them; and every blow of the charged player on this case's deceased
   in this case is harm left behind: in the second of their death or the one after, or a burn, a
   shot, a hazard or an explosion within 8 seconds of it, and none before it.

The second look runs only in the audit. `SelfDefenceResolver` still judges a stored fight exactly as
it always did, so loading a case changes nothing.

### Cleanup

After deploy, `/hs admin audit` re-judges every solved-case point by the new rule. Measured on
production: it should void the 120 consent points and 18 of the 21 Thorns points (those whose
attacker's hits were consent-lawful). The other 3 (3BC3-AF20, 520B-06ED, 8C2E-168F) were stored
before hit order was kept, so the audit cannot be sure, and they are voided by hand.

## Architecture

- **`api`:** `Lawfulness` enum in `api.investigation.fight`. `AttackDto.lawfulness()`;
  `wasLawful()` stays, as `lawfulness() != CRIME`. `RecordedAttack.answers` and
  `answeredByNobody` take a `Lawfulness`. A breaking api change, which ships in 2.0.0.
- **`core`:**
  - `CrimeScope.judge(...)` returns the `Lawfulness`; `isCrime` stays as `judge(...) == CRIME`.
    Order: world, then duel, then consent, then region.
  - One rule for "does this hit open an exchange": `Openers` in `investigation.attribution`, built
    once per fight (the pairs whose `UNKNOWN` hits are two-sided), read by `SelfDefenceResolver`
    (`byTheDeceased`, `by`), `PetFights` and `FightDtoImp` (first exchange, `replayExchanges`).
    `CaseAttribution.answerableFor` keeps reading `wasLawful()`.
  - `HazardBlame.Contact`, `LastingHarm.Applied` and `FightRecorder.LastHit` carry the
    `Lawfulness` instead of a boolean, so a landing or a burn keeps the reason of what caused it.
  - Thorns: `FightRecorder` answers a Thorns hit with nobody; `WhoAnswers`/`CaseAttribution` read a
    stored `THORNS` attack as nobody's.
- **Database:** V13 adds `lawfulness VARCHAR(16) NULL` to `Attack`, fills it from `lawful`
  (0 to `CRIME`, 1 to `UNKNOWN`, NULL stays NULL), then drops `lawful`; each step guarded so it is
  safe on a database without the table or already migrated. `AttackEntity.lawful` becomes
  `lawfulness` (`String`, nullable, read through `Lawfulness.fromDb`). `docs/database/V10-rollback.sql`
  gains the reverse of V13 at its start (`lawful` back from `lawfulness`, `DUEL`/`CONSENT`/`PLACE`/
  `UNKNOWN` to 1).
- **Plugin:** `LawfulHits` returns a `Lawfulness`. `FightStartNotifications` tells of a fight opened
  by a consent hit as of any other, and stays silent for one opened in a place that makes no case:
  nothing there is a crime, so a promise there would say nothing true. New `FightBars` (a listener-free service on a
  once-a-second main-thread timer) owns the boss bars. Deviation: the bars are pulled, not pushed. `FightBars` asks `DuelManager` and the fights each second, since a fight ends by the clock with nothing to tell anybody, and a duel ends in six ways; `DuelManager` only marks the players it flashed an interruption to (`takeFlashed`), so `DUEL OVER` does not follow `DUEL INTERRUPTED`.
  The two death lines are sent from `DeathInvestigationListener` (survivors) and a
  `PlayerRespawnEvent` listener (the dead player).

## Conventions

- **database:** a new migration, never an edited one; `SchemaSnapshotTest`, `MigrationsTest`
  checksums, `SchemaRenameIT` with the rollback script, a round-trip with a distinct value per
  column.
- **localisation:** every new line in `messages.yml` under a new key named for what it is
  (`-line`, `-label`), constants in `MessageKeys`.
- **configuration:** `fight-bar` and `duel-bar` ship with a comment; `ShippedConfigTest`.
- **threading:** the bars run on a main-thread timer; nothing touches the database.
- **testing:** rule tests first; live tests for PvP.

## Testing

- **Rule tests** (`SelfDefenceResolverTest`, `CaseAttributionTest`, `CaseAuditTest`), each failing
  first:
  - the reporter: A hits consenting B, B's Thorns kills A: no case;
  - A hits consenting B, B kills A with a sword: B is cleared;
  - a duel, then a kill after it ends: the killer is still charged, whichever duellist landed hits;
  - A consent fight as stored (`UNKNOWN` one way): cleared; a two-sided `UNKNOWN` fight: charged;
  - Thorns finishing somebody another player beat down: that player is named.
- **`SelfDefenceFencesTest`:** the random fights also draw each lawful hit's reason, and the fence
  that holds every telling to the judgement covers consent and place hits.
- **Database:** V13 on a V12 database with 0, 1 and NULL rows; the rollback run twice.
- **Live** (`pvp-melee-rules`, `duels`): a consenting player hit back, Thorns, the boss bars
  appearing and going, the end flash, the two death lines.
- **Audit dump** (`CaseAuditDumpIT`) on a restored copy of production: the report names the 120
  consent points and 18 Thorns points, and no point outside those lists.

## Known limitations

- **Old one-sided duels.** A V9 to V12 duel where only one duellist landed hits reads as consent.
- **Old Thorns rows on production** look like sword swings. Only those the consent fix clears are
  found by the audit; the rest are voided by hand.
- **About 19 voided cases** have no recorded attack from the dead player. Not addressed; they stay
  voided.
- **Other plugins' kill statistics still count the wearer of Thorns.** The server credits the
  wearer on the entity, and since nobody answers for Thorns we set nothing in its place. Nothing of
  ours reads that credit while the fight holds a killing blow.
- **A shot passing near a bystander** still counts as firing at them (decided: fine for now).
- **Harm in flight at the end of the grace.** A step-in is judged when its first blow lands, so an
  arrow loosed in the grace that lands after it does not count. When it was fired is not stored.
- **Split cases from before 2.0.0.** The audit joins a case only to the cases just before it, one
  level deep, and only for the two shapes above. A neighbour voided whole is not loaded, so it is
  not read. A death that opened no case is in no table, so a bystander who died that way between
  the telling and their step-in is not seen. There is no check for self-defence across two cases: a
  point whose deceased struck the charged player first only in the case before stays, and is voided
  by hand. A split case of another shape is still voided by hand.
- **Bars and other plugins.** Another plugin's boss bar can stack with ours; Minecraft shows them
  one under another.
