# Llena la API desplegada con areas y riesgos de ejemplo.
# Uso: powershell -ExecutionPolicy Bypass -File .\poblar-demo.ps1
# Pide la contrasena del administrador (no se guarda ni se muestra).

$base = "https://safeops-owti.onrender.com"

function Llamar($metodo, $ruta, $token, $cuerpo) {
    $p = @{ Method = $metodo; Uri = "$base$ruta"; UseBasicParsing = $true; TimeoutSec = 120 }
    if ($token) { $p["Headers"] = @{ Authorization = "Bearer $token" } }
    if ($null -ne $cuerpo) {
        $p["ContentType"] = "application/json; charset=utf-8"
        $p["Body"] = [Text.Encoding]::UTF8.GetBytes(($cuerpo | ConvertTo-Json -Compress))
    }
    $r = Invoke-WebRequest @p
    return ($r.Content | ConvertFrom-Json)
}

$usuario = Read-Host "Usuario ADMIN (Enter = superadmin)"
if (-not $usuario) { $usuario = "superadmin" }
$s = Read-Host "Contrasena de $usuario" -AsSecureString
$clave = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($s))

Write-Host "Conectando (si el servidor estaba dormido puede tardar hasta 1 minuto)..."
$token = (Llamar POST "/api/auth/login" $null @{ nombreUsuario = $usuario; password = $clave }).token
if (-not $token) { Write-Host "No se pudo iniciar sesion." -ForegroundColor Red; exit 1 }

$existentes = @(Llamar GET "/api/areas" $token $null)
if ($existentes.Count -gt 0) {
    Write-Host "Ya hay $($existentes.Count) area(s) registradas; no se agrega nada para no duplicar." -ForegroundColor Yellow
    exit 0
}

$datos = @(
    @{ nombre = "Almacén de despacho"; ubicacion = "Nave 1, muelle de carga"; riesgos = @(
        @{ peligro = "Piso mojado"; descripcion = "Charcos en el pasillo del muelle por la limpieza y la lluvia; riesgo de caída del personal."; probabilidad = 3; impacto = 5 },
        @{ peligro = "Caída de objetos"; descripcion = "Cajas apiladas a más de 3 metros sin malla de contención en los estantes."; probabilidad = 4; impacto = 4 },
        @{ peligro = "Piso resbaladizo"; descripcion = "Rampa de acceso al muelle sin superficie antideslizante."; probabilidad = 3; impacto = 3 }
    ) },
    @{ nombre = "Planta de producción"; ubicacion = "Nave 2, línea de prensado"; riesgos = @(
        @{ peligro = "Atrapamiento en prensa hidráulica"; descripcion = "La prensa opera sin guarda fija ni cortina de luz en la zona de carga."; probabilidad = 3; impacto = 5 },
        @{ peligro = "Ruido continuo de maquinaria"; descripcion = "Niveles de ruido sostenidos sobre el límite permitido durante todo el turno."; probabilidad = 4; impacto = 3 },
        @{ peligro = "Proyección de partículas"; descripcion = "El corte y esmerilado proyectan virutas metálicas hacia el operario."; probabilidad = 3; impacto = 4 }
    ) },
    @{ nombre = "Taller de mantenimiento"; ubicacion = "Edificio anexo, segundo nivel"; riesgos = @(
        @{ peligro = "Trabajo en altura sin arnés"; descripcion = "Reparaciones en la estructura del techo sin línea de vida ni arnés."; probabilidad = 2; impacto = 5 },
        @{ peligro = "Contacto eléctrico en tableros"; descripcion = "Tableros con cables expuestos y sin bloqueo ni etiquetado durante el mantenimiento."; probabilidad = 2; impacto = 5 },
        @{ peligro = "Derrame de aceite lubricante"; descripcion = "Goteo de aceite bajo la máquina sin bandeja ni kit antiderrame."; probabilidad = 3; impacto = 2 }
    ) }
)

foreach ($a in $datos) {
    $area = Llamar POST "/api/areas" $token @{ nombre = $a.nombre; ubicacion = $a.ubicacion }
    Write-Host "Area creada: $($a.nombre)" -ForegroundColor Green
    foreach ($r in $a.riesgos) {
        $nuevo = Llamar POST "/api/areas/$($area.id)/riesgos" $token $r
        Write-Host ("   Riesgo: {0} (nivel {1})" -f $r.peligro, $nuevo.nivel)
    }
}
Write-Host "`nListo. Recarga https://safeops-web.vercel.app" -ForegroundColor Green
