package com.muledetection.service;

import com.muledetection.exception.InvalidCSVException;
import com.muledetection.model.InvalidRowDetail;
import com.muledetection.model.Transaction;
import com.muledetection.model.TransactionType;
import com.muledetection.model.ValidationResult;
import com.muledetection.repository.TransactionRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

// This is where accepted CSV rows become the transactions used by the rest of the application.
@Service
public class CSVService {

    private static final Logger logger = LoggerFactory.getLogger(CSVService.class);

    private final DataValidationService validationService;
    private final TransactionRepository transactionRepository;

    // In-memory active state for fast analytics & responsiveness
    private final List<Transaction> activeTransactions = new CopyOnWriteArrayList<>();
    private ValidationResult latestValidationResult;

    public CSVService(DataValidationService validationService, TransactionRepository transactionRepository) {
        this.validationService = validationService;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public ValidationResult processAndIngestCSV(MultipartFile file) {
        // Check the file before clearing anything. An empty or unusable upload should leave the last dataset available.
        // Step 1: Validate file & headers, inspect all rows
        ValidationResult valResult = validationService.validateAndInspect(file);


        if (!valResult.isValid() || valResult.getValidRecords() == 0) {
            throw new InvalidCSVException(valResult.getErrorMessage() != null ?
                    valResult.getErrorMessage() : "CSV validation failed: no valid transactions found.");
        }

        // The first pass tells the user what went wrong. This second pass builds the objects we can analyze.
        // Keep these checks in step with DataValidationService so the reported counts agree with the rows we save.
        // Step 2: Parse valid transactions
        List<Transaction> parsedTransactions = parseTransactions(file, valResult);

        // Step 3: Update in-memory active dataset
        activeTransactions.clear();
        activeTransactions.addAll(parsedTransactions);

        // Step 4: Persist to repository
        transactionRepository.deleteAllInBatch();
        transactionRepository.saveAll(parsedTransactions);

        this.latestValidationResult = valResult;
        return valResult;
    }

    public List<Transaction> parseTransactions(MultipartFile file, ValidationResult valResult) {
        try {
            return parseTransactionsFromStream(file.getInputStream(), file.getOriginalFilename());
        } catch (Exception e) {
            logger.error("Error reading stream from multipart file: ", e);
            throw new InvalidCSVException("Failed to read CSV stream: " + e.getMessage(), e);
        }
    }

    private List<Transaction> parseTransactionsFromStream(InputStream inputStream, String filename) {
        List<Transaction> transactions = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            CSVFormat format = CSVFormat.Builder.create(CSVFormat.DEFAULT)
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setIgnoreHeaderCase(true)
                    .setTrim(true)
                    .build();

            CSVParser parser = format.parse(reader);
            Map<String, Integer> headers = parser.getHeaderMap();
            validationService.validateRequiredHeaders(headers);

            for (CSVRecord record : parser) {
                String txId = validationService.getFieldValue(record, DataValidationService.COL_TRANSACTION_ID);
                String sender = validationService.getFieldValue(record, DataValidationService.COL_SENDER);
                String receiver = validationService.getFieldValue(record, DataValidationService.COL_RECEIVER);
                String amountStr = validationService.getFieldValue(record, DataValidationService.COL_AMOUNT);
                String timestampStr = validationService.getFieldValue(record, DataValidationService.COL_TIMESTAMP);
                String typeStr = validationService.getFieldValue(record, DataValidationService.COL_TYPE);

                if (txId == null || txId.trim().isEmpty() ||
                    sender == null || sender.trim().isEmpty() ||
                    receiver == null || receiver.trim().isEmpty() ||
                    sender.trim().equalsIgnoreCase(receiver.trim())) {
                    continue;
                }

                if (seenIds.contains(txId.trim())) {
                    continue;
                }

                BigDecimal amount;
                try {
                    amount = new BigDecimal(amountStr.trim().replace(",", ""));
                    if (amount.compareTo(BigDecimal.ZERO) <= 0) continue;
                } catch (Exception e) {
                    continue;
                }

                LocalDateTime timestamp = validationService.parseTimestamp(timestampStr);
                if (timestamp == null) continue;

                // Only claim the ID after all required checks pass. A bad first row should not block a later valid one.
                seenIds.add(txId.trim());

                Transaction tx = new Transaction();
                tx.setTransactionId(txId.trim());
                tx.setSenderAccount(sender.trim());
                tx.setReceiverAccount(receiver.trim());
                tx.setAmount(amount);
                tx.setTimestamp(timestamp);
                tx.setTransactionType(TransactionType.fromString(typeStr));

                // Optional metadata fields
                tx.setAccountType(validationService.getFieldValue(record, "account_type"));
                tx.setBranch(validationService.getFieldValue(record, "branch"));
                tx.setLocation(validationService.getFieldValue(record, "location"));
                tx.setChannel(validationService.getFieldValue(record, "channel"));
                tx.setCurrency(validationService.getFieldValue(record, "currency"));

                String balBeforeStr = validationService.getFieldValue(record, "balance_before");
                if (balBeforeStr != null && !balBeforeStr.trim().isEmpty()) {
                    try { tx.setBalanceBefore(new BigDecimal(balBeforeStr.trim())); } catch (Exception ignored) {}
                }
                String balAfterStr = validationService.getFieldValue(record, "balance_after");
                if (balAfterStr != null && !balAfterStr.trim().isEmpty()) {
                    try { tx.setBalanceAfter(new BigDecimal(balAfterStr.trim())); } catch (Exception ignored) {}
                }

                transactions.add(tx);
            }
        } catch (Exception e) {
            logger.error("Failed to parse CSV stream: ", e);
            throw new InvalidCSVException("Failed to parse CSV stream: " + e.getMessage(), e);
        }

        return transactions;
    }

    void resetActiveData(ValidationResult previous) {
        activeTransactions.clear();
        latestValidationResult = previous;
    }

    // The list starts empty after a restart. Load saved transactions on demand and keep callers from
    // changing the shared list through the value we return.
    public synchronized List<Transaction> getActiveTransactions() {
        if (activeTransactions.isEmpty()) {
            List<Transaction> dbList = transactionRepository.findAll();
            if (!dbList.isEmpty()) {
                activeTransactions.addAll(dbList);
            }
        }
        return Collections.unmodifiableList(activeTransactions);
    }

    public ValidationResult getLatestValidationResult() {
        return latestValidationResult;
    }
}
