# MiContabilidad

App de contabilidad personal en Kotlin Multiplatform + Compose Multiplatform (Android, escritorio JVM e iOS).
Registra ingresos/gastos (fijos o variables, puntuales o mensuales), permite cambiar el importe desde una fecha
y muestra el desglose mensual por categoría. Más detalle en `README.md`.

## Módulos y dependencias

```
androidApp / desktopApp / (iOS) → puntos de entrada
composeApp                      → ViewModels + UiState, UI Compose, DI (Koin)
core:assistant                  → asistente con LLM local: herramientas, propuestas, bucle de conversación
core:assistant-litert           → motor LiteRT-LM y descarga del modelo (solo Android y escritorio)
core:data                       → SQLDelight, repositorios, drivers por plataforma
core:domain                     → modelos, reglas, interfaces de repositorio, casos de uso
```

Las dependencias solo apuntan hacia el dominio. Nunca importes `composeApp` ni `core:data` desde `core:domain`,
ni `composeApp` desde `core:data`. `core:assistant` depende solo de `core:domain`; `core:assistant-litert` solo de `core:assistant` y lo usan `androidApp` y `desktopApp`.

## Reglas de código

- `core:domain` es Kotlin común sin UI, SQLDelight ni APIs de plataforma; solo usa coroutines (`Flow`) y kotlinx-datetime. Para la fecha actual se inyecta `DateProvider` (hoy lo usan los ViewModels y el DI, no los casos de uso).
- Errores de negocio: los casos de uso devuelven `Result<T>` (`runCatching`) y lanzan `MovementValidationException(MovementError.X)` para validaciones; el ViewModel los traduce a su `UiState`.
- Los importes son `Money` (value class sobre céntimos `Long`). Nunca uses `Double`/`Float` para dinero; el único `Float` actual es una fracción de dibujo en `CategoryBreakdownChart`.
- `Movement` es el agregado: la lógica de en qué meses ocurre (`occurrenceDateIn`) y qué importe tiene
  (`amountAt`) vive ahí, no en ViewModels ni repositorios.
- Recurrencias: `Recurrence.Repeating` (`Monthly`, `EveryMonths(n≥2)`, `Weekly(n)`); usa `Recurrence.everyMonths(n)` para elegir la clase. Un movimiento puede aparecer **varias veces en un mes** (semanal): usa `occurrenceDatesIn(month)` (la antigua `occurrenceDateIn` devuelve solo la primera) y no uses `movementId` como clave única en listas (usa `"$movementId-$date"`).
- Las gráficas usan un único color a propósito (la longitud codifica la cantidad); el color de categoría solo se usa como punto en las listas.
- Un caso de uso = una responsabilidad. Los casos de uso sencillos van en `SimpleUseCases.kt`; los que tienen lógica propia, en su archivo.
- Cada pantalla tiene un ViewModel que expone un único `StateFlow<UiState>`. Los composables son stateless:
  reciben estado y callbacks (flujo unidireccional).
- Textos de UI en `composeApp/src/commonMain/composeResources/values/strings.xml`, no hardcodeados.
- Archivos (exportar/importar) y notificaciones son específicos de plataforma: `FileTransfer` (`expect fun rememberFileTransfer()` en `composeApp/.../platform`, actuals en `androidMain`, `jvmMain` e `iosMain`; el de iOS es un stub pendiente de un Mac) y el aviso diario de Android (`androidApp/.../ReminderWorker.kt`, WorkManager). El texto de las notificaciones sale de `ReminderFormat` (común y testeable).
- Código común en `commonMain`; solo lo específico de plataforma en `androidMain`/`iosMain`/`jvmMain`.
- Versiones y dependencias solo en `gradle/libs.versions.toml`.
- Esquema SQLDelight (versión 2): tablas en `core/data/src/commonMain/sqldelight/.../db/` (`MovementEntity`, `AmountChangeEntity`, `CategoryEntity`, `BudgetEntity`, `SettingEntity`; fechas en ISO-8601 como `TEXT`). **Todo cambio de esquema necesita una migración** `migrations/N.sqm` (de la versión N a N+1) y una instantánea nueva (`./gradlew :core:data:generateCommonMainAccountingDatabaseSchema`, genera `databases/N+1.db`); `verifyMigrations` está activo, así que `./gradlew :core:data:verifySqlDelightMigration` falla si migración y `.sq` no coinciden. Las columnas nuevas van al final de la tabla y con `DEFAULT`. Añade un test de migración en `SqlFeaturesTest`. La conversión fila→dominio está en `core/data/.../mapper/MovementRow.kt`.
- DI (Koin) en `composeApp/.../di/AppModule.kt`: `domainModule` (casos de uso con `factoryOf`), `presentationModule` (`viewModelOf`; `MovementEditorViewModel` se construye a mano con parámetros) y `dataModule` en `core:data`.

## Asistente (`core:assistant`)

Diseño y fases en `docs/asistente-ia.md`. Reglas:
- El modelo nunca escribe datos: las herramientas de escritura devuelven una `AssistantProposal` y solo se guarda al confirmarla, con `ApplyProposalUseCase` (que usa los casos de uso del dominio y restaura el movimiento si un paso falla). La IA no borra.
- Las herramientas devuelven cifras ya calculadas por el dominio (importes como texto en euros con punto, `"12.50"`); los importes que llegan del modelo se convierten con `AmountParser`, nunca con `Double`.
- Una herramienta nueva implementa `AssistantTool`, se registra en `assistantModule` y lleva test con `ScriptedLanguageModel`.
- El motor es un puerto (`LocalLanguageModel`, `ModelInstaller`); sin motor se usa `UnavailableLanguageModel`. En Android y escritorio lo sustituye `liteRtAssistantModule` (`core:assistant-litert`, LiteRT-LM + Gemma 4 E2B), cargado con `initKoin(platformModules = ...)`.
- En `core:assistant-litert` el código que usa LiteRT-LM va en `src/litertMain` (se compila para Android y JVM). Sus tests (`jvmTest`) no necesitan el modelo: usan un servidor HTTP local y archivos falsos.

## Funcionalidades (resumen)

Categorías editables con color y presupuesto mensual, recurrencias (semanal, cada N semanas, mensual, trimestral, semestral, anual, cada N meses), dejar de repetir desde una fecha, búsqueda y filtros del mes, resumen anual con comparativa, previsión de saldo (saldo actual indicado por el usuario), copia de seguridad JSON, exportación CSV anual, importación de extractos bancarios CSV y avisos (pantalla principal y notificación diaria en Android). Diseño pendiente de decisión: `docs/diseno-cuentas.md` (cuentas/carteras, no implementado).

## Reglas de negocio (no romper)

- Puntual: cuenta solo en el mes de su fecha (puede ser futuro).
- Mensual: se repite desde la fecha de inicio hasta la de fin (si existe); en meses cortos usa el último día.
- Editar importe: corrige el inicial y conserva los cambios programados posteriores.
- Cambiar importe desde una fecha: los meses anteriores mantienen su importe.
- Dejar de repetir desde una fecha: fija la fecha de fin el día anterior; no se puede si eso queda antes del inicio.
- Presupuesto: solo cuentan los gastos de la categoría; "cerca del límite" desde el 80 %, "superado" si el gasto es mayor que el límite.
- Previsión: del mes actual solo cuentan las apariciones posteriores a hoy.
- Importar CSV: importe negativo = gasto, positivo = ingreso; no se duplican movimientos puntuales idénticos (fecha, título, tipo e importe).
- Restaurar una copia sustituye todos los datos y es atómico; si el archivo es inválido no cambia nada.

## Comandos

```bash
./gradlew :desktopApp:run                                              # ejecutar en escritorio
./gradlew :androidApp:installDebug                                     # Android (dispositivo/emulador)
./gradlew :core:domain:jvmTest :core:data:jvmTest :core:assistant:jvmTest :core:assistant-litert:jvmTest :composeApp:jvmTest  # todos los tests
```

Requisitos: JDK 21+ (LiteRT-LM para escritorio está compilado para Java 21) y Android SDK (compileSdk 37.2). Si `java` no está en el PATH, usa el JBR de Android Studio: `export JAVA_HOME=/home/juan/Descargas/android-studio/jbr` (se ha probado con JDK 25). iOS necesita un Mac; el proyecto Xcode `iosApp` aún no existe.

## Tests

- Dominio: `core/domain/src/commonTest` (usa `Fixtures.kt`).
- Datos: `core/data/src/jvmTest` (SQLite en JVM, con Turbine).
- Asistente: `core/assistant/src/commonTest` (modelo guionizado `ScriptedLanguageModel`) y `core/assistant-litert/src/jvmTest` (descarga, mapeo a LiteRT-LM).
- ViewModels y formato: `composeApp/src/commonTest` (coroutines-test + Turbine).
- Toda regla de negocio nueva o cambiada lleva test en el módulo donde vive. Ejecuta los tests antes de dar una tarea por terminada.

## Flujo de trabajo

- Rama de trabajo: `dev`; `main` es la rama principal para PRs.
- Mensajes de commit en español, descriptivos (como los del historial). No hagas commit ni push sin que se pida.
