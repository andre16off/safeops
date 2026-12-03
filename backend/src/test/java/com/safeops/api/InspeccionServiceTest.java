package com.safeops.api;

import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Area;
import com.safeops.api.model.Inspeccion;
import com.safeops.api.model.Riesgo;
import com.safeops.api.repository.AreaRepository;
import com.safeops.api.repository.InspeccionRepository;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.service.ChecklistPlantilla;
import com.safeops.api.service.InspeccionService;
import com.safeops.api.service.RiesgoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InspeccionServiceTest {

    @Mock
    private InspeccionRepository inspeccionRepository;

    @Mock
    private AreaRepository areaRepository;

    @Mock
    private RiesgoRepository riesgoRepository;

    @Mock
    private RiesgoService riesgoService;

    @InjectMocks
    private InspeccionService inspeccionService;

    // Todas "SI" salvo las preguntas indicadas, que van "NO".
    private InspeccionService.Solicitud respuestas(int... conNo) {
        List<InspeccionService.Respuesta> lista = new ArrayList<>();
        for (ChecklistPlantilla.Pregunta p : ChecklistPlantilla.PREGUNTAS) {
            boolean no = false;
            for (int n : conNo) no |= n == p.orden();
            lista.add(new InspeccionService.Respuesta(p.orden(), no ? "NO" : "SI", null));
        }
        return new InspeccionService.Solicitud(null, lista);
    }

    @Test
    void cadaNoCreaUnRiesgoEnElArea() {
        Area area = new Area(1L, "Almacén Central", "Sede Lima");
        when(areaRepository.findById(1L)).thenReturn(Optional.of(area));
        when(riesgoRepository.findByAreaId(1L)).thenReturn(List.of());
        when(riesgoService.registrar(eq(1L), any())).thenAnswer(i -> {
            Riesgo r = i.getArgument(1);
            r.setId(40L);
            return r;
        });
        when(inspeccionRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        InspeccionService.Resultado resultado =
                inspeccionService.registrar(1L, respuestas(3), Map.of(), "andre");

        Inspeccion inspeccion = resultado.inspeccion();
        assertEquals(1, resultado.nuevos().size());
        assertEquals("Extintores vencidos o inaccesibles", resultado.nuevos().get(0).getPeligro());
        assertEquals(1, inspeccion.hallazgos());
        assertEquals(88, inspeccion.cumplimiento()); // 7 de 8
        assertEquals(40L, inspeccion.getItems().get(2).getRiesgoId());
    }

    @Test
    void siYaHayUnRiesgoIgualAbiertoSeEnlazaSinDuplicar() {
        Area area = new Area(1L, "Almacén Central", "Sede Lima");
        Riesgo existente = new Riesgo();
        existente.setId(9L);
        existente.setPeligro("Extintores vencidos o inaccesibles");
        existente.setEstado("EN_TRATAMIENTO");
        when(areaRepository.findById(1L)).thenReturn(Optional.of(area));
        when(riesgoRepository.findByAreaId(1L)).thenReturn(List.of(existente));
        when(inspeccionRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        InspeccionService.Resultado resultado =
                inspeccionService.registrar(1L, respuestas(3), Map.of(), "andre");

        assertTrue(resultado.nuevos().isEmpty());
        assertEquals(9L, resultado.inspeccion().getItems().get(2).getRiesgoId());
        assertFalse(resultado.inspeccion().getItems().get(2).isRiesgoNuevo());
        verify(riesgoService, never()).registrar(any(), any());
    }

    @Test
    void debeResponderTodasLasPreguntas() {
        when(areaRepository.findById(1L)).thenReturn(Optional.of(new Area(1L, "Almacén", "Lima")));

        assertThrows(SolicitudInvalidaException.class, () -> inspeccionService.registrar(
                1L, new InspeccionService.Solicitud(null, List.of()), Map.of(), "andre"));
    }
}
