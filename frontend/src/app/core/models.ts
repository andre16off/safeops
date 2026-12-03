export type Rol = 'ADMIN' | 'USER' | 'GUEST';
export type Nivel = 'BAJO' | 'MEDIO' | 'ALTO';
export type Estado = 'ABIERTO' | 'EN_TRATAMIENTO' | 'CERRADO';

export interface Area {
  id: number;
  nombre: string;
  ubicacion: string;
}

export type AreaDatos = Omit<Area, 'id'>;

export interface Riesgo {
  id: number;
  peligro: string;
  descripcion: string;
  probabilidad: number;
  impacto: number;
  nivel: Nivel;
  area: Area;
  tieneFoto?: boolean;
  reportadoPor?: string | null;
  registradoEn?: string | null;
  estado?: Estado;
  accionCorrectiva?: string | null;
  responsable?: string | null;
  fechaLimite?: string | null;
  vencido?: boolean;
}

export type RiesgoDatos = Pick<Riesgo, 'peligro' | 'descripcion' | 'probabilidad' | 'impacto' | 'estado' | 'accionCorrectiva'>;

// Un paso del tratamiento: cambio de estado con su nota y su foto de evidencia.
export interface Seguimiento {
  id: number;
  estadoAnterior: Estado;
  estadoNuevo: Estado;
  nota: string;
  usuario: string | null;
  fecha: string | null;
  tieneFoto: boolean;
}

export interface Alerta {
  id: number;
  tipo: 'ASIGNADO' | 'POR_VENCER' | 'VENCIDO' | 'RIESGO_ALTO' | 'INCIDENTE' | 'INSPECCION' | 'PREVENTIVA';
  mensaje: string;
  riesgoId: number | null;
  fecha: string;
  leida: boolean;
}

export type TipoIncidente = 'ACCIDENTE' | 'CASI_ACCIDENTE';

export const ETIQUETA_INCIDENTE: Record<TipoIncidente, string> = {
  ACCIDENTE: 'Accidente',
  CASI_ACCIDENTE: 'Casi accidente',
};

export interface Incidente {
  id: number;
  tipo: TipoIncidente;
  descripcion: string;
  ocurridoEn: string;
  registradoEn: string | null;
  reportadoPor: string | null;
  tieneFoto: boolean;
  riesgoId: number;
  riesgoPeligro: string;
  areaNombre: string | null;
}

export interface AccionPreventiva {
  id: number;
  descripcion: string;
  responsable: string | null;
  fechaLimite: string | null;
  completada: boolean;
  completadaEn: string | null;
  creadaPor: string | null;
  vencida: boolean;
  riesgoId: number;
  riesgoPeligro: string;
}

export type RespuestaChecklist = 'SI' | 'NO' | 'NA';

export interface PreguntaChecklist {
  orden: number;
  pregunta: string;
  peligro: string;
  probabilidad: number;
  impacto: number;
}

export interface ItemInspeccion {
  id: number;
  orden: number;
  pregunta: string;
  respuesta: RespuestaChecklist;
  comentario: string | null;
  riesgoId: number | null;
  riesgoNuevo: boolean;
}

export interface Inspeccion {
  id: number;
  area: Area;
  inspector: string | null;
  fecha: string;
  observaciones: string | null;
  items: ItemInspeccion[];
  hallazgos: number;
  cumplimiento: number;
}

export interface Responsable {
  nombreUsuario: string;
  rol: Rol;
}

export interface Usuario {
  id: number;
  nombreUsuario: string;
  rol: Rol;
}

export interface Sesion {
  token: string;
  nombreUsuario: string;
  rol: Rol;
}

export const NIVELES: Nivel[] = ['BAJO', 'MEDIO', 'ALTO'];

export const ETIQUETA_NIVEL: Record<Nivel, string> = {
  BAJO: 'Bajo',
  MEDIO: 'Medio',
  ALTO: 'Alto',
};

// Seguimiento del riesgo, en el orden en que avanza.
export const ESTADOS: Estado[] = ['ABIERTO', 'EN_TRATAMIENTO', 'CERRADO'];

export const ETIQUETA_ESTADO: Record<Estado, string> = {
  ABIERTO: 'Abierto',
  EN_TRATAMIENTO: 'En tratamiento',
  CERRADO: 'Cerrado',
};

export const ORDEN_ESTADO: Record<Estado, number> = { ABIERTO: 1, EN_TRATAMIENTO: 2, CERRADO: 3 };

// Los riesgos guardados antes de existir el estado se tratan como abiertos.
export function estadoDe(riesgo: Riesgo): Estado {
  return riesgo.estado ?? 'ABIERTO';
}

export const ETIQUETA_ROL: Record<Rol, string> = {
  ADMIN: 'Administrador',
  USER: 'Usuario',
  GUEST: 'Invitado',
};

// Orden de menor a mayor gravedad, para ordenar tablas.
export const ORDEN_NIVEL: Record<Nivel, number> = { BAJO: 1, MEDIO: 2, ALTO: 3 };

// Misma regla que aplica la API: probabilidad × impacto.
export function calcularNivel(probabilidad: number, impacto: number): Nivel {
  const resultado = probabilidad * impacto;
  if (resultado <= 5) return 'BAJO';
  if (resultado <= 12) return 'MEDIO';
  return 'ALTO';
}
