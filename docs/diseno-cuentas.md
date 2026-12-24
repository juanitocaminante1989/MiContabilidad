# Diseño: cuentas o carteras (propuesta, sin implementar)

Estado: **propuesta para decidir**. No hay código de esta funcionalidad. Este documento sirve para acordar el
alcance antes de tocar el modelo, porque es el cambio más profundo de los que se han valorado.

> Desde el esquema v3 la app tiene **varias contabilidades** (`Ledger`). Las cuentas o carteras de este documento son
> otra cosa: vivirían *dentro* de una contabilidad (habría que añadirles `ledger_id` y crear una por contabilidad).

## 1. Qué problema resuelve

Hoy la app responde a "¿cuánto gasto e ingreso por mes?", pero no a "¿cuánto dinero tengo y dónde?".
Las cuentas añaden:

- Saldo por cuenta (banco, efectivo, tarjeta, ahorro) y saldo total.
- Movimientos asignados a una cuenta.
- Transferencias entre cuentas, que **no** son ingreso ni gasto.
- Previsión de saldo real por cuenta, en lugar del "saldo actual" manual que existe ahora
  (`starting_balance_cents` de cada contabilidad en `LedgerEntity`).

## 2. Decisiones de diseño, con recomendación

### 2.1. Saldo: ¿lo planificado ocurrió o hay que confirmarlo?

Los movimientos recurrentes son reglas que se proyectan en el tiempo; no hay "apuntes" reales. Para calcular el
saldo de hoy hay dos opciones:

| Opción | Cómo funciona | Pros | Contras |
| --- | --- | --- | --- |
| **A. Se asume que ocurrió** (recomendada) | Saldo(fecha) = saldo inicial + ingresos − gastos con fecha ≤ `fecha`. Para corregir desviaciones se crean **ajustes de saldo**. | Sin trabajo diario; encaja con el modelo actual. | Si un pago no se hizo o varió, el saldo se desvía hasta el siguiente ajuste. |
| B. Confirmación de cada aparición | Cada aparición pasa de "prevista" a "confirmada". | Saldo exacto. | Mucho trabajo para el usuario; obliga a guardar estado por aparición (nueva tabla). |

Recomendación: **A + ajuste de saldo** ("hoy tengo X en esta cuenta" crea una corrección de la diferencia).
B se puede añadir después sin romper A.

### 2.2. Transferencias

- **Recomendada:** entidad `Transfer(from, to, amount, date, recurrence?)` independiente de `Movement`.
  No cuenta en ingresos ni gastos, ni en presupuestos, y resta de una cuenta y suma en la otra.
- Descartada: dos movimientos enlazados (gasto + ingreso). Contaminaría los totales y las gráficas.

### 2.3. Saldo inicial

Cada cuenta tiene `initialBalance` con su `initialBalanceDate`. Solo cuentan los movimientos desde esa fecha.
Así se puede empezar a usar la app hoy sin reconstruir el pasado.

### 2.4. Presupuestos y categorías

Siguen siendo **globales** (por categoría, sumando todas las cuentas). Filtrar por cuenta en la pantalla del mes
es una vista, no cambia el presupuesto.

## 3. Modelo de dominio

```
Account(id, name, type: CHECKING | CASH | CARD | SAVINGS, initialBalance: Money,
        initialBalanceDate: LocalDate, color: Long?, archived: Boolean)
Movement  + accountId: Long
Transfer(id, fromAccountId, toAccountId, amount: Money, date: LocalDate, recurrence: Recurrence)
BalanceAdjustment(id, accountId, date, amount: Money)   // positivo o negativo
```

Casos de uso nuevos: `ObserveAccountsUseCase` (con saldo a hoy), `Add/Update/ArchiveAccountUseCase`,
`DeleteAccountUseCase(id, reassignTo)`, `SaveTransferUseCase`, `AdjustBalanceUseCase(account, realBalance)`,
y `ObserveForecastUseCase` pasa a recibir la cuenta o el conjunto de cuentas.

Reglas a testear: saldo con recurrencias semanales, trimestrales y con fecha de fin; transferencias recurrentes;
ajustes; cuenta archivada (no se ofrece en el editor, pero conserva su historial); borrar cuenta reasigna.

## 4. Datos y migración (esquema v4)

`core/data/src/commonMain/sqldelight/migrations/3.sqm`:

```sql
CREATE TABLE AccountEntity (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, type TEXT NOT NULL,
    initial_cents INTEGER NOT NULL, initial_date TEXT NOT NULL, color INTEGER, archived INTEGER NOT NULL DEFAULT 0);
INSERT INTO AccountEntity (name, type, initial_cents, initial_date)
    VALUES ('Cuenta principal', 'CHECKING', 0, '2000-01-01');
ALTER TABLE MovementEntity ADD COLUMN account_id INTEGER NOT NULL DEFAULT 1;   -- todos a la cuenta creada
CREATE TABLE TransferEntity (...);
CREATE TABLE BalanceAdjustmentEntity (...);
```

- Los movimientos existentes pasan a la **Cuenta principal**, así nadie pierde datos.
- El saldo manual de la previsión (`LedgerEntity.starting_balance_cents`) se convierte en el saldo inicial de esa cuenta
  (a fecha de hoy) y la columna deja de usarse.
- Hay que generar la instantánea `4.db` con `generateCommonMainAccountingDatabaseSchema` y mantener el test de
  migración de `SqlFeaturesTest` (v1→v2 y v2→v3) y añadir uno v3→v4.
- **Copia de seguridad:** `BackupCodec.FORMAT_VERSION = 2`. El decodificador debe seguir aceptando la versión 1
  (sin cuentas) y asignarla a una cuenta por defecto.

## 5. Impacto por capa

| Capa | Cambios |
| --- | --- |
| `core:domain` | Modelos y casos de uso anteriores; `Movement.accountId`; previsión por cuenta. |
| `core:data` | Tablas y repositorios nuevos; `SqlBackupRepository` incluye cuentas, transferencias y ajustes. |
| `composeApp` | Selector de cuenta en el editor; filtro por cuenta en el mes; pantalla de cuentas con saldos; editor de transferencias; la pestaña de previsión usa los saldos reales. |
| Importar CSV | Pedir la cuenta de destino; la clave anti-duplicados incluye la cuenta. |
| Exportar CSV | Columna "Cuenta". |
| Avisos | Posible aviso de "saldo previsto negativo" (extiende `Reminders`). |

## 6. Plan por fases

1. **Cuentas básicas:** modelo, migración, `accountId` en movimientos, selector en el editor, pantalla de cuentas
   con saldo. Entrega útil por sí sola.
2. **Previsión por cuenta** (sustituye al saldo manual) y ajuste de saldo.
3. **Transferencias** (puntuales y recurrentes).
4. Importación/exportación y copia de seguridad v2.

Cada fase deja la app funcionando y con tests; se estima por tamaño relativo: 1 (media), 2 (pequeña),
3 (media-grande), 4 (pequeña).

## 7. Riesgos

- Es el único cambio que toca **todos** los movimientos existentes: la migración debe probarse con datos reales
  (hay un test que migra una base v1 con datos; habría que repetirlo).
- El saldo de la opción A es una estimación: hay que dejar claro en la UI que se calcula a partir de lo registrado.
- Las tarjetas de crédito (el gasto se carga en otra fecha) no encajan en este modelo sin una fecha de cargo.

## 8. Preguntas para decidir

1. ¿Necesitas varias cuentas de verdad, o te basta un único saldo? (Si es lo segundo, la previsión actual con
   "saldo actual" ya lo cubre y esto sobra.)
2. ¿Hay tarjetas de crédito con cargo diferido que quieras reflejar?
3. ¿Prefieres la opción A (se asume que ocurrió, con ajustes) o B (confirmar cada pago)?
4. ¿Hacen falta transferencias recurrentes (p. ej. ahorro mensual) o solo puntuales?
5. ¿Quieres metas de ahorro asociadas a una cuenta? (No está en este diseño.)
