package com.muledetection.repository;

import com.muledetection.model.RiskCategory;
import com.muledetection.model.RiskResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

// We can look up the saved decision either by category or by a minimum score. That keeps the
// stored explanation available without running the clustering step again.
@Repository
public interface RiskResultRepository extends JpaRepository<RiskResult, String> {
    List<RiskResult> findByRiskCategoryOrderByRiskScoreDesc(RiskCategory riskCategory);

    List<RiskResult> findAllByOrderByRiskScoreDesc();

    List<RiskResult> findByRiskScoreGreaterThanEqualOrderByRiskScoreDesc(double minScore);
}
