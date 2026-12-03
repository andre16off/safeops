import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { mensajeDeError } from '../../core/errores';
import { InspeccionService } from '../../core/inspeccion.service';
import { Inspeccion } from '../../core/models';

// Inspecciones realizadas, de la más reciente a la más antigua.
@Component({
  selector: 'app-inspecciones-lista',
  imports: [RouterLink, DatePipe],
  templateUrl: './inspecciones-lista.html',
  styleUrl: './inspecciones.scss',
})
export class InspeccionesLista {
  private readonly servicio = inject(InspeccionService);
  protected readonly auth = inject(AuthService);

  protected readonly inspecciones = signal<Inspeccion[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.servicio.listar().subscribe({
      next: (lista) => {
        this.inspecciones.set(lista);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.cargando.set(false);
      },
    });
  }

  protected nivelCumplimiento(i: Inspeccion): 'bajo' | 'medio' | 'alto' {
    // El color va al revés que el riesgo: mucho cumplimiento es verde.
    if (i.cumplimiento >= 85) return 'bajo';
    if (i.cumplimiento >= 60) return 'medio';
    return 'alto';
  }
}
