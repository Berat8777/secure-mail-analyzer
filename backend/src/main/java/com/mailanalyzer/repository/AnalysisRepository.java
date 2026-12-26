package com.mailanalyzer.repository;

import com.mailanalyzer.entity.Analysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnalysisRepository extends JpaRepository<Analysis, Integer> {

    List<Analysis> findByUserIdOrderByCreatedAtDesc(Integer userId);

    long countByRiskLevel(String riskLevel);

    @Query("select a.threatTypes from Analysis a where a.threatTypes is not null")
    List<String> findAllThreatTypes();
}
