package com.safeops.api.demo;

import com.safeops.api.model.AccionPreventiva;
import com.safeops.api.model.Area;
import com.safeops.api.model.Incidente;
import com.safeops.api.model.Inspeccion;
import com.safeops.api.model.ItemInspeccion;
import com.safeops.api.model.Riesgo;
import com.safeops.api.repository.AccionPreventivaRepository;
import com.safeops.api.repository.AreaRepository;
import com.safeops.api.repository.IncidenteRepository;
import com.safeops.api.repository.InspeccionRepository;
import com.safeops.api.repository.RiesgoRepository;
import com.safeops.api.repository.SeguimientoRepository;
import com.safeops.api.service.ChecklistPlantilla;
import com.safeops.api.service.RiesgoService;
import com.safeops.api.service.TratamientoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Carga las imágenes de ejemplo (hechas con IA) en los riesgos de prueba:
// la foto de cómo estaba la situación y, según el caso, los pasos de
// tratamiento y cierre con su foto de evidencia.
//
// Solo toca riesgos de prueba conocidos que todavía no tienen foto ni historial,
// así que se puede dejar activo: después de la primera vez no cambia nada.
// Se desactiva con safeops.demo.cargar=false.
@Component
@ConditionalOnProperty(name = "safeops.demo.cargar", havingValue = "true")
public class DemoInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoInitializer.class);
    private static final Path CARPETA = Path.of("demo", "imagenes");
    private static final Path LISTA = Path.of("demo", "imagenes.txt");

    // Cómo debe quedar cada riesgo de prueba y qué se hizo en cada paso.
    private record Caso(String estado, String notaTratamiento, String notaCierre) {}

    private static final Map<String, Caso> CASOS = Map.of(
            "piso-mojado", new Caso("CERRADO",
                    "Se colocó un cono de piso mojado y se está secando el pasillo de despacho.",
                    "Se instaló una alfombra antideslizante en la entrada del muelle y se revisa el piso cada turno."),
            "caida-de-objetos", new Caso("EN_TRATAMIENTO",
                    "Se están reacomodando las cajas y se instala una malla de protección en el borde de los estantes.",
                    null),
            "piso-resbaladizo", new Caso("ABIERTO", null, null),
            "atrapamiento-en-prensa-hidraulica", new Caso("EN_TRATAMIENTO",
                    "Mantenimiento instala una guarda de policarbonato y una cortina de luz en la prensa.",
                    null),
            "ruido-continuo-de-maquinaria", new Caso("CERRADO",
                    "Se entregan protectores auditivos y se montan paneles acústicos alrededor de la máquina.",
                    "Todo el personal usa orejeras y la máquina quedó encerrada con paneles acústicos."),
            "proyeccion-de-particulas", new Caso("ABIERTO", null, null),
            "trabajo-en-altura-sin-arnes", new Caso("ABIERTO", null, null),
            "contacto-electrico-en-tableros", new Caso("EN_TRATAMIENTO",
                    "Se aplica bloqueo y etiquetado al tablero y se delimita la zona con cinta.",
                    null),
            "derrame-de-aceite-lubricante", new Caso("CERRADO",
                    "Se esparce material absorbente sobre el derrame con el kit antiderrame.",
                    "Se instaló una bandeja antigoteo bajo la máquina y un kit antiderrame en la pared.")
    );

    private final RiesgoRepository riesgoRepository;
    private final SeguimientoRepository seguimientoRepository;
    private final TratamientoService tratamientoService;
    private final AccionPreventivaRepository preventivaRepository;
    private final IncidenteRepository incidenteRepository;
    private final AreaRepository areaRepository;
    private final InspeccionRepository inspeccionRepository;
    private final RiesgoService riesgoService;

    public DemoInitializer(
            RiesgoRepository riesgoRepository,
            SeguimientoRepository seguimientoRepository,
            TratamientoService tratamientoService,
            AccionPreventivaRepository preventivaRepository,
            IncidenteRepository incidenteRepository,
            AreaRepository areaRepository,
            InspeccionRepository inspeccionRepository,
            RiesgoService riesgoService) {
        this.riesgoRepository = riesgoRepository;
        this.seguimientoRepository = seguimientoRepository;
        this.tratamientoService = tratamientoService;
        this.preventivaRepository = preventivaRepository;
        this.incidenteRepository = incidenteRepository;
        this.areaRepository = areaRepository;
        this.inspeccionRepository = inspeccionRepository;
        this.riesgoService = riesgoService;
    }

    // Acción preventiva de ejemplo: dias es el plazo desde hoy (negativo = ya vencida).
    private record Preventiva(String descripcion, int dias, boolean completada) {}

    // Incidente de ejemplo: horasDespues se cuenta desde que se registró el riesgo.
    private record Suceso(String tipo, String descripcion, int horasDespues) {}

    private static final Map<String, List<Preventiva>> PREVENTIVAS = Map.of(
            "piso-mojado", List.of(
                    new Preventiva("Revisar cada semana la canaleta del techo sobre el pasillo de despacho", 10, false),
                    new Preventiva("Colocar una señal permanente de piso resbaladizo en el pasillo de despacho", 5, true)),
            "caida-de-objetos", List.of(
                    new Preventiva("Capacitar al personal en apilado seguro y límite de altura", 10, false),
                    new Preventiva("Marcar en cada estante el peso y la altura máxima permitidos", 14, false)),
            "piso-resbaladizo", List.of(
                    new Preventiva("Programar la limpieza del piso al final de cada turno", 7, false),
                    new Preventiva("Instalar cinta antideslizante en la rampa de ingreso", -3, false)),
            "atrapamiento-en-prensa-hidraulica", List.of(
                    new Preventiva("Capacitar a los operarios en bloqueo y etiquetado de la prensa", 9, false),
                    new Preventiva("Probar la parada de emergencia de la prensa cada semana", 6, true)),
            "ruido-continuo-de-maquinaria", List.of(
                    new Preventiva("Medir el nivel de ruido de la planta cada 6 meses", 4, true),
                    new Preventiva("Hacer el control de audición anual al personal expuesto", 20, false)),
            "proyeccion-de-particulas", List.of(
                    new Preventiva("Exigir lentes y careta en la estación de corte antes de iniciar el turno", 4, false)),
            "trabajo-en-altura-sin-arnes", List.of(
                    new Preventiva("Comprar cuatro arneses con línea de vida para el equipo de mantenimiento", -1, false),
                    new Preventiva("Capacitar en trabajo en altura y rescate", 12, false)),
            "contacto-electrico-en-tableros", List.of(
                    new Preventiva("Poner candado y etiqueta en cada tablero eléctrico", 3, true),
                    new Preventiva("Hacer una termografía de los tableros una vez al año", 15, false)),
            "derrame-de-aceite-lubricante", List.of(
                    new Preventiva("Programar el cambio de retenes de la máquina cada 3 meses", 10, false),
                    new Preventiva("Revisar el kit antiderrame el primer día de cada mes", 8, true))
    );

    private static final Map<String, List<Suceso>> INCIDENTES = Map.of(
            "piso-mojado", List.of(new Suceso("ACCIDENTE",
                    "Un operario resbaló en el pasillo de despacho y se golpeó la rodilla; recibió primeros auxilios y siguió trabajando.", 3)),
            "caida-de-objetos", List.of(new Suceso("CASI_ACCIDENTE",
                    "Una caja cayó del estante superior a un metro de un operario; nadie resultó herido.", 6)),
            "piso-resbaladizo", List.of(new Suceso("CASI_ACCIDENTE",
                    "Un montacargas patinó sobre una mancha de grasa en la rampa y se detuvo sin chocar.", 30)),
            "atrapamiento-en-prensa-hidraulica", List.of(new Suceso("CASI_ACCIDENTE",
                    "Un operario retiró la mano justo cuando bajaba la prensa; se accionó la parada de emergencia.", 40)),
            "proyeccion-de-particulas", List.of(new Suceso("ACCIDENTE",
                    "Una partícula caliente tocó el brazo de un operario sin manga larga; quemadura leve atendida en el tópico.", 50)),
            "trabajo-en-altura-sin-arnes", List.of(new Suceso("CASI_ACCIDENTE",
                    "Un técnico perdió el equilibrio en la escalera y alcanzó a sujetarse de la estructura.", 60)),
            "contacto-electrico-en-tableros", List.of(new Suceso("CASI_ACCIDENTE",
                    "Saltó una chispa al abrir un tablero sin bloqueo; el técnico no tocó partes con tensión.", 45)),
            "derrame-de-aceite-lubricante", List.of(new Suceso("CASI_ACCIDENTE",
                    "Un trabajador pisó el aceite del derrame y se agarró de la máquina antes de caer.", 8))
    );

    // Qué riesgos hacen que una pregunta del checklist se conteste "No".
    private static final Map<Integer, List<String>> RIESGOS_POR_PREGUNTA = Map.of(
            2, List.of("piso-mojado", "piso-resbaladizo", "derrame-de-aceite-lubricante"),
            4, List.of("contacto-electrico-en-tableros"),
            5, List.of("proyeccion-de-particulas", "ruido-continuo-de-maquinaria", "trabajo-en-altura-sin-arnes"),
            6, List.of("atrapamiento-en-prensa-hidraulica"),
            7, List.of("caida-de-objetos")
    );

    private static final Map<Integer, String> COMENTARIOS_NO = Map.of(
            2, "Hay zonas con piso húmedo o con manchas de aceite.",
            4, "El tablero se encontró sin candado ni señalización.",
            5, "Se vio personal trabajando sin su equipo de protección completo.",
            6, "La máquina no tiene instaladas todas sus guardas.",
            7, "Hay cajas apiladas por encima de la altura permitida."
    );

    @Override
    public void run(ApplicationArguments args) {
        descargarImagenes();
        sembrarBase();

        int cargados = 0;
        for (Riesgo riesgo : riesgoRepository.findAll()) {
            String clave = clave(riesgo.getPeligro());
            Caso caso = CASOS.get(clave);
            if (caso == null || riesgo.tieneFoto()
                    || seguimientoRepository.existsByRiesgoId(riesgo.getId())) {
                continue;
            }
            byte[] antes = leer(clave + "-antes");
            if (antes == null) {
                continue;
            }
            try {
                cargar(riesgo, clave, caso, antes);
                cargados++;
            } catch (RuntimeException e) {
                // Por ejemplo, si el riesgo ya estaba cerrado a mano: se deja como está.
                log.warn("Demo: no se completó {}: {}", riesgo.getPeligro(), e.getMessage());
            }
        }
        if (cargados > 0) {
            log.info("Demo: se cargaron imágenes de ejemplo en {} riesgos", cargados);
        }

        try {
            completar();
        } catch (RuntimeException e) {
            log.warn("Demo: no se completaron los datos de ejemplo: {}", e.getMessage());
        }
    }

    // Área de ejemplo con sus riesgos: peligro, descripción, probabilidad e impacto.
    private record RiesgoBase(String peligro, String descripcion, int probabilidad, int impacto) {}

    private record AreaBase(String nombre, String ubicacion, List<RiesgoBase> riesgos) {}

    private static final List<AreaBase> BASE = List.of(
            new AreaBase("Almacén de despacho", "Nave 1, muelle de carga", List.of(
                    new RiesgoBase("Piso mojado",
                            "Charcos en el pasillo del muelle por la limpieza y la lluvia; riesgo de caída del personal.", 3, 5),
                    new RiesgoBase("Caída de objetos",
                            "Cajas apiladas a más de 3 metros sin malla de contención en los estantes.", 4, 4),
                    new RiesgoBase("Piso resbaladizo",
                            "Rampa de acceso al muelle sin superficie antideslizante.", 3, 3))),
            new AreaBase("Planta de producción", "Nave 2, línea de prensado", List.of(
                    new RiesgoBase("Atrapamiento en prensa hidráulica",
                            "La prensa opera sin guarda fija ni cortina de luz en la zona de carga.", 3, 5),
                    new RiesgoBase("Ruido continuo de maquinaria",
                            "Niveles de ruido sostenidos sobre el límite permitido durante todo el turno.", 4, 3),
                    new RiesgoBase("Proyección de partículas",
                            "El corte y esmerilado proyectan virutas metálicas hacia el operario.", 3, 4))),
            new AreaBase("Taller de mantenimiento", "Edificio anexo, segundo nivel", List.of(
                    new RiesgoBase("Trabajo en altura sin arnés",
                            "Reparaciones en la estructura del techo sin línea de vida ni arnés.", 2, 5),
                    new RiesgoBase("Contacto eléctrico en tableros",
                            "Tableros con cables expuestos y sin bloqueo ni etiquetado durante el mantenimiento.", 2, 5),
                    new RiesgoBase("Derrame de aceite lubricante",
                            "Goteo de aceite bajo la máquina sin bandeja ni kit antiderrame.", 3, 2))),
            new AreaBase("Laboratorio de control de calidad", "Edificio administrativo, primer piso", List.of(
                    new RiesgoBase("Exposición a vapores de solventes",
                            "Se manipulan solventes sin campana extractora y con los frascos abiertos.", 3, 4),
                    new RiesgoBase("Corte con material de vidrio",
                            "Vidrio roto en las mesas de trabajo, sin contenedor para desecharlo.", 3, 2),
                    new RiesgoBase("Postura forzada en trabajo repetitivo",
                            "Inspección de piezas por más de seis horas con silla y mesa sin ajustar.", 4, 2))),
            new AreaBase("Sala de calderas", "Patio posterior, sala técnica", List.of(
                    new RiesgoBase("Sobrepresión en la caldera",
                            "La válvula de seguridad no tiene una calibración vigente registrada.", 2, 5),
                    new RiesgoBase("Quemaduras por tuberías de vapor",
                            "Tuberías de vapor sin aislamiento térmico al alcance del personal.", 3, 4),
                    new RiesgoBase("Monóxido de carbono en la sala",
                            "Ventilación insuficiente y sin detector de gases en la sala de calderas.", 2, 5))),
            new AreaBase("Zona de carga y descarga", "Patio de maniobras, portón norte", List.of(
                    new RiesgoBase("Atropello por camión en maniobra",
                            "Peatones y camiones comparten la misma ruta, sin señalización ni vigía.", 3, 5),
                    new RiesgoBase("Sobreesfuerzo al cargar sacos",
                            "Carga manual de sacos de más de 25 kg sin ayudas mecánicas.", 4, 3),
                    new RiesgoBase("Vuelco de montacargas",
                            "El montacargas circula con la carga elevada por el desnivel del patio.", 2, 5))));

    // Si la base de datos está vacía (por ejemplo, en un servidor gratuito que se reinicia),
    // crea las áreas y los riesgos de ejemplo; después el resto de la carga los completa.
    // Si ya hay áreas registradas no hace nada.
    private void sembrarBase() {
        if (areaRepository.count() > 0) {
            return;
        }
        LocalDateTime ahora = LocalDateTime.now();
        int turno = 0;
        for (AreaBase datos : BASE) {
            Area area = new Area();
            area.setNombre(datos.nombre());
            area.setUbicacion(datos.ubicacion());
            area = areaRepository.save(area);
            for (RiesgoBase base : datos.riesgos()) {
                Riesgo riesgo = new Riesgo();
                riesgo.setPeligro(base.peligro());
                riesgo.setDescripcion(base.descripcion());
                riesgo.setProbabilidad(base.probabilidad());
                riesgo.setImpacto(base.impacto());
                riesgo.setNivel(riesgoService.calcularNivel(base.probabilidad(), base.impacto()));
                riesgo.setArea(area);
                riesgo.setReportadoPor("superadmin");
                // Registrados hace unos días para que los incidentes y pasos queden en el pasado.
                riesgo.setRegistradoEn(ahora.minusDays(6).minusHours(turno * 2L));
                riesgoRepository.save(riesgo);
                turno++;
            }
        }
        log.info("Demo: se crearon {} áreas con sus riesgos de ejemplo", BASE.size());
    }

    // Responsables y plazos, acciones preventivas, incidentes e inspecciones de ejemplo.
    // Cada dato se agrega solo si todavía no existe, así que se puede repetir sin duplicar.
    private void completar() {
        LocalDate hoy = LocalDate.now();
        LocalDateTime ahora = LocalDateTime.now();
        List<Riesgo> riesgos = riesgoRepository.findAll();
        int nuevasPreventivas = 0;
        int nuevosIncidentes = 0;
        int fotosIncidentes = 0;

        for (Riesgo riesgo : riesgos) {
            String clave = clave(riesgo.getPeligro());
            if (!CASOS.containsKey(clave)) {
                continue;
            }
            String usuario = riesgo.getReportadoPor() != null ? riesgo.getReportadoPor() : "superadmin";

            if ("EN_TRATAMIENTO".equals(riesgo.getEstado()) && riesgo.getResponsable() == null) {
                riesgo.setResponsable(usuario);
                // Contacto eléctrico queda vencido para que se vea la alerta en rojo.
                riesgo.setFechaLimite("contacto-electrico-en-tableros".equals(clave)
                        ? hoy.minusDays(2) : hoy.plusDays(5));
                riesgoRepository.save(riesgo);
            }

            List<AccionPreventiva> existentes =
                    preventivaRepository.findByRiesgoIdOrderByCreadaEnAsc(riesgo.getId());
            for (Preventiva plan : PREVENTIVAS.getOrDefault(clave, List.of())) {
                if (existentes.stream().anyMatch(a -> plan.descripcion().equals(a.getDescripcion()))) {
                    continue;
                }
                AccionPreventiva accion = new AccionPreventiva();
                accion.setRiesgo(riesgo);
                accion.setDescripcion(plan.descripcion());
                accion.setResponsable(usuario);
                accion.setFechaLimite(hoy.plusDays(plan.dias()));
                accion.setCreadaPor(usuario);
                accion.setCreadaEn(ahora.minusDays(8));
                if (plan.completada()) {
                    accion.setCompletada(true);
                    accion.setCompletadaEn(ahora.minusDays(2));
                }
                preventivaRepository.save(accion);
                nuevasPreventivas++;
            }

            List<Incidente> registrados =
                    incidenteRepository.findByRiesgoIdOrderByOcurridoEnDesc(riesgo.getId());
            // Como en el formulario real, cada incidente lleva su foto. Si todavía no se
            // pudo descargar, el incidente se crea igual y la foto se agrega en el próximo arranque.
            byte[] fotoIncidente = leer("incidente-" + clave);
            LocalDateTime base = riesgo.getRegistradoEn() != null
                    ? riesgo.getRegistradoEn() : ahora.minusDays(3);
            for (Suceso suceso : INCIDENTES.getOrDefault(clave, List.of())) {
                Incidente existente = registrados.stream()
                        .filter(i -> suceso.descripcion().equals(i.getDescripcion()))
                        .findFirst().orElse(null);
                if (existente != null) {
                    if (!existente.tieneFoto() && fotoIncidente != null) {
                        existente.setFoto(fotoIncidente);
                        existente.setFotoTipo("image/jpeg");
                        incidenteRepository.save(existente);
                        fotosIncidentes++;
                    }
                    continue;
                }
                // Nunca en el futuro: si el riesgo es muy reciente se ubica un poco antes de ahora.
                LocalDateTime ocurrido = base.plusHours(suceso.horasDespues());
                if (ocurrido.isAfter(ahora.minusHours(2))) {
                    ocurrido = ahora.minusHours(2 + suceso.horasDespues() % 48);
                }
                Incidente incidente = new Incidente();
                incidente.setRiesgo(riesgo);
                incidente.setTipo(suceso.tipo());
                incidente.setDescripcion(suceso.descripcion());
                incidente.setOcurridoEn(ocurrido);
                incidente.setRegistradoEn(ocurrido.plusHours(1));
                incidente.setReportadoPor(usuario);
                if (fotoIncidente != null) {
                    incidente.setFoto(fotoIncidente);
                    incidente.setFotoTipo("image/jpeg");
                    fotosIncidentes++;
                }
                incidenteRepository.save(incidente);
                nuevosIncidentes++;
            }
        }

        int nuevasInspecciones = cargarInspecciones(riesgos, ahora);
        if (nuevasPreventivas + nuevosIncidentes + fotosIncidentes + nuevasInspecciones > 0) {
            log.info("Demo: se agregaron {} acciones preventivas, {} incidentes ({} con foto) y {} inspecciones",
                    nuevasPreventivas, nuevosIncidentes, fotosIncidentes, nuevasInspecciones);
        }
    }

    // Dos rondas por área: una de hace unas semanas (con todos los hallazgos) y otra
    // reciente donde ya salen bien los riesgos que se cerraron. Los "No" se enlazan
    // a los riesgos que ya existen; no se crean riesgos nuevos.
    private int cargarInspecciones(List<Riesgo> riesgos, LocalDateTime ahora) {
        if (inspeccionRepository.count() > 0) {
            return 0;
        }
        List<String> inspectores = riesgos.stream()
                .map(Riesgo::getReportadoPor)
                .filter(u -> u != null && !u.isBlank())
                .distinct()
                .toList();
        int total = 0;
        int turno = 0;
        for (Area area : areaRepository.findAll()) {
            List<Riesgo> delArea = riesgos.stream()
                    .filter(r -> r.getArea() != null && area.getId().equals(r.getArea().getId()))
                    .filter(r -> CASOS.containsKey(clave(r.getPeligro())))
                    .toList();
            if (delArea.isEmpty()) {
                continue;
            }
            String inspector = inspectores.isEmpty() ? "superadmin" : inspectores.get(turno % inspectores.size());
            turno++;
            LocalDateTime antigua = ahora.minusDays(18).withHour(9).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime reciente = ahora.minusDays(4).withHour(10).withMinute(30).withSecond(0).withNano(0);
            inspeccionRepository.save(armarInspeccion(area, delArea, antigua, false, inspector,
                    "Ronda mensual de inspección del área."));
            inspeccionRepository.save(armarInspeccion(area, delArea, reciente, true, inspector,
                    "Ronda de seguimiento: se revisaron los tratamientos que siguen en curso."));
            total += 2;
        }
        return total;
    }

    private Inspeccion armarInspeccion(Area area, List<Riesgo> delArea, LocalDateTime fecha,
                                       boolean reciente, String inspector, String observaciones) {
        Inspeccion inspeccion = new Inspeccion();
        inspeccion.setArea(area);
        inspeccion.setInspector(inspector);
        inspeccion.setFecha(fecha);
        inspeccion.setObservaciones(observaciones);
        for (ChecklistPlantilla.Pregunta pregunta : ChecklistPlantilla.PREGUNTAS) {
            List<String> claves = RIESGOS_POR_PREGUNTA.getOrDefault(pregunta.orden(), List.of());
            Riesgo hallazgo = delArea.stream()
                    .filter(r -> claves.contains(clave(r.getPeligro())))
                    // En la ronda reciente los riesgos ya cerrados salen bien.
                    .filter(r -> !reciente || !"CERRADO".equals(r.getEstado()))
                    .findFirst()
                    .orElse(null);
            ItemInspeccion item = new ItemInspeccion();
            item.setInspeccion(inspeccion);
            item.setOrden(pregunta.orden());
            item.setPregunta(pregunta.pregunta());
            if (hallazgo != null) {
                item.setRespuesta("NO");
                item.setComentario(COMENTARIOS_NO.get(pregunta.orden()));
                item.setRiesgoId(hallazgo.getId());
                item.setRiesgoNuevo(false);
            } else {
                item.setRespuesta("SI");
            }
            inspeccion.getItems().add(item);
        }
        return inspeccion;
    }

    private void cargar(Riesgo riesgo, String clave, Caso caso, byte[] antes) {
        riesgo.setFoto(antes);
        riesgo.setFotoTipo("image/jpeg");
        riesgoRepository.save(riesgo);

        // Las fechas de los pasos se ubican después del registro del riesgo.
        LocalDateTime base = riesgo.getRegistradoEn() != null
                ? riesgo.getRegistradoEn() : LocalDateTime.now().minusDays(3);
        String usuario = riesgo.getReportadoPor() != null ? riesgo.getReportadoPor() : "superadmin";

        if (!"ABIERTO".equals(caso.estado()) && "ABIERTO".equals(riesgo.getEstado())) {
            byte[] tratamiento = leer(clave + "-tratamiento");
            if (tratamiento == null) return;
            tratamientoService.avanzar(riesgo.getId(), "ABIERTO", "EN_TRATAMIENTO",
                    caso.notaTratamiento(), tratamiento, "image/jpeg", usuario,
                    base.plusHours(20), "");
        }
        if ("CERRADO".equals(caso.estado())) {
            byte[] despues = leer(clave + "-despues");
            if (despues == null) return;
            tratamientoService.avanzar(riesgo.getId(), "EN_TRATAMIENTO", "CERRADO",
                    caso.notaCierre(), despues, "image/jpeg", usuario,
                    base.plusDays(2).plusHours(3), "");
        }
    }

    // Descarga las imágenes de demo/imagenes.txt que todavía no estén en demo/imagenes/.
    private void descargarImagenes() {
        if (!Files.exists(LISTA)) {
            return;
        }
        try {
            Files.createDirectories(CARPETA);
            HttpClient cliente = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            List<String> lineas = Files.readAllLines(LISTA);
            for (String linea : lineas) {
                String[] partes = linea.trim().split("\\s+");
                if (partes.length != 2 || partes[0].startsWith("#")) continue;
                Path destino = CARPETA.resolve(partes[0] + ".jpg");
                if (Files.exists(destino)) continue;
                try {
                    HttpResponse<byte[]> respuesta = cliente.send(
                            HttpRequest.newBuilder(URI.create(partes[1]))
                                    .timeout(Duration.ofSeconds(30)).GET().build(),
                            HttpResponse.BodyHandlers.ofByteArray());
                    if (respuesta.statusCode() == 200 && respuesta.body().length > 0) {
                        Files.write(destino, respuesta.body());
                        log.info("Demo: imagen descargada {}", destino);
                    } else {
                        log.warn("Demo: no se pudo descargar {} (HTTP {})", partes[0], respuesta.statusCode());
                    }
                } catch (IOException e) {
                    log.warn("Demo: no se pudo descargar {}: {}", partes[0], e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("Demo: no se pudieron preparar las imágenes: {}", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private byte[] leer(String nombre) {
        Path archivo = CARPETA.resolve(nombre + ".jpg");
        try {
            return Files.exists(archivo) ? Files.readAllBytes(archivo) : null;
        } catch (IOException e) {
            log.warn("Demo: no se pudo leer {}: {}", archivo, e.getMessage());
            return null;
        }
    }

    // "Atrapamiento en prensa hidráulica" → "atrapamiento-en-prensa-hidraulica"
    static String clave(String texto) {
        String sinTildes = Normalizer.normalize(texto == null ? "" : texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinTildes.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
    }
}
