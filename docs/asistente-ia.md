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

## Fases

1. **Base (hecha):** módulo, herramientas, propuestas con confirmación y deshacer, ViewModel, tests con
   un modelo guionizado. Validación de categoría en `SaveMovementUseCase`.
2. **Motor en Android y escritorio:** implementar `LocalLanguageModel` y `ModelInstaller` con LiteRT-LM
   (`androidMain`/`jvmMain` de un módulo nuevo o de `core:assistant`), descarga de Gemma 4 E2B con progreso,
   Wi-Fi y comprobación de espacio y hash. Detectar dispositivos sin RAM suficiente (Unavailable).
   Medir latencia, RAM y precisión con frases en español.
3. **Pantalla del asistente:** chat, tarjetas de propuesta con antes/después, botón Deshacer, estado de
   descarga. Textos en `strings.xml`.
4. **Ampliaciones:** Gemini Nano (ML Kit) como motor alternativo en Android compatibles; Apple Foundation
   Models en iOS; opcionalmente columna `source` (MANUAL/CSV/IA) con migración para trazabilidad.
