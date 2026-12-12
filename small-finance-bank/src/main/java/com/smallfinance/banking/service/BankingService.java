package com.smallfinance.banking.service;

import com.smallfinance.banking.dto.RegisterRequest;
import com.smallfinance.banking.model.BankTransaction;
import com.smallfinance.banking.model.UserAccount;
import com.smallfinance.banking.repository.BankTransactionRepository;
import com.smallfinance.banking.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class BankingService {

    private final UserAccountRepository accountRepository;
    private final BankTransactionRepository transactionRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public BankingService(UserAccountRepository accountRepository,
                          BankTransactionRepository transactionRepository,
                          PasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount registerAccount(RegisterRequest req) {
        String normalizedEmail = req.getEmail().toLowerCase().trim();
        if (accountRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        UserAccount account = new UserAccount();
        account.setFullName(req.getFullName().trim());
        account.setEmail(normalizedEmail);
        account.setPhone(req.getPhone().trim());
        account.setPassword(passwordEncoder.encode(req.getPassword()));
        account.setAccountType(req.getAccountType() != null ? req.getAccountType().toUpperCase() : "SAVINGS");
        account.setAccountNumber(generateUniqueAccountNumber());
        account.setBalance(new BigDecimal("1000.00"));
        account.setCreatedAt(LocalDateTime.now());

        UserAccount saved = accountRepository.save(account);
        recordTransaction(saved.getAccountNumber(), "DEPOSIT", new BigDecimal("1000.00"),
                saved.getBalance(), "Welcome Opening Bonus Credit");
        return saved;
    }

    public UserAccount getByEmail(String email) {
        return accountRepository.findByEmail(email.toLowerCase().trim())
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));
    }

    public String lookupAccountHolderName(String accountNumber) {
        return accountRepository.findByAccountNumber(accountNumber.trim())
                .map(UserAccount::getFullName)
                .orElseThrow(() -> new IllegalArgumentException("Beneficiary account number not found"));
    }

    @Transactional
    public UserAccount deposit(String email, BigDecimal rawAmount, String remarks) {
        BigDecimal amount = validateAmount(rawAmount);
        UserAccount user = getByEmail(email);
        UserAccount locked = accountRepository.findByAccountNumberForUpdate(user.getAccountNumber())
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        locked.setBalance(locked.getBalance().add(amount));
        UserAccount updated = accountRepository.save(locked);

        String desc = (remarks != null && !remarks.isBlank()) ? remarks.trim() : "Cash / Online Deposit";
        recordTransaction(updated.getAccountNumber(), "DEPOSIT", amount, updated.getBalance(), desc);
        return updated;
    }

    @Transactional
    public UserAccount withdraw(String email, BigDecimal rawAmount, String remarks) {
        BigDecimal amount = validateAmount(rawAmount);
        UserAccount user = getByEmail(email);
        UserAccount locked = accountRepository.findByAccountNumberForUpdate(user.getAccountNumber())
                .orElseThrow(() -> new IllegalArgumentException("Account not found"));

        if (locked.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient balance for withdrawal.");
        }

        locked.setBalance(locked.getBalance().subtract(amount));
        UserAccount updated = accountRepository.save(locked);

        String desc = (remarks != null && !remarks.isBlank()) ? remarks.trim() : "Branch / ATM Withdrawal";
        recordTransaction(updated.getAccountNumber(), "WITHDRAWAL", amount, updated.getBalance(), desc);
        return updated;
    }

    @Transactional
    public UserAccount transfer(String senderEmail, String toAccountNumber, BigDecimal rawAmount, String remarks) {
        BigDecimal amount = validateAmount(rawAmount);
        String targetAcc = toAccountNumber.trim();
        UserAccount senderLookup = getByEmail(senderEmail);

        if (senderLookup.getAccountNumber().equals(targetAcc)) {
            throw new IllegalArgumentException("Cannot transfer funds to your own account.");
        }

        String firstLock = senderLookup.getAccountNumber().compareTo(targetAcc) < 0
                ? senderLookup.getAccountNumber() : targetAcc;
        String secondLock = senderLookup.getAccountNumber().compareTo(targetAcc) < 0
                ? targetAcc : senderLookup.getAccountNumber();

        UserAccount first = accountRepository.findByAccountNumberForUpdate(firstLock)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + firstLock));
        UserAccount second = accountRepository.findByAccountNumberForUpdate(secondLock)
                .orElseThrow(() -> new IllegalArgumentException("Account not found: " + secondLock));

        UserAccount sender = first.getAccountNumber().equals(senderLookup.getAccountNumber()) ? first : second;
        UserAccount receiver = first.getAccountNumber().equals(targetAcc) ? first : second;

        if (sender.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient funds for transfer.");
        }

        sender.setBalance(sender.getBalance().subtract(amount));
        receiver.setBalance(receiver.getBalance().add(amount));

        accountRepository.save(sender);
        accountRepository.save(receiver);

        String note = (remarks != null && !remarks.isBlank()) ? " (" + remarks.trim() + ")" : "";
        recordTransaction(sender.getAccountNumber(), "TRANSFER_OUT", amount, sender.getBalance(),
                "Transfer to " + receiver.getFullName() + " [" + receiver.getAccountNumber() + "]" + note);
        recordTransaction(receiver.getAccountNumber(), "TRANSFER_IN", amount, receiver.getBalance(),
                "Received from " + sender.getFullName() + " [" + sender.getAccountNumber() + "]" + note);

        return sender;
    }

    public List<BankTransaction> getRecentTransactions(String accountNumber) {
        return transactionRepository.findTop50ByAccountNumberOrderByTimestampDesc(accountNumber);
    }

    private BigDecimal validateAmount(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException("Amount must be at least 1.00");
        }
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    private String generateUniqueAccountNumber() {
        String acc;
        do {
            long num = 100100000000L + (long) (random.nextDouble() * 899999999L);
            acc = String.valueOf(num);
        } while (accountRepository.existsByAccountNumber(acc));
        return acc;
    }

    public void recordTransaction(String accountNumber, String type, BigDecimal amount,
                                  BigDecimal postBalance, String description) {
        BankTransaction tx = new BankTransaction();
        tx.setReferenceId("TXN" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        tx.setAccountNumber(accountNumber);
        tx.setType(type);
        tx.setAmount(amount);
        tx.setPostBalance(postBalance);
        tx.setDescription(description);
        tx.setTimestamp(LocalDateTime.now());
        transactionRepository.save(tx);
    }
}
