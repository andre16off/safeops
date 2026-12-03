const LADO_MAXIMO = 1280;

// Reduce la imagen a 1280 px de lado como máximo y la convierte a JPEG,
// para que la foto de evidencia pese poco al subirla.
export async function comprimirImagen(archivo: File): Promise<Blob> {
  const imagen = await createImageBitmap(archivo);
  const escala = Math.min(1, LADO_MAXIMO / Math.max(imagen.width, imagen.height));
  const lienzo = document.createElement('canvas');
  lienzo.width = Math.round(imagen.width * escala);
  lienzo.height = Math.round(imagen.height * escala);
  lienzo.getContext('2d')?.drawImage(imagen, 0, 0, lienzo.width, lienzo.height);
  imagen.close();
  return new Promise((listo, fallo) =>
    lienzo.toBlob((blob) => (blob ? listo(blob) : fallo(new Error('No se pudo procesar la imagen'))), 'image/jpeg', 0.8),
  );
}
