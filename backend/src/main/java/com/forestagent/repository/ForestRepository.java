package com.forestagent.repository;

import com.forestagent.model.Forest;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ForestRepository extends JpaRepository<Forest, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select f from Forest f where f.id=:id")
    Optional<Forest> lock(@Param("id") long id);

    Optional<Forest> findByIdAndIsSample(Long id, Boolean isSample);

    @Query("""
            select f from Forest f where f.isSample = :sample and
            (locate(lower(:query), lower(f.name)) > 0 or
             locate(lower(:query), lower(coalesce(f.address, ''))) > 0)
            """)
    Page<Forest> search(@Param("sample") boolean sample, @Param("query") String query, Pageable pageable);
}
