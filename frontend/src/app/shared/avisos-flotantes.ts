import { Component, inject } from '@angular/core';
import { AvisosService } from '../core/avisos.service';

// Muestra las notificaciones de AvisosService en una esquina de la pantalla.
@Component({
  selector: 'app-avisos-flotantes',
  template: `
    <div class="flotantes" aria-live="polite">
      @for (aviso of avisos.avisos(); track aviso.id) {
        <div class="flotante" [class]="'flotante--' + aviso.tipo" [attr.role]="aviso.tipo === 'exito' ? 'status' : 'alert'">
          <span class="flotante__marca" aria-hidden="true">{{ aviso.tipo === 'exito' ? '✓' : '!' }}</span>
          <span class="flotante__texto">{{ aviso.texto }}</span>
          <button type="button" class="flotante__cerrar" aria-label="Cerrar aviso" (click)="avisos.cerrar(aviso.id)">×</button>
        </div>
      }
    </div>
  `,
  styles: `
    .flotantes {
      position: fixed;
      right: 1rem;
      bottom: 1rem;
      z-index: 20;
      display: grid;
      gap: 0.5rem;
      width: min(24rem, calc(100vw - 2rem));
    }

    // Notificación al estilo de macOS: vidrio, esquinas redondas y sombra suave.
    .flotante {
      display: grid;
      grid-template-columns: auto 1fr auto;
      align-items: center;
      gap: 0.75rem;
      padding: 0.75rem 0.625rem 0.75rem 0.875rem;
      background: var(--vidrio);
      backdrop-filter: saturate(180%) blur(24px);
      -webkit-backdrop-filter: saturate(180%) blur(24px);
      color: var(--tinta);
      border: 1px solid color-mix(in srgb, var(--regla) 70%, transparent);
      border-radius: 1rem;
      box-shadow: var(--sombra);
      font-size: 0.9375rem;
      font-weight: 500;
      animation: entrar 260ms cubic-bezier(0.2, 0.9, 0.3, 1);
    }

    .flotante__marca {
      display: grid;
      place-items: center;
      width: 1.75rem;
      height: 1.75rem;
      border-radius: 50%;
      background: var(--bajo);
      color: #fff;
      font-weight: 700;
      font-size: 0.875rem;
    }

    .flotante--error .flotante__marca,
    .flotante--alerta .flotante__marca {
      background: var(--alto);
    }

    .flotante__cerrar {
      width: 1.75rem;
      height: 1.75rem;
      border: 0;
      border-radius: 50%;
      background: transparent;
      color: var(--acero);
      font-size: 1.125rem;
      line-height: 1;
      cursor: pointer;
    }

    .flotante__cerrar:hover {
      background: var(--regla-suave);
      color: var(--tinta);
    }

    @keyframes entrar {
      from {
        opacity: 0;
        transform: translateY(0.75rem) scale(0.98);
      }
    }
  `,
})
export class AvisosFlotantes {
  protected readonly avisos = inject(AvisosService);
}
