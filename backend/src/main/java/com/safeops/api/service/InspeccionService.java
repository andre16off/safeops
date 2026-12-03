package com.safeops.api.service;

import com.safeops.api.exception.RecursoNoEncontradoException;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Area;
import com.safeops.api.model.Inspeccion;
import com.safeops.api.model.ItemInspeccion;
import com.safeops.api.model.Riesgo;
import com.safeops.api.repository.AreaRepository;
import com.safeops.api.repository.InspeccionRepository;
import com.safeops.api.repository.RiesgoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Inspecciones con la lista de verificación. Cada "No" crea un riesgo en el área,
// salvo que ya haya uno igual sin cerrar: en ese caso se enlaza con ese.
@Service
public class InspeccionService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d/M/yyyy");

    // Respuesta a una pregunta de la lista
    public record Respuesta(int orden, String respuesta, String comentario) {}

    // Cuerpo de la petición
    public record Solicitud(String observaciones, List<Respuesta> respuestas) {}

    // Foto de evidencia de una respuesta "No"
    public record Foto(byte[] datos, String tipo) {}

    // Resultado: la inspección y los riesgos que se crearon
    public record Resultado(Inspeccion inspeccion, List<Riesgo> nuevos) {}

    private final InspeccionRepository inspeccionRepository;
    private final AreaRepository areaRepository;
    private final RiesgoRepository riesgoRepository;
    private final RiesgoService riesgoService;

    public InspeccionService(
            InspeccionRepository inspeccionRepository,
            AreaRepository areaRepository,
            RiesgoRepository riesgoRepository,
            RiesgoService riesgoService) {
        this.inspeccionRepository = inspeccionRepository;
        this.areaRepository = areaRepository;
        this.riesgoRepository = riesgoRepository;
        this.riesgoService = riesgoService;
    }

    @Transactional
    public Resultado registrar(
            Long areaId, Solicitud solicitud, Map<Integer, Foto> fotos, String inspector) {

        Area area = areaRepository.findById(areaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Área no encontrada"));

        if (solicitud == null || solicitud.respuestas() == null
                || solicitud.respuestas().size() != ChecklistPlantilla.PREGUNTAS.size()) {
            throw new SolicitudInvalidaException("Responde todas las preguntas de la lista");
        }
        String observaciones = solicitud.observaciones() == null ? null : solicitud.observaciones().trim();
        if (observaciones != null && observaciones.length() > 500) {
            throw new SolicitudInvalidaException("Las observaciones admiten hasta 500 caracteres");
        }

        LocalDateTime ahora = LocalDateTime.now();
        Inspeccion inspeccion = new Inspeccion();
        inspeccion.setArea(area);
        inspeccion.setInspector(inspector);
        inspeccion.setFecha(ahora);
        inspeccion.setObservaciones(observaciones == null || observaciones.isEmpty() ? null : observaciones);

        List<Riesgo> nuevos = new ArrayList<>();
        for (ChecklistPlantilla.Pregunta pregunta : ChecklistPlantilla.PREGUNTAS) {
            Respuesta respuesta = solicitud.respuestas().stream()
                    .filter(r -> r.orden() == pregunta.orden())
                    .findFirst()
                    .orElseThrow(() -> new SolicitudInvalidaException(
                            "Falta la respuesta de la pregunta " + pregunta.orden()));

            String valor = respuesta.respuesta() == null ? "" : respuesta.respuesta().toUpperCase();
            if (!valor.equals("SI") && !valor.equals("NO") && !valor.equals("NA")) {
                throw new SolicitudInvalidaException(
                        "La respuesta de la pregunta " + pregunta.orden() + " debe ser SI, NO o NA");
            }
            String comentario = respuesta.comentario() == null ? "" : respuesta.comentario().trim();
            if (comentario.length() > 300) {
                throw new SolicitudInvalidaException("Los comentarios admiten hasta 300 caracteres");
            }

            ItemInspeccion item = new ItemInspeccion();
            item.setInspeccion(inspeccion);
            item.setOrden(pregunta.orden());
            item.setPregunta(pregunta.pregunta());
            item.setRespuesta(valor);
            item.setComentario(comentario.isEmpty() ? null : comentario);

            if (valor.equals("NO")) {
                Optional<Riesgo> abierto = riesgoRepository.findByAreaId(areaId).stream()
                        .filter(r -> r.getPeligro().equalsIgnoreCase(pregunta.peligro()))
                        .filter(r -> !"CERRADO".equals(r.getEstado()))
                        .findFirst();
                if (abierto.isPresent()) {
                    item.setRiesgoId(abierto.get().getId());
                    item.setRiesgoNuevo(false);
                } else {
                    Riesgo riesgo = new Riesgo();
                    riesgo.setPeligro(pregunta.peligro());
                    riesgo.setDescripcion(comentario.isEmpty()
                            ? "Detectado en la inspección del " + ahora.format(DIA) + ": " + pregunta.pregunta()
                            : comentario);
                    riesgo.setProbabilidad(pregunta.probabilidad());
                    riesgo.setImpacto(pregunta.impacto());
                    riesgo.setReportadoPor(inspector);
                    Foto foto = fotos.get(pregunta.orden());
                    if (foto != null) {
                        riesgo.setFoto(foto.datos());
                        riesgo.setFotoTipo(foto.tipo());
                    }
                    Riesgo creado = riesgoService.registrar(areaId, riesgo);
                    item.setRiesgoId(creado.getId());
                    item.setRiesgoNuevo(true);
                    nuevos.add(creado);
                }
            }
            inspeccion.getItems().add(item);
        }

        return new Resultado(inspeccionRepository.save(inspeccion), nuevos);
    }

    @Transactional(readOnly = true)
    public List<Inspeccion> listar() {
        return inspeccionRepository.findAllByOrderByFechaDesc();
    }

    @Transactional(readOnly = true)
    public Inspeccion obtener(Long id) {
        return inspeccionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Inspección no encontrada"));
    }
}
