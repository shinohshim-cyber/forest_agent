package com.forestagent.repository;

import com.forestagent.model.AirQuality;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AirQualityRepository extends JpaRepository<AirQuality, Long> {
    List<AirQuality> findTop20ByForestIdAndIsSampleOrderByObservedAtDescIdDesc(Long forestId, boolean isSample);
}
