import { Component, computed, input } from '@angular/core';
import { ETIQUETA_ESTADO, Estado } from '../core/models';

// Estado de seguimiento de un riesgo, como la casilla marcada de un formato.
@Component({
  selector: 'app-estado-marca',
  template: `<span class="estado" [class]="'estado estado--' + clase()">{{ etiqueta() }}</span>`,
})
export class EstadoMarca {
  readonly estado = input.required<Estado>();
  protected readonly etiqueta = computed(() => ETIQUETA_ESTADO[this.estado()]);
  protected readonly clase = computed(() => this.estado().toLowerCase().replace('_', '-'));
}
