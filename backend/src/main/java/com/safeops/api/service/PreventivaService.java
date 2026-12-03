package com.safeops.api.service;

import com.safeops.api.exception.ConflictoException;
import com.safeops.api.exception.RecursoNoEncontradoException;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.AccionPreventiva;
import com.safeops.api.model.Riesgo;
import com.safeops.api.repository.AccionPreventivaRepository;
import com.safeops.api.repository.RiesgoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Acciones preventivas de un riesgo: qué hacer para que no vuelva a pasar.
@Service
public class PreventivaService {

    private final AccionPreventivaRepository preventivaRepository;
    private final RiesgoRepository riesgoRepository;
    private final TratamientoService tratamientoService;
    private final AlertaService alertaService;

    public PreventivaService(
            AccionPreventivaRepository preventivaRepository,
            RiesgoRepository riesgoRepository,
            TratamientoService tratamientoService,
            AlertaService alertaService) {
        this.preventivaRepository = preventivaRepository;
        this.riesgoRepository = riesgoRepository;
        this.tratamientoService = tratamientoService;
        this.alertaService = alertaService;
    }

    @Transactional
    public AccionPreventiva crear(
            Long riesgoId, String descripcion, String responsable,
            LocalDate fechaLimite, String usuario) {

        Riesgo riesgo = riesgoRepository.findById(riesgoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Riesgo no encontrado"));

        String texto = descripcion == null ? "" : descripcion.trim();
        if (texto.length() < 5 || texto.length() > 300) {
            throw new SolicitudInvalidaException("Describe la acción en 5 a 300 caracteres");
        }
        tratamientoService.validarResponsable(responsable);
        tratamientoService.validarFechaLimite(fechaLimite);

        AccionPreventiva accion = new AccionPreventiva();
        accion.setRiesgo(riesgo);
        accion.setDescripcion(texto);
        accion.setResponsable(responsable);
        accion.setFechaLimite(fechaLimite);
        accion.setCompletada(false);
        accion.setCreadaPor(usuario);
        accion.setCreadaEn(LocalDateTime.now());
        accion = preventivaRepository.save(accion);

        if (!responsable.equals(usuario)) {
            alertaService.notificar(responsable, "PREVENTIVA",
                    usuario + " te asignó una acción preventiva en «" + riesgo.getPeligro() + "»",
                    riesgo.getId());
        }
        return accion;
    }

    @Transactional
    public AccionPreventiva completar(Long id) {
        AccionPreventiva accion = preventivaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Acción preventiva no encontrada"));
        if (accion.isCompletada()) {
            throw new ConflictoException("La acción ya está completada");
        }
        accion.setCompletada(true);
        accion.setCompletadaEn(LocalDateTime.now());
        return preventivaRepository.save(accion);
    }

    @Transactional(readOnly = true)
    public List<AccionPreventiva> listarPorRiesgo(Long riesgoId) {
        if (!riesgoRepository.existsById(riesgoId)) {
            throw new RecursoNoEncontradoException("Riesgo no encontrado");
        }
        return preventivaRepository.findByRiesgoIdOrderByCreadaEnAsc(riesgoId);
    }

    @Transactional(readOnly = true)
    public List<AccionPreventiva> pendientesDe(String usuario) {
        return preventivaRepository.findByResponsableAndCompletadaFalseOrderByFechaLimiteAsc(usuario);
    }
}
