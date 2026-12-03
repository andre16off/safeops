import { Component, DestroyRef, ElementRef, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { Router } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AlertasService } from '../core/alertas.service';
import { EnVivoService } from '../core/en-vivo.service';
import { Alerta } from '../core/models';

const REVISION_MS = 60_000;

// Campanita de alertas con el número de no leídas y un panel desplegable.
@Component({
  selector: 'app-campanita',
  imports: [DatePipe],
  host: { '(document:click)': 'alClicFuera($event)', '(document:keydown.escape)': 'abierto.set(false)' },
  template: `
    <button
      type="button"
      class="campana"
      [class.campana--con]="alertas.noLeidas() > 0"
      [attr.aria-expanded]="abierto()"
      aria-controls="panel-alertas"
      [attr.aria-label]="alertas.noLeidas() > 0 ? alertas.noLeidas() + ' alertas sin leer' : 'Alertas'"
      (click)="alternar()"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z" />
        <path d="M10 20.5a2.2 2.2 0 0 0 4 0" />
      </svg>
      @if (alertas.noLeidas() > 0) {
        <span class="campana__numero">{{ alertas.noLeidas() > 9 ? '9+' : alertas.noLeidas() }}</span>
      }
    </button>

    @if (abierto()) {
      <div class="panel-alertas" id="panel-alertas" role="dialog" aria-label="Alertas">
        <div class="panel-alertas__cabeza">
          <strong>Alertas</strong>
          @if (alertas.noLeidas() > 0) {
            <button type="button" class="panel-alertas__todas" (click)="alertas.marcarTodas()">Marcar todas como leídas</button>
          }
        </div>
        @if (alertas.alertas().length === 0) {
          <p class="panel-alertas__vacio">No tienes alertas.</p>
        } @else {
          <ul>
            @for (a of alertas.alertas(); track a.id) {
              <li>
                <button type="button" class="alerta" [class.alerta--nueva]="!a.leida" (click)="abrir(a)">
                  <span class="alerta__icono" [class]="'alerta__icono alerta__icono--' + a.tipo.toLowerCase()" aria-hidden="true"></span>
                  <span class="alerta__texto">
                    <span>{{ a.mensaje }}</span>
                    <span class="alerta__fecha">{{ a.fecha | date: "d 'de' MMM, HH:mm" }}</span>
                  </span>
                </button>
              </li>
            }
          </ul>
        }
      </div>
    }
  `,
  styleUrl: './campanita.scss',
})
export class Campanita {
  protected readonly alertas = inject(AlertasService);
  private readonly router = inject(Router);
  private readonly elemento = inject(ElementRef<HTMLElement>);
  protected readonly abierto = signal(false);

  constructor() {
    this.alertas.cargar();
    // Vuelve a consultar cuando llega una alerta en vivo y, por los plazos, cada minuto.
    inject(EnVivoService).alertas.pipe(takeUntilDestroyed()).subscribe(() => this.alertas.cargar());
    const intervalo = setInterval(() => this.alertas.cargar(), REVISION_MS);
    inject(DestroyRef).onDestroy(() => {
      clearInterval(intervalo);
      this.alertas.limpiar();
    });
  }

  protected alternar(): void {
    this.abierto.update((v) => !v);
    if (this.abierto()) this.alertas.cargar();
  }

  protected abrir(alerta: Alerta): void {
    this.alertas.marcarLeida(alerta);
    this.abierto.set(false);
    if (alerta.riesgoId) this.router.navigate(['/riesgos', alerta.riesgoId]);
    else if (alerta.tipo === 'INSPECCION') this.router.navigate(['/inspecciones']);
  }

  protected alClicFuera(evento: MouseEvent): void {
    if (this.abierto() && !this.elemento.nativeElement.contains(evento.target as Node)) {
      this.abierto.set(false);
    }
  }
}
