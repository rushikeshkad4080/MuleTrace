package com.muledetection.service;

import com.muledetection.exception.InvalidCSVException;
import com.muledetection.model.ValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

// Small CSV strings let us deliberately break one part of an upload without depending on a local file.
class DataValidationServiceTest {

    private DataValidationService validationService;

    @BeforeEach
    void setUp() {
        validationService = new DataValidationService();
    }

    @Test
    @DisplayName("Should validate correct CSV and report valid records")
    void testValidCSV() {
        String csv = "transaction_id,sender_account,receiver_account,amount,timestamp,transaction_type\n" +
                     "T001,A100,B200,5000.00,2026-09-01 10:00:00,TRANSFER\n" +
                     "T002,B200,C300,4800.00,2026-09-01 10:05:00,TRANSFER\n";

        MockMultipartFile file = new MockMultipartFile("file", "transactions.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        ValidationResult result = validationService.validateAndInspect(file);

        assertTrue(result.isValid());
        assertEquals(2, result.getTotalRecords());
        assertEquals(2, result.getValidRecords());
        assertEquals(0, result.getInvalidRecords());
        assertEquals(0, result.getDuplicateRecords());
    }

    @Test
    @DisplayName("Should detect invalid amount and duplicate IDs")
    void testInvalidAndDuplicateRecords() {
        String csv = "transaction_id,sender_account,receiver_account,amount,timestamp,transaction_type\n" +
                     "T001,A100,B200,5000.00,2026-09-01 10:00:00,TRANSFER\n" +
                     "T001,A100,B200,5000.00,2026-09-01 10:00:00,TRANSFER\n" + // duplicate
                     "T002,A100,B200,-100.00,2026-09-01 10:00:00,TRANSFER\n" +  // negative amount
                     "T003,SAME,SAME,1000.00,2026-09-01 10:00:00,TRANSFER\n";   // sender == receiver

        MockMultipartFile file = new MockMultipartFile("file", "bad.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        ValidationResult result = validationService.validateAndInspect(file);

        assertEquals(4, result.getTotalRecords());
        assertEquals(1, result.getValidRecords());
        assertEquals(3, result.getInvalidRecords());
        assertEquals(1, result.getDuplicateRecords());
        assertEquals(3, result.getInvalidRowDetails().size());
    }

    @Test
    @DisplayName("Should reject file missing required columns")
    void testMissingRequiredColumn() {
        String csv = "sender_account,receiver_account,amount\n" +
                     "A100,B200,5000.00\n";

        MockMultipartFile file = new MockMultipartFile("file", "incomplete.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        assertThrows(InvalidCSVException.class, () -> validationService.validateAndInspect(file));
    }

    @Test
    // A spreadsheet can put an invisible character before the first column name. This checks that
    // the reader still recognizes that column.
    @DisplayName("Should accept CSV files exported by Excel with UTF-8 BOM")
    void testUtf8BomHeaderAccepted() {
        String csvWithBom = "\uFEFFtransaction_id,sender_account,receiver_account,amount,timestamp,transaction_type\n" +
                            "T001,A100,B200,5000.00,2026-09-01 10:00:00,TRANSFER\n";

        MockMultipartFile file = new MockMultipartFile("file", "excel_bom.csv", "text/csv", csvWithBom.getBytes(StandardCharsets.UTF_8));
        ValidationResult result = validationService.validateAndInspect(file);

        assertTrue(result.isValid());
        assertEquals(1, result.getValidRecords());
        assertEquals(0, result.getInvalidRecords());
    }
}
