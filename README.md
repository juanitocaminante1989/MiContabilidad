# MiContabilidad

App de contabilidad personal en **Kotlin Multiplatform** con **Compose Multiplatform** (Android, iOS y escritorio).
Permite registrar ingresos y gastos, fijos o variables, puntuales o que se repiten cada mes, cambiar su importe
a partir de una fecha y ver el desglose mensual por tipo en gráficas.

## Arquitectura

Clean Architecture + MVVM, con dependencias que siempre apuntan hacia el dominio:

```
androidApp / desktopApp / (iOS)   → puntos de entrada de cada plataforma
        │
composeApp                        → presentación (ViewModels + UiState) y UI Compose, DI con Koin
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
- **Datos** (`core:data`): implementaciones SQLDelight de `MovementRepository` y `CategoryRepository`.
  Las categorías por defecto (Casa, Supermercados, Streaming...) se crean con el esquema.
- **Presentación** (`composeApp`): cada pantalla tiene un `ViewModel` que expone un único `StateFlow<UiState>`;
  los composables son *stateless* y reciben estado y callbacks (flujo de datos unidireccional).

## Reglas de negocio

| Concepto | Comportamiento |
| --- | --- |
| Movimiento puntual | Cuenta solo en el mes de su fecha (puede ser un mes futuro). |
| Movimiento mensual | Se repite cada mes desde su fecha de inicio, hasta su fecha de fin si la tiene. En meses más cortos se usa el último día. |
| Editar importe | Corrige el importe inicial y conserva los cambios programados posteriores. |
| Cambiar importe desde una fecha | Los meses anteriores mantienen su importe; desde esa fecha se contabiliza el nuevo. |

## Cómo ejecutar

Requisitos: JDK 17+ y Android SDK (compileSdk 37.2).

```bash
./gradlew :desktopApp:run            # escritorio
./gradlew :androidApp:installDebug   # Android (dispositivo o emulador conectado)
./gradlew :core:domain:jvmTest :core:data:jvmTest :composeApp:jvmTest   # tests
```

iOS: el módulo `composeApp` genera el framework `ComposeApp` (`MainViewController()` e `initKoinIos()`).
El proyecto Xcode (`iosApp`) está pendiente de añadir y requiere un Mac.
