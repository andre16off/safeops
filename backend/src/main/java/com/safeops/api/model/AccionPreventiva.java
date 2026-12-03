package com.safeops.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Acción para que el riesgo no vuelva a aparecer (además de la correctiva),
// con su responsable y su fecha límite.
@Entity
@Table(name = "acciones_preventivas")
@Getter
@Setter
@NoArgsConstructor
public class AccionPreventiva {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "riesgo_id", nullable = false)
    @JsonIgnore
    private Riesgo riesgo;

    @Column(nullable = false, length = 300)
    private String descripcion;

    private String responsable;

    private LocalDate fechaLimite;

    private boolean completada;

    private LocalDateTime completadaEn;

    private String creadaPor;

    private LocalDateTime creadaEn;

    @JsonProperty("vencida")
    public boolean estaVencida() {
        return !completada && fechaLimite != null && fechaLimite.isBefore(LocalDate.now());
    }

    @JsonProperty("riesgoId")
    public Long riesgoId() {
        return riesgo == null ? null : riesgo.getId();
    }

    @JsonProperty("riesgoPeligro")
    public String riesgoPeligro() {
        return riesgo == null ? null : riesgo.getPeligro();
    }
}
