package com.safeops.api.service;

import com.safeops.api.exception.RecursoNoEncontradoException;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Incidente;
import com.safeops.api.model.Riesgo;
import com.safeops.api.model.Seguimiento;
import com.safeops.api.repository.IncidenteRepository;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.SeguimientoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

// Accidentes y casi accidentes. Si el riesgo estaba cerrado, el incidente lo
// reabre: el control no funcionó y hay que tratarlo de nuevo.
@Service
public class IncidenteService {

    private final IncidenteRepository incidenteRepository;
    private final RiesgoRepository riesgoRepository;
    private final SeguimientoRepository seguimientoRepository;
    private final AlertaService alertaService;

    public IncidenteService(
            IncidenteRepository incidenteRepository,
            RiesgoRepository riesgoRepository,
            SeguimientoRepository seguimientoRepository,
            AlertaService alertaService) {
        this.incidenteRepository = incidenteRepository;
        this.riesgoRepository = riesgoRepository;
        this.seguimientoRepository = seguimientoRepository;
        this.alertaService = alertaService;
    }

    // Resultado del registro: el incidente y si reabrió el riesgo.
    public record Registro(Incidente incidente, Riesgo riesgo, boolean reabierto) {}

    @Transactional
    public Registro registrar(
            Long riesgoId, String tipo, String descripcion, LocalDateTime ocurridoEn,
            byte[] foto, String fotoTipo, String usuario) {

        Riesgo riesgo = riesgoRepository.findById(riesgoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Riesgo no encontrado"));

        if (!"ACCIDENTE".equals(tipo) && !"CASI_ACCIDENTE".equals(tipo)) {
            throw new SolicitudInvalidaException("El tipo debe ser ACCIDENTE o CASI_ACCIDENTE");
        }
        String texto = descripcion == null ? "" : descripcion.trim();
        if (texto.length() < 10 || texto.length() > 500) {
            throw new SolicitudInvalidaException("Describe qué pasó en 10 a 500 caracteres");
        }
        if (ocurridoEn == null) {
            throw new SolicitudInvalidaException("Indica cuándo ocurrió");
        }
        if (ocurridoEn.isAfter(LocalDateTime.now().plusMinutes(5))) {
            throw new SolicitudInvalidaException("La fecha del incidente no puede estar en el futuro");
        }
        boolean conFoto = foto != null && foto.length > 0;
        if (conFoto && (fotoTipo == null || !fotoTipo.startsWith("image/"))) {
            throw new SolicitudInvalidaException("La foto debe ser una imagen");
        }

        Incidente incidente = new Incidente();
        incidente.setRiesgo(riesgo);
        incidente.setTipo(tipo);
        incidente.setDescripcion(texto);
        incidente.setOcurridoEn(ocurridoEn);
        incidente.setRegistradoEn(LocalDateTime.now());
        incidente.setReportadoPor(usuario);
        if (conFoto) {
            incidente.setFoto(foto);
            incidente.setFotoTipo(fotoTipo);
        }
        incidente = incidenteRepository.save(incidente);

        String nombre = "ACCIDENTE".equals(tipo) ? "accidente" : "casi accidente";
        boolean reabierto = "CERRADO".equals(riesgo.getEstado());
        if (reabierto) {
            Seguimiento paso = new Seguimiento();
            paso.setRiesgo(riesgo);
            paso.setEstadoAnterior("CERRADO");
            paso.setEstadoNuevo("ABIERTO");
            String nota = "Reabierto por un " + nombre + ": " + texto;
            paso.setNota(nota.length() > 500 ? nota.substring(0, 499) + "…" : nota);
            if (conFoto) {
                paso.setFoto(foto);
                paso.setFotoTipo(fotoTipo);
            }
            paso.setUsuario(usuario);
            paso.setFecha(LocalDateTime.now());
            seguimientoRepository.save(paso);

            riesgo.setEstado("ABIERTO");
            riesgo.setAccionCorrectiva(null);
            riesgo.setResponsable(null);
            riesgo.setFechaLimite(null);
            riesgo = riesgoRepository.save(riesgo);
        }

        alertaService.notificarEquipo(usuario, "INCIDENTE",
                "Se registró un " + nombre + " en «" + riesgo.getPeligro() + "»"
                        + (reabierto ? "; el riesgo se reabrió" : ""),
                riesgo.getId());

        return new Registro(incidente, riesgo, reabierto);
    }

    @Transactional(readOnly = true)
    public List<Incidente> listarPorRiesgo(Long riesgoId) {
        if (!riesgoRepository.existsById(riesgoId)) {
            throw new RecursoNoEncontradoException("Riesgo no encontrado");
        }
        return incidenteRepository.findByRiesgoIdOrderByOcurridoEnDesc(riesgoId);
    }

    @Transactional(readOnly = true)
    public List<Incidente> listar() {
        return incidenteRepository.findAllByOrderByOcurridoEnDesc();
    }

    @Transactional(readOnly = true)
    public Incidente obtener(Long id) {
        return incidenteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Incidente no encontrado"));
    }
}
