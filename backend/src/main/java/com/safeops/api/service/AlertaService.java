package com.safeops.api.service;

import com.safeops.api.evento.EventosService;
import com.safeops.api.exception.RecursoNoEncontradoException;
import com.safeops.api.model.Alerta;
import com.safeops.api.model.Riesgo;
import com.safeops.api.model.Usuario;
import com.safeops.api.repository.AlertaRepository;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

// Alertas dentro de la aplicación (la campanita).
@Service
public class AlertaService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d/M");

    private final AlertaRepository alertaRepository;
    private final UsuarioRepository usuarioRepository;
    private final RiesgoRepository riesgoRepository;
    private final EventosService eventosService;

    public AlertaService(
            AlertaRepository alertaRepository,
            UsuarioRepository usuarioRepository,
            RiesgoRepository riesgoRepository,
            EventosService eventosService) {
        this.alertaRepository = alertaRepository;
        this.usuarioRepository = usuarioRepository;
        this.riesgoRepository = riesgoRepository;
        this.eventosService = eventosService;
    }

    // Alerta para un usuario.
    @Transactional
    public void notificar(String usuario, String tipo, String mensaje, Long riesgoId) {
        if (usuario == null || usuario.isBlank()) {
            return;
        }
        guardar(usuario, tipo, mensaje, riesgoId);
        eventosService.publicar("alerta", Map.of("tipo", tipo));
    }

    // Alerta para todo el equipo que puede actuar (ADMIN y USER), menos quien la causó.
    @Transactional
    public void notificarEquipo(String excepto, String tipo, String mensaje, Long riesgoId) {
        for (Usuario u : usuarioRepository.findAll()) {
            if ("GUEST".equals(u.getRol()) || u.getNombreUsuario().equals(excepto)) {
                continue;
            }
            guardar(u.getNombreUsuario(), tipo, mensaje, riesgoId);
        }
        eventosService.publicar("alerta", Map.of("tipo", tipo));
    }

    // Últimas alertas del usuario. Antes revisa sus plazos para avisar lo que vence.
    @Transactional
    public List<Alerta> misAlertas(String usuario) {
        revisarPlazos(usuario);
        return alertaRepository.findTop30ByUsuarioOrderByFechaDescIdDesc(usuario);
    }

    @Transactional
    public void marcarLeida(Long id, String usuario) {
        Alerta alerta = alertaRepository.findById(id)
                .filter(a -> a.getUsuario().equals(usuario))
                .orElseThrow(() -> new RecursoNoEncontradoException("Alerta no encontrada"));
        alerta.setLeida(true);
        alertaRepository.save(alerta);
    }

    @Transactional
    public void marcarTodas(String usuario) {
        List<Alerta> pendientes = alertaRepository.findByUsuarioAndLeidaFalse(usuario);
        pendientes.forEach(a -> a.setLeida(true));
        alertaRepository.saveAll(pendientes);
    }

    // Avisa una sola vez cuando un tratamiento asignado vence en 2 días o menos, y cuando ya venció.
    private void revisarPlazos(String usuario) {
        LocalDate hoy = LocalDate.now();
        for (Riesgo r : riesgoRepository.findByResponsableAndEstado(usuario, "EN_TRATAMIENTO")) {
            LocalDate limite = r.getFechaLimite();
            if (limite == null) {
                continue;
            }
            if (limite.isBefore(hoy)) {
                if (!alertaRepository.existsByUsuarioAndTipoAndRiesgoId(usuario, "VENCIDO", r.getId())) {
                    guardar(usuario, "VENCIDO",
                            "Venció el plazo de «" + r.getPeligro() + "» (" + limite.format(DIA) + ")", r.getId());
                }
            } else if (!limite.isAfter(hoy.plusDays(2))) {
                if (!alertaRepository.existsByUsuarioAndTipoAndRiesgoId(usuario, "POR_VENCER", r.getId())) {
                    guardar(usuario, "POR_VENCER",
                            "El plazo de «" + r.getPeligro() + "» vence el " + limite.format(DIA), r.getId());
                }
            }
        }
    }

    private void guardar(String usuario, String tipo, String mensaje, Long riesgoId) {
        Alerta alerta = new Alerta();
        alerta.setUsuario(usuario);
        alerta.setTipo(tipo);
        alerta.setMensaje(mensaje.length() > 300 ? mensaje.substring(0, 299) + "…" : mensaje);
        alerta.setRiesgoId(riesgoId);
        alerta.setFecha(LocalDateTime.now());
        alerta.setLeida(false);
        alertaRepository.save(alerta);
    }
}
