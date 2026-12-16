package com.helios.ledger.application.port.in;

import com.helios.ledger.application.model.MoneyMovementResult;

/**
 * Inbound port for money movement. Every operation is idempotent: the caller supplies a key and
 * receives the original result again if the request is retried.
 */
public interface FundsUseCase {

    MoneyMovementResult deposit(DepositCommand command);

    MoneyMovementResult withdraw(WithdrawalCommand command);

    MoneyMovementResult transfer(TransferCommand command);
}
