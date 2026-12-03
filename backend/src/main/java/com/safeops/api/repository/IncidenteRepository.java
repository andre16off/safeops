package com.safeops.api.repository;

import com.safeops.api.model.Incidente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IncidenteRepository extends JpaRepository<Incidente, Long> {

    List<Incidente> findByRiesgoIdOrderByOcurridoEnDesc(Long riesgoId);

    List<Incidente> findAllByOrderByOcurridoEnDesc();

    void deleteByRiesgoId(Long riesgoId);
}
