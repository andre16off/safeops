import { Component, ElementRef, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { AvisosService } from '../../core/avisos.service';
import { mensajeDeControl, mensajeDeError, sinSoloEspacios } from '../../core/errores';
import { ahoraISO } from '../../core/fechas';
import { comprimirImagen } from '../../core/imagen';
import { ETIQUETA_INCIDENTE, Incidente, Riesgo, TipoIncidente, estadoDe } from '../../core/models';
import { RiesgoService } from '../../core/riesgo.service';
import { FotoRiesgo } from '../../shared/foto-riesgo';

// Accidentes y casi accidentes ocurridos por un riesgo.
@Component({
  selector: 'app-incidentes-riesgo',
  imports: [ReactiveFormsModule, DatePipe, FotoRiesgo],
  templateUrl: './incidentes-riesgo.html',
  styleUrl: './incidentes-riesgo.scss',
})
export class IncidentesRiesgo {
  private readonly riesgoService = inject(RiesgoService);
  private readonly avisos = inject(AvisosService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly auth = inject(AuthService);

  readonly riesgo = input.required<Riesgo>();
  readonly version = input(0);
  // Se emite después de registrar, para que la ficha vuelva a leer el riesgo (pudo reabrirse).
  readonly registrado = output<void>();

  protected readonly etiqueta = ETIQUETA_INCIDENTE;
  protected readonly tipos: TipoIncidente[] = ['CASI_ACCIDENTE', 'ACCIDENTE'];
  protected readonly estadoDe = estadoDe;

  protected readonly incidentes = signal<Incidente[]>([]);
  private readonly dialogo = viewChild<ElementRef<HTMLDialogElement>>('dialogo');
  protected readonly abierto = signal(false);
  protected readonly foto = signal<Blob | null>(null);
  protected readonly vistaPrevia = signal<string | null>(null);
  protected readonly enviando = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly ahora = signal(ahoraISO());

  protected readonly formulario = this.fb.group({
    tipo: this.fb.control<TipoIncidente>('CASI_ACCIDENTE'),
    ocurridoEn: ['', Validators.required],
    descripcion: ['', [Validators.required, sinSoloEspacios, Validators.minLength(10), Validators.maxLength(500)]],
  });

  constructor() {
    effect(() => {
      const id = this.riesgo().id;
      this.version();
      this.riesgoService.incidentes(id).subscribe((lista) => this.incidentes.set(lista));
    });
  }

  protected errorDescripcion(): string | null {
    return mensajeDeControl(this.formulario.controls.descripcion, 'La descripción');
  }

  protected abrir(): void {
    this.ahora.set(ahoraISO());
    this.formulario.reset({ tipo: 'CASI_ACCIDENTE', ocurridoEn: this.ahora(), descripcion: '' });
    this.quitarFoto();
    this.error.set(null);
    this.abierto.set(true);
    this.dialogo()?.nativeElement.showModal();
  }

  protected cerrar(): void {
    this.dialogo()?.nativeElement.close();
  }

  protected alCerrar(): void {
    this.quitarFoto();
    this.abierto.set(false);
  }

  protected async elegirFoto(evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0];
    entrada.value = '';
    if (!archivo || !archivo.type.startsWith('image/')) return;
    try {
      const blob = await comprimirImagen(archivo);
      this.quitarFoto();
      this.foto.set(blob);
      this.vistaPrevia.set(URL.createObjectURL(blob));
    } catch {
      this.error.set('No se pudo leer la imagen. Prueba con otra.');
    }
  }

  protected quitarFoto(): void {
    const actual = this.vistaPrevia();
    if (actual) URL.revokeObjectURL(actual);
    this.vistaPrevia.set(null);
    this.foto.set(null);
  }

  protected enviar(): void {
    const valores = this.formulario.getRawValue();
    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }
    if (valores.ocurridoEn > ahoraISO()) {
      this.error.set('La fecha del incidente no puede estar en el futuro.');
      return;
    }
    const reabre = estadoDe(this.riesgo()) === 'CERRADO';
    this.enviando.set(true);
    this.error.set(null);
    this.riesgoService
      .registrarIncidente(this.riesgo().id, valores.tipo, valores.descripcion.trim(), valores.ocurridoEn, this.foto())
      .subscribe({
        next: (incidente) => {
          this.incidentes.update((lista) => [incidente, ...lista]);
          this.enviando.set(false);
          this.cerrar();
          this.avisos.exito(
            `${ETIQUETA_INCIDENTE[incidente.tipo]} registrado.` + (reabre ? ' El riesgo se reabrió.' : ''),
          );
          this.registrado.emit();
        },
        error: (e) => {
          this.error.set(mensajeDeError(e));
          this.enviando.set(false);
        },
      });
  }
}
