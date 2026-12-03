package com.safeops.api.controller;

import com.safeops.api.evento.EventosService;
import com.safeops.api.model.Inspeccion;
import com.safeops.api.model.Riesgo;
import com.safeops.api.service.AlertaService;
import com.safeops.api.service.ChecklistPlantilla;
import com.safeops.api.service.InspeccionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class InspeccionController {

    private final InspeccionService inspeccionService;
    private final AlertaService alertaService;
    private final EventosService eventosService;

    public InspeccionController(
            InspeccionService inspeccionService,
            AlertaService alertaService,
            EventosService eventosService) {
        this.inspeccionService = inspeccionService;
        this.alertaService = alertaService;
        this.eventosService = eventosService;
    }

    // Preguntas de la lista de verificación
    @GetMapping("/inspecciones/plantilla")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<ChecklistPlantilla.Pregunta>> plantilla() {
        return ResponseEntity.ok(ChecklistPlantilla.PREGUNTAS);
    }

    @GetMapping("/inspecciones")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Inspeccion>> listar() {
        return ResponseEntity.ok(inspeccionService.listar());
    }

    @GetMapping("/inspecciones/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<Inspeccion> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(inspeccionService.obtener(id));
    }

    // Multipart: la parte "datos" (JSON con las respuestas) y una foto opcional
    // "foto-N" por cada respuesta "No", donde N es el número de la pregunta.
    @PostMapping("/areas/{areaId}/inspecciones")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Inspeccion> registrar(
            @PathVariable Long areaId,
            @RequestPart("datos") InspeccionService.Solicitud datos,
            @RequestParam Map<String, MultipartFile> archivos,
            Authentication authentication) throws IOException {

        Map<Integer, InspeccionService.Foto> fotos = new HashMap<>();
        for (Map.Entry<String, MultipartFile> archivo : archivos.entrySet()) {
            MultipartFile foto = archivo.getValue();
            String tipo = foto.getContentType();
            if (archivo.getKey().startsWith("foto-") && !foto.isEmpty()
                    && tipo != null && tipo.startsWith("image/")) {
                try {
                    int orden = Integer.parseInt(archivo.getKey().substring(5));
                    fotos.put(orden, new InspeccionService.Foto(foto.getBytes(), tipo));
                } catch (NumberFormatException ignorado) {
                    // Nombre de archivo que no corresponde a una pregunta: se ignora.
                }
            }
        }

        String inspector = authentication.getName();
        InspeccionService.Resultado resultado =
                inspeccionService.registrar(areaId, datos, fotos, inspector);

        Inspeccion inspeccion = resultado.inspeccion();
        for (Riesgo nuevo : resultado.nuevos()) {
            eventosService.publicar("riesgo-creado", nuevo);
        }
        long hallazgos = inspeccion.hallazgos();
        if (hallazgos > 0) {
            alertaService.notificarEquipo(inspector, "INSPECCION",
                    "Inspección en " + inspeccion.getArea().getNombre() + ": "
                            + hallazgos + (hallazgos == 1 ? " hallazgo" : " hallazgos"),
                    null);
        }
        return new ResponseEntity<>(inspeccion, HttpStatus.CREATED);
    }
}
