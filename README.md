# Unitech transfer Saga and idempotency

My part of the Unitech project is the money transfer flow across `ms-transfer` and `ms-account`. I used a Saga to track each transfer step and idempotency keys to handle repeated requests.

## Transfer Saga

[`TransferService`](ms-transfer/src/main/java/org/unitech/mstransfer/service/TransferService.java) saves a transfer as `PENDING`, debits the sender, and records `DEBITED` before crediting the recipient. A successful credit moves it to `COMPLETED`. If debit fails, the transfer becomes `FAILED`. If credit fails after debit, the service attempts a separate refund and records `COMPENSATED` after it succeeds. If the refund fails, the transfer stays `DEBITED` for manual follow-up.

## Idempotency

| Where | Key | What happens on a repeat |
| --- | --- | --- |
| Client to `ms-transfer` | `Idempotency-Key` | [`TransferController`](ms-transfer/src/main/java/org/unitech/mstransfer/controller/TransferController.java) passes the key to the service, which looks up the existing transfer and returns it with the same ID. |
| `ms-transfer` to `ms-account` | `Operation-Id` | Each debit, credit, or refund gets its own ID. [`AccountService`](ms-account/src/main/java/org/unitech/msaccount/service/AccountService.java) skips an already recorded operation and saves a new [`ProcessedOperation`](ms-account/src/main/java/org/unitech/msaccount/domain/entity/ProcessedOperation.java) in the same database transaction as the balance update. |

## Build and demo

This branch contains the source files for my part. The [build and demo instructions](docs/BUILD.md) use the [full project on `main`](https://github.com/maqa817/finalprojectunitech/tree/main).
