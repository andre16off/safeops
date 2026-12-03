package com.safeops.api.repository;

import com.safeops.api.model.Inspeccion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspeccionRepository extends JpaRepository<Inspeccion, Long> {

    List<Inspeccion> findAllByOrderByFechaDesc();

    boolean existsByAreaId(Long areaId);
}
