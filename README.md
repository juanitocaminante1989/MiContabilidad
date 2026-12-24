# MiContabilidad

App de contabilidad personal en **Kotlin Multiplatform** con **Compose Multiplatform** (Android, iOS y escritorio).
Permite registrar ingresos y gastos, fijos o variables, puntuales o recurrentes (semanal, mensual, trimestral, anual...),
cambiar su importe a partir de una fecha y ver el desglose mensual por categoría en gráficas.

## Funcionalidades

- **Varias contabilidades** independientes, listadas en la pantalla principal (crear, renombrar y eliminar). Comparten
  las categorías; movimientos, presupuestos y saldo son de cada una.
- **Ajustes** (menú lateral): aviso diario, idioma (español o inglés) y modo oscuro.
- **Categorías** editables (nombre, color) y **presupuestos mensuales** con avisos al acercarse o superar el límite.
- **Recurrencias**: cada semana, cada N semanas, mensual, trimestral, semestral, anual o cada N meses; con fecha de fin
  o "dejar de repetir desde aquí".
- **Búsqueda y filtros** del mes por texto, tipo, fijo/variable y categoría.
- **Resumen anual** con comparativa respecto al mes anterior y gasto medio por categoría.
- **Previsión de saldo** de los próximos 12 meses a partir del saldo actual.
- **Copia de seguridad** JSON por contabilidad (guardar y restaurar), **exportación CSV** de un año (lista para Excel) e
  **importación de extractos bancarios** CSV sin duplicar.
- **Avisos** de pagos próximos y presupuestos: en la pantalla principal y, en Android, como notificación diaria a las 9:00.

Pendiente de decidir: cuentas o carteras (ver [`docs/diseno-cuentas.md`](docs/diseno-cuentas.md)).

## Arquitectura

Clean Architecture + MVVM, con dependencias que siempre apuntan hacia el dominio:

```
androidApp / desktopApp / (iOS)   → puntos de entrada de cada plataforma
        │
composeApp                        → presentación (ViewModels + UiState) y UI Compose, DI con Koin
        │
core:assistant(-litert)           → asistente con LLM local y su motor LiteRT-LM (ver docs/asistente-ia.md)
        │
core:data                         → SQLDelight, repositorios, drivers por plataforma
        │
core:domain                       → modelos, reglas de negocio, interfaces de repositorio y casos de uso
```

- **Dominio puro** (`core:domain`): sin dependencias de UI ni de base de datos. `Movement` es el agregado principal:
  sabe en qué meses ocurre (`occurrenceDateIn`) y qué importe tiene en cada fecha (`amountAt`) gracias a su historial
  de importes (`AmountChange`). Los importes se guardan en céntimos (`Money`) para evitar errores de redondeo.
- **Casos de uso** con una única responsabilidad: `ObserveMonthSummaryUseCase`, `SaveMovementUseCase`,
  `ChangeAmountFromDateUseCase`, `DeleteMovementUseCase`, etc.
- **Datos** (`core:data`): implementaciones SQLDelight de los repositorios del dominio.
  Las categorías por defecto (Casa, Supermercados, Streaming...) se crean con el esquema. El esquema está versionado
  con migraciones SQLDelight (`migrations/*.sqm`) verificadas contra instantáneas (`databases/*.db`).
- **Presentación** (`composeApp`): cada pantalla tiene un `ViewModel` que expone un único `StateFlow<UiState>`;
  los composables son *stateless* y reciben estado y callbacks (flujo de datos unidireccional).

## Reglas de negocio

| Concepto | Comportamiento |
| --- | --- |
| Movimiento puntual | Cuenta solo en el mes de su fecha (puede ser un mes futuro). |
| Movimiento mensual | Se repite cada mes desde su fecha de inicio, hasta su fecha de fin si la tiene. En meses más cortos se usa el último día. |
| Editar importe | Corrige el importe inicial y conserva los cambios programados posteriores. |
| Cambiar importe desde una fecha | Los meses anteriores mantienen su importe; desde esa fecha se contabiliza el nuevo. |
| Dejar de repetir desde una fecha | Las apariciones anteriores se conservan; desde esa fecha deja de contar. |
| Presupuesto | Límite mensual de gasto por categoría: aviso desde el 80 % y al superarlo. |
| Previsión | Parte del saldo actual indicado; del mes en curso solo cuenta lo que queda después de hoy. |

## Cómo ejecutar

Requisitos: JDK 21+ y Android SDK (compileSdk 37.2).

```bash
./gradlew :desktopApp:run            # escritorio
./gradlew :androidApp:installDebug   # Android (dispositivo o emulador conectado)
./gradlew :core:domain:jvmTest :core:data:jvmTest :composeApp:jvmTest   # tests
```

Si `java` no está en el PATH, puedes usar el JBR de Android Studio (`export JAVA_HOME=<ruta>/android-studio/jbr`).

iOS: el módulo `composeApp` genera el framework `ComposeApp` (`MainViewController()` e `initKoinIos()`).
El proyecto Xcode (`iosApp`) está pendiente de añadir y requiere un Mac. Además, guardar/abrir archivos (copia de
seguridad, CSV) y las notificaciones aún no están implementados en iOS.
