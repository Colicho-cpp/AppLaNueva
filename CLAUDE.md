# La Nueva — Registro de ventas de la panadería

## Qué es
App Android para una tablet del mostrador (un solo dispositivo, sin internet). Reemplaza el cuaderno
donde se anotaba cada venta y si fue por transferencia ("mp"). Además guarda todo para un futuro modelo
de predicción de ventas (evitar pérdidas por sobrantes).

La panadería abre de lunes a sábado; cierra de 13 a 16:30. Se hacen 100–160 ventas por día.

## Stack técnico
- Kotlin + Jetpack Compose + Material 3, MVVM (Screen → ViewModel → Repository → DAO), Hilt, Room,
  Navigation Compose con rutas tipadas. Mismas versiones que la app personal (AGP 9.4.1, Kotlin 2.4.21).
- minSdk 33 (Android 13) · targetSdk 37.
- Sin librerías de imágenes: las fotos se decodifican con `ImageDecoder` y se cachean en `PhotoStore`.

## Comandos (Windows, desde la raíz)
- Compilar: `.\gradlew.bat assembleDebug`
- Instalar en la tablet conectada: `.\gradlew.bat installDebug`
- Tests: `.\gradlew.bat testDebugUnitTest`

Antes de dar una tarea por terminada: **debe compilar y deben pasar los tests**.

## Estructura
```
app/src/main/java/com/tomas/lanueva/
├── data/
│   ├── catalog/  # Categorías, productos, historial de precios
│   ├── sales/    # Cajas, ventas, líneas; SaleDraft (venta en pantalla) y CashStats (cierre)
│   ├── photo/    # PhotoStore: importar, guardar y cargar fotos
│   └── backup/   # Exportar respaldo .zip (base SQLite + fotos)
├── di/           # Módulos de Hilt
├── ui/
│   ├── sale/     # Pantalla principal de venta
│   ├── cash/     # Ventas del día, resumen de caja, historial
│   ├── catalog/  # Categorías y productos
│   ├── components/
│   ├── navigation/
│   └── theme/
└── util/         # Formatos ($ 4.500, 250 g, fechas)
```

## Convenciones
- Código en inglés; textos visibles en español, en `strings.xml`.
- Montos en **pesos enteros** (`Long`), sin centavos. Formato `$ 4.500`.
- Productos por peso: cantidad en **gramos** (`Long`), precio **por kilo**. Importe = gramos × precio / 1000, redondeado.
- Fechas con `java.time`: `LocalDate` (epoch day) para días, `Instant` (epoch ms) para momentos. `Clock` inyectado.
- Repositorios como interfaces con implementación Room (`RoomXxxRepository`).
- ViewModels con id de ruta: assisted injection + `hiltViewModel(creationCallback = …)`.
- Íconos como vector drawables en `res/drawable/` (sin `material-icons-extended`).

## Decisiones tomadas
- [2026-12-18] Los productos son **opcionales** en una venta: lo único obligatorio es el monto.
- [2026-12-18] Los productos calculan el monto, nunca al revés. Mientras no se toca el teclado, el monto es la
  suma de los productos; si se escribe un número, manda lo escrito y se guarda `itemsTotal` aparte (la
  diferencia queda registrada). `Sale.amountTyped` dice de dónde salió el monto.
- [2026-12-18] Tocar Efectivo o MP **guarda la venta** y limpia la pantalla. "Deshacer" (en el aviso) borra la
  venta recién guardada y devuelve sus datos a la pantalla. Un `Mutex` evita guardar dos veces con doble toque.
- [2026-12-18] Las ventas no se borran después: se **corrigen** (monto/medio, marca `editedAt`) o se **anulan**
  (`annulledAt`, no suman y se pueden restaurar).
- [2026-12-18] Cada línea de venta copia nombre, tipo y precio del momento (`sale_items`).
- [2026-12-18] Historial de precios en `product_prices`: se agrega una fila solo si el precio cambia.
- [2026-12-18] Categorías y productos no se borran: se **archivan** (ventas y precios viejos siguen apuntando a algo).
- [2026-12-18] **Una caja por día**. Abrir caja con la de hoy cerrada la reabre. El turno (mañana/tarde) sale de
  la hora de la venta: antes de las 15:00 es mañana. Si queda abierta una caja de otro día se avisa con un cartel.
- [2026-12-18] Cierre: total, efectivo, transferencias, cantidad, ticket promedio, turnos, y comparación contra
  la caja anterior y contra el mismo día de la semana pasada.
- [2026-12-18] Control de transferencias: tilde opcional en cada venta MP de la lista del día (`transferChecked`).
- [2026-12-18] Fotos: cámara del sistema (`TakePicture` + `FileProvider`, sin permiso de cámara) o selector de
  fotos; se guardan cuadradas de 384 px en `filesDir/photos`. Sin foto se muestran iniciales.
- [2026-12-18] Respaldo: `.zip` con la base SQLite tal cual (sirve directo para análisis de datos) y las fotos.
- [2026-12-18] La pantalla de venta se adapta: horizontal (teclado a la izquierda, productos a la derecha) o
  vertical. Android 16+ ignora el bloqueo de orientación en tablets, así que no se fija.

## Pendiente (próximos pasos)
- Producción y sobrantes por día, y marcar productos **agotados** con la hora (sin marca = no se agotó).
- Importar respaldo.
- Más estadísticas (por producto, por hora) y, con meses de datos, el modelo de predicción.

## Git
- Repositorio en GitHub. Commits en español, en imperativo, **sin líneas de coautoría de Claude**.
- Nunca commitear `local.properties`, `build/`, `.gradle/`, keystores.
