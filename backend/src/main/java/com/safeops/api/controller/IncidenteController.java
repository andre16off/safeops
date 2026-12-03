package com.safeops.api.controller;

import com.safeops.api.evento.EventosService;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Incidente;
import com.safeops.api.service.IncidenteService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api")
public class IncidenteController {

    private final IncidenteService incidenteService;
    private final EventosService eventosService;

    public IncidenteController(IncidenteService incidenteService, EventosService eventosService) {
        this.incidenteService = incidenteService;
        this.eventosService = eventosService;
    }

    // Todos los incidentes, del más reciente al más antiguo
    @GetMapping("/incidentes")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Incidente>> listar() {
        return ResponseEntity.ok(incidenteService.listar());
    }

    @GetMapping("/riesgos/{id}/incidentes")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Incidente>> listarPorRiesgo(@PathVariable Long id) {
        return ResponseEntity.ok(incidenteService.listarPorRiesgo(id));
    }

    // Registrar un accidente o casi accidente (multipart: tipo, descripcion, ocurridoEn y foto opcional)
    @PostMapping("/riesgos/{id}/incidentes")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<Incidente> registrar(
            @PathVariable Long id,
            @RequestParam(value = "tipo", required = false) String tipo,
            @RequestParam(value = "descripcion", required = false) String descripcion,
            @RequestParam(value = "ocurridoEn", required = false) String ocurridoEn,
            @RequestParam(value = "foto", required = false) MultipartFile foto,
            Authentication authentication) throws IOException {

        IncidenteService.Registro registro = incidenteService.registrar(
                id, tipo, descripcion, fechaHora(ocurridoEn),
                TratamientoController.bytes(foto), TratamientoController.tipo(foto),
                authentication.getName());

        eventosService.publicar("riesgo-actualizado", registro.riesgo());
        return new ResponseEntity<>(registro.incidente(), HttpStatus.CREATED);
    }

    @GetMapping("/incidentes/{id}/foto")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<byte[]> foto(@PathVariable Long id) {
        Incidente incidente = incidenteService.obtener(id);
        if (!incidente.tieneFoto()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(incidente.getFotoTipo()))
                .body(incidente.getFoto());
    }

    // "2026-11-25T08:30" → fecha y hora
    private static LocalDateTime fechaHora(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new SolicitudInvalidaException("La fecha debe tener el formato AAAA-MM-DDTHH:MM");
        }
    }
}
