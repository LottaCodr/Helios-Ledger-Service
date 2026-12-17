package com.helios.ledger.application.model;

import com.helios.ledger.domain.model.AccountId;
import com.helios.ledger.domain.model.Money;
import com.helios.ledger.domain.model.TransactionId;
import com.helios.ledger.domain.model.TransactionType;

import java.time.Instant;

/**
 * Outcome of a money movement.
 *
 * @param replayed         true when this is an idempotent replay of an earlier request rather than
 *                         a newly recorded movement
 * @param sourceBalanceAfter balance of the debitted account after the movement, null when the
 *                            movement has no source or when the result is a replay
 * @param targetBalanceAfter balance of the credited account after the movement, null when the
 *                            movement has no target or when the result is a replay
 */
public record MoneyMovementResult(TransactionId transactionId,
                                  TransactionType type,
                                  AccountId sourceAccountId,
                                  AccountId targetAccountId,
                                  Money amount,
                                  String description,
                                  Instant occurredAt,
                                  boolean replayed,
                                  Money sourceBalanceAfter,
                                  Money targetBalanceAfter) {
}
