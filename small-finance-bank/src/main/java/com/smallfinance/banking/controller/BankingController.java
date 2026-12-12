package com.smallfinance.banking.controller;

import com.smallfinance.banking.dto.AmountRequest;
import com.smallfinance.banking.dto.RegisterRequest;
import com.smallfinance.banking.dto.TransferRequest;
import com.smallfinance.banking.model.BankTransaction;
import com.smallfinance.banking.model.UserAccount;
import com.smallfinance.banking.service.BankingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class BankingController {

    private final BankingService bankingService;
    private final AuthenticationManager authenticationManager;

    public BankingController(BankingService bankingService, AuthenticationManager authenticationManager) {
        this.bankingService = bankingService;
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/auth/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        try {
            UserAccount created = bankingService.registerAccount(request);
            authenticateSession(created.getEmail(), request.getPassword(), httpRequest);
            return ResponseEntity.ok(toAccountSummary(created));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/auth/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials, HttpServletRequest httpRequest) {
        try {
            String email = credentials.getOrDefault("email", "").trim().toLowerCase();
            String password = credentials.getOrDefault("password", "");
            authenticateSession(email, password, httpRequest);
            UserAccount account = bankingService.getByEmail(email);
            return ResponseEntity.ok(toAccountSummary(account));
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid email or password"));
        }
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/account/me")
    public ResponseEntity<?> currentAccount(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Not authenticated"));
        }
        UserAccount account = bankingService.getByEmail(auth.getName());
        List<BankTransaction> transactions = bankingService.getRecentTransactions(account.getAccountNumber());
        Map<String, Object> payload = new HashMap<>(toAccountSummary(account));
        payload.put("transactions", transactions);
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/account/lookup/{accountNumber}")
    public ResponseEntity<?> lookupBeneficiary(@PathVariable String accountNumber) {
        try {
            String name = bankingService.lookupAccountHolderName(accountNumber);
            return ResponseEntity.ok(Map.of("accountNumber", accountNumber, "fullName", name));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/transactions/deposit")
    public ResponseEntity<?> deposit(@Valid @RequestBody AmountRequest req, Authentication auth) {
        try {
            UserAccount updated = bankingService.deposit(auth.getName(), req.getAmount(), req.getRemarks());
            return ResponseEntity.ok(toAccountSummary(updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/transactions/withdraw")
    public ResponseEntity<?> withdraw(@Valid @RequestBody AmountRequest req, Authentication auth) {
        try {
            UserAccount updated = bankingService.withdraw(auth.getName(), req.getAmount(), req.getRemarks());
            return ResponseEntity.ok(toAccountSummary(updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/transactions/transfer")
    public ResponseEntity<?> transfer(@Valid @RequestBody TransferRequest req, Authentication auth) {
        try {
            UserAccount updated = bankingService.transfer(
                    auth.getName(), req.getToAccountNumber(), req.getAmount(), req.getRemarks());
            return ResponseEntity.ok(toAccountSummary(updated));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    private void authenticateSession(String email, String rawPassword, HttpServletRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, rawPassword)
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        HttpSession session = request.getSession(true);
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    }

    private Map<String, Object> toAccountSummary(UserAccount acc) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", acc.getId());
        map.put("fullName", acc.getFullName());
        map.put("email", acc.getEmail());
        map.put("phone", acc.getPhone());
        map.put("accountNumber", acc.getAccountNumber());
        map.put("accountType", acc.getAccountType());
        map.put("balance", acc.getBalance());
        return map;
    }
}
