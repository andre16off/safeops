import { Component, DestroyRef, effect, inject, input, signal } from '@angular/core';
import { RiesgoService } from '../core/riesgo.service';

// Muestra la foto de evidencia de un riesgo o de un paso de su tratamiento. La descarga con HttpClient
// (para que lleve el token) y la muestra desde una URL temporal del navegador.
@Component({
  selector: 'app-foto-riesgo',
  template: `
    @if (url(); as src) {
      <img [src]="src" [alt]="alt()" />
    } @else if (cargando()) {
      <span class="foto__estado" role="status">Cargando foto…</span>
    }
  `,
  styles: `
    :host {
      display: block;
    }

    img {
      display: block;
      width: 100%;
      height: 100%;
      object-fit: cover;
    }

    .foto__estado {
      display: grid;
      place-items: center;
      height: 100%;
      min-height: 4rem;
      color: var(--acero);
      font-size: 0.8125rem;
    }
  `,
})
export class FotoRiesgo {
  private readonly riesgoService = inject(RiesgoService);

  readonly riesgoId = input<number>();
  // Foto de un paso del historial de tratamiento, en lugar de la del riesgo.
  readonly seguimientoId = input<number>();
  // Foto de un incidente.
  readonly incidenteId = input<number>();
  // Cambiar este valor vuelve a descargar la foto (por ejemplo, cuando llega una nueva).
  readonly version = input(0);
  readonly alt = input('Foto de evidencia del riesgo');

  protected readonly url = signal<string | null>(null);
  protected readonly cargando = signal(false);

  constructor() {
    effect((alLimpiar) => {
      const riesgoId = this.riesgoId();
      const seguimientoId = this.seguimientoId();
      const incidenteId = this.incidenteId();
      this.version();
      if (riesgoId === undefined && seguimientoId === undefined && incidenteId === undefined) return;
      this.cargando.set(true);
      const peticion =
        incidenteId !== undefined
          ? this.riesgoService.obtenerFotoIncidente(incidenteId)
          : seguimientoId !== undefined
            ? this.riesgoService.obtenerFotoSeguimiento(seguimientoId)
            : this.riesgoService.obtenerFoto(riesgoId!);
      const suscripcion = peticion.subscribe({
        next: (blob) => {
          this.liberar();
          this.url.set(URL.createObjectURL(blob));
          this.cargando.set(false);
        },
        error: () => this.cargando.set(false),
      });
      alLimpiar(() => suscripcion.unsubscribe());
    });
    inject(DestroyRef).onDestroy(() => this.liberar());
  }

  private liberar(): void {
    const actual = this.url();
    if (actual) URL.revokeObjectURL(actual);
    this.url.set(null);
  }
}
