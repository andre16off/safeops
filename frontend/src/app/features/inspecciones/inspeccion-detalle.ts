import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { mensajeDeError } from '../../core/errores';
import { InspeccionService } from '../../core/inspeccion.service';
import { Inspeccion } from '../../core/models';

// Resultado de una inspección, con enlaces a los riesgos que generó.
@Component({
  selector: 'app-inspeccion-detalle',
  imports: [RouterLink, DatePipe],
  templateUrl: './inspeccion-detalle.html',
  styleUrl: './inspecciones.scss',
})
export class InspeccionDetalle {
  private readonly servicio = inject(InspeccionService);

  readonly id = input.required<string>();

  protected readonly inspeccion = signal<Inspeccion | null>(null);
  protected readonly error = signal<string | null>(null);

  protected readonly textoRespuesta = { SI: 'Sí', NO: 'No', NA: 'No aplica' } as const;

  constructor() {
    effect(() => {
      this.servicio.obtener(Number(this.id())).subscribe({
        next: (i) => this.inspeccion.set(i),
        error: (e) => this.error.set(mensajeDeError(e)),
      });
    });
  }

  protected nivelCumplimiento(i: Inspeccion): 'bajo' | 'medio' | 'alto' {
    if (i.cumplimiento >= 85) return 'bajo';
    if (i.cumplimiento >= 60) return 'medio';
    return 'alto';
  }
}
