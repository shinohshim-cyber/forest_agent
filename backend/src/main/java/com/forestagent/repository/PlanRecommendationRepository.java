package com.forestagent.repository;

import com.forestagent.model.PlanRecommendation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRecommendationRepository extends JpaRepository<PlanRecommendation, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from PlanRecommendation p where p.id=:id")
    java.util.Optional<PlanRecommendation> lock(@org.springframework.data.repository.query.Param("id") long id);
    List<PlanRecommendation> findByPlanIdOrderByCreatedAtDescIdDesc(Long planId);
}
