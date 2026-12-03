import { Component, computed, inject, input, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Area, ETIQUETA_NIVEL, Nivel, Riesgo } from '../core/models';

// Red de nodos al estilo de TouchDesigner: áreas → riesgos → niveles.
// Cada cable toma el color del nivel del riesgo que conecta.

interface Nodo {
  clave: string;
  tipo: 'area' | 'riesgo' | 'nivel';
  operador: string; // nombre corto del nodo, como en TouchDesigner (area1, riesgo4…)
  texto: string;
  detalle: string;
  x: number;
  y: number;
  ancho: number;
  nivel: Nivel | null;
  ruta: (string | number)[];
  consulta?: Record<string, string>;
  etiqueta: string; // texto para lectores de pantalla
}

interface Cable {
  clave: string;
  desde: string;
  hacia: string;
  d: string;
  nivel: Nivel;
  orden: number;
}

const ALTO_NODO = 46;
const FILA = 68;
const MARGEN_Y = 50;
const MAXIMO_RIESGOS = 12;
const COLUMNAS = { area: 0, riesgo: 380, nivel: 830 };
const ANCHOS = { area: 230, riesgo: 300, nivel: 170 };
const NIVELES: Nivel[] = ['ALTO', 'MEDIO', 'BAJO'];

function recortar(texto: string, maximo: number): string {
  return texto.length > maximo ? texto.slice(0, maximo - 1).trimEnd() + '…' : texto;
}

function curva(x1: number, y1: number, x2: number, y2: number): string {
  const medio = (x2 - x1) * 0.5;
  return `M${x1},${y1} C${x1 + medio},${y1} ${x2 - medio},${y2} ${x2},${y2}`;
}

@Component({
  selector: 'app-red-nodos',
  templateUrl: './red-nodos.html',
  styleUrl: './red-nodos.scss',
})
export class RedNodos {
  private readonly router = inject(Router);

  readonly areas = input.required<Area[]>();
  readonly riesgos = input.required<Riesgo[]>();

  // Nodo bajo el puntero o con el foco: resalta sus cables y apaga el resto.
  protected readonly foco = signal<string | null>(null);

  // Los riesgos más graves, agrupados por área, hasta un máximo para que la red se lea.
  private readonly visibles = computed(() => {
    const producto = (r: Riesgo) => r.probabilidad * r.impacto;
    const elegidos = [...this.riesgos()].sort((a, b) => producto(b) - producto(a)).slice(0, MAXIMO_RIESGOS);
    const ordenArea = new Map(this.areas().map((a, i) => [a.id, i]));
    return elegidos.sort(
      (a, b) => (ordenArea.get(a.area.id) ?? 0) - (ordenArea.get(b.area.id) ?? 0) || producto(b) - producto(a),
    );
  });

  protected readonly ocultos = computed(() => this.riesgos().length - this.visibles().length);

  private readonly modelo = computed(() => {
    const riesgos = this.visibles();
    const nodos: Nodo[] = [];
    const cables: Cable[] = [];
    const filas = Math.max(riesgos.length, this.areas().length, NIVELES.length, 1);
    const alto = MARGEN_Y * 2 + filas * FILA - (FILA - ALTO_NODO);
    const yFila = (i: number) => MARGEN_Y + i * FILA + ALTO_NODO / 2;

    // Riesgos en la columna del medio.
    riesgos.forEach((r, i) => {
      nodos.push({
        clave: `riesgo-${r.id}`,
        tipo: 'riesgo',
        operador: `riesgo${r.id}`,
        texto: recortar(r.peligro, 30),
        detalle: `${r.probabilidad} × ${r.impacto} = ${r.probabilidad * r.impacto}`,
        x: COLUMNAS.riesgo,
        y: yFila(i),
        ancho: ANCHOS.riesgo,
        nivel: r.nivel,
        ruta: ['/riesgos', r.id],
        etiqueta: `Riesgo ${r.peligro}, nivel ${ETIQUETA_NIVEL[r.nivel].toLowerCase()}`,
      });
    });

    // Áreas a la izquierda, centradas frente a sus riesgos; las que no tienen, al final.
    const conRiesgos = this.areas().filter((a) => riesgos.some((r) => r.area.id === a.id));
    const sinRiesgos = this.areas().filter((a) => !riesgos.some((r) => r.area.id === a.id));
    let libre = 0;
    const posiciones = new Map<number, number>();
    for (const a of conRiesgos) {
      const indices = riesgos.flatMap((r, i) => (r.area.id === a.id ? [i] : []));
      const centro = (indices[0] + indices[indices.length - 1]) / 2;
      const fila = Math.max(centro, libre);
      posiciones.set(a.id, fila);
      libre = fila + 1;
    }
    for (const a of sinRiesgos) {
      posiciones.set(a.id, libre++);
    }
    for (const a of this.areas()) {
      const total = this.riesgos().filter((r) => r.area.id === a.id).length;
      nodos.push({
        clave: `area-${a.id}`,
        tipo: 'area',
        operador: `area${a.id}`,
        texto: recortar(a.nombre, 24),
        detalle: `${total} ${total === 1 ? 'riesgo' : 'riesgos'}`,
        x: COLUMNAS.area,
        y: yFila(posiciones.get(a.id) ?? 0),
        ancho: ANCHOS.area,
        nivel: null,
        ruta: ['/areas', a.id, 'riesgos'],
        etiqueta: `Área ${a.nombre}, ${total} ${total === 1 ? 'riesgo' : 'riesgos'}`,
      });
    }

    // Niveles a la derecha, repartidos en la altura de la red.
    const paso = (alto - MARGEN_Y * 2 - ALTO_NODO) / (NIVELES.length - 1 || 1);
    NIVELES.forEach((n, i) => {
      const total = this.riesgos().filter((r) => r.nivel === n).length;
      nodos.push({
        clave: `nivel-${n}`,
        tipo: 'nivel',
        operador: `nivel_${n.toLowerCase()}`,
        texto: ETIQUETA_NIVEL[n],
        detalle: `${total}`,
        x: COLUMNAS.nivel,
        y: MARGEN_Y + ALTO_NODO / 2 + i * paso,
        ancho: ANCHOS.nivel,
        nivel: n,
        ruta: ['/riesgos'],
        consulta: { filtroNivel: n },
        etiqueta: `Nivel ${ETIQUETA_NIVEL[n].toLowerCase()}: ${total} ${total === 1 ? 'riesgo' : 'riesgos'}`,
      });
    });

    const porClave = new Map(nodos.map((n) => [n.clave, n]));
    riesgos.forEach((r, i) => {
      const area = porClave.get(`area-${r.area.id}`);
      const riesgo = porClave.get(`riesgo-${r.id}`)!;
      const nivel = porClave.get(`nivel-${r.nivel}`)!;
      if (area) {
        cables.push({
          clave: `${area.clave}>${riesgo.clave}`,
          desde: area.clave,
          hacia: riesgo.clave,
          d: curva(area.x + area.ancho, area.y, riesgo.x, riesgo.y),
          nivel: r.nivel,
          orden: i,
        });
      }
      cables.push({
        clave: `${riesgo.clave}>${nivel.clave}`,
        desde: riesgo.clave,
        hacia: nivel.clave,
        d: curva(riesgo.x + riesgo.ancho, riesgo.y, nivel.x, nivel.y),
        nivel: r.nivel,
        orden: i + 2,
      });
    });

    return { nodos, cables, alto };
  });

  protected readonly nodos = computed(() => this.modelo().nodos);
  protected readonly cables = computed(() => this.modelo().cables);
  protected readonly alto = computed(() => this.modelo().alto);
  protected readonly altoNodo = ALTO_NODO;
  protected readonly columnas = COLUMNAS;
  protected readonly anchos = ANCHOS;

  // Claves de los nodos en el camino del que tiene el foco: hacia adelante
  // (área → riesgos → niveles) y hacia atrás (nivel → riesgos → áreas).
  private readonly conectados = computed(() => {
    const foco = this.foco();
    if (!foco) return null;
    const recorrer = (siguiente: (c: Cable) => [string, string]) => {
      const vistos = new Set([foco]);
      let cambio = true;
      while (cambio) {
        cambio = false;
        for (const c of this.cables()) {
          const [origen, destino] = siguiente(c);
          if (vistos.has(origen) && !vistos.has(destino)) {
            vistos.add(destino);
            cambio = true;
          }
        }
      }
      return vistos;
    };
    const adelante = recorrer((c) => [c.desde, c.hacia]);
    const atras = recorrer((c) => [c.hacia, c.desde]);
    return new Set([...adelante, ...atras]);
  });

  protected nodoApagado(n: Nodo): boolean {
    const c = this.conectados();
    return !!c && !c.has(n.clave);
  }

  protected cableEncendido(c: Cable): boolean | null {
    const enlazados = this.conectados();
    if (!enlazados) return null;
    return enlazados.has(c.desde) && enlazados.has(c.hacia);
  }

  protected abrir(n: Nodo): void {
    this.router.navigate(n.ruta, n.consulta ? { queryParams: n.consulta } : {});
  }
}
