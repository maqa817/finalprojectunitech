package org.unitech.mstransfer.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.unitech.mstransfer.domain.entity.Transfer;
import org.unitech.mstransfer.domain.repo.TransferDao;
import org.unitech.mstransfer.exception.ForbiddenException;
import org.unitech.mstransfer.exception.InsufficientFundsException;
import org.unitech.mstransfer.exception.InvalidTransferException;
import org.unitech.mstransfer.exception.NotFoundException;
import org.unitech.mstransfer.kafka.TransferEventProducer;
import org.unitech.mstransfer.mapper.TransferMapper;
import org.unitech.mstransfer.model.dto.request.TransferRequest;
import org.unitech.mstransfer.model.dto.response.AccountResponse;
import org.unitech.mstransfer.model.dto.response.CurrencyResponse;
import org.unitech.mstransfer.model.dto.response.TransferResponse;
import org.unitech.mstransfer.model.enums.TransferStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransferService {
    private final AccountService accountService;
    private final TransferMapper transferMapper;
    private final TransferDao transferDao;
    private final CurrencyService currencyService;
    private final TransferEventProducer eventProducer;

    @Value("${demo.fail-credit:false}")
    private boolean failCredit;

    public TransferResponse createTransfer(TransferRequest transferRequest, String idempotencyKey, Long currentUserId) {
        if (idempotencyKey != null) {
            Optional<Transfer> existing = transferDao.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Repeated request with Idempotency-Key {}, returning transfer {}",
                        idempotencyKey, existing.get().getId());
                return transferMapper.toResponse(existing.get());
            }
        }

        AccountResponse fromAccount = getAccount(transferRequest.getFromAccountId());
        AccountResponse toAccount = getAccount(transferRequest.getToAccountId());

        if (currentUserId != null && !currentUserId.equals(fromAccount.getUserId())) {
            throw new ForbiddenException("You can transfer only from your own account");
        }

        if (fromAccount.getId().equals(toAccount.getId())) {
            throw new InvalidTransferException("Cannot transfer to the same account");
        }

        CurrencyResponse currencyResponse = currencyService.getExchangeRate(fromAccount.getCurrency(), toAccount.getCurrency());
        BigDecimal amount = transferRequest.getAmount();
        BigDecimal convertedAmount = amount.multiply(currencyResponse.getRate());

        if (fromAccount.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds in account");
        }

        Transfer transfer = transferMapper.toEntity(transferRequest);
        transfer.setUserId(fromAccount.getUserId());
        transfer.setCurrencyFrom(fromAccount.getCurrency());
        transfer.setCurrencyTo(toAccount.getCurrency());
        transfer.setExchangeRate(currencyResponse.getRate());
        transfer.setConvertedAmount(convertedAmount);
        transfer.setIdempotencyKey(idempotencyKey);
        transfer.setStatus(TransferStatus.PENDING);
        transfer = transferDao.save(transfer);
        Long id = transfer.getId();
        log.info("Transfer {}: PENDING", id);
        eventProducer.send(transfer, "TRANSFER_INITIATED");

        try {
            accountService.updateBalance(fromAccount.getId(), amount.negate(), "transfer-" + id + "-debit");
        } catch (Exception e) {
            log.warn("Transfer {}: debit failed, transfer FAILED", id);
            transfer.setStatus(TransferStatus.FAILED);
            transferDao.save(transfer);
            eventProducer.send(transfer, "TRANSFER_FAILED");
            throw new InvalidTransferException("Transfer failed: could not debit account");
        }
        transfer.setStatus(TransferStatus.DEBITED);
        transferDao.save(transfer);
        log.info("Transfer {}: DEBITED from account {}", id, fromAccount.getId());

        try {
            if (failCredit) {
                throw new IllegalStateException("Simulated credit failure");
            }
            accountService.updateBalance(toAccount.getId(), convertedAmount, "transfer-" + id + "-credit");
        } catch (Exception e) {
            log.warn("Transfer {}: credit failed ({}), compensating", id, e.getMessage());
            compensate(transfer, fromAccount.getId(), amount);
            return transferMapper.toResponse(transfer);
        }

        transfer.setStatus(TransferStatus.COMPLETED);
        transferDao.save(transfer);
        log.info("Transfer {}: COMPLETED", id);
        eventProducer.send(transfer, "TRANSFER_COMPLETED");

        return transferMapper.toResponse(transfer);
    }

    private void compensate(Transfer transfer, Long fromAccountId, BigDecimal amount) {
        Long id = transfer.getId();
        try {
            accountService.updateBalance(fromAccountId, amount, "transfer-" + id + "-refund");
        } catch (Exception e) {
            log.error("Transfer {}: refund failed, stays DEBITED, manual action needed", id);
            throw new InvalidTransferException("Transfer failed and refund is pending");
        }
        transfer.setStatus(TransferStatus.COMPENSATED);
        transferDao.save(transfer);
        log.info("Transfer {}: COMPENSATED, {} returned to account {}", id, amount, fromAccountId);
        eventProducer.send(transfer, "TRANSFER_COMPENSATED");
    }

    public List<TransferResponse> getRecentTransfersByUser(Long userId, int limit) {
        Pageable pageable = PageRequest.of(0, limit);
        List<Transfer> transfers = transferDao.findRecentTransfersByUserId(userId, pageable);
        return transferMapper.toResponseList(transfers);
    }

    public List<TransferResponse> getTransfersByAccount(Long accountId) {
        List<Transfer> transfers = transferDao.getTransferByAccountId(accountId);
        return transferMapper.toResponseList(transfers);
    }

    public TransferResponse getTransferById(Long id) {
        Transfer transfer = transferDao.findById(id)
                .orElseThrow(() -> new NotFoundException("Transfer not found with ID: " + id));
        return transferMapper.toResponse(transfer);
    }

    private AccountResponse getAccount(Long accountId) {
        try {
            AccountResponse account = accountService.getAccountById(accountId);
            if (!account.getAccountStatus().equals("ACTIVE")) {
                throw new IllegalArgumentException("Account is not ACTIVE");
            }
            return account;
        } catch (Exception e) {
            throw new NotFoundException("Account not found with id " + accountId);
        }
    }
}
