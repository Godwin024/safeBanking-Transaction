package ng.safebanking.controller;

import jakarta.validation.Valid;
import ng.safebanking.dtos.request.DepositRequestDto;
import ng.safebanking.dtos.request.WithdrawalRequestDto;
import ng.safebanking.dtos.response.AccountResponse;
import ng.safebanking.dtos.response.TransactionResponse;
import ng.safebanking.service.AccountService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
   private  final AccountService accountService;

   public AccountController(AccountService accountService) {
       this.accountService = accountService;
    }
    @GetMapping("/{accountId}/transactions")
    public List<TransactionResponse> getTransactionsHistory(@PathVariable Long accountId) {
       return  accountService.getTransactionHistory(accountId);
    }

    @PostMapping("/{accountId}/deposit")
    public AccountResponse deposit(@PathVariable Long accountId,@Valid @RequestBody DepositRequestDto request) {
       return accountService.deposit(accountId, request.amount());
    }

    @PostMapping("/{accountId}/withdraw")
    public AccountResponse withdraw(
            @PathVariable Long accountId,
            @Valid @RequestBody WithdrawalRequestDto request) {
        return accountService.withdraw(accountId, request.amount());
    }
}
