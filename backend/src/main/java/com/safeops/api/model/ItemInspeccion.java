package com.safeops.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Una pregunta de la lista de verificación y su respuesta: SI, NO o NA.
@Entity
@Table(name = "items_inspeccion")
@Getter
@Setter
@NoArgsConstructor
public class ItemInspeccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "inspeccion_id", nullable = false)
    @JsonIgnore
    private Inspeccion inspeccion;

    private int orden;

    @Column(nullable = false)
    private String pregunta;

    @Column(nullable = false)
    private String respuesta;

    @Column(length = 300)
    private String comentario;

    // Riesgo creado o enlazado por esta respuesta "No"
    private Long riesgoId;

    // true si la respuesta creó un riesgo nuevo; false si se enlazó con uno abierto
    private boolean riesgoNuevo;
}
