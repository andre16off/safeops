package com.safeops.api.repository;

import com.safeops.api.model.Seguimiento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SeguimientoRepository extends JpaRepository<Seguimiento, Long> {

    // Historial de un riesgo, del paso más antiguo al más reciente
    List<Seguimiento> findByRiesgoIdOrderByFechaAscIdAsc(Long riesgoId);

    boolean existsByRiesgoId(Long riesgoId);

    // Al eliminar un riesgo se elimina también su historial
    void deleteByRiesgoId(Long riesgoId);
}
