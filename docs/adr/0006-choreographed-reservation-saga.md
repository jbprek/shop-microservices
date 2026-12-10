# ADR-0006: Stock reservation as a choreographed saga

**Status:** Accepted – supersedes the monolith's ADR-0004/0005 gap ("a shortage leaves the order PLACED")

## Context

An order is only binding if stock is reserved for all its lines. Orders and inventory have separate databases, so
there is no distributed transaction.

## Decision

A **choreographed saga** – no central coordinator; each service reacts to the other's events:

| Step | Service | Local transaction | Event |
|---|---|---|---|
| 1 | orders | order `PLACED` | `OrderPlaced` |
| 2 | inventory | reserve **all lines or none** (`StockAllocation`) | `StockReserved` or `StockReservationFailed` |
| 3a | orders | `PLACED → CONFIRMED` | `OrderConfirmed` |
| 3b | orders | `PLACED → REJECTED` (reason = shortages) | `OrderRejected` |
| compensation | orders → inventory | `CANCELLED` → release reservation | `OrderCancelled` |

Design points:

* All-or-nothing allocation in one inventory transaction across several `StockItem` aggregates (deliberate exception
  to "one aggregate per transaction"); optimistic locking on each item handles concurrent orders.
* Saga replies for orders no longer `PLACED` are ignored; the `OrderCancelled` already sent makes inventory release.
* Events of one order share a key ⇒ inventory never sees `OrderCancelled` before `OrderPlaced`.

## Consequences

* + No coordinator to operate; each service owns its step.
* + Failure of inventory only delays confirmation; no lost orders.
* − The overall flow is implicit (spread across listeners) – documented in README and domain-model.md.
* − If the flow grows (payment, shipping), switch to an **orchestrated** saga (a process manager in orders) to keep it
  understandable.
