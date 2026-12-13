package com.muledetection.repository;

import com.muledetection.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

// A payment matters to both the sender and the receiver. Searching both columns gives us the
// timeline for one account even when it changes roles.
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    List<Transaction> findBySenderAccountOrReceiverAccountOrderByTimestampAsc(String senderAccount, String receiverAccount);

    @Query("SELECT t FROM Transaction t WHERE t.senderAccount = :accountId OR t.receiverAccount = :accountId ORDER BY t.timestamp ASC")
    List<Transaction> findByAccountId(@Param("accountId") String accountId);

    List<Transaction> findBySenderAccount(String senderAccount);

    List<Transaction> findByReceiverAccount(String receiverAccount);

    boolean existsByTransactionId(String transactionId);
}
