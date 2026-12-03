import { ETIQUETA_ESTADO, ETIQUETA_NIVEL, Riesgo, estadoDe } from './models';

// Encierra cada valor entre comillas para que comas y saltos de línea no rompan las columnas.
function celda(valor: string | number | null | undefined): string {
  const texto = valor === null || valor === undefined ? '' : String(valor);
  return `"${texto.replace(/"/g, '""')}"`;
}

function fecha(valor: string | null | undefined): string {
  if (!valor) return '';
  const d = new Date(valor);
  if (Number.isNaN(d.getTime())) return valor;
  const dos = (n: number) => String(n).padStart(2, '0');
  return `${dos(d.getDate())}/${dos(d.getMonth() + 1)}/${d.getFullYear()} ${dos(d.getHours())}:${dos(d.getMinutes())}`;
}

// Descarga los riesgos como CSV. La marca BOM inicial hace que Excel lea bien las tildes.
export function exportarRiesgosCsv(riesgos: Riesgo[], nombreArchivo: string): void {
  const encabezados = [
    'ID', 'Peligro', 'Descripción', 'Área', 'Ubicación', 'Probabilidad', 'Impacto',
    'Probabilidad × impacto', 'Nivel', 'Estado', 'Acción correctiva', 'Reportado por', 'Fecha de registro',
  ];
  const filas = riesgos.map((r) => [
    r.id, r.peligro, r.descripcion, r.area.nombre, r.area.ubicacion, r.probabilidad, r.impacto,
    r.probabilidad * r.impacto, ETIQUETA_NIVEL[r.nivel], ETIQUETA_ESTADO[estadoDe(r)],
    r.accionCorrectiva, r.reportadoPor, fecha(r.registradoEn),
  ]);
  const contenido = [encabezados, ...filas].map((fila) => fila.map(celda).join(',')).join('\r\n');

  const archivo = new Blob(['﻿' + contenido], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(archivo);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombreArchivo;
  enlace.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
