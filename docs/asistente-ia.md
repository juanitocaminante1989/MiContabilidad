# Asistente con LLM local

Asistente que responde preguntas sobre los datos del usuario y propone altas y ediciones de movimientos,
todo en el dispositivo. Análisis completo de viabilidad (opciones, rendimiento, riesgos): documento
"Estado del repo y viabilidad de un LLM local" del proyecto.

## Decisiones

- **La IA consulta, no calcula.** El modelo recibe herramientas que devuelven datos ya calculados por el
  dominio (resúmenes, búsquedas, previsión). Nunca se vuelca la base de datos en el prompt.
- **La IA propone, el usuario confirma.** Las herramientas de escritura (`proponer_alta`,
  `proponer_edicion`) solo crean una `AssistantProposal`. Se guarda al confirmarla, con
  `ApplyProposalUseCase`, que pasa por `SaveMovementUseCase`, `ChangeAmountFromDateUseCase` y
  `StopRecurrenceUseCase`. Lo aplicado se puede deshacer (`UndoAppliedProposalUseCase`).
- **La IA no borra** y hace como máximo 3 propuestas por mensaje.
- En un recurrente, un cambio de importe es por defecto "desde hoy": los meses pasados no cambian.
- **Modelo:** Gemma 4 E2B (~2,6 GB), descargado bajo demanda, con LiteRT-LM en Android y escritorio.
  iOS: Apple Foundation Models cuando haya Mac.

## Módulo `core:assistant`

```
llm/           LocalLanguageModel (generar) y ModelInstaller (disponibilidad y descarga): puertos por plataforma
model/         ChatMessage, ToolCall, ToolSpec, ModelReply, ModelAvailability, AssistantError
tool/          AssistantTool + ToolRegistry; herramientas de lectura y de propuesta; AmountParser
proposal/      AssistantProposal, ApplyProposalUseCase, UndoAppliedProposalUseCase
conversation/  AskAssistantUseCase (bucle modelo ↔ herramientas) y SystemPrompt
di/            assistantModule (Koin)
```

Depende solo de `core:domain`. La presentación (`AssistantViewModel`) está en `composeApp`.
Mientras no haya motor, Koin registra `UnavailableLanguageModel` y el asistente aparece como no disponible.

## Módulo `core:assistant-litert` (Android y escritorio)

- `LiteRtLanguageModel`: implementa `LocalLanguageModel` con LiteRT-LM 0.19.1. Carga el motor la primera vez
  (GPU y, si falla, CPU en Android; CPU en escritorio), abre una conversación por petición con el historial y
  la llamada automática a herramientas desactivada. `LiteRtMapping` traduce mensajes y herramientas.
- `LiteRtModelInstaller`: implementa `ModelInstaller`. Estado inicial: no disponible (dispositivo sin arm64/x86_64
  o con menos de ~6 GB de RAM), descargable o listo (el archivo existe y mide lo esperado).
  `install()` exige red sin límite de datos y espacio libre (modelo + 500 MB).
- `ModelDownloader`: descarga a `.part`, retoma con Range y verifica tamaño y SHA-256 antes de dejar el archivo final.
- Modelo: `gemma-4-E2B-it.litertlm` (2.588.147.712 bytes) de `litert-community/gemma-4-E2B-it-litert-lm`,
  fijado a una revisión concreta (`LiteRtModelFile.GEMMA_4_E2B`). Se guarda en `filesDir/models` (Android) o
  `~/.micontabilidad/models` (escritorio).
- El código que usa LiteRT-LM está en `src/litertMain` y se compila para Android (`litertlm-android`) y JVM
  (`litertlm-jvm`): Google publica la misma API en dos artefactos que no son multiplataforma.
- Se usa LiteRT-LM 0.19.1 y no 0.20.x porque `litertlm-jvm` 0.20 está compilado para Java 25.
- `androidApp` y `desktopApp` cargan `liteRtAssistantModule` después de los módulos comunes
  (`initKoin(platformModules = ...)`), sustituyendo a `UnavailableLanguageModel`. iOS sigue sin motor.

## Fases

1. **Base (hecha, PR #2):** módulo, herramientas, propuestas con confirmación y deshacer, ViewModel, tests con
   un modelo guionizado. Validación de categoría en `SaveMovementUseCase`.
2. **Motor en Android y escritorio (hecha):** módulo `core:assistant-litert` (ver abajo). Pendiente de
   medir en un móvil real latencia, RAM y precisión con frases en español.
   Mejoras posibles: descarga con WorkManager para que siga con la app cerrada, y reutilizar la
   conversación entre pasos en vez de volver a procesar todo el historial en cada petición.
3. **Pantalla del asistente (hecha):** `ui/assistant/AssistantScreen.kt`, accesible desde el menú ⋮ del mes
   («Asistente (IA local)»). Muestra el botón de descarga del modelo y su progreso, el chat, tarjetas de
   propuesta con antes/después (Guardar / Descartar) y la barra Deshacer. Textos en `strings.xml`.
   La descarga sigue aunque se salga de la pantalla (mientras la app esté abierta).

### Cómo probarlo

1. Abre la app en Android (≥ 6 GB de RAM, arm64) o escritorio (Linux/macOS/Windows de 64 bits, ≥ 6 GB de RAM).
2. Menú ⋮ → «Asistente (IA local)» → «Descargar modelo» (2,6 GB, solo con Wi-Fi o red sin límite).
3. Cuando termine, escribe una pregunta («¿Cuánto he gastado este mes?») o pide un movimiento
   («Añade un gasto de 12,50 € en comida hoy») y confirma la propuesta.
4. **Ampliaciones:** Gemini Nano (ML Kit) como motor alternativo en Android compatibles; Apple Foundation
   Models en iOS; opcionalmente columna `source` (MANUAL/CSV/IA) con migración para trazabilidad.
