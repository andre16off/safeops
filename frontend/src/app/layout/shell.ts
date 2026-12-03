import { Component, DestroyRef, computed, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { AvisosService } from '../core/avisos.service';
import { EnVivoService } from '../core/en-vivo.service';
import { ETIQUETA_NIVEL, ETIQUETA_ROL } from '../core/models';
import { Campanita } from '../shared/campanita';
import { TemaBoton } from '../shared/tema-boton';

// Estructura común de las vistas con sesión: cabecera, navegación y contenido.
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, TemaBoton, Campanita],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);
  protected readonly vivo = inject(EnVivoService);
  private readonly avisos = inject(AvisosService);

  constructor() {
    // Con la sesión iniciada, la app queda conectada en vivo con la API.
    this.vivo.conectar();
    inject(DestroyRef).onDestroy(() => this.vivo.desconectar());

    // Aviso cuando otra persona reporta un riesgo.
    this.vivo.eventos.pipe(takeUntilDestroyed()).subscribe(({ tipo, riesgo }) => {
      if (tipo !== 'riesgo-creado' || !riesgo || riesgo.reportadoPor === this.auth.usuario()) return;
      const texto = `Nuevo riesgo ${ETIQUETA_NIVEL[riesgo.nivel].toLowerCase()} en ${riesgo.area.nombre}: ${riesgo.peligro}.`;
      if (riesgo.nivel === 'ALTO') this.avisos.alerta(texto);
      else this.avisos.exito(texto);
    });
  }

  protected readonly rol = computed(() => {
    const rol = this.auth.rol();
    return rol ? ETIQUETA_ROL[rol] : '';
  });

  protected cerrarSesion(): void {
    this.vivo.desconectar();
    this.auth.cerrarSesion();
    this.router.navigate(['/login']);
  }
}
