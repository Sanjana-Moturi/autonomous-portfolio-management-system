package com.portfolio.trading.application.service;

import com.portfolio.trading.application.command.SubmitTradeCommand;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

import org.springframework.stereotype.Component;

@Component
public class TradeRequestFingerprintService {

    public String calculate(SubmitTradeCommand command) {
        Objects.requireNonNull(command, "Trade command is required");

        String canonicalRequest = String.join(
                "|",
                command.portfolioId().toString(),
                command.instrumentId().toString(),
                command.side().name(),
                command.quantity().stripTrailingZeros().toPlainString(),
                command.limitPrice().stripTrailingZeros().toPlainString()
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    canonicalRequest.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is not available in this runtime",
                    exception
            );
        }
    }
}