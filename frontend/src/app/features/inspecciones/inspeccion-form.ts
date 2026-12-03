import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AreaService } from '../../core/area.service';
import { AvisosService } from '../../core/avisos.service';
import { mensajeDeError } from '../../core/errores';
import { comprimirImagen } from '../../core/imagen';
import { InspeccionService } from '../../core/inspeccion.service';
import { Area, PreguntaChecklist, RespuestaChecklist, calcularNivel, ETIQUETA_NIVEL } from '../../core/models';

interface Respuesta {
  valor: RespuestaChecklist | null;
  comentario: string;
  foto: Blob | null;
  vistaPrevia: string | null;
}

// Inspección de un área con la lista de verificación.
@Component({
  selector: 'app-inspeccion-form',
  imports: [RouterLink],
  templateUrl: './inspeccion-form.html',
  styleUrl: './inspecciones.scss',
})
export class InspeccionForm {
  private readonly servicio = inject(InspeccionService);
  private readonly areaService = inject(AreaService);
  private readonly avisos = inject(AvisosService);
  private readonly router = inject(Router);

  protected readonly opciones: { valor: RespuestaChecklist; texto: string }[] = [
    { valor: 'SI', texto: 'Sí' },
    { valor: 'NO', texto: 'No' },
    { valor: 'NA', texto: 'No aplica' },
  ];

  protected readonly areas = signal<Area[]>([]);
  protected readonly preguntas = signal<PreguntaChecklist[]>([]);
  protected readonly areaId = signal<number | null>(null);
  protected readonly respuestas = signal<Record<number, Respuesta>>({});
  protected readonly observaciones = signal('');
  protected readonly enviando = signal(false);
  protected readonly intentado = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly respondidas = computed(
    () => Object.values(this.respuestas()).filter((r) => r.valor !== null).length,
  );
  protected readonly hallazgos = computed(
    () => Object.values(this.respuestas()).filter((r) => r.valor === 'NO').length,
  );
  protected readonly completa = computed(
    () => this.areaId() !== null && this.preguntas().length > 0 && this.respondidas() === this.preguntas().length,
  );

  constructor() {
    this.areaService.listar().subscribe((areas) => this.areas.set(areas));
    this.servicio.plantilla().subscribe({
      next: (preguntas) => {
        this.preguntas.set(preguntas);
        const vacias: Record<number, Respuesta> = {};
        for (const p of preguntas) vacias[p.orden] = { valor: null, comentario: '', foto: null, vistaPrevia: null };
        this.respuestas.set(vacias);
      },
      error: (e) => this.error.set(mensajeDeError(e)),
    });
    inject(DestroyRef).onDestroy(() => {
      for (const r of Object.values(this.respuestas())) if (r.vistaPrevia) URL.revokeObjectURL(r.vistaPrevia);
    });
  }

  protected nivel(p: PreguntaChecklist): string {
    return ETIQUETA_NIVEL[calcularNivel(p.probabilidad, p.impacto)].toLowerCase();
  }

  private actualizar(orden: number, cambio: Partial<Respuesta>): void {
    this.respuestas.update((todas) => ({ ...todas, [orden]: { ...todas[orden], ...cambio } }));
  }

  protected responder(orden: number, valor: RespuestaChecklist): void {
    this.actualizar(orden, { valor });
  }

  protected comentar(orden: number, comentario: string): void {
    this.actualizar(orden, { comentario });
  }

  protected async elegirFoto(orden: number, evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0];
    entrada.value = '';
    if (!archivo || !archivo.type.startsWith('image/')) return;
    try {
      const foto = await comprimirImagen(archivo);
      const anterior = this.respuestas()[orden]?.vistaPrevia;
      if (anterior) URL.revokeObjectURL(anterior);
      this.actualizar(orden, { foto, vistaPrevia: URL.createObjectURL(foto) });
    } catch {
      this.error.set('No se pudo leer la imagen. Prueba con otra.');
    }
  }

  protected guardar(): void {
    this.intentado.set(true);
    const areaId = this.areaId();
    if (!this.completa() || areaId === null) {
      this.error.set(areaId === null ? 'Elige el área que inspeccionaste.' : 'Responde todas las preguntas.');
      return;
    }
    const fotos = new Map<number, Blob>();
    const respuestas = this.preguntas().map((p) => {
      const r = this.respuestas()[p.orden];
      if (r.valor === 'NO' && r.foto) fotos.set(p.orden, r.foto);
      return { orden: p.orden, respuesta: r.valor!, comentario: r.comentario.trim() || null };
    });

    this.enviando.set(true);
    this.error.set(null);
    this.servicio.registrar(areaId, respuestas, this.observaciones().trim() || null, fotos).subscribe({
      next: (inspeccion) => {
        const nuevos = inspeccion.items.filter((i) => i.riesgoNuevo).length;
        this.avisos.exito(
          nuevos === 0
            ? 'Inspección guardada.'
            : `Inspección guardada. Se ${nuevos === 1 ? 'creó 1 riesgo' : `crearon ${nuevos} riesgos`}.`,
        );
        this.router.navigate(['/inspecciones', inspeccion.id]);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.enviando.set(false);
      },
    });
  }
}
