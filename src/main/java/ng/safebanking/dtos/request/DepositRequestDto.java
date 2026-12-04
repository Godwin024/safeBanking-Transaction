package ng.safebanking.dtos.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record DepositRequestDto(
        @NotNull(message = "Deposit amount is required")
        @DecimalMin(value = "0.00", inclusive = false,
                message = "Deposit amount must be greater than zero")
        BigDecimal amount
) {
}
