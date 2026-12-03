import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Inspeccion, PreguntaChecklist, RespuestaChecklist } from './models';

export interface RespuestaInspeccion {
  orden: number;
  respuesta: RespuestaChecklist;
  comentario: string | null;
}

// Inspecciones con lista de verificación.
@Injectable({ providedIn: 'root' })
export class InspeccionService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.apiUrl;

  plantilla(): Observable<PreguntaChecklist[]> {
    return this.http.get<PreguntaChecklist[]>(`${this.url}/inspecciones/plantilla`);
  }

  listar(): Observable<Inspeccion[]> {
    return this.http.get<Inspeccion[]>(`${this.url}/inspecciones`);
  }

  obtener(id: number): Observable<Inspeccion> {
    return this.http.get<Inspeccion>(`${this.url}/inspecciones/${id}`);
  }

  // Las respuestas van como JSON en la parte "datos"; cada foto como "foto-N".
  registrar(
    areaId: number,
    respuestas: RespuestaInspeccion[],
    observaciones: string | null,
    fotos: Map<number, Blob>,
  ): Observable<Inspeccion> {
    const datos = new FormData();
    datos.append('datos', new Blob([JSON.stringify({ observaciones, respuestas })], { type: 'application/json' }));
    for (const [orden, foto] of fotos) {
      datos.append(`foto-${orden}`, foto, `hallazgo-${orden}.jpg`);
    }
    return this.http.post<Inspeccion>(`${this.url}/areas/${areaId}/inspecciones`, datos);
  }
}
