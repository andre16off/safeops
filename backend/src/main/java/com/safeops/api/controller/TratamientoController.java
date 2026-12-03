package com.safeops.api.controller;

import com.safeops.api.evento.EventosService;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Riesgo;
import com.safeops.api.model.Seguimiento;
import com.safeops.api.service.TratamientoService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api")
public class TratamientoController {

    private final TratamientoService tratamientoService;
    private final EventosService eventosService;

    public TratamientoController(
            TratamientoService tratamientoService,
            EventosService eventosService) {
        this.tratamientoService = tratamientoService;
        this.eventosService = eventosService;
    }

    // Historial de tratamiento de un riesgo
    @GetMapping("/riesgos/{id}/seguimientos")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Seguimiento>> historial(@PathVariable Long id) {
        return ResponseEntity.ok(tratamientoService.historial(id));
    }

    // Abierto → En tratamiento (multipart: nota, foto, responsable y fechaLimite AAAA-MM-DD)
    @PostMapping("/riesgos/{id}/tratamiento")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Riesgo> iniciarTratamiento(
            @PathVariable Long id,
            @RequestParam(value = "nota", required = false) String nota,
            @RequestParam(value = "foto", required = false) MultipartFile foto,
            @RequestParam(value = "responsable", required = false) String responsable,
            @RequestParam(value = "fechaLimite", required = false) String fechaLimite,
            Authentication authentication) throws IOException {

        Riesgo riesgo = tratamientoService.iniciarTratamiento(
                id, nota, bytes(foto), tipo(foto), authentication.getName(),
                responsable, fecha(fechaLimite));
        eventosService.publicar("riesgo-actualizado", riesgo);
        return ResponseEntity.ok(riesgo);
    }

    // En tratamiento → Cerrado (multipart: nota y foto)
    @PostMapping("/riesgos/{id}/cierre")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Riesgo> cerrar(
            @PathVariable Long id,
            @RequestParam(value = "nota", required = false) String nota,
            @RequestParam(value = "foto", required = false) MultipartFile foto,
            Authentication authentication) throws IOException {

        Riesgo riesgo = tratamientoService.cerrar(
                id, nota, bytes(foto), tipo(foto), authentication.getName());
        eventosService.publicar("riesgo-actualizado", riesgo);
        return ResponseEntity.ok(riesgo);
    }

    // Foto de evidencia de un paso del historial
    @GetMapping("/seguimientos/{id}/foto")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<byte[]> foto(@PathVariable Long id) {
        Seguimiento paso = tratamientoService.obtener(id);
        if (!paso.tieneFoto()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(paso.getFotoTipo()))
                .body(paso.getFoto());
    }

    // "2026-12-05" → fecha; vacío → null; mal escrito → 400.
    static LocalDate fecha(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new SolicitudInvalidaException("La fecha debe tener el formato AAAA-MM-DD");
        }
    }

    static byte[] bytes(MultipartFile foto) throws IOException {
        return foto == null || foto.isEmpty() ? null : foto.getBytes();
    }

    static String tipo(MultipartFile foto) {
        return foto == null ? null : foto.getContentType();
    }
}
