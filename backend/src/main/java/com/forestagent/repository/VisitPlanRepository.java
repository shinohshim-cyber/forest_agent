package com.forestagent.repository;

import com.forestagent.model.VisitPlan;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface VisitPlanRepository extends JpaRepository<VisitPlan, Long> {
    @Query("select p from VisitPlan p where p.forest.isSample=:sample and (:status is null or cast(p.status as string)=:status)")
    Page<VisitPlan> search(@Param("sample") boolean sample, @Param("status") String status, Pageable pageable);

    Optional<VisitPlan> findByIdAndForestIsSample(Long id, boolean sample);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from VisitPlan p where p.id=:id and p.forest.isSample=:sample")
    Optional<VisitPlan> lock(@Param("id") long id, @Param("sample") boolean sample);

    @Query(value = """
            select count(*) from visit_plans where forest_id=:forest and start_at=:start and end_at=:end
            and session_id is not distinct from cast(:session as bigint) and preferences=cast(:preferences as jsonb)
            and status='SCHEDULED' and (cast(:excluded as bigint) is null or id<>:excluded)
            """, nativeQuery = true)
    long duplicates(@Param("forest") long forest, @Param("start") Instant start, @Param("end") Instant end,
            @Param("session") Long session, @Param("preferences") String preferences, @Param("excluded") Long excluded);
}
