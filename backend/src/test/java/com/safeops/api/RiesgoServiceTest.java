package com.safeops.api;

import com.safeops.api.model.Area;
import com.safeops.api.model.Riesgo;
import com.safeops.api.repository.AreaRepository;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.AccionPreventivaRepository;
import com.safeops.api.repository.AlertaRepository;
import com.safeops.api.repository.IncidenteRepository;
import com.safeops.api.repository.SeguimientoRepository;
import com.safeops.api.service.RiesgoService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RiesgoServiceTest {

    @Mock
    private RiesgoRepository riesgoRepository;

    @Mock
    private AreaRepository areaRepository;

    @Mock
    private SeguimientoRepository seguimientoRepository;

    @Mock
    private IncidenteRepository incidenteRepository;

    @Mock
    private AccionPreventivaRepository preventivaRepository;

    @Mock
    private AlertaRepository alertaRepository;

    @InjectMocks
    private RiesgoService riesgoService;

    @Test
    void debeCalcularNivelAlto() {

        String resultado = riesgoService.calcularNivel(3, 5);

        assertEquals("ALTO", resultado);
    }

    @Test
    void debeRegistrarRiesgoCorrectamente() {

        Area area = new Area();
        area.setId(1L);
        area.setNombre("Almacén");
        area.setUbicacion("Área de almacenamiento principal");

        Riesgo riesgo = new Riesgo();
        riesgo.setPeligro("Piso mojado");
        riesgo.setDescripcion("Posible caída del personal");
        riesgo.setProbabilidad(3);
        riesgo.setImpacto(5);

        when(areaRepository.findById(1L))
                .thenReturn(Optional.of(area));

        when(riesgoRepository.save(riesgo))
                .thenReturn(riesgo);

        Riesgo resultado = riesgoService.registrar(1L, riesgo);

        assertEquals("ALTO", resultado.getNivel());
        assertEquals(area, resultado.getArea());

        verify(areaRepository).findById(1L);
        verify(riesgoRepository).save(riesgo);
    }

    @Test
    void debeRechazarProbabilidadMayorQueCinco() {

        Riesgo riesgo = new Riesgo();
        riesgo.setPeligro("Piso mojado");
        riesgo.setDescripcion("Posible caída del personal");
        riesgo.setProbabilidad(6);
        riesgo.setImpacto(5);

        ValidatorFactory factory =
                Validation.buildDefaultValidatorFactory();

        Validator validator = factory.getValidator();

        Set<ConstraintViolation<Riesgo>> errores =
                validator.validate(riesgo);

        assertEquals(1, errores.size());

        factory.close();
    }

    @Test
    void debeRechazarCierreSinAccionCorrectiva() {

        Riesgo riesgo = new Riesgo();
        riesgo.setPeligro("Piso mojado");
        riesgo.setDescripcion("Posible caída del personal");
        riesgo.setProbabilidad(3);
        riesgo.setImpacto(5);
        riesgo.setEstado("CERRADO");

        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();

            assertEquals(1, validator.validate(riesgo).size());

            riesgo.setAccionCorrectiva("Se colocó piso antideslizante y señalización");
            assertEquals(0, validator.validate(riesgo).size());
        }
    }

    @Test
    void editarNoCambiaElEstadoDelTratamiento() {

        Riesgo guardado = new Riesgo();
        guardado.setId(7L);
        guardado.setEstado("EN_TRATAMIENTO");

        Riesgo cambios = new Riesgo();
        cambios.setPeligro("Piso mojado");
        cambios.setDescripcion("Posible caída del personal");
        cambios.setProbabilidad(1);
        cambios.setImpacto(2);
        cambios.setEstado("CERRADO");

        when(riesgoRepository.findById(7L)).thenReturn(Optional.of(guardado));
        when(riesgoRepository.save(guardado)).thenReturn(guardado);

        Riesgo resultado = riesgoService.actualizar(7L, cambios);

        // El estado solo avanza con el flujo de tratamiento, no al editar.
        assertEquals("EN_TRATAMIENTO", resultado.getEstado());
        assertEquals("BAJO", resultado.getNivel());
    }
}
