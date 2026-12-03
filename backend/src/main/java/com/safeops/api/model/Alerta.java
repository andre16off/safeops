package com.safeops.api.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Aviso dentro de la aplicación para un usuario: le asignaron algo,
// un plazo está por vencer, se registró un riesgo alto o un incidente.
@Entity
@Table(name = "alertas")
@Getter
@Setter
@NoArgsConstructor
public class Alerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Usuario que recibe la alerta
    @Column(nullable = false)
    private String usuario;

    // ASIGNADO, POR_VENCER, VENCIDO, RIESGO_ALTO, INCIDENTE, INSPECCION, PREVENTIVA
    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false, length = 300)
    private String mensaje;

    // Riesgo al que lleva la alerta (puede faltar)
    private Long riesgoId;

    private LocalDateTime fecha;

    private boolean leida;
}
