package com.safeops.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Un paso del tratamiento de un riesgo: el cambio de estado, quién lo hizo,
// cuándo, qué se hizo y la foto que lo demuestra.
@Entity
@Table(name = "seguimientos")
@Getter
@Setter
@NoArgsConstructor
public class Seguimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "riesgo_id", nullable = false)
    @JsonIgnore
    private Riesgo riesgo;

    @Column(nullable = false)
    private String estadoAnterior;

    @Column(nullable = false)
    private String estadoNuevo;

    @Column(nullable = false, length = 500)
    private String nota;

    // Foto de evidencia del paso. Se descarga aparte desde /api/seguimientos/{id}/foto.
    @Lob
    @JsonIgnore
    private byte[] foto;

    @JsonIgnore
    private String fotoTipo;

    private String usuario;

    private LocalDateTime fecha;

    @JsonProperty("tieneFoto")
    public boolean tieneFoto() {
        return foto != null && foto.length > 0;
    }
}
