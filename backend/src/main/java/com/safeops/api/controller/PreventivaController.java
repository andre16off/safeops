package com.safeops.api.controller;

import com.safeops.api.model.AccionPreventiva;
import com.safeops.api.service.PreventivaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PreventivaController {

    // Cuerpo para crear una acción preventiva; fechaLimite en formato AAAA-MM-DD
    public record Solicitud(String descripcion, String responsable, String fechaLimite) {}

    private final PreventivaService preventivaService;

    public PreventivaController(PreventivaService preventivaService) {
        this.preventivaService = preventivaService;
    }

    @GetMapping("/riesgos/{id}/preventivas")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<AccionPreventiva>> listar(@PathVariable Long id) {
        return ResponseEntity.ok(preventivaService.listarPorRiesgo(id));
    }

    @PostMapping("/riesgos/{id}/preventivas")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<AccionPreventiva> crear(
            @PathVariable Long id,
            @RequestBody Solicitud solicitud,
            Authentication authentication) {

        AccionPreventiva accion = preventivaService.crear(
                id, solicitud.descripcion(), solicitud.responsable(),
                TratamientoController.fecha(solicitud.fechaLimite()), authentication.getName());
        return new ResponseEntity<>(accion, HttpStatus.CREATED);
    }

    @PostMapping("/preventivas/{id}/completar")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<AccionPreventiva> completar(@PathVariable Long id) {
        return ResponseEntity.ok(preventivaService.completar(id));
    }

    // Acciones preventivas pendientes del usuario (para "Mis tareas")
    @GetMapping("/preventivas/mias")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<List<AccionPreventiva>> mias(Authentication authentication) {
        return ResponseEntity.ok(preventivaService.pendientesDe(authentication.getName()));
    }
}
