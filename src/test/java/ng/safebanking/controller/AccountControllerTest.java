package ng.safebanking.controller;


import ng.safebanking.data.repositories.AccountRepository;
import ng.safebanking.data.repositories.TransactionRepository;
import ng.safebanking.dtos.request.CreateAccountRequest;
import ng.safebanking.dtos.response.AccountResponse;
import ng.safebanking.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AccountControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
    }

    @Test
    void shouldGetAccountTransactionHistory() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        accountService.deposit(account.id(), new BigDecimal("10000"));
        accountService.withdraw(account.id(), new BigDecimal("3000"));
        mockMvc.perform(get("/api/accounts/" + account.id() + "/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }


    @Test
    void shouldDepositMoneyIntoAccount() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        mockMvc.perform(post(
                        "/api/accounts/" + account.id() + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 5000
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(5000));
    }

    @Test
    void shouldRejectDepositOfZero() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 0
                            }
                            """)).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNegativeDeposit() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": -500
                            }
                            """)).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectDepositWhenAmountIsMissing() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest("Godwin", "godwin@gmail.com", "08012345678", "Password123"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")).andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundWhenDepositingIntoNonexistentAccount() throws Exception {
        mockMvc.perform(post("/api/accounts/999999/deposit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 5000
                            }
                            """)).andExpect(status().isNotFound());
    }

    @Test
    void shouldWithdrawMoneyFromAccount() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        accountService.deposit(account.id(), new BigDecimal("10000"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 3000
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(7000));
    }

    @Test
    void shouldRejectWithdrawalOfZero() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 0
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectNegativeWithdrawal() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": -500
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWithdrawalWhenAmountIsMissing() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectWithdrawalWhenFundsAreInsufficient() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        accountService.deposit(account.id(), new BigDecimal("5000"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 8000
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnNotFoundWhenWithdrawingFromNonexistentAccount() throws Exception {
        mockMvc.perform(post("/api/accounts/999999/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 5000
                            }
                            """))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectWithdrawalAboveMaximumLimit() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        accountService.deposit(account.id(), new BigDecimal("150000"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 100001
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldAllowWithdrawalAtMaximumLimit() throws Exception {
        AccountResponse account = accountService.createAccount(
                new CreateAccountRequest(
                        "Godwin",
                        "godwin@gmail.com",
                        "08012345678",
                        "Password123"));
        accountService.deposit(account.id(), new BigDecimal("150000"));
        mockMvc.perform(post("/api/accounts/" + account.id() + "/withdraw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                                "amount": 100000
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(50000));
    }

}