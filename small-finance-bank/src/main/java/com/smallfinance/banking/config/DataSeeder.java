package com.smallfinance.banking.config;

import com.smallfinance.banking.model.UserAccount;
import com.smallfinance.banking.repository.UserAccountRepository;
import com.smallfinance.banking.service.BankingService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserAccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;
    private final BankingService bankingService;

    public DataSeeder(UserAccountRepository accountRepository,
                      PasswordEncoder passwordEncoder,
                      BankingService bankingService) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
        this.bankingService = bankingService;
    }

    @Override
    public void run(String... args) {
        if (accountRepository.count() == 0) {
            UserAccount aarav = new UserAccount();
            aarav.setFullName("Aarav Sharma");
            aarav.setEmail("aarav@novabank.in");
            aarav.setPhone("+91 98201 11223");
            aarav.setPassword(passwordEncoder.encode("Pass@123"));
            aarav.setAccountNumber("100100000001");
            aarav.setAccountType("SAVINGS");
            aarav.setBalance(new BigDecimal("50000.00"));
            aarav.setCreatedAt(LocalDateTime.now());
            accountRepository.save(aarav);
            bankingService.recordTransaction("100100000001", "DEPOSIT", new BigDecimal("50000.00"),
                    new BigDecimal("50000.00"), "Initial Branch Capital Deposit");

            UserAccount priya = new UserAccount();
            priya.setFullName("Priya Nair");
            priya.setEmail("priya@novabank.in");
            priya.setPhone("+91 98201 44556");
            priya.setPassword(passwordEncoder.encode("Pass@123"));
            priya.setAccountNumber("100100000002");
            priya.setAccountType("CURRENT");
            priya.setBalance(new BigDecimal("25000.00"));
            priya.setCreatedAt(LocalDateTime.now());
            accountRepository.save(priya);
            bankingService.recordTransaction("100100000002", "DEPOSIT", new BigDecimal("25000.00"),
                    new BigDecimal("25000.00"), "Initial Business Account Deposit");
        }
    }
}
