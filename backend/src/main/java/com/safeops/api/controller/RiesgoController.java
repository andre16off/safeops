
package com.safeops.api.controller;

import com.safeops.api.evento.EventosService;
import com.safeops.api.model.Riesgo;
import com.safeops.api.service.AlertaService;
import com.safeops.api.service.RiesgoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RiesgoController {

    private final RiesgoService riesgoService;
    private final EventosService eventosService;
    private final AlertaService alertaService;

    public RiesgoController(
            RiesgoService riesgoService,
            EventosService eventosService,
            AlertaService alertaService) {
        this.riesgoService = riesgoService;
        this.eventosService = eventosService;
        this.alertaService = alertaService;
    }

    // Listar todos los riesgos
    @GetMapping("/riesgos")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Riesgo>> listar() {
        return ResponseEntity.ok(riesgoService.listar());
    }

    // Consultar un riesgo por su id
    @GetMapping("/riesgos/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<Riesgo> obtenerPorId(
            @PathVariable Long id) {
        return ResponseEntity.ok(riesgoService.obtenerPorId(id));
    }

    // Listar riesgos de un área
    @GetMapping("/areas/{areaId}/riesgos")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Riesgo>> listarPorArea(
            @PathVariable Long areaId) {

        return ResponseEntity.ok(
                riesgoService.listarPorArea(areaId));
    }

    // Registrar un riesgo
    @PostMapping("/areas/{areaId}/riesgos")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Riesgo> registrar(
            @PathVariable Long areaId,
            @Valid @RequestBody Riesgo riesgo,
            Authentication authentication) {

        riesgo.setReportadoPor(authentication.getName());
        riesgo.setRegistradoEn(null);
        // Todo riesgo nuevo empieza abierto; el estado avanza con el flujo de tratamiento.
        riesgo.setEstado(null);
        riesgo.setAccionCorrectiva(null);
        riesgo.setResponsable(null);
        riesgo.setFechaLimite(null);

        Riesgo riesgoRegistrado =
                riesgoService.registrar(areaId, riesgo);

        // Aviso en vivo a todos los navegadores conectados.
        eventosService.publicar("riesgo-creado", riesgoRegistrado);
        if ("ALTO".equals(riesgoRegistrado.getNivel())) {
            alertaService.notificarEquipo(authentication.getName(), "RIESGO_ALTO",
                    "Nuevo riesgo alto en " + riesgoRegistrado.getArea().getNombre()
                            + ": «" + riesgoRegistrado.getPeligro() + "»",
                    riesgoRegistrado.getId());
        }

        return new ResponseEntity<>(
                riesgoRegistrado, HttpStatus.CREATED);
    }

    // Actualizar un riesgo
    @PutMapping("/riesgos/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Riesgo> actualizar(
            @PathVariable Long id,
            @Valid @RequestBody Riesgo riesgo) {

        Riesgo actualizado = riesgoService.actualizar(id, riesgo);
        eventosService.publicar("riesgo-actualizado", actualizado);
        return ResponseEntity.ok(actualizado);
    }

    // Eliminar un riesgo: solo ADMIN
    @DeleteMapping("/riesgos/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> eliminar(
            @PathVariable Long id) {

        riesgoService.eliminar(id);
        eventosService.publicar("riesgo-eliminado", Map.of("id", id));
        return ResponseEntity.noContent().build();
    }

    // Subir la foto de evidencia de un riesgo (imagen de hasta 5 MB)
    @PostMapping(value = "/riesgos/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<?> subirFoto(
            @PathVariable Long id,
            @RequestParam("foto") MultipartFile foto) throws IOException {

        String tipo = foto.getContentType();
        if (foto.isEmpty() || tipo == null || !tipo.startsWith("image/")) {
            return ResponseEntity.badRequest().body(Map.of(
                    "estado", 400,
                    "mensaje", "La foto debe ser una imagen"));
        }

        Riesgo riesgo = riesgoService.guardarFoto(id, foto.getBytes(), tipo);
        eventosService.publicar("riesgo-foto", riesgo);
        return ResponseEntity.ok(riesgo);
    }

    // Descargar la foto de evidencia de un riesgo
    @GetMapping("/riesgos/{id}/foto")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<byte[]> obtenerFoto(@PathVariable Long id) {
        Riesgo riesgo = riesgoService.obtenerPorId(id);
        if (!riesgo.tieneFoto()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(riesgo.getFotoTipo()))
                .body(riesgo.getFoto());
    }

    // Consulta JPQL por nivel de riesgo
    @GetMapping("/riesgos/nivel/{nivel}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Riesgo>> listarPorNivel(
            @PathVariable String nivel) {

        return ResponseEntity.ok(
                riesgoService.listarPorNivel(
                        nivel.toUpperCase()));
    }

    // Consulta JPQL por impacto mínimo
    @GetMapping("/riesgos/impacto-minimo/{impacto}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Riesgo>> listarPorImpactoMinimo(
            @PathVariable Integer impacto) {

        return ResponseEntity.ok(
                riesgoService.listarPorImpactoMinimo(impacto));
    }
}
