package com.safeops.api.repository;

import com.safeops.api.model.Alerta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {

    List<Alerta> findTop30ByUsuarioOrderByFechaDescIdDesc(String usuario);

    List<Alerta> findByUsuarioAndLeidaFalse(String usuario);

    boolean existsByUsuarioAndTipoAndRiesgoId(String usuario, String tipo, Long riesgoId);

    void deleteByRiesgoId(Long riesgoId);
}
