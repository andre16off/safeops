import { Component, ElementRef, computed, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { AvisosService } from '../../core/avisos.service';
import { mensajeDeControl, mensajeDeError, sinSoloEspacios } from '../../core/errores';
import { comprimirImagen } from '../../core/imagen';
import { diaISO, textoPlazo } from '../../core/fechas';
import { ETIQUETA_ESTADO, ESTADOS, Estado, Responsable, Riesgo, Seguimiento, estadoDe } from '../../core/models';
import { UsuarioService } from '../../core/usuario.service';
import { RiesgoService } from '../../core/riesgo.service';
import { FotoRiesgo } from '../../shared/foto-riesgo';

type Accion = 'tratamiento' | 'cierre';

// Lo que pide cada paso del flujo.
const ACCIONES: Record<Accion, { titulo: string; boton: string; foto: string; nota: string; ayuda: string; hecho: string }> = {
  tratamiento: {
    titulo: 'Iniciar tratamiento',
    boton: 'Iniciar tratamiento',
    foto: 'Foto de que ya se está atendiendo',
    nota: 'Qué se está haciendo',
    ayuda: 'Por ejemplo: se colocó señalización y se está secando la zona.',
    hecho: 'Tratamiento iniciado',
  },
  cierre: {
    titulo: 'Cerrar riesgo',
    boton: 'Cerrar riesgo',
    foto: 'Foto de cómo quedó solucionado',
    nota: 'Acción correctiva',
    ayuda: 'Qué se hizo para controlar el riesgo. Queda registrada en la ficha.',
    hecho: 'Riesgo cerrado',
  },
};

// Flujo de tratamiento de un riesgo: Abierto → En tratamiento → Cerrado.
// Cada paso exige una foto de evidencia y una nota, y queda en el historial.
@Component({
  selector: 'app-tratamiento',
  imports: [ReactiveFormsModule, DatePipe, FotoRiesgo],
  templateUrl: './tratamiento.html',
  styleUrl: './tratamiento.scss',
})
export class Tratamiento {
  private readonly riesgoService = inject(RiesgoService);
  private readonly avisos = inject(AvisosService);
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly usuarioService = inject(UsuarioService);
  protected readonly auth = inject(AuthService);

  readonly riesgo = input.required<Riesgo>();
  // Aumenta cuando llega un cambio en vivo de este riesgo: vuelve a leer el historial.
  readonly version = input(0);
  readonly cambio = output<Riesgo>();

  protected readonly estados = ESTADOS;
  protected readonly etiquetaEstado = ETIQUETA_ESTADO;
  protected readonly acciones = ACCIONES;

  protected readonly historial = signal<Seguimiento[]>([]);
  protected readonly cargando = signal(true);

  protected readonly estado = computed(() => estadoDe(this.riesgo()));
  protected readonly indice = computed(() => ESTADOS.indexOf(this.estado()));
  protected readonly siguiente = computed<Accion | null>(() => {
    const estado = this.estado();
    if (estado === 'ABIERTO') return 'tratamiento';
    if (estado === 'EN_TRATAMIENTO') return 'cierre';
    return null;
  });

  // El último paso con foto, para mostrarlo junto a la foto del reporte.
  protected readonly ultimoPaso = computed(() => {
    const conFoto = this.historial().filter((p) => p.tieneFoto);
    return conFoto[conFoto.length - 1] ?? null;
  });

  // ---------- Diálogo del paso ----------
  private readonly dialogo = viewChild<ElementRef<HTMLDialogElement>>('dialogo');
  protected readonly accion = signal<Accion | null>(null);
  protected readonly foto = signal<Blob | null>(null);
  protected readonly vistaPrevia = signal<string | null>(null);
  protected readonly procesandoFoto = signal(false);
  protected readonly faltaFoto = signal(false);
  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly formulario = this.fb.group({
    nota: ['', [Validators.required, sinSoloEspacios, Validators.minLength(10), Validators.maxLength(500)]],
    responsable: [''],
    fechaLimite: [''],
  });

  // Usuarios que pueden ser responsables; se cargan al abrir el diálogo.
  protected readonly responsables = signal<Responsable[]>([]);
  protected readonly hoy = diaISO();
  protected readonly textoPlazo = textoPlazo;

  constructor() {
    effect(() => {
      const id = this.riesgo().id;
      this.version();
      this.riesgoService.historial(id).subscribe({
        next: (pasos) => {
          this.historial.set(pasos);
          this.cargando.set(false);
        },
        error: () => this.cargando.set(false),
      });
    });
  }

  protected titulo(paso: Seguimiento): string {
    if (paso.estadoNuevo === 'CERRADO') return 'Riesgo cerrado';
    if (paso.estadoNuevo === 'ABIERTO') return 'Riesgo reabierto';
    return 'Tratamiento iniciado';
  }

  protected errorAsignacion(campo: 'responsable' | 'fechaLimite'): string | null {
    const control = this.formulario.controls[campo];
    if (!control.errors || !(control.touched || control.dirty)) return null;
    if (control.errors['required']) return campo === 'responsable' ? 'Elige un responsable.' : 'Indica la fecha límite.';
    if (control.errors['pasado']) return 'La fecha límite no puede estar en el pasado.';
    return null;
  }

  protected errorNota(): string | null {
    return mensajeDeControl(this.formulario.controls.nota, 'La nota');
  }

  protected abrir(accion: Accion): void {
    this.accion.set(accion);
    this.formulario.reset();
    const { responsable, fechaLimite } = this.formulario.controls;
    if (accion === 'tratamiento') {
      // Por defecto: quien inicia el tratamiento, con una semana de plazo.
      responsable.setValue(this.auth.usuario() ?? '');
      fechaLimite.setValue(diaISO(7));
      responsable.setValidators(Validators.required);
      fechaLimite.setValidators([
        Validators.required,
        (c) => (c.value && c.value < diaISO() ? { pasado: true } : null),
      ]);
      if (this.responsables().length === 0) {
        this.usuarioService.responsables().subscribe((lista) => this.responsables.set(lista));
      }
    } else {
      responsable.clearValidators();
      fechaLimite.clearValidators();
    }
    responsable.updateValueAndValidity();
    fechaLimite.updateValueAndValidity();
    this.quitarFoto();
    this.faltaFoto.set(false);
    this.error.set(null);
    this.dialogo()?.nativeElement.showModal();
  }

  protected cerrarDialogo(): void {
    this.dialogo()?.nativeElement.close();
  }

  protected alCerrarDialogo(): void {
    this.quitarFoto();
    this.accion.set(null);
  }

  protected async elegirFoto(evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0];
    entrada.value = '';
    if (!archivo) return;
    if (!archivo.type.startsWith('image/')) {
      this.error.set('El archivo elegido no es una imagen.');
      return;
    }
    this.procesandoFoto.set(true);
    this.error.set(null);
    try {
      const blob = await comprimirImagen(archivo);
      this.quitarFoto();
      this.foto.set(blob);
      this.vistaPrevia.set(URL.createObjectURL(blob));
      this.faltaFoto.set(false);
    } catch {
      this.error.set('No se pudo leer la imagen. Prueba con otra.');
    } finally {
      this.procesandoFoto.set(false);
    }
  }

  protected quitarFoto(): void {
    const actual = this.vistaPrevia();
    if (actual) URL.revokeObjectURL(actual);
    this.vistaPrevia.set(null);
    this.foto.set(null);
  }

  protected enviar(): void {
    const accion = this.accion();
    const foto = this.foto();
    this.faltaFoto.set(!foto);
    if (!accion || this.formulario.invalid || !foto) {
      this.formulario.markAllAsTouched();
      return;
    }

    const id = this.riesgo().id;
    const valores = this.formulario.getRawValue();
    const nota = valores.nota.trim();
    const peticion =
      accion === 'tratamiento'
        ? this.riesgoService.iniciarTratamiento(id, nota, foto, valores.responsable, valores.fechaLimite)
        : this.riesgoService.cerrar(id, nota, foto);

    this.enviando.set(true);
    this.error.set(null);
    peticion.subscribe({
      next: (riesgo) => {
        this.enviando.set(false);
        this.cerrarDialogo();
        this.avisos.exito(`${ACCIONES[accion].hecho}: «${riesgo.peligro}».`);
        this.cambio.emit(riesgo);
      },
      error: (e) => {
        this.error.set(mensajeDeError(e));
        this.enviando.set(false);
      },
    });
  }

  protected pasoHecho(e: Estado): boolean {
    return ESTADOS.indexOf(e) < this.indice();
  }
}
