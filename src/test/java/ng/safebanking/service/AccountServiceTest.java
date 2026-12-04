package ng.safebanking.service;

import jakarta.persistence.EntityManager;
import ng.safebanking.data.models.Account;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class AccountServiceTest {

    @Autowired
    private AccountService accountService;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private TransactionRepository transactionRepository;
    @BeforeEach
    public void setUp () {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
    }


    @Test
    void shouldCreateAccountWithValidDetails() {
        CreateAccountRequest request = new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123");
        AccountResponse response = accountService.createAccount(request);
        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals("Godwin", response.accountName());
        assertNotNull(response.createdAt());
    }

    @Test
    void shouldStartNewAccountWithZeroBalance() {
        AccountResponse response = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertEquals(0, BigDecimal.ZERO.compareTo(response.balance()));
    }

    @Test
    void shouldTrimAccountNameBeforeSaving() {
        CreateAccountRequest request =new CreateAccountRequest("  Godwin ", "godwin@gmail.com", "08012345678", "Password123");
        AccountResponse response = accountService.createAccount(request);
        assertEquals("Godwin", response.accountName());
    }

    @Test
    void shouldRejectBlankAccountName() {
        CreateAccountRequest request = new CreateAccountRequest(" ", "godwin@gmail.com", "08012345678", "Password123");
        assertThrows(InvalidAccountException.class,
                () -> accountService.createAccount(request));
    }

    @Test
    void shouldRejectNullAccountName() {
        CreateAccountRequest request = new CreateAccountRequest(null, "godwin@gmail.com", "08012345678", "Password123");
        assertThrows(InvalidAccountException.class,
                () -> accountService.createAccount(request));
    }

    @Test
    void shouldGenerateTenDigitAccountNumber() {
        AccountResponse response = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertTrue(response.accountNumber().matches("\\d{10}"));
    }

    @Test
    void shouldGenerateUniqueAccountNumbersForDifferentAccounts() {
        AccountResponse firstAccount = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        AccountResponse secondAccount = accountService.createAccount(new CreateAccountRequest("John", "john@gmail.com", "08098765432", "Password456"));
        assertNotEquals(firstAccount.accountNumber(), secondAccount.accountNumber());
    }

    @Test
    void shouldNotAllowDuplicateAccountNumbersInDatabase() {
        Account firstAccount = new Account();
        firstAccount.setAccountName("Godwin");
        firstAccount.setAccountNumber("1234567890");
        accountRepository.saveAndFlush(firstAccount);
        Account secondAccount = new Account();
        secondAccount.setAccountName("John");
        secondAccount.setAccountNumber("1234567890");

        assertThrows(
                DataIntegrityViolationException.class,
                () -> accountRepository.saveAndFlush(secondAccount));
    }

    @Test
    void shouldPersistUpdatedAccountBalance() {
        Account account = new Account();
        account.setAccountName("Godwin");
        account.setAccountNumber("1234567890");
        Account savedAccount = accountRepository.saveAndFlush(account);
        savedAccount.setBalance(new BigDecimal("5000.00"));
        accountRepository.saveAndFlush(savedAccount);
        entityManager.clear();
        Account updatedAccount = accountRepository.findById(savedAccount.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("5000.00").compareTo(updatedAccount.getBalance()));
    }


    @Test
    void shouldDepositMoneySuccessfully() {
        AccountResponse createdAccount = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        AccountResponse response = accountService.deposit(createdAccount.id(), new BigDecimal("5000.00"));
        assertEquals(0, new BigDecimal("5000.00").compareTo(response.balance()));
    }

    @Test
    void shouldRejectZeroDeposit() {
        AccountResponse createdAccount = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InvalidAmountException.class,
                () -> accountService.deposit(
                        createdAccount.id(), BigDecimal.ZERO));
    }

    @Test
    void shouldRejectNegativeDeposit() {
        AccountResponse createdAccount = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InvalidAmountException.class,
                () -> accountService.deposit(
                        createdAccount.id(), new BigDecimal("-500")));
    }

    @Test
    void shouldRejectDepositForNonexistentAccount() {
        assertThrows(InvalidAccountException.class,
                () -> accountService.deposit(
                        Long.MAX_VALUE, new BigDecimal("5000")));
    }

    @Test
    void shouldNotChangeBalanceWhenDepositIsRejected() {
        AccountResponse createdAccount = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InvalidAmountException.class,
                () -> accountService.deposit(
                        createdAccount.id(), new BigDecimal("-500")));
        Account account = accountRepository.findById(createdAccount.id())
                .orElseThrow();
        assertEquals(0, BigDecimal.ZERO.compareTo(account.getBalance()));
    }

    @Test
    void shouldWithdrawMoneySuccessfully() {
        AccountResponse createdAccount = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(createdAccount.id(), new BigDecimal("200000"));
        AccountResponse response = accountService.withdraw(
                createdAccount.id(), new BigDecimal("50000"));
        assertEquals(0, new BigDecimal("150000")
                .compareTo(response.balance()));
    }

    @Test
    void shouldRejectZeroWithdrawal() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InvalidAmountException.class,
                () -> accountService.withdraw(account.id(), BigDecimal.ZERO));
    }

    @Test
    void shouldRejectNegativeWithdrawal() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InvalidAmountException.class,
                () -> accountService.withdraw(account.id(), new BigDecimal("-500")));
    }

    @Test
    void shouldRejectWithdrawalExceedingAvailableBalance() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InsufficientFundsException.class,
                () -> accountService.withdraw(account.id(), new BigDecimal("5000")));
    }

    @Test
    void shouldRejectWithdrawalExceedingWithdrawalLimit() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("200000"));
        assertThrows(WithdrawalLimitExceededException.class,
                () -> accountService.withdraw(account.id(), new BigDecimal("120000")));
    }

    @Test
    void shouldNotChangeBalanceWhenWithdrawalExceedsAvailableBalance() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("50000"));
        assertThrows(InsufficientFundsException.class,
                () -> accountService.withdraw(account.id(), new BigDecimal("60000")));
        Account updatedAccount = accountRepository.findById(account.id())
                .orElseThrow();
        assertEquals(0, new BigDecimal("50000").compareTo(updatedAccount.getBalance()));
    }

    @Test
    void shouldNotChangeBalanceWhenWithdrawalExceedsLimit() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("200000"));
        assertThrows(WithdrawalLimitExceededException.class,
                () -> accountService.withdraw(account.id(), new BigDecimal("120000")));
        Account updatedAccount = accountRepository.findById(account.id())
                .orElseThrow();
        assertEquals(0, new BigDecimal("200000").compareTo(updatedAccount.getBalance()));
    }

    @Test
    void shouldRecordSuccessfulDepositInTransactionHistory() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("5000"));
        assertEquals(1, transactionRepository.countByAccount_Id(account.id()));
    }

    @Test
    void shouldRecordSuccessfulWithdrawalInTransactionHistory() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("10000"));
        accountService.withdraw(account.id(), new BigDecimal("5000"));
        assertEquals(1, transactionRepository.countByAccount_IdAndTransactionType(
                        account.id(),
                        TransactionType.WITHDRAWAL));
    }

    @Test
    void shouldNotRecordTransactionWhenWithdrawalFails() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("5000"));
        assertThrows(
                InsufficientFundsException.class,
                () -> accountService.withdraw(account.id(), new BigDecimal("10000")));
        assertEquals(0, transactionRepository.countByAccount_IdAndTransactionType(account.id(),
                        TransactionType.WITHDRAWAL));
    }

    @Test
    void shouldRetrieveAccountTransactionHistory() {
        AccountResponse account = accountService.createAccount(new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("10000"));
        accountService.withdraw(account.id(), new BigDecimal("3000"));
        List<TransactionResponse> history =
                accountService.getTransactionHistory(account.id());
        assertEquals(2, history.size());
        assertTrue(history.stream().anyMatch(
                transaction -> transaction.transactionType()
                        == TransactionType.DEPOSIT));
        assertTrue(history.stream().anyMatch(
                transaction -> transaction.transactionType()
                        == TransactionType.WITHDRAWAL));
    }


    @Test
    void shouldTransferMoneySuccessfully() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin David", "godwin@gmail.com",
                        "08012345678", "Password123"));
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest(
                        "Benjamin Franklin", "bigBen@gmail.com",
                        "08098765432", "Password456"));
        accountService.deposit(sender.id(), new BigDecimal("10000"));
        accountService.transfer(
                sender.id(),
                recipient.id(),
                new BigDecimal("3000"));
        Account updatedSender = accountRepository.findById(sender.id())
                .orElseThrow();
        Account updatedRecipient = accountRepository.findById(recipient.id())
                .orElseThrow();
        assertEquals(0, new BigDecimal("7000")
                .compareTo(updatedSender.getBalance()));
        assertEquals(0, new BigDecimal("3000")
                .compareTo(updatedRecipient.getBalance()));
        List<TransactionResponse> senderHistory =
                accountService.getTransactionHistory(sender.id());
        List<TransactionResponse> recipientHistory =
                accountService.getTransactionHistory(recipient.id());
        assertEquals(2, senderHistory.size());
        assertEquals(1, recipientHistory.size());
    }

    @Test
    void shouldRejectZeroTransferAmount() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin", "godwin@gmail.com",
                        "08012345678", "Password123"));
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest(
                        "Benjamin", "bigBen@gmail.com",
                        "08098765432", "Password456"));
        assertThrows(
                InvalidAmountException.class,
                () -> accountService.transfer(
                        sender.id(),
                        recipient.id(),
                        BigDecimal.ZERO));
    }

    @Test
    void shouldRejectNegativeTransferAmount() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest("Benjamin", "benjamin@gmail.com", "08098765432", "Password456"));
        assertThrows(
                InvalidAmountException.class,
                () -> accountService.transfer(
                        sender.id(),
                        recipient.id(),
                        new BigDecimal("-5000")));
    }

    @Test
    void shouldRejectTransferWhenSenderHasInsufficientFunds() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest("Benjamin", "benjamin@gmail.com", "08098765432", "Password456"));
        accountService.deposit(sender.id(), new BigDecimal("2000"));
        accountService.deposit(recipient.id(), new BigDecimal("1000"));
        assertThrows(
                InsufficientFundsException.class,
                () -> accountService.transfer(
                        sender.id(),
                        recipient.id(),
                        new BigDecimal("5000")));
        assertEquals(
                0,
                new BigDecimal("2000").compareTo(
                        accountRepository.findById(sender.id())
                                .orElseThrow().getBalance()));
        assertEquals(
                0,
                new BigDecimal("1000").compareTo(
                        accountRepository.findById(recipient.id())
                                .orElseThrow().getBalance()));
    }

    @Test
    void shouldRejectTransferWhenSenderAndRecipientAreSameAccount() {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        assertThrows(InvalidAccountException.class, () ->
                accountService.transfer(
                        account.id(),
                        account.id(),
                        new BigDecimal("1000")));
    }

    @Test
    void shouldNotRecordTransferTransactionsWhenTransferFails() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest("Benjamin", "benjaminfrankline@gmail.com", "08098765432", "Password456"));
        accountService.deposit(sender.id(), new BigDecimal("2000"));
        assertThrows(InsufficientFundsException.class, () ->
                accountService.transfer(
                        sender.id(),
                        recipient.id(),
                        new BigDecimal("5000")));
        assertEquals(0, transactionRepository.countByAccount_IdAndTransactionType(
                sender.id(), TransactionType.TRANSFER_OUT));
        assertEquals(0, transactionRepository.countByAccount_IdAndTransactionType(
                recipient.id(), TransactionType.TRANSFER_IN));
    }

    @Test
    void shouldRejectTransferWhenSenderAccountDoesNotExist() {
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest("Benjamin", "benjamin@gmail.com", "08098765432", "Password456"));
        assertThrows(InvalidAccountException.class, () ->
                accountService.transfer(
                        Long.MAX_VALUE,
                        recipient.id(),
                        new BigDecimal("1000")));
    }

    @Test
    void shouldRejectTransferWhenRecipientAccountDoesNotExist() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(sender.id(), new BigDecimal("5000"));
        assertThrows(InvalidAccountException.class, () ->
                accountService.transfer(
                        sender.id(),
                        Long.MAX_VALUE,
                        new BigDecimal("1000")));
    }

    @Test
    void shouldRecordCorrectTransactionTypesForSuccessfulTransfer() {
        AccountResponse sender = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        AccountResponse recipient = accountService.createAccount(
                new CreateAccountRequest("Benjamin", "benjamin@gmail.com", "08098765432", "Password456"));
        accountService.deposit(sender.id(), new BigDecimal("5000"));
        accountService.transfer(
                sender.id(),
                recipient.id(),
                new BigDecimal("2000"));
        assertEquals(1, transactionRepository.countByAccount_IdAndTransactionType(sender.id(), TransactionType.TRANSFER_OUT));
        assertEquals(1, transactionRepository.countByAccount_IdAndTransactionType(recipient.id(), TransactionType.TRANSFER_IN));
    }



}
