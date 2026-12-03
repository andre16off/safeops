package com.safeops.api;

import com.safeops.api.exception.ConflictoException;
import com.safeops.api.exception.SolicitudInvalidaException;
import com.safeops.api.model.Riesgo;
import com.safeops.api.model.Seguimiento;
import com.safeops.api.model.Usuario;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.SeguimientoRepository;
import com.safeops.api.repository.UsuarioRepository;
import com.safeops.api.service.AlertaService;
import com.safeops.api.service.TratamientoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TratamientoServiceTest {

    private static final byte[] FOTO = {1, 2, 3};
    private static final LocalDate PLAZO = LocalDate.now().plusDays(7);

    @Mock
    private RiesgoRepository riesgoRepository;

    @Mock
    private SeguimientoRepository seguimientoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AlertaService alertaService;

    @InjectMocks
    private TratamientoService tratamientoService;

    private Riesgo riesgoEn(String estado) {
        Riesgo riesgo = new Riesgo();
        riesgo.setId(5L);
        riesgo.setPeligro("Piso mojado");
        riesgo.setEstado(estado);
        return riesgo;
    }

    private void existeUsuario(String nombre, String rol) {
        Usuario usuario = new Usuario();
        usuario.setNombreUsuario(nombre);
        usuario.setRol(rol);
        when(usuarioRepository.findByNombreUsuario(nombre)).thenReturn(Optional.of(usuario));
    }

    @Test
    void debeIniciarTratamientoConResponsableYPlazo() {
        Riesgo riesgo = riesgoEn("ABIERTO");
        existeUsuario("maria", "USER");
        when(riesgoRepository.findById(5L)).thenReturn(Optional.of(riesgo));
        when(riesgoRepository.save(riesgo)).thenReturn(riesgo);

        Riesgo resultado = tratamientoService.iniciarTratamiento(
                5L, "Se colocó señalización en la zona", FOTO, "image/jpeg", "andre", "maria", PLAZO);

        assertEquals("EN_TRATAMIENTO", resultado.getEstado());
        assertEquals("maria", resultado.getResponsable());
        assertEquals(PLAZO, resultado.getFechaLimite());
        ArgumentCaptor<Seguimiento> paso = ArgumentCaptor.forClass(Seguimiento.class);
        verify(seguimientoRepository).save(paso.capture());
        assertEquals("ABIERTO", paso.getValue().getEstadoAnterior());
        assertEquals("EN_TRATAMIENTO", paso.getValue().getEstadoNuevo());
        // La responsable recibe una alerta de asignación
        verify(alertaService).notificar(eq("maria"), eq("ASIGNADO"), anyString(), eq(5L));
    }

    @Test
    void unInvitadoNoPuedeSerResponsable() {
        existeUsuario("invitado", "GUEST");

        assertThrows(SolicitudInvalidaException.class, () -> tratamientoService.iniciarTratamiento(
                5L, "Se colocó señalización en la zona", FOTO, "image/jpeg", "andre", "invitado", PLAZO));
        verify(seguimientoRepository, never()).save(any());
    }

    @Test
    void laFechaLimiteNoPuedeEstarEnElPasado() {
        existeUsuario("maria", "USER");

        assertThrows(SolicitudInvalidaException.class, () -> tratamientoService.iniciarTratamiento(
                5L, "Se colocó señalización en la zona", FOTO, "image/jpeg", "andre", "maria",
                LocalDate.now().minusDays(1)));
    }

    @Test
    void elRiesgoEnTratamientoSeMarcaVencidoAlPasarElPlazo() {
        Riesgo riesgo = riesgoEn("EN_TRATAMIENTO");
        riesgo.setFechaLimite(LocalDate.now().minusDays(1));
        assertTrue(riesgo.estaVencido());

        riesgo.setFechaLimite(LocalDate.now());
        assertFalse(riesgo.estaVencido());
    }

    @Test
    void alCerrarLaNotaQuedaComoAccionCorrectiva() {
        Riesgo riesgo = riesgoEn("EN_TRATAMIENTO");
        when(riesgoRepository.findById(5L)).thenReturn(Optional.of(riesgo));
        when(riesgoRepository.save(riesgo)).thenReturn(riesgo);

        Riesgo resultado = tratamientoService.cerrar(
                5L, "Se instaló piso antideslizante", FOTO, "image/png", "andre");

        assertEquals("CERRADO", resultado.getEstado());
        assertEquals("Se instaló piso antideslizante", resultado.getAccionCorrectiva());
    }

    @Test
    void noSePuedeCerrarUnRiesgoAbierto() {
        when(riesgoRepository.findById(5L)).thenReturn(Optional.of(riesgoEn("ABIERTO")));

        assertThrows(ConflictoException.class, () -> tratamientoService.cerrar(
                5L, "Se instaló piso antideslizante", FOTO, "image/jpeg", "andre"));
        verify(seguimientoRepository, never()).save(any());
    }

    @Test
    void debeExigirFotoDeEvidencia() {
        when(riesgoRepository.findById(5L)).thenReturn(Optional.of(riesgoEn("EN_TRATAMIENTO")));

        SolicitudInvalidaException error = assertThrows(SolicitudInvalidaException.class,
                () -> tratamientoService.cerrar(5L, "Se instaló piso antideslizante", null, null, "andre"));
        assertEquals("La foto de evidencia es obligatoria", error.getMessage());
    }

    @Test
    void debeExigirUnaNotaDescriptiva() {
        when(riesgoRepository.findById(5L)).thenReturn(Optional.of(riesgoEn("EN_TRATAMIENTO")));

        assertThrows(SolicitudInvalidaException.class, () -> tratamientoService.cerrar(
                5L, "   ok   ", FOTO, "image/jpeg", "andre"));
    }
}
