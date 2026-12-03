import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { environment } from '../../environments/environment';
import { Alerta } from './models';

// Alertas del usuario (la campanita). El estado se comparte en toda la app.
@Injectable({ providedIn: 'root' })
export class AlertasService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/alertas`;

  readonly alertas = signal<Alerta[]>([]);
  readonly noLeidas = computed(() => this.alertas().filter((a) => !a.leida).length);

  cargar(): void {
    this.http.get<Alerta[]>(this.url).subscribe({
      next: (alertas) => this.alertas.set(alertas),
      error: () => {
        // Sin conexión o sesión vencida: se mantiene la lista anterior.
      },
    });
  }

  marcarLeida(alerta: Alerta): void {
    if (alerta.leida) return;
    this.alertas.update((lista) => lista.map((a) => (a.id === alerta.id ? { ...a, leida: true } : a)));
    this.http.post<void>(`${this.url}/${alerta.id}/leida`, {}).subscribe({ error: () => this.cargar() });
  }

  marcarTodas(): void {
    this.alertas.update((lista) => lista.map((a) => ({ ...a, leida: true })));
    this.http.post<void>(`${this.url}/leidas`, {}).subscribe({ error: () => this.cargar() });
  }

  limpiar(): void {
    this.alertas.set([]);
  }
}
