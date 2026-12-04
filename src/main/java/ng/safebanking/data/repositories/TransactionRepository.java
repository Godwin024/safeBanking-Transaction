package ng.safebanking.data.repositories;

import ng.safebanking.data.models.Transaction;
import ng.safebanking.data.models.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    long countByAccount_Id(Long accountId);

    int countByAccount_IdAndTransactionType(Long id, TransactionType transactionType);

    List<Transaction> findByAccount_IdOrderByTransactionDateDesc(long accountId);
}
