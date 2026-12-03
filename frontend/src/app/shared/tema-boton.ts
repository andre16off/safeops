import { Component, inject } from '@angular/core';
import { TemaService } from '../core/tema.service';

// Botón para cambiar entre tema claro y oscuro.
@Component({
  selector: 'app-tema-boton',
  template: `
    <button
      type="button"
      class="tema"
      [attr.aria-pressed]="tema.tema() === 'oscuro'"
      [attr.aria-label]="tema.tema() === 'oscuro' ? 'Usar tema claro' : 'Usar tema oscuro'"
      [title]="tema.tema() === 'oscuro' ? 'Tema claro' : 'Tema oscuro'"
      (click)="tema.alternar()"
    >
      @if (tema.tema() === 'oscuro') {
        <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4.5" /><path d="M12 2v2.5M12 19.5V22M2 12h2.5M19.5 12H22M4.9 4.9l1.8 1.8M17.3 17.3l1.8 1.8M4.9 19.1l1.8-1.8M17.3 6.7l1.8-1.8" /></svg>
      } @else {
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z" /></svg>
      }
    </button>
  `,
  styles: `
    .tema {
      display: grid;
      place-items: center;
      width: 2rem;
      height: 2rem;
      padding: 0;
      border: 0;
      border-radius: 50%;
      background: transparent;
      color: inherit;
      cursor: pointer;
      opacity: 0.8;
    }

    .tema:hover {
      opacity: 1;
      background: color-mix(in srgb, currentColor 10%, transparent);
    }

    svg {
      width: 1.125rem;
      height: 1.125rem;
      fill: none;
      stroke: currentColor;
      stroke-width: 1.7;
      stroke-linecap: round;
      stroke-linejoin: round;
    }
  `,
})
export class TemaBoton {
  protected readonly tema = inject(TemaService);
}
