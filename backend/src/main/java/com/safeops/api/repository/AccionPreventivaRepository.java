package com.safeops.api.repository;

import com.safeops.api.model.AccionPreventiva;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccionPreventivaRepository extends JpaRepository<AccionPreventiva, Long> {

    List<AccionPreventiva> findByRiesgoIdOrderByCreadaEnAsc(Long riesgoId);

    List<AccionPreventiva> findByResponsableAndCompletadaFalseOrderByFechaLimiteAsc(String responsable);

    void deleteByRiesgoId(Long riesgoId);
}
