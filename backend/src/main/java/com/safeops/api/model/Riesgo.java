package com.safeops.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "riesgos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Riesgo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "El peligro es obligatorio")
    @Column(nullable = false)
    private String peligro;

    @NotBlank(message = "La descripción es obligatoria")
    @Column(nullable = false)
    private String descripcion;

    @NotNull(message = "La probabilidad es obligatoria")
    @Min(value = 1, message = "La probabilidad debe ser mínimo 1")
    @Max(value = 5, message = "La probabilidad debe ser máximo 5")
    private Integer probabilidad;

    @NotNull(message = "El impacto es obligatorio")
    @Min(value = 1, message = "El impacto debe ser mínimo 1")
    @Max(value = 5, message = "El impacto debe ser máximo 5")
    private Integer impacto;

    private String nivel;

    @ManyToOne
    @JoinColumn(name = "area_id", nullable = false)
    private Area area;

    // Foto de evidencia tomada al reportar. No se incluye en el JSON:
    // se descarga aparte desde /api/riesgos/{id}/foto.
    @Lob
    @JsonIgnore
    private byte[] foto;

    @JsonIgnore
    private String fotoTipo;

    // Usuario que registró el riesgo y fecha y hora del registro.
    private String reportadoPor;

    private LocalDateTime registradoEn;

    // Seguimiento del riesgo: ABIERTO, EN_TRATAMIENTO o CERRADO.
    @Pattern(regexp = "ABIERTO|EN_TRATAMIENTO|CERRADO",
            message = "El estado debe ser ABIERTO, EN_TRATAMIENTO o CERRADO")
    private String estado;

    // Qué se hizo o se hará para controlar el riesgo.
    @Size(max = 500, message = "La acción correctiva admite hasta 500 caracteres")
    @Column(length = 500)
    private String accionCorrectiva;

    // Quién se encarga del tratamiento y hasta cuándo tiene plazo.
    // Se asignan al iniciar el tratamiento, no al registrar ni al editar.
    private String responsable;

    private LocalDate fechaLimite;

    @PrePersist
    void alRegistrar() {
        if (registradoEn == null) {
            registradoEn = LocalDateTime.now();
        }
        if (estado == null) {
            estado = "ABIERTO";
        }
    }

    // Los riesgos registrados antes de agregar el estado se leen como abiertos.
    @PostLoad
    void alCargar() {
        if (estado == null) {
            estado = "ABIERTO";
        }
    }

    // Un riesgo solo se puede cerrar si se indica la acción correctiva.
    @JsonIgnore
    @AssertTrue(message = "Para cerrar el riesgo describe la acción correctiva")
    public boolean isCierreConAccion() {
        return !"CERRADO".equals(estado)
                || (accionCorrectiva != null && !accionCorrectiva.isBlank());
    }

    // En tratamiento y con la fecha límite ya pasada.
    @JsonProperty("vencido")
    public boolean estaVencido() {
        return "EN_TRATAMIENTO".equals(estado)
                && fechaLimite != null
                && fechaLimite.isBefore(LocalDate.now());
    }

    @JsonProperty("tieneFoto")
    public boolean tieneFoto() {
        return foto != null && foto.length > 0;
    }
}