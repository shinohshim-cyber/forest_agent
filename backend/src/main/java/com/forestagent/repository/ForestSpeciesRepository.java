package com.forestagent.repository;

import com.forestagent.model.ForestSpecies;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ForestSpeciesRepository extends JpaRepository<ForestSpecies, Long> {
    List<ForestSpecies> findByForestIdAndDatasetVersionOrderByIdAsc(Long forestId, String datasetVersion);
}
