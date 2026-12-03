package com.safeops.api.evento;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// Mantiene abiertas las conexiones de los navegadores (Server-Sent Events)
// y les envía al instante cada cambio en los riesgos.
@Service
public class EventosService {

    private final List<SseEmitter> clientes = new CopyOnWriteArrayList<>();

    // Un "latido" cada 20 segundos evita que la conexión se cierre por inactividad.
    private final ScheduledExecutorService latido =
            Executors.newSingleThreadScheduledExecutor();

    public EventosService() {
        latido.scheduleAtFixedRate(this::enviarLatido, 20, 20, TimeUnit.SECONDS);
    }

    public SseEmitter suscribir() {
        // 0 = sin límite de tiempo: la conexión queda abierta mientras la página esté abierta.
        SseEmitter cliente = new SseEmitter(0L);
        clientes.add(cliente);

        cliente.onCompletion(() -> clientes.remove(cliente));
        cliente.onTimeout(() -> clientes.remove(cliente));
        cliente.onError(error -> clientes.remove(cliente));

        try {
            cliente.send(SseEmitter.event()
                    .name("conectado")
                    .data(Map.of("clientes", clientes.size())));
        } catch (Exception e) {
            clientes.remove(cliente);
        }

        return cliente;
    }

    // Envía un evento con nombre (por ejemplo "riesgo-creado") a todos los navegadores conectados.
    public void publicar(String tipo, Object datos) {
        for (SseEmitter cliente : clientes) {
            try {
                cliente.send(SseEmitter.event().name(tipo).data(datos));
            } catch (Exception e) {
                clientes.remove(cliente);
            }
        }
    }

    private void enviarLatido() {
        for (SseEmitter cliente : clientes) {
            try {
                cliente.send(SseEmitter.event().comment("latido"));
            } catch (Exception e) {
                clientes.remove(cliente);
            }
        }
    }

    @PreDestroy
    public void cerrar() {
        latido.shutdownNow();
        clientes.forEach(SseEmitter::complete);
        clientes.clear();
    }
}
