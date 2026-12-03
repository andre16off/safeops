package com.safeops.api.controller;

import com.safeops.api.model.Alerta;
import com.safeops.api.service.AlertaService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Alertas del usuario que inició sesión (la campanita).
@RestController
@RequestMapping("/api/alertas")
public class AlertaController {

    private final AlertaService alertaService;

    public AlertaController(AlertaService alertaService) {
        this.alertaService = alertaService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<List<Alerta>> misAlertas(Authentication authentication) {
        return ResponseEntity.ok(alertaService.misAlertas(authentication.getName()));
    }

    @PostMapping("/{id}/leida")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<Void> marcarLeida(@PathVariable Long id, Authentication authentication) {
        alertaService.marcarLeida(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/leidas")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER', 'GUEST')")
    public ResponseEntity<Void> marcarTodas(Authentication authentication) {
        alertaService.marcarTodas(authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
