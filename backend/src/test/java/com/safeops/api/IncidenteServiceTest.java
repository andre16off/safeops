package com.safeops.api;

import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Riesgo;
import com.safeops.api.model.Seguimiento;
import com.safeops.api.repository.IncidenteRepository;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.SeguimientoRepository;
import com.safeops.api.service.AlertaService;
import com.safeops.api.service.IncidenteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncidenteServiceTest {

    @Mock
    private IncidenteRepository incidenteRepository;

    @Mock
    private RiesgoRepository riesgoRepository;

    @Mock
    private SeguimientoRepository seguimientoRepository;

    @Mock
    private AlertaService alertaService;

    @InjectMocks
    private IncidenteService incidenteService;

    private Riesgo riesgoEn(String estado) {
        Riesgo riesgo = new Riesgo();
        riesgo.setId(3L);
        riesgo.setPeligro("Caída de objetos");
        riesgo.setEstado(estado);
        riesgo.setAccionCorrectiva(estado.equals("CERRADO") ? "Se instaló una malla" : null);
        return riesgo;
    }

    @Test
    void unIncidenteEnUnRiesgoCerradoLoReabre() {
        Riesgo riesgo = riesgoEn("CERRADO");
        when(riesgoRepository.findById(3L)).thenReturn(Optional.of(riesgo));
        when(incidenteRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(riesgoRepository.save(riesgo)).thenReturn(riesgo);

        IncidenteService.Registro registro = incidenteService.registrar(
                3L, "ACCIDENTE", "Una caja golpeó a un operario en el hombro",
                LocalDateTime.now().minusHours(1), null, null, "andre");

        assertTrue(registro.reabierto());
        assertEquals("ABIERTO", riesgo.getEstado());
        assertNull(riesgo.getAccionCorrectiva());
        ArgumentCaptor<Seguimiento> paso = ArgumentCaptor.forClass(Seguimiento.class);
        verify(seguimientoRepository).save(paso.capture());
        assertEquals("CERRADO", paso.getValue().getEstadoAnterior());
        assertEquals("ABIERTO", paso.getValue().getEstadoNuevo());
        verify(alertaService).notificarEquipo(eq("andre"), eq("INCIDENTE"), anyString(), eq(3L));
    }

    @Test
    void unCasiAccidenteEnUnRiesgoAbiertoNoCambiaElEstado() {
        Riesgo riesgo = riesgoEn("EN_TRATAMIENTO");
        when(riesgoRepository.findById(3L)).thenReturn(Optional.of(riesgo));
        when(incidenteRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        IncidenteService.Registro registro = incidenteService.registrar(
                3L, "CASI_ACCIDENTE", "Una caja cayó cerca de un operario",
                LocalDateTime.now().minusHours(2), null, null, "andre");

        assertFalse(registro.reabierto());
        assertEquals("EN_TRATAMIENTO", riesgo.getEstado());
        verify(seguimientoRepository, never()).save(any());
    }

    @Test
    void noAceptaUnaFechaFutura() {
        when(riesgoRepository.findById(3L)).thenReturn(Optional.of(riesgoEn("ABIERTO")));

        assertThrows(SolicitudInvalidaException.class, () -> incidenteService.registrar(
                3L, "ACCIDENTE", "Una caja golpeó a un operario en el hombro",
                LocalDateTime.now().plusDays(1), null, null, "andre"));
    }
}
