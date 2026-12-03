// Fechas locales en el formato que espera la API.

function dos(n: number): string {
  return String(n).padStart(2, '0');
}

// Hoy más (o menos) unos días, como AAAA-MM-DD.
export function diaISO(dias = 0): string {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`;
}

// Ahora, como AAAA-MM-DDTHH:MM (para <input type="datetime-local">).
export function ahoraISO(): string {
  const d = new Date();
  return `${diaISO()}T${dos(d.getHours())}:${dos(d.getMinutes())}`;
}

// Días que faltan para una fecha AAAA-MM-DD (negativo si ya pasó).
export function diasHasta(fecha: string): number {
  const [a, m, d] = fecha.split('-').map(Number);
  const limite = new Date(a, m - 1, d);
  const hoy = new Date();
  hoy.setHours(0, 0, 0, 0);
  return Math.round((limite.getTime() - hoy.getTime()) / 86_400_000);
}

// "Vence hoy", "Vence en 3 días", "Venció hace 2 días"
export function textoPlazo(fecha: string): string {
  const dias = diasHasta(fecha);
  if (dias === 0) return 'Vence hoy';
  if (dias === 1) return 'Vence mañana';
  if (dias > 1) return `Vence en ${dias} días`;
  if (dias === -1) return 'Venció ayer';
  return `Venció hace ${-dias} días`;
}
