package com.muledetection.controller;

import com.muledetection.dto.AccountInvestigationDTO;
import com.muledetection.dto.RiskResultDTO;
import com.muledetection.model.AccountFeature;
import com.muledetection.model.RiskCategory;
import com.muledetection.model.RiskResult;
import com.muledetection.model.Transaction;
import com.muledetection.service.AccountService;
import com.muledetection.service.DetectionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

// The account list needs a quick summary. We fetch the longer investigation and payment history
// only when someone opens an account.
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final DetectionService detectionService;
    private final AccountService accountService;

    public AccountController(DetectionService detectionService, AccountService accountService) {
        this.detectionService = detectionService;
        this.accountService = accountService;
    }

    @GetMapping("/suspicious")
    public ResponseEntity<List<RiskResultDTO>> getSuspiciousAccounts(
            @RequestParam(value = "minCategory", required = false) String minCategoryStr) {

        // Leaving the filter empty shows all categories. A name we do not recognize also leaves this as null.
        RiskCategory minCategory = null;
        if (minCategoryStr != null && !minCategoryStr.trim().isEmpty()) {
            try {
                minCategory = RiskCategory.valueOf(minCategoryStr.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        List<RiskResult> results = detectionService.getSuspiciousAccounts(minCategory);
        // The score and the measurements live separately. Putting the columns together here saves the
        // browser from making an extra request for every row of the table.
        List<RiskResultDTO> dtos = new ArrayList<>();

        for (RiskResult r : results) {
            RiskResultDTO dto = new RiskResultDTO();
            dto.setAccountId(r.getAccountId());
            dto.setRiskScore(r.getRiskScore());
            dto.setRiskCategory(r.getRiskCategory());
            dto.setIndicators(r.getIndicators());
            dto.setExplanation(r.getExplanation());
            dto.setRuleScore(r.getRuleScore());
            dto.setAnomalyScore(r.getAnomalyScore());
            dto.setClusterId(r.getClusterId());
            dto.setAnalysisTimestamp(r.getAnalysisTimestamp());

            AccountFeature f = detectionService.getFeatureForAccount(r.getAccountId());
            if (f != null) {
                dto.setPassThroughRatio(f.getPassThroughRatio());
                dto.setAvgHoldingTimeMinutes(f.getAvgHoldingTimeMinutes());
                dto.setRapidTransferCount(f.getRapidTransferCount());
                dto.setDegree(f.getDegree());
                dto.setBetweennessCentrality(f.getBetweennessCentrality());
                dto.setPageRank(f.getPageRank());
                dto.setHighRiskConnectedCount(f.getHighRiskConnectedCount());
            }

            dtos.add(dto);
        }

        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<AccountInvestigationDTO> getAccountInvestigation(@PathVariable String accountId) {
        AccountInvestigationDTO dto = accountService.getInvestigationProfile(accountId);
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/{accountId}/transactions")
    public ResponseEntity<List<Transaction>> getAccountTransactions(@PathVariable String accountId) {
        List<Transaction> transactions = accountService.getAccountTransactions(accountId);
        return ResponseEntity.ok(transactions);
    }

    @GetMapping("/{accountId}/features")
    public ResponseEntity<AccountFeature> getAccountFeatures(@PathVariable String accountId) {
        AccountFeature feature = detectionService.getFeatureForAccount(accountId);
        if (feature == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(feature);
    }
}
