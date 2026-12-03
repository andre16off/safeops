package com.safeops.api.service;

import com.safeops.api.exception.ConflictoException;
import com.safeops.api.exception.RecursoNoEncontradoException;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Riesgo;
import com.safeops.api.model.Seguimiento;
import com.safeops.api.model.Usuario;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.SeguimientoRepository;
import com.safeops.api.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Flujo de tratamiento de un riesgo: ABIERTO → EN_TRATAMIENTO → CERRADO.
// Cada paso exige una nota y una foto de evidencia, y queda en el historial.
@Service
public class TratamientoService {

    private final RiesgoRepository riesgoRepository;
    private final SeguimientoRepository seguimientoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AlertaService alertaService;

    public TratamientoService(
            RiesgoRepository riesgoRepository,
            SeguimientoRepository seguimientoRepository,
            UsuarioRepository usuarioRepository,
            AlertaService alertaService) {
        this.riesgoRepository = riesgoRepository;
        this.seguimientoRepository = seguimientoRepository;
        this.usuarioRepository = usuarioRepository;
        this.alertaService = alertaService;
    }

    // Abierto → En tratamiento: la foto muestra que ya se está atendiendo.
    // Se asigna un responsable con fecha límite, que recibe una alerta.
    @Transactional
    public Riesgo iniciarTratamiento(
            Long riesgoId, String nota, byte[] foto, String fotoTipo, String usuario,
            String responsable, LocalDate fechaLimite) {

        validarResponsable(responsable);
        validarFechaLimite(fechaLimite);

        Riesgo riesgo = avanzar(riesgoId, "ABIERTO", "EN_TRATAMIENTO",
                nota, foto, fotoTipo, usuario, LocalDateTime.now(),
                "Solo se puede iniciar el tratamiento de un riesgo abierto");

        riesgo.setResponsable(responsable);
        riesgo.setFechaLimite(fechaLimite);
        Riesgo guardado = riesgoRepository.save(riesgo);

        if (!responsable.equals(usuario)) {
            alertaService.notificar(responsable, "ASIGNADO",
                    usuario + " te asignó el tratamiento de «" + riesgo.getPeligro() + "»",
                    riesgo.getId());
        }
        return guardado;
    }

    // El responsable debe existir y no ser invitado.
    public void validarResponsable(String responsable) {
        if (responsable == null || responsable.isBlank()) {
            throw new SolicitudInvalidaException("Elige un responsable");
        }
        Usuario usuario = usuarioRepository.findByNombreUsuario(responsable)
                .orElseThrow(() -> new SolicitudInvalidaException("El responsable no existe"));
        if ("GUEST".equals(usuario.getRol())) {
            throw new SolicitudInvalidaException("Un invitado no puede ser responsable");
        }
    }

    public void validarFechaLimite(LocalDate fechaLimite) {
        if (fechaLimite == null) {
            throw new SolicitudInvalidaException("Indica la fecha límite");
        }
        if (fechaLimite.isBefore(LocalDate.now())) {
            throw new SolicitudInvalidaException("La fecha límite no puede estar en el pasado");
        }
    }

    // En tratamiento → Cerrado: la foto muestra cómo quedó solucionado.
    // La nota queda como acción correctiva del riesgo.
    @Transactional
    public Riesgo cerrar(
            Long riesgoId, String nota, byte[] foto, String fotoTipo, String usuario) {
        return avanzar(riesgoId, "EN_TRATAMIENTO", "CERRADO",
                nota, foto, fotoTipo, usuario, LocalDateTime.now(),
                "Solo se puede cerrar un riesgo que está en tratamiento");
    }

    @Transactional
    public Riesgo avanzar(
            Long riesgoId, String desde, String hacia,
            String nota, byte[] foto, String fotoTipo,
            String usuario, LocalDateTime fecha, String mensajeConflicto) {

        Riesgo riesgo = riesgoRepository.findById(riesgoId)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("Riesgo no encontrado"));

        if (!desde.equals(riesgo.getEstado())) {
            throw new ConflictoException(mensajeConflicto);
        }

        String texto = nota == null ? "" : nota.trim();
        if (texto.length() < 10) {
            throw new SolicitudInvalidaException(
                    "Describe lo que se hizo en al menos 10 caracteres");
        }
        if (texto.length() > 500) {
            throw new SolicitudInvalidaException(
                    "La nota admite hasta 500 caracteres");
        }
        if (foto == null || foto.length == 0) {
            throw new SolicitudInvalidaException(
                    "La foto de evidencia es obligatoria");
        }
        if (fotoTipo == null || !fotoTipo.startsWith("image/")) {
            throw new SolicitudInvalidaException(
                    "La evidencia debe ser una imagen");
        }

        Seguimiento paso = new Seguimiento();
        paso.setRiesgo(riesgo);
        paso.setEstadoAnterior(desde);
        paso.setEstadoNuevo(hacia);
        paso.setNota(texto);
        paso.setFoto(foto);
        paso.setFotoTipo(fotoTipo);
        paso.setUsuario(usuario);
        paso.setFecha(fecha);
        seguimientoRepository.save(paso);

        riesgo.setEstado(hacia);
        if ("CERRADO".equals(hacia)) {
            riesgo.setAccionCorrectiva(texto);
        }
        return riesgoRepository.save(riesgo);
    }

    @Transactional(readOnly = true)
    public List<Seguimiento> historial(Long riesgoId) {
        if (!riesgoRepository.existsById(riesgoId)) {
            throw new RecursoNoEncontradoException("Riesgo no encontrado");
        }
        return seguimientoRepository.findByRiesgoIdOrderByFechaAscIdAsc(riesgoId);
    }

    @Transactional(readOnly = true)
    public Seguimiento obtener(Long seguimientoId) {
        return seguimientoRepository.findById(seguimientoId)
                .orElseThrow(() ->
                        new RecursoNoEncontradoException("Paso del historial no encontrado"));
    }
}
