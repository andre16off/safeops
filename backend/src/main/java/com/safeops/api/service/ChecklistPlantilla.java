package com.safeops.api.service;

import java.util.List;

// Lista de verificación estándar para inspeccionar un área. Cada pregunta trae
// el riesgo que se crea si la respuesta es "No", con su probabilidad e impacto.
public final class ChecklistPlantilla {

    public record Pregunta(int orden, String pregunta, String peligro, int probabilidad, int impacto) {}

    public static final List<Pregunta> PREGUNTAS = List.of(
            new Pregunta(1, "¿Los pasillos y salidas de emergencia están libres?",
                    "Pasillos o salidas obstruidas", 3, 4),
            new Pregunta(2, "¿El piso está seco, limpio y sin derrames?",
                    "Piso con derrames o húmedo", 3, 3),
            new Pregunta(3, "¿Los extintores están vigentes, señalizados y accesibles?",
                    "Extintores vencidos o inaccesibles", 2, 5),
            new Pregunta(4, "¿Los tableros eléctricos están cerrados y señalizados?",
                    "Tableros eléctricos expuestos", 2, 5),
            new Pregunta(5, "¿El personal usa su equipo de protección personal?",
                    "Personal sin equipo de protección", 3, 4),
            new Pregunta(6, "¿Las máquinas tienen sus guardas de seguridad?",
                    "Máquinas sin guardas de seguridad", 2, 5),
            new Pregunta(7, "¿Los materiales están bien apilados y almacenados?",
                    "Almacenamiento inestable", 3, 3),
            new Pregunta(8, "¿La señalización de seguridad está completa y visible?",
                    "Señalización de seguridad deficiente", 3, 2)
    );

    private ChecklistPlantilla() {
    }
}
