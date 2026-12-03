import { Component, effect, inject, input, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AuthService } from '../../core/auth.service';
import { AvisosService } from '../../core/avisos.service';
import { mensajeDeError, sinSoloEspacios } from '../../core/errores';
import { diaISO, textoPlazo } from '../../core/fechas';
import { AccionPreventiva, Responsable, Riesgo } from '../../core/models';
import { RiesgoService } from '../../core/riesgo.service';
import { UsuarioService } from '../../core/usuario.service';

// Acciones preventivas de un riesgo: qué hacer para que no vuelva a pasar.
@Component({
  selector: 'app-preventivas',
  imports: [ReactiveFormsModule, DatePipe],
  templateUrl: './preventivas.html',
  styleUrl: './preventivas.scss',
})
export class Preventivas {
  private readonly riesgoService = inject(RiesgoService);
  private readonly usuarioService = inject(UsuarioService);
  private readonly avisos = inject(AvisosService);
  private readonly fb = inject(NonNullableFormBuilder);
  protected readonly auth = inject(AuthService);

  readonly riesgo = input.required<Riesgo>();
  readonly version = input(0);

  protected readonly acciones = signal<AccionPreventiva[]>([]);
  protected readonly responsables = signal<Responsable[]>([]);
  protected readonly agregando = signal(false);
  protected readonly enviando = signal(false);
  protected readonly completando = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly hoy = diaISO();
  protected readonly textoPlazo = textoPlazo;

  protected readonly formulario = this.fb.group({
    descripcion: ['', [Validators.required, sinSoloEspacios, Validators.minLength(5), Validators.maxLength(300)]],
    responsable: ['', Validators.required],
    fechaLimite: ['', Validators.required],
  });

  constructor() {
    effect(() => {
      const id = this.riesgo().id;
      this.version();
      this.riesgoService.preventivas(id).subscribe((lista) => this.acciones.set(lista));
    });
  }

  protected abrir(): void {
    this.formulario.reset({ descripcion: '', responsable: this.auth.usuario() ?? '', fechaLimite: diaISO(14) });
    this.error.set(null);
    this.agregando.set(true);
    if (this.responsables().length === 0) {
      this.usuarioService.responsables().subscribe((lista) => this.responsables.set(lista));
    }
  }

  protected guardar(): void {
    const valores = this.formulario.getRawValue();
    if (this.formulario.invalid || valores.fechaLimite < this.hoy) {
      this.formulario.markAllAsTouched();
      this.error.set(
        valores.fechaLimite && valores.fechaLimite < this.hoy
          ? 'La fecha límite no puede estar en el pasado.'
          : 'Describe la acción (al menos 5 caracteres), elige un responsable y una fecha.',
      );
      return;
    }
    this.enviando.set(true);
    this.error.set(null);
    this.riesgoService
      .crearPreventiva(this.riesgo().id, { ...valores, descripcion: valores.descripcion.trim() })
      .subscribe({
        next: (accion) => {
          this.acciones.update((lista) => [...lista, accion]);
          this.agregando.set(false);
          this.enviando.set(false);
          this.avisos.exito('Acción preventiva agregada.');
        },
        error: (e) => {
          this.error.set(mensajeDeError(e));
          this.enviando.set(false);
        },
      });
  }

  protected completar(accion: AccionPreventiva): void {
    this.completando.set(accion.id);
    this.riesgoService.completarPreventiva(accion.id).subscribe({
      next: (hecha) => {
        this.acciones.update((lista) => lista.map((a) => (a.id === hecha.id ? hecha : a)));
        this.completando.set(null);
        this.avisos.exito('Acción preventiva completada.');
      },
      error: (e) => {
        this.avisos.error(mensajeDeError(e));
        this.completando.set(null);
      },
    });
  }
}
