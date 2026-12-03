import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Responsable, Usuario } from './models';

// Administración de usuarios (solo ADMIN).
@Injectable({ providedIn: 'root' })
export class UsuarioService {
  private readonly http = inject(HttpClient);
  private readonly url = `${environment.apiUrl}/usuarios`;

  listar(): Observable<Usuario[]> {
    return this.http.get<Usuario[]>(this.url);
  }

  // Usuarios que pueden ser responsables de un tratamiento (ADMIN y USER).
  responsables(): Observable<Responsable[]> {
    return this.http.get<Responsable[]>(`${this.url}/responsables`);
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
