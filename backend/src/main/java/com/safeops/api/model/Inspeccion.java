package com.safeops.api.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Inspección de un área con la lista de verificación. Cada respuesta "No"
// crea un riesgo en el área (o se enlaza con uno igual que siga abierto).
@Entity
@Table(name = "inspecciones")
@Getter
@Setter
@NoArgsConstructor
public class Inspeccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "area_id", nullable = false)
    private Area area;

    private String inspector;

    private LocalDateTime fecha;

    @Column(length = 500)
    private String observaciones;

    @OneToMany(mappedBy = "inspeccion", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("orden ASC")
    private List<ItemInspeccion> items = new ArrayList<>();

    // Cantidad de respuestas "No"
    @JsonProperty("hallazgos")
    public long hallazgos() {
        return items.stream().filter(i -> "NO".equals(i.getRespuesta())).count();
    }

    // Porcentaje de "Sí" entre las preguntas que aplican
    @JsonProperty("cumplimiento")
    public int cumplimiento() {
        long si = items.stream().filter(i -> "SI".equals(i.getRespuesta())).count();
        long aplican = si + hallazgos();
        return aplican == 0 ? 100 : (int) Math.round(si * 100.0 / aplican);
    }
}
