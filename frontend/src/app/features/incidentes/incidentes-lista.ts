import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EnVivoService } from '../../core/en-vivo.service';
import { mensajeDeError } from '../../core/errores';
import { ETIQUETA_INCIDENTE, Incidente, TipoIncidente } from '../../core/models';
import { RiesgoService } from '../../core/riesgo.service';
import { FotoRiesgo } from '../../shared/foto-riesgo';

// Todos los incidentes, del más reciente al más antiguo.
@Component({
  selector: 'app-incidentes-lista',
  imports: [RouterLink, DatePipe, FotoRiesgo],
  templateUrl: './incidentes-lista.html',
  styleUrl: './incidentes-lista.scss',
})
export class IncidentesLista {
  private readonly riesgoService = inject(RiesgoService);

  protected readonly etiqueta = ETIQUETA_INCIDENTE;
  protected readonly incidentes = signal<Incidente[]>([]);
  protected readonly filtro = signal<TipoIncidente | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  protected readonly visibles = computed(() => {
    const f = this.filtro();
    return f ? this.incidentes().filter((i) => i.tipo === f) : this.incidentes();
  });
  protected readonly accidentes = computed(() => this.incidentes().filter((i) => i.tipo === 'ACCIDENTE').length);
  protected readonly casi = computed(() => this.incidentes().filter((i) => i.tipo === 'CASI_ACCIDENTE').length);

  // Días desde el último accidente, como el letrero de las plantas.
  protected readonly diasSinAccidentes = computed(() => {
    const ultimo = this.incidentes().find((i) => i.tipo === 'ACCIDENTE');
    if (!ultimo) return null;
    const ms = Date.now() - new Date(ultimo.ocurridoEn).getTime();
    return Math.max(0, Math.floor(ms / 86_400_000));
  });

  constructor() {
    this.cargar();
    inject(EnVivoService).eventos.pipe(takeUntilDestroyed()).subscribe(() => this.cargar());
  }

  private cargar(): void {
    this.riesgoService.todosLosIncidentes().subscribe({
      next: (lista) => {
        this.incidentes.set(lista);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.cargando.set(false);
      },
    });
  }
}
