package org.unitech.mstransfer.service;

import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.unitech.mstransfer.client.AccountClient;
import org.unitech.mstransfer.model.dto.response.AccountResponse;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccountService {
    private final AccountClient accountClient;

    @Retry(name = "accountService")
    public AccountResponse getAccountById(Long id) {
        return accountClient.getAccountById(id);
    }

    @Retry(name = "accountService")
    public void updateBalance(Long accountId, BigDecimal amount, String operationId) {
        log.info("Calling ms-account: account={} amount={} operationId={}", accountId, amount, operationId);
        accountClient.updateBalance(accountId, amount, operationId);
    }
}
