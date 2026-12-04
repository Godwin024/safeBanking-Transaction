package ng.safebanking.dtos.response;

import ng.safebanking.data.models.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(
         BigDecimal amount,
         TransactionType transactionType,
         LocalDateTime localDateTime
) {
}
