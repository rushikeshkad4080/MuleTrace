package com.muledetection.repository;

import com.muledetection.model.AccountFeature;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

// Spring supplies the usual database operations for us. The account ID is enough to find the
// measurements for that account in the active dataset.
@Repository
public interface AccountFeatureRepository extends JpaRepository<AccountFeature, String> {
}
