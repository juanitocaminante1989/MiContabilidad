---
name: nuevo-caso-de-uso
description: Añade un caso de uso al dominio de MiContabilidad con su test y, si procede, lo conecta al repositorio, a Koin y a un ViewModel. Úsala al implementar una nueva operación de negocio.
---

# Nuevo caso de uso

1. **Dominio** (`core/domain/src/commonMain/kotlin/com/micontabilidad/domain/usecase/`):
   - Una sola responsabilidad. Archivo propio si tiene lógica; si es un simple paso a repositorio, `SimpleUseCases.kt`.
   - La lógica sobre movimientos va en `Movement` (modelo), no en el caso de uso.
   - Convención: `class XUseCase(repo)` con `operator fun invoke`; si puede fallar por validación, devuelve `Result<T>` con `runCatching` y lanza `MovementValidationException(MovementError.X)`.
   - Si necesita datos nuevos, amplía la interfaz en `domain/repository/`. Sin dependencias de plataforma.
2. **Datos** (si se amplió el repositorio): implementa en `core/data/.../repository/Sql*Repository.kt`
   y añade las consultas a los `.sq` de SQLDelight. Si cambia el esquema, usa la skill `migrar-esquema`. Si se añade un
   método al repositorio, actualiza los fakes de tests (`Fixtures.kt` en dominio y `Fakes.kt` en `composeApp`).
   Si afecta a los datos del usuario, inclúyelo también en `BackupData`/`BackupCodec`.
3. **DI**: añade `factoryOf(::MiCasoDeUso)` en `domainModule` de `composeApp/.../di/AppModule.kt`. Si es un ViewModel nuevo, `viewModelOf(...)` en `presentationModule`. `DiGraphTest` comprueba que todo se puede resolver.
4. **Presentación**: úsalo desde el ViewModel correspondiente y refleja el resultado en su `UiState`.
5. **Tests**: en `core/domain/src/commonTest` (usa `Fixtures.kt`) y, si hay SQL nuevo, en `core/data/src/jvmTest`.
6. Ejecuta la skill `probar` y resume lo cambiado.
