package com.muledetection.repository;

import com.muledetection.model.Account;
import com.muledetection.model.RiskCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

// These method names tell Spring which risk categories to look for and how to order the accounts.
// Sorting by score puts the ones needing attention first.
@Repository
public interface AccountRepository extends JpaRepository<Account, String> {
    List<Account> findByRiskCategoryOrderByRiskScoreDesc(RiskCategory riskCategory);

    List<Account> findAllByOrderByRiskScoreDesc();

    List<Account> findByRiskCategoryInOrderByRiskScoreDesc(List<RiskCategory> categories);
}
