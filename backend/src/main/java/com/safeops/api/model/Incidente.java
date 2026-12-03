package com.safeops.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Algo que pasó por culpa de un riesgo: un accidente o un casi accidente.
@Entity
@Table(name = "incidentes")
@Getter
@Setter
@NoArgsConstructor
public class Incidente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "riesgo_id", nullable = false)
    @JsonIgnore
    private Riesgo riesgo;

    // ACCIDENTE o CASI_ACCIDENTE
    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false, length = 500)
    private String descripcion;

    // Cuándo ocurrió y cuándo se registró
    private LocalDateTime ocurridoEn;

    private LocalDateTime registradoEn;

    private String reportadoPor;

    @Lob
    @JsonIgnore
    private byte[] foto;

    @JsonIgnore
    private String fotoTipo;

    @JsonProperty("tieneFoto")
    public boolean tieneFoto() {
        return foto != null && foto.length > 0;
    }

    @JsonProperty("riesgoId")
    public Long riesgoId() {
        return riesgo == null ? null : riesgo.getId();
    }

    @JsonProperty("riesgoPeligro")
    public String riesgoPeligro() {
        return riesgo == null ? null : riesgo.getPeligro();
    }

    @JsonProperty("areaNombre")
    public String areaNombre() {
        return riesgo == null || riesgo.getArea() == null ? null : riesgo.getArea().getNombre();
    }
}
