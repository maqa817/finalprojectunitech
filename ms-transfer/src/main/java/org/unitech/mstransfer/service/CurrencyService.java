package org.unitech.mstransfer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.unitech.mstransfer.client.CurrencyClient;
import org.unitech.mstransfer.exception.InvalidTransferException;
import org.unitech.mstransfer.model.dto.response.CurrencyResponse;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class CurrencyService {
    private final CurrencyClient currencyClient;
    private final Map<String, CurrencyResponse> lastKnownRates = new ConcurrentHashMap<>();

    @CircuitBreaker(name = "currencyService", fallbackMethod = "lastKnownRate")
    public CurrencyResponse getExchangeRate(String fromCurrency, String toCurrency) {
        CurrencyResponse rate = currencyClient.getExchangeRate(fromCurrency, toCurrency);
        lastKnownRates.put(fromCurrency + ":" + toCurrency, rate);
        return rate;
    }

    public CurrencyResponse lastKnownRate(String fromCurrency, String toCurrency, Throwable error) {
        log.warn("ms-currency unavailable ({}), using last known rate {}:{}",
                error.getClass().getSimpleName(), fromCurrency, toCurrency);
        CurrencyResponse rate = lastKnownRates.get(fromCurrency + ":" + toCurrency);
        if (rate == null) {
            throw new InvalidTransferException("Currency service is unavailable, try again later");
        }
        return rate;
    }
}
