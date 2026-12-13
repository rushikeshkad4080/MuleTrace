package com.muledetection.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// This is the upload receipt. Duplicate rows are already counted among the invalid rows, so adding
// the duplicate count to the invalid count would count those rows twice.
public class ValidationResult implements Serializable {
    private String filename;
    private long totalRecords;
    private long validRecords;
    private long invalidRecords;
    private long duplicateRecords;
    private boolean valid;
    private String errorMessage;
    private List<InvalidRowDetail> invalidRowDetails = new ArrayList<>();

    public ValidationResult() {}

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }

    public long getTotalRecords() { return totalRecords; }
    public void setTotalRecords(long totalRecords) { this.totalRecords = totalRecords; }

    public long getValidRecords() { return validRecords; }
    public void setValidRecords(long validRecords) { this.validRecords = validRecords; }

    public long getInvalidRecords() { return invalidRecords; }
    public void setInvalidRecords(long invalidRecords) { this.invalidRecords = invalidRecords; }

    public long getDuplicateRecords() { return duplicateRecords; }
    public void setDuplicateRecords(long duplicateRecords) { this.duplicateRecords = duplicateRecords; }

    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public List<InvalidRowDetail> getInvalidRowDetails() { return invalidRowDetails; }
    public void setInvalidRowDetails(List<InvalidRowDetail> invalidRowDetails) {
        this.invalidRowDetails = invalidRowDetails;
    }

    public void addInvalidRow(InvalidRowDetail detail) {
        this.invalidRowDetails.add(detail);
        this.invalidRecords++;
    }

    public void incrementDuplicate() {
        this.duplicateRecords++;
    }

    public void incrementValid() {
        this.validRecords++;
    }

    public void incrementTotal() {
        this.totalRecords++;
    }
}
