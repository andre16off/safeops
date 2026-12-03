import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { AccionPreventiva, Incidente, Nivel, Riesgo, RiesgoDatos, Seguimiento, TipoIncidente } from './models';

@Injectable({ providedIn: 'root' })
export class RiesgoService {
  private readonly http = inject(HttpClient);
  private readonly url = environment.apiUrl;

  listar(): Observable<Riesgo[]> {
    return this.http.get<Riesgo[]>(`${this.url}/riesgos`);
  }

  listarPorArea(areaId: number): Observable<Riesgo[]> {
    return this.http.get<Riesgo[]>(`${this.url}/areas/${areaId}/riesgos`);
  }

  // Consulta JPQL de la API: riesgos de un nivel.
  listarPorNivel(nivel: Nivel): Observable<Riesgo[]> {
    return this.http.get<Riesgo[]>(`${this.url}/riesgos/nivel/${nivel}`);
  }

  // Consulta JPQL de la API: riesgos con impacto igual o superior al indicado.
  listarPorImpactoMinimo(impacto: number): Observable<Riesgo[]> {
    return this.http.get<Riesgo[]>(`${this.url}/riesgos/impacto-minimo/${impacto}`);
  }

  obtener(id: number): Observable<Riesgo> {
    return this.http.get<Riesgo>(`${this.url}/riesgos/${id}`);
  }

  registrar(areaId: number, datos: RiesgoDatos): Observable<Riesgo> {
    return this.http.post<Riesgo>(`${this.url}/areas/${areaId}/riesgos`, datos);
  }

  actualizar(id: number, datos: RiesgoDatos): Observable<Riesgo> {
    return this.http.put<Riesgo>(`${this.url}/riesgos/${id}`, datos);
  }

  subirFoto(id: number, foto: Blob): Observable<Riesgo> {
    const datos = new FormData();
    datos.append('foto', foto, 'evidencia.jpg');
    return this.http.post<Riesgo>(`${this.url}/riesgos/${id}/foto`, datos);
  }

  obtenerFoto(id: number): Observable<Blob> {
    return this.http.get(`${this.url}/riesgos/${id}/foto`, { responseType: 'blob' });
  }

  eliminar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/riesgos/${id}`);
  }

  // ---------- Tratamiento ----------

  historial(id: number): Observable<Seguimiento[]> {
    return this.http.get<Seguimiento[]>(`${this.url}/riesgos/${id}/seguimientos`);
  }

  // Abierto → En tratamiento, con la nota, la foto, el responsable y la fecha límite (AAAA-MM-DD).
  iniciarTratamiento(id: number, nota: string, foto: Blob, responsable: string, fechaLimite: string): Observable<Riesgo> {
    const datos = this.paso(nota, foto);
    datos.append('responsable', responsable);
    datos.append('fechaLimite', fechaLimite);
    return this.http.post<Riesgo>(`${this.url}/riesgos/${id}/tratamiento`, datos);
  }

  // En tratamiento → Cerrado; la nota queda como acción correctiva.
  cerrar(id: number, nota: string, foto: Blob): Observable<Riesgo> {
    return this.http.post<Riesgo>(`${this.url}/riesgos/${id}/cierre`, this.paso(nota, foto));
  }

  obtenerFotoSeguimiento(id: number): Observable<Blob> {
    return this.http.get(`${this.url}/seguimientos/${id}/foto`, { responseType: 'blob' });
  }

  private paso(nota: string, foto: Blob): FormData {
    const datos = new FormData();
    datos.append('nota', nota);
    datos.append('foto', foto, 'evidencia.jpg');
    return datos;
  }

  // ---------- Incidentes ----------

  incidentes(id: number): Observable<Incidente[]> {
    return this.http.get<Incidente[]>(`${this.url}/riesgos/${id}/incidentes`);
  }

  todosLosIncidentes(): Observable<Incidente[]> {
    return this.http.get<Incidente[]>(`${this.url}/incidentes`);
  }

  // ocurridoEn con formato AAAA-MM-DDTHH:MM; la foto es opcional.
  registrarIncidente(id: number, tipo: TipoIncidente, descripcion: string, ocurridoEn: string, foto: Blob | null): Observable<Incidente> {
    const datos = new FormData();
    datos.append('tipo', tipo);
    datos.append('descripcion', descripcion);
    datos.append('ocurridoEn', ocurridoEn);
    if (foto) datos.append('foto', foto, 'incidente.jpg');
    return this.http.post<Incidente>(`${this.url}/riesgos/${id}/incidentes`, datos);
  }

  obtenerFotoIncidente(id: number): Observable<Blob> {
    return this.http.get(`${this.url}/incidentes/${id}/foto`, { responseType: 'blob' });
  }

  // ---------- Acciones preventivas ----------

  preventivas(id: number): Observable<AccionPreventiva[]> {
    return this.http.get<AccionPreventiva[]>(`${this.url}/riesgos/${id}/preventivas`);
  }

  crearPreventiva(id: number, datos: { descripcion: string; responsable: string; fechaLimite: string }): Observable<AccionPreventiva> {
    return this.http.post<AccionPreventiva>(`${this.url}/riesgos/${id}/preventivas`, datos);
  }

  completarPreventiva(id: number): Observable<AccionPreventiva> {
    return this.http.post<AccionPreventiva>(`${this.url}/preventivas/${id}/completar`, {});
  }

  misPreventivas(): Observable<AccionPreventiva[]> {
    return this.http.get<AccionPreventiva[]>(`${this.url}/preventivas/mias`);
  }
}
