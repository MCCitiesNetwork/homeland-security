# Playbook alignment, stage 7: currency

## Goal

Bring the money code in line with the playbook's `currency` skill.

## What was already in line

- **Economy access sits behind interfaces**: `EconomyService` takes money, `PayoutService` pays it
  out of a government, `FineCollectionService` collects fines. Treasury is preferred and Vault is
  the fallback.
- **A transfer returns a typed outcome**, never a boolean and never an exception: `ChargeResult`,
  `PayoutResult`.
- **A Vault transfer puts the withdrawal back when the deposit fails**, inside the provider.
- **The row is written before the money moves.** A fine collection saves its amount and waits for
  the save before it transfers.
- **A levy rounds down.** A collection takes `Cents.floorOf` the balance, never more than is there.
- **`BigDecimal.valueOf`, never `new BigDecimal(double)`.**
- **Economy calls stay off the main thread** for Treasury. Vault's run on it, because Vault's
  economies are not thread safe.

## What changed

- **An amount worked out from a rate is rounded once, where it is worked out.** Bail is a rate
  times the minutes left, and a payout is a base plus a rate per point, so both came with more
  than two decimal places. Bail was charged raw through Vault while the dialog showed it rounded:
  123,457 ms at 3.33 a minute was shown as 6.85 and charged as 6.8518635. `Money.payable` rounds
  half up to two places, in `BailServiceImp.calculateBail` and in `PayoutsSettings`, so the number
  shown and the number charged are one number.
- **Vault amounts are rounded at the boundary as well**, in `VaultEconomyServiceImp.charge` and
  `VaultPayoutServiceImp.pay`. Treasury's already were.
- **With no economy to ask, an amount is written by `PayoutAmounts.plain`** (`1,234.50`), a
  `String.format` in `Locale.ROOT`. The shared `CurrencyFormatter` formats with the server's
  default locale, so a Spanish server would have read `1.234,50`.
- **A ceiling rounds down** (`Money.payableAtMost`) and caps the amount before it rounds, so a
  rounding never exceeds a configured maximum. An amount too large to hold is refused with a
  warning (`Money.payable` throws, callers check `isTooLargeToHold`); a bail that large is not offered. A floor, bail's minimum, rounds up with the amount.
- **Bail is shown through `EconomyService.format`**, the economy that charges it (not the payout
  service, which is Treasury's when both are installed), in the dialog, the chat
  replies, the paid notice and the event. The paid line names the price at the click. `amount-decimals` and `currency-symbol` are gone from
  `bail-config.yml`, and with them the `%symbol%` placeholder: the economy's format already
  carries its symbol.
- **`format` rounds first** in every payout service, so 6.8518635 reads as 6.85.
- **A bail that would be free is refused.** A price above zero that rounds to nothing, or that is
  not a number, is not offered and `payBail` answers `DISABLED`, as for a price too large to hold
  (`BailServiceImp.refusesAsUnpayable`). Each reason is warned of once per session, naming the keys
  to correct. `/hs bail` says bail is not available for it, not that the prisoner has no sentence.
  Both payout services answer `NOTHING_OWED` for a payout that rounds to nothing, and
  `EconomyService.charge` succeeds without asking the economy for an amount that rounds to nothing.

## Rules set aside, and why

- **"Amounts are `double`, and `DOUBLE` in the database", for fines and debts.** Payouts and bail
  are `double` and stay so. Fines and debts are whole cents in a `long` and a `BIGINT`, and stay
  so. A debt is paid off in parts and refunded in shares, and the rule that money never moves
  twice depends on a retry sending exactly the amount that was saved. A `double` cannot promise
  that. The playbook gives no reason for `double` beyond it being the convention for now, says the
  convention is under review, and lists accumulated error as its own trap. Turning the cents
  columns into `DOUBLE` would be a data change to production's money for a worse guarantee.
- **A sealed `PaymentResult`.** The outcomes are enums in `api/`, which other plugins compile
  against. They already say why a payment failed. Changing their shape is a breaking change for
  the same information.
- **Disabling the plugin when no economy is installed.** The economy is a soft dependency here.
  Police work goes on without it: a charge is refused and a payout is reported as unavailable.
- **One `EconomyProvider` with `transfer`.** Taking money, paying from a government and collecting
  a fine with a retry key are three different contracts. One interface would have to carry all
  three.

## Tests

- `MoneyTest`: half up to two places, whole cents left alone, nothing for a negative or
  non-finite or too large amount, a ceiling rounded down, and the plain format in a foreign locale.
- `PayoutsSettingsTest`: an arrest, a solved case and a ceiling each come out in whole cents.
- `BailServiceImpTest`: the price is whole cents, the price shown is the price charged, a
  minimum with more places is rounded too, and a price that is too large, infinite, not a number or
  rounds to nothing is not offered, charges nobody and releases nobody.
- `PayoutFormatTest`: every payout service writes an amount rounded, and pays nothing for one that
  rounds to nothing.
- `BailMenuTest`: each result line that names a price names the one at the click.
- `BailCommandTest`: the `%symbol%` placeholder of an old template reads as nothing, and who may
  pay whose bail.
- `OperatorWrittenConfigTest`: removed bail keys left in a file are ignored, and a `.nan` minimum
  reads as written, so the service has to refuse it.

## Known limitations

- **An amount passed straight to `PayoutService.pay` by another plugin** is rounded at the
  boundary, so what that plugin shows is its own to round.
