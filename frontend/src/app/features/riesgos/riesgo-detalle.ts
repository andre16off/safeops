import { Component, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { AvisosService } from '../../core/avisos.service';
import { mensajeDeError } from '../../core/errores';
import { ETIQUETA_NIVEL, Riesgo, estadoDe } from '../../core/models';
import { RiesgoService } from '../../core/riesgo.service';
import { EstadoMarca } from '../../shared/estado-marca';
import { MatrizRiesgo } from '../../shared/matriz-riesgo';
import { EnVivoService } from '../../core/en-vivo.service';
import { IncidentesRiesgo } from './incidentes-riesgo';
import { Preventivas } from './preventivas';
import { Tratamiento } from './tratamiento';

// Detalle de un riesgo, con su ubicación en la matriz.
@Component({
  selector: 'app-riesgo-detalle',
  imports: [RouterLink, DatePipe, MatrizRiesgo, EstadoMarca, Tratamiento, Preventivas, IncidentesRiesgo],
  templateUrl: './riesgo-detalle.html',
  styleUrl: './riesgo-detalle.scss',
})
export class RiesgoDetalle {
  private readonly riesgoService = inject(RiesgoService);
  private readonly router = inject(Router);
  private readonly avisos = inject(AvisosService);
  protected readonly auth = inject(AuthService);

  readonly id = input.required<string>();

  protected readonly etiquetaNivel = ETIQUETA_NIVEL;
  protected readonly estadoDe = estadoDe;
  protected readonly hoy = new Date();

  protected readonly riesgo = signal<Riesgo | null>(null);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly confirmando = signal(false);
  protected readonly eliminando = signal(false);
  // Aumenta cuando llega un cambio en vivo de este riesgo.
  protected readonly version = signal(0);

  constructor() {
    // Si otra persona avanza el tratamiento, la ficha se actualiza sola.
    inject(EnVivoService)
      .eventos.pipe(takeUntilDestroyed())
      .subscribe(({ tipo, riesgo, id }) => {
        const actual = this.riesgo();
        if (!actual || (riesgo?.id ?? id) !== actual.id || tipo === 'riesgo-eliminado') return;
        if (riesgo) this.riesgo.set(riesgo);
        this.version.update((n) => n + 1);
      });

    effect(() => {
      const id = Number(this.id());
      this.cargando.set(true);
      this.error.set(null);
      this.riesgoService.obtener(id).subscribe({
        next: (riesgo) => {
          this.riesgo.set(riesgo);
          this.cargando.set(false);
        },
        error: (e) => {
          this.riesgo.set(null);
          this.error.set(mensajeDeError(e));
          this.cargando.set(false);
        },
      });
    });
  }

  // Vuelve a leer el riesgo (por ejemplo, si un incidente lo reabrió).
  protected recargar(): void {
    const actual = this.riesgo();
    if (!actual) return;
    this.riesgoService.obtener(actual.id).subscribe((riesgo) => {
      this.riesgo.set(riesgo);
      this.version.update((n) => n + 1);
    });
  }

  // Abre el diálogo de impresión del navegador; desde ahí también se guarda como PDF.
  protected imprimir(): void {
    window.print();
  }

  protected eliminar(riesgo: Riesgo): void {
    this.eliminando.set(true);
    this.error.set(null);
    this.riesgoService.eliminar(riesgo.id).subscribe({
      next: () => {
        this.avisos.exito(`Riesgo «${riesgo.peligro}» eliminado.`);
        this.router.navigate(['/areas', riesgo.area.id, 'riesgos']);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.confirmando.set(false);
        this.eliminando.set(false);
      },
    });
  }
}
