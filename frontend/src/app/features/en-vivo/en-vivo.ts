import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { EnVivoService, EventoVivo } from '../../core/en-vivo.service';
import { mensajeDeError } from '../../core/errores';
import { ETIQUETA_NIVEL, Riesgo } from '../../core/models';
import { RiesgoService } from '../../core/riesgo.service';
import { FotoRiesgo } from '../../shared/foto-riesgo';

interface Reporte {
  riesgo: Riesgo;
  nuevo: boolean;
  versionFoto: number;
}

const MAXIMO_REPORTES = 12;

// Ordena del más reciente al más antiguo (los registros antiguos no tienen fecha: se ordenan por id).
function masReciente(a: Riesgo, b: Riesgo): number {
  const fa = a.registradoEn ? Date.parse(a.registradoEn) : 0;
  const fb = b.registradoEn ? Date.parse(b.registradoEn) : 0;
  return fb - fa || b.id - a.id;
}

// Monitor para la pantalla grande: muestra los reportes al instante,
// y alerta los de nivel alto.
@Component({
  selector: 'app-en-vivo',
  imports: [RouterLink, FotoRiesgo],
  templateUrl: './en-vivo.html',
  styleUrl: './en-vivo.scss',
})
export class EnVivo {
  private readonly riesgoService = inject(RiesgoService);
  protected readonly vivo = inject(EnVivoService);
  protected readonly auth = inject(AuthService);

  protected readonly etiquetaNivel = ETIQUETA_NIVEL;
  protected readonly reportes = signal<Reporte[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly alerta = signal<Riesgo | null>(null);
  protected readonly sonido = signal(false);
  protected readonly recibidos = signal(0);

  protected readonly estadoTexto = computed(() => {
    switch (this.vivo.estado()) {
      case 'conectado':
        return 'Conectado en vivo';
      case 'conectando':
        return 'Conectando…';
      default:
        return 'Sin conexión';
    }
  });

  private audio: AudioContext | null = null;

  constructor() {
    this.riesgoService.listar().subscribe({
      next: (riesgos) => {
        const recientes = [...riesgos].sort(masReciente).slice(0, MAXIMO_REPORTES);
        this.reportes.set(recientes.map((riesgo) => ({ riesgo, nuevo: false, versionFoto: 0 })));
        this.cargando.set(false);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.cargando.set(false);
      },
    });

    this.vivo.eventos.pipe(takeUntilDestroyed()).subscribe((evento) => this.recibir(evento));
    inject(DestroyRef).onDestroy(() => void this.audio?.close());
  }

  private recibir(evento: EventoVivo): void {
    const { tipo, riesgo, id } = evento;

    if (tipo === 'riesgo-eliminado') {
      this.reportes.update((lista) => lista.filter((r) => r.riesgo.id !== id));
      return;
    }
    if (!riesgo) return;

    if (tipo === 'riesgo-creado') {
      this.recibidos.update((n) => n + 1);
      this.reportes.update((lista) =>
        [{ riesgo, nuevo: true, versionFoto: 0 }, ...lista.filter((r) => r.riesgo.id !== id)].slice(0, MAXIMO_REPORTES),
      );
      if (riesgo.nivel === 'ALTO') {
        this.alerta.set(riesgo);
        this.pitar();
      }
      return;
    }

    // Actualización o foto nueva: se reemplaza la ficha sin moverla de lugar.
    this.reportes.update((lista) =>
      lista.map((r) =>
        r.riesgo.id === id
          ? { ...r, riesgo, versionFoto: tipo === 'riesgo-foto' ? r.versionFoto + 1 : r.versionFoto }
          : r,
      ),
    );
  }

  protected alternarSonido(): void {
    const activar = !this.sonido();
    this.sonido.set(activar);
    if (activar) {
      this.audio ??= new AudioContext();
      void this.audio.resume();
      this.pitar(true);
    }
  }

  // Dos tonos cortos, solo si el sonido está activado.
  private pitar(forzar = false): void {
    if (!this.audio || (!this.sonido() && !forzar)) return;
    const ahora = this.audio.currentTime;
    [0, 0.22].forEach((retraso) => {
      const osc = this.audio!.createOscillator();
      const volumen = this.audio!.createGain();
      osc.type = 'square';
      osc.frequency.value = 880;
      volumen.gain.setValueAtTime(0.08, ahora + retraso);
      volumen.gain.exponentialRampToValueAtTime(0.0001, ahora + retraso + 0.18);
      osc.connect(volumen).connect(this.audio!.destination);
      osc.start(ahora + retraso);
      osc.stop(ahora + retraso + 0.2);
    });
  }

  protected hora(riesgo: Riesgo): string | null {
    if (!riesgo.registradoEn) return null;
    return new Date(riesgo.registradoEn).toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit', hourCycle: 'h23' });
  }
}
