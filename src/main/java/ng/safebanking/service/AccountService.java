package ng.safebanking.service;


import ng.safebanking.data.models.Account;
import ng.safebanking.data.models.Transaction;
import ng.safebanking.data.models.TransactionType;
import ng.safebanking.data.repositories.AccountRepository;
import ng.safebanking.data.repositories.TransactionRepository;
import ng.safebanking.dtos.request.CreateAccountRequest;
import ng.safebanking.dtos.response.AccountResponse;
import ng.safebanking.dtos.response.TransactionResponse;
import ng.safebanking.exception.InsufficientFundsException;
import ng.safebanking.exception.InvalidAccountException;
import ng.safebanking.exception.InvalidAmountException;
import ng.safebanking.exception.WithdrawalLimitExceededException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;

@Service

public class AccountService {

    private final AccountRepository accountRepository;
    private final SecureRandom random = new SecureRandom();
    private final TransactionRepository transactionRepository;

    public AccountService(AccountRepository accountRepository,
                          TransactionRepository transactionRepository
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    public AccountResponse createAccount(CreateAccountRequest request) {
        validateAccountName(request);
        Account account = new Account();
        account.setAccountName(request.accountName().trim());
        account.setAccountNumber(generateUniqueAccountNumber());

        Account savedAccount = accountRepository.save(account);

        return toResponse(savedAccount);
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getAccountName(),
                account.getBalance(),
                account.getCreatedAt()
        );
    }

    private String generateUniqueAccountNumber() {
        String accountNumber;
        do {
            accountNumber = String.format("%010d", random.nextLong(10_000_000_000L));
        } while (accountRepository.existsByAccountNumber(accountNumber));
        return accountNumber;
    }

    private void validateAccountName(CreateAccountRequest request) {
        if (request == null || request.accountName() == null || request.accountName().isBlank()) {
            throw new InvalidAccountException("Account name is required");
        }
    }
    @Transactional
    public AccountResponse deposit(Long id, BigDecimal depositAmount) {
        if (depositAmount == null || depositAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException(
                    "Deposit amount must be greater than zero");
        }
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new InvalidAccountException("Account not found"));
        account.setBalance(account.getBalance().add(depositAmount));
        Account updatedAccount = accountRepository.save(account);
        Transaction transaction = new Transaction();
        transaction.setAmount(depositAmount);
        transaction.setTransactionType(TransactionType.DEPOSIT);
        transaction.setAccount(updatedAccount);
        transactionRepository.save(transaction);
        return toResponse(updatedAccount);
    }

    @Transactional
    public AccountResponse withdraw(Long id, BigDecimal withdrawalAmount) {
        if (withdrawalAmount == null || withdrawalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException(
                    "Withdrawal amount must be greater than zero");
        }
        BigDecimal withdrawalLimit = new BigDecimal("100000");
        if (withdrawalAmount.compareTo(withdrawalLimit) > 0) {
            throw new WithdrawalLimitExceededException(
                    "Maximum withdrawal limit is 100000");
        }
        Account account = accountRepository.findById(id)
                .orElseThrow(() ->
                        new InvalidAccountException("Account not found"));
        if (withdrawalAmount.compareTo(account.getBalance()) > 0) {
            throw new InsufficientFundsException("Insufficient funds");
        }
        account.setBalance(account.getBalance().subtract(withdrawalAmount));
        Account updatedAccount = accountRepository.save(account);
        Transaction transaction = new Transaction();
        transaction.setAmount(withdrawalAmount);
        transaction.setTransactionType(TransactionType.WITHDRAWAL);
        transaction.setAccount(updatedAccount);
        transactionRepository.save(transaction);
        return toResponse(updatedAccount);
    }

    public List<TransactionResponse> getTransactionHistory(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() ->
                        new InvalidAccountException("Account not found"));
        return transactionRepository
                .findByAccount_IdOrderByTransactionDateDesc(account.getId()).stream().map(transaction -> new TransactionResponse(
                        transaction.getAmount(),
                        transaction.getTransactionType(),
                        transaction.getTransactionDate())).toList();
    }

    @Transactional
    public void transfer(Long senderId, Long receiverId, BigDecimal transferAmount) {
        if (transferAmount == null || transferAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException(
                    "Transfer amount must be greater than zero");
        }

        if (senderId.equals(receiverId)) {
            throw new InvalidAccountException(
                    "Cannot transfer money to the same account");
        }

        Account sender = accountRepository.findById(senderId)
                .orElseThrow(() ->
                        new InvalidAccountException("Sender account not found"));
        Account receiver = accountRepository.findById(receiverId)
                .orElseThrow(() ->
                        new InvalidAccountException("Recipient account not found"));
        if (transferAmount.compareTo(sender.getBalance()) > 0) {
            throw new InsufficientFundsException("Insufficient funds");
        }

        BigDecimal senderNewBalance =
                sender.getBalance().subtract(transferAmount);
        BigDecimal receiverNewBalance =
                receiver.getBalance().add(transferAmount);
        sender.setBalance(senderNewBalance);
        receiver.setBalance(receiverNewBalance);
        accountRepository.save(sender);
        accountRepository.save(receiver);

        Transaction outgoingTransaction = new Transaction();
        outgoingTransaction.setAmount(transferAmount);
        outgoingTransaction.setTransactionType(TransactionType.TRANSFER_OUT);
        outgoingTransaction.setAccount(sender);

        Transaction incomingTransaction = new Transaction();
        incomingTransaction.setAmount(transferAmount);
        incomingTransaction.setTransactionType(TransactionType.TRANSFER_IN);
        incomingTransaction.setAccount(receiver);

        transactionRepository.save(outgoingTransaction);
        transactionRepository.save(incomingTransaction);
    }
}
