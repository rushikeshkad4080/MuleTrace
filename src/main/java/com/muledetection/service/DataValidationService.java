package com.muledetection.service;

import com.muledetection.exception.InvalidCSVException;
import com.muledetection.model.InvalidRowDetail;
import com.muledetection.model.ValidationResult;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

// We check what we can use and keep the reason for each rejected row so the uploader can fix the file.
@Service
public class DataValidationService {

    private static final Logger logger = LoggerFactory.getLogger(DataValidationService.class);

    public static final String COL_TRANSACTION_ID = "transaction_id";
    public static final String COL_SENDER = "sender_account";
    public static final String COL_RECEIVER = "receiver_account";
    public static final String COL_AMOUNT = "amount";
    public static final String COL_TIMESTAMP = "timestamp";
    public static final String COL_TYPE = "transaction_type";

    private static final List<DateTimeFormatter> DATE_FORMATTERS = Arrays.asList(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME
    );

    public ValidationResult validateFileBasic(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidCSVException("No CSV file selected or file is empty.");
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.toLowerCase().endsWith(".csv")) {
            throw new InvalidCSVException("Uploaded file is not a CSV file (must have .csv extension).");
        }

        ValidationResult result = new ValidationResult();
        result.setFilename(originalFilename);
        result.setValid(true);
        return result;
    }

    public ValidationResult validateAndInspect(MultipartFile file) {
        ValidationResult result = validateFileBasic(file);

        // IDs only have to be unique within this upload. A set makes checking for a repeat quick.
        Set<String> seenTransactionIds = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            CSVFormat format = CSVFormat.Builder.create(CSVFormat.DEFAULT)
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .setIgnoreHeaderCase(true)
                    .setTrim(true)
                    .build();

            CSVParser parser = format.parse(reader);
            Map<String, Integer> headerMap = parser.getHeaderMap();

            // Validate required columns
            validateRequiredHeaders(headerMap);

            // Count the header as row 1 so the first data record is reported as row 2.
            long rowNum = 1; // 1-indexed after header
            for (CSVRecord record : parser) {
                result.incrementTotal();
                rowNum++;

                String rowRaw = String.join(",", record.toList());
                String txId = getFieldValue(record, COL_TRANSACTION_ID);
                String sender = getFieldValue(record, COL_SENDER);
                String receiver = getFieldValue(record, COL_RECEIVER);
                String amountStr = getFieldValue(record, COL_AMOUNT);
                String timestampStr = getFieldValue(record, COL_TIMESTAMP);
                String typeStr = getFieldValue(record, COL_TYPE);

                // After the first problem we move on to the next row. Otherwise one bad payment could inflate
                // the rejected row count by failing several checks.
                // Check 1: Non-empty IDs
                if (txId == null || txId.trim().isEmpty()) {
                    result.addInvalidRow(new InvalidRowDetail(rowNum, "UNKNOWN", rowRaw, "transaction_id is empty or missing"));
                    continue;
                }
                if (sender == null || sender.trim().isEmpty()) {
                    result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "sender_account is empty or missing"));
                    continue;
                }
                if (receiver == null || receiver.trim().isEmpty()) {
                    result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "receiver_account is empty or missing"));
                    continue;
                }

                // A payment back to the same account would add both incoming and outgoing activity without linking two people.
                // Check 2: Sender != Receiver
                if (sender.trim().equalsIgnoreCase(receiver.trim())) {
                    result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "sender_account cannot be identical to receiver_account"));
                    continue;
                }

                // Check 3: Amount > 0
                BigDecimal amount;
                try {
                    amount = new BigDecimal(amountStr.trim().replace(",", ""));
                    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                        result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "amount must be greater than zero: " + amountStr));
                        continue;
                    }
                } catch (Exception e) {
                    result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "amount is not a valid numeric value: " + amountStr));
                    continue;
                }

                // Check 4: Valid Timestamp
                LocalDateTime parsedTimestamp = parseTimestamp(timestampStr);
                if (parsedTimestamp == null) {
                    result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "timestamp cannot be parsed: " + timestampStr));
                    continue;
                }

                // Two equal payments can be real. We use the transaction ID to tell a repeated record apart from a new payment.
                // Check 5: Duplicate transaction_id
                if (seenTransactionIds.contains(txId.trim())) {
                    result.incrementDuplicate();
                    result.addInvalidRow(new InvalidRowDetail(rowNum, txId, rowRaw, "Duplicate transaction_id: " + txId));
                    continue;
                }
                seenTransactionIds.add(txId.trim());

                result.incrementValid();
            }

            // Some bad rows are fine as long as we have at least one usable payment. A header alone gives us nothing to analyze.
            if (result.getTotalRecords() == 0) {
                result.setValid(false);
                result.setErrorMessage("Dataset contains no records.");
            } else if (result.getValidRecords() == 0) {
                result.setValid(false);
                result.setErrorMessage("Dataset contains no valid transactions.");
            } else {
                result.setValid(true);
            }

        } catch (InvalidCSVException ex) {
            throw ex;
        } catch (Exception ex) {
            logger.error("Error reading CSV file: ", ex);
            throw new InvalidCSVException("Failed to parse CSV file: " + ex.getMessage(), ex);
        }

        return result;
    }

    public void validateRequiredHeaders(Map<String, Integer> headerMap) {
        if (headerMap == null || headerMap.isEmpty()) {
            throw new InvalidCSVException("CSV file contains no header row.");
        }

        // Some spreadsheet exports put an invisible marker before the first heading. Clean it up so a valid
        // transaction_id column does not look missing.
        Set<String> normalizedHeaders = new HashSet<>();
        for (String h : headerMap.keySet()) {
            String clean = h.replace("\uFEFF", "").trim().toLowerCase();
            normalizedHeaders.add(clean);
        }

        List<String> missingHeaders = new ArrayList<>();
        if (!normalizedHeaders.contains(COL_TRANSACTION_ID)) missingHeaders.add(COL_TRANSACTION_ID);
        if (!normalizedHeaders.contains(COL_SENDER)) missingHeaders.add(COL_SENDER);
        if (!normalizedHeaders.contains(COL_RECEIVER)) missingHeaders.add(COL_RECEIVER);
        if (!normalizedHeaders.contains(COL_AMOUNT)) missingHeaders.add(COL_AMOUNT);
        if (!normalizedHeaders.contains(COL_TIMESTAMP)) missingHeaders.add(COL_TIMESTAMP);
        if (!normalizedHeaders.contains(COL_TYPE)) missingHeaders.add(COL_TYPE);

        if (!missingHeaders.isEmpty()) {
            throw new InvalidCSVException("Missing required column(s): " + String.join(", ", missingHeaders));
        }
    }

    // Try the date formats we support. Guessing a time for an unreadable value would change the holding times.
    public LocalDateTime parseTimestamp(String timestampStr) {
        if (timestampStr == null || timestampStr.trim().isEmpty()) {
            return null;
        }
        String cleanStr = timestampStr.trim();
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                return LocalDateTime.parse(cleanStr, formatter);
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    public String getFieldValue(CSVRecord record, String column) {
        for (String key : record.getParser().getHeaderMap().keySet()) {
            String cleanKey = key.replace("\uFEFF", "").trim();
            if (cleanKey.equalsIgnoreCase(column)) {
                return record.get(key);
            }
        }
        return null;
    }
}
