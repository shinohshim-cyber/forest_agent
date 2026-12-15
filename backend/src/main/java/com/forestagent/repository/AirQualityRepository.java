package com.forestagent.repository;

import com.forestagent.model.AirQuality;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AirQualityRepository extends JpaRepository<AirQuality, Long> {
    @org.springframework.data.jpa.repository.Query("select a from AirQuality a where a.forest.id = :id and a.isSample = :sample and (:sample = true or (a.source = 'AIRKOREA_STATION' and a.stationName = :station)) order by a.observedAt desc, a.id desc")
    List<AirQuality> savedObservation(Long id, boolean sample, String station,
            org.springframework.data.domain.Pageable limit);

    List<AirQuality> findTop20ByForestIdAndIsSampleOrderByObservedAtDescIdDesc(Long forestId, boolean isSample);
}
