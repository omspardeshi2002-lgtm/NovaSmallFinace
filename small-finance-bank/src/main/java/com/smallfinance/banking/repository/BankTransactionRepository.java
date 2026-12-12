package com.smallfinance.banking.repository;

import com.smallfinance.banking.model.BankTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, Long> {
    List<BankTransaction> findTop50ByAccountNumberOrderByTimestampDesc(String accountNumber);
}
