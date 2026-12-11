package com.forestagent.repository;

import com.forestagent.model.PlanRecommendation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRecommendationRepository extends JpaRepository<PlanRecommendation, Long> {
    List<PlanRecommendation> findByPlanIdOrderByCreatedAtDescIdDesc(Long planId);
}
