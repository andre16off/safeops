import { Injectable, inject, signal } from '@angular/core';
import { Subject } from 'rxjs';
import { environment } from '../../environments/environment';
import { AuthService } from './auth.service';
import { Riesgo } from './models';

export type TipoEvento = 'riesgo-creado' | 'riesgo-actualizado' | 'riesgo-foto' | 'riesgo-eliminado';

export interface EventoVivo {
  tipo: TipoEvento;
  riesgo?: Riesgo;
  id: number;
}

export type EstadoConexion = 'desconectado' | 'conectando' | 'conectado';

const ESPERA_RECONEXION_MS = 3000;

// Conexión en vivo con la API (Server-Sent Events).
// Se usa fetch en lugar de EventSource porque EventSource no permite enviar
// el encabezado Authorization con el token JWT.
@Injectable({ providedIn: 'root' })
export class EnVivoService {
  private readonly auth = inject(AuthService);
  private control: AbortController | null = null;

  readonly estado = signal<EstadoConexion>('desconectado');
  readonly eventos = new Subject<EventoVivo>();
  // Avisa que llegó una alerta nueva para alguien: la campanita vuelve a consultar.
  readonly alertas = new Subject<void>();

  conectar(): void {
    if (this.control) return;
    this.control = new AbortController();
    void this.mantenerConexion(this.control.signal);
  }

  desconectar(): void {
    this.control?.abort();
    this.control = null;
    this.estado.set('desconectado');
  }

  // Abre la conexión y, si se corta, vuelve a intentarlo cada 3 segundos.
  private async mantenerConexion(senal: AbortSignal): Promise<void> {
    while (!senal.aborted) {
      const token = this.auth.token();
      if (!token) break;

      try {
        this.estado.set('conectando');
        const respuesta = await fetch(`${environment.apiUrl}/eventos`, {
          headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
          cache: 'no-store',
          signal: senal,
        });
        if (respuesta.status === 401) {
          this.auth.cerrarSesion();
          break;
        }
        if (!respuesta.ok || !respuesta.body) {
          throw new Error(`Estado ${respuesta.status}`);
        }
        this.estado.set('conectado');
        await this.leer(respuesta.body);
      } catch {
        if (senal.aborted) break;
      }

      if (senal.aborted) break;
      this.estado.set('conectando');
      await new Promise((listo) => setTimeout(listo, ESPERA_RECONEXION_MS));
    }
    if (this.control?.signal === senal) this.control = null;
    if (senal.aborted || !this.auth.token()) this.estado.set('desconectado');
  }

  // Lee el flujo de texto y separa los eventos (bloques separados por una línea en blanco).
  private async leer(cuerpo: ReadableStream<Uint8Array>): Promise<void> {
    const lector = cuerpo.getReader();
    const decodificador = new TextDecoder();
    let pendiente = '';
    while (true) {
      const { value, done } = await lector.read();
      if (done) return;
      pendiente += decodificador.decode(value, { stream: true }).replace(/\r\n/g, '\n');
      let corte: number;
      while ((corte = pendiente.indexOf('\n\n')) >= 0) {
        this.procesar(pendiente.slice(0, corte));
        pendiente = pendiente.slice(corte + 2);
      }
    }
  }

  private procesar(bloque: string): void {
    let nombre = '';
    const datos: string[] = [];
    for (const linea of bloque.split('\n')) {
      if (linea.startsWith('event:')) nombre = linea.slice(6).trim();
      else if (linea.startsWith('data:')) datos.push(linea.slice(5).replace(/^ /, ''));
    }
    if (nombre === 'alerta') {
      this.alertas.next();
      return;
    }
    if (!nombre.startsWith('riesgo-') || datos.length === 0) return;

    try {
      const contenido = JSON.parse(datos.join('\n'));
      const tipo = nombre as TipoEvento;
      if (tipo === 'riesgo-eliminado') {
        this.eventos.next({ tipo, id: Number(contenido.id) });
      } else {
        const riesgo = contenido as Riesgo;
        this.eventos.next({ tipo, riesgo, id: riesgo.id });
      }
    } catch {
      // Evento con formato inesperado: se ignora.
    }
  }
}
