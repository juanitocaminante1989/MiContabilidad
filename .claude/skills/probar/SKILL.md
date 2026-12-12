---
name: probar
description: Ejecuta los tests de MiContabilidad (dominio, datos y presentación) y resume los resultados. Úsala tras cambiar código o cuando se pida comprobar que todo funciona.
---

# Probar MiContabilidad

0. Si `java` no está en el PATH, ejecuta antes `export JAVA_HOME=/home/juan/Descargas/android-studio/jbr` (JBR de Android Studio, probado con JDK 25) en la misma llamada de shell.
1. Ejecuta desde la raíz del proyecto:
   `./gradlew :core:domain:jvmTest :core:data:jvmTest :composeApp:jvmTest`
   (si el usuario indica un módulo concreto, ejecuta solo ese). Si se ha tocado `core/data` (esquema), añade `:core:data:verifySqlDelightMigration`; si se ha tocado Android, `:androidApp:assembleDebug`.
2. Si falla la compilación o un test, lee el informe en `build/reports/tests/` del módulo afectado y localiza la causa.
3. Informa por módulo: tests pasados, fallidos y la causa de cada fallo (los recuentos salen de los XML de `build/test-results/jvmTest`; `BUILD SUCCESSFUL` en 1 s puede ser caché, comprueba los XML). No arregles tests cambiando
   su expectativa sin confirmar que la regla de negocio de `CLAUDE.md` lo justifica.
4. Si no hay Android SDK o JDK 17+, dilo explícitamente en lugar de dar los tests por pasados.
