import { Component, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../core/auth.service';
import { AvisosService } from '../../core/avisos.service';
import { EnVivoService } from '../../core/en-vivo.service';
import { mensajeDeError } from '../../core/errores';
import { diasHasta, textoPlazo } from '../../core/fechas';
import { AccionPreventiva, Riesgo, estadoDe } from '../../core/models';
import { RiesgoService } from '../../core/riesgo.service';
import { NivelInsignia } from '../../shared/nivel-insignia';

// Lo que tiene asignado el usuario: tratamientos y acciones preventivas pendientes,
// ordenados por fecha límite.
@Component({
  selector: 'app-mis-tareas',
  imports: [RouterLink, DatePipe, NivelInsignia],
  templateUrl: './mis-tareas.html',
  styleUrl: './mis-tareas.scss',
})
export class MisTareas {
  private readonly riesgoService = inject(RiesgoService);
  private readonly avisos = inject(AvisosService);
  protected readonly auth = inject(AuthService);

  private readonly riesgos = signal<Riesgo[]>([]);
  protected readonly preventivas = signal<AccionPreventiva[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly completando = signal<number | null>(null);
  protected readonly textoPlazo = textoPlazo;

  // Tratamientos asignados, del plazo más próximo (o vencido) al más lejano.
  protected readonly tratamientos = computed(() =>
    this.riesgos()
      .filter((r) => r.responsable === this.auth.usuario() && estadoDe(r) === 'EN_TRATAMIENTO')
      .sort((a, b) => (a.fechaLimite ?? '9999').localeCompare(b.fechaLimite ?? '9999')),
  );

  protected readonly vencidas = computed(
    () =>
      this.tratamientos().filter((r) => r.vencido).length + this.preventivas().filter((p) => p.vencida).length,
  );
  protected readonly total = computed(() => this.tratamientos().length + this.preventivas().length);

  constructor() {
    this.cargar();
    inject(EnVivoService).eventos.pipe(takeUntilDestroyed()).subscribe(() => this.cargar());
  }

  private cargar(): void {
    forkJoin({ riesgos: this.riesgoService.listar(), preventivas: this.riesgoService.misPreventivas() }).subscribe({
      next: ({ riesgos, preventivas }) => {
        this.riesgos.set(riesgos);
        this.preventivas.set(preventivas);
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.cargando.set(false);
      },
    });
  }

  protected urgencia(fecha: string | null | undefined): 'vencida' | 'pronto' | 'normal' {
    if (!fecha) return 'normal';
    const dias = diasHasta(fecha);
    if (dias < 0) return 'vencida';
    if (dias <= 2) return 'pronto';
    return 'normal';
  }

  protected completar(accion: AccionPreventiva): void {
    this.completando.set(accion.id);
    this.riesgoService.completarPreventiva(accion.id).subscribe({
      next: () => {
        this.preventivas.update((lista) => lista.filter((p) => p.id !== accion.id));
        this.completando.set(null);
        this.avisos.exito('Acción preventiva completada.');
      },
      error: (e) => {
        this.avisos.error(mensajeDeError(e));
        this.completando.set(null);
      },
    });
  }
}
