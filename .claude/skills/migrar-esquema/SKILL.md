---
name: migrar-esquema
description: Cambia el esquema SQLDelight de MiContabilidad con su migración, instantánea y test. Úsala siempre que haya que añadir tablas o columnas, para no perder los datos de quien ya usa la app.
---

# Migrar el esquema

El esquema actual es la **versión 3** (ver `core/data/src/commonMain/sqldelight/`). Para pasar de la versión N a N+1:

1. **No modifiques todavía los `.sq`.** Con el esquema actual, asegúrate de que existe `databases/N.db`
   (si no: `./gradlew :core:data:generateCommonMainAccountingDatabaseSchema`).
2. Crea `migrations/N.sqm` (migra de N a N+1) con `ALTER TABLE ... ADD COLUMN` (columnas al final y con `DEFAULT`
   si son `NOT NULL`) o `CREATE TABLE`. Si hay datos existentes, rellénalos en la propia migración.
3. Actualiza los `.sq` al estado final: mismas columnas, **mismo orden** (las nuevas al final) y mismos tipos.
4. Ajusta mappers (`mapper/MovementRow.kt`), repositorios, consultas y el repositorio de copia de seguridad
   (`SqlBackupRepository`). Si cambia lo que se guarda, sube `BackupCodec.FORMAT_VERSION` y mantén la lectura de la versión anterior.
5. Genera la instantánea nueva: `./gradlew :core:data:generateCommonMainAccountingDatabaseSchema` (crea `databases/N+1.db`).
6. Verifica: `./gradlew :core:data:verifySqlDelightMigration` (falla si migración y `.sq` no coinciden).
7. Añade un test en `SqlFeaturesTest` que cree el esquema anterior a mano con datos, llame a
   `AccountingDatabase.Schema.migrate(driver, N, N+1)` y compruebe que los datos se conservan.
8. Ejecuta la skill `probar`.

Nunca edites ni borres un `.sqm` ya publicado ni una instantánea `.db` antigua.
