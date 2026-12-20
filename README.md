# Expense Tracker

Aplicación Android que **registra tus gastos automáticamente leyendo las notificaciones push de tus apps bancarias** (BBVA México y Hey Banco), los clasifica por categoría y te muestra cuánto gastas contra tus presupuestos. Funciona **100 % offline**: todo se guarda en una base de datos local en tu teléfono.

> Estado: MVP funcional. Pensado para uso personal; los formatos de notificación soportados se obtuvieron de notificaciones reales.

---

## Qué hace

- **Captura gastos automáticamente**: un `NotificationListenerService` detecta la notificación de compra del banco, extrae monto y comercio, y guarda la transacción sin que abras la app.
- **Categoriza por palabras clave**: compara el nombre del comercio contra reglas (p. ej. `uber` → Transporte). Si no hay coincidencia queda en **"Sin categoría"**.
- **Edición manual**: puedes reasignar la categoría de cualquier transacción desde un bottom sheet.
- **Categorías personalizadas**: crea, edita y elimina categorías propias (nombre, ícono y color). Las 7 categorías por defecto no se pueden borrar; al borrar una personalizada, sus transacciones pasan a "Sin categoría".
- **Presupuestos**: globales o por categoría, con periodo semanal, mensual o anual.
- **Dashboard**: total gastado, gráfica de barras por categoría (Vico), desglose con porcentajes y barras de progreso de presupuesto (naranja ≥ 80 %, rojo ≥ 100 %).
- **Filtros de periodo**: Semana / Mes / Año / Rango personalizado, en Dashboard y Transacciones.
- **Pestaña Debug**: bitácora de notificaciones recibidas con su resultado (`SAVED`, `NO_MATCH`, `IGNORED`, `ERROR`) para diagnosticar por qué una notificación no se registró.

## Qué NO hace

- No usa internet ni tiene permiso `INTERNET`; **no hay sincronización en la nube ni exportación**.
- No registra **depósitos, retiros, transferencias, pagos, alertas de saldo ni promociones**: los parsers devuelven `null` y se descartan.
- No soporta **compras con tarjeta de débito**: solo los formatos de compra con tarjeta de crédito descritos abajo.
- No distingue entre **varias tarjetas/cuentas del mismo banco** (el número de tarjeta de Hey Banco se lee pero se ignora).
- No detecta **gastos recurrentes** ni ofrece **widgets**.
- No **deduplica** transacciones: cada notificación que cumple el patrón genera un registro.
- No renueva ni guarda historial de presupuestos: son reglas fijas que se reutilizan cada periodo.
- No soporta otros bancos (ver [Agregar otro banco](#agregar-otro-banco)).
- No lee SMS, correo ni el contenido de otras apps.

---

## Qué apps lee

El servicio solo parsea notificaciones de estos dos paquetes:

| Banco | Package name |
|---|---|
| BBVA México | `com.bancomer.mbanking` |
| Hey Banco | `com.banregio.hey` |

Para cualquier otra app:

- Si el nombre del paquete **no** contiene palabras como `banco`, `bank`, `bbva`, `hey`, `banregio`, `banamex`, `santander`, `hsbc`, `scotiabank`, `inbursa`, `citibanamex`, la notificación **se descarta sin guardarse**.
- Si sí las contiene (posible app bancaria aún no soportada), se guarda **solo en la bitácora de depuración** con estado `IGNORED` (título y texto incluidos), para que puedas descubrir el package name correcto. **No se crea ninguna transacción.**

## Cómo lee las notificaciones

```mermaid
flowchart TD
    A[Notificación publicada en el sistema] --> B{¿Paquete BBVA o Hey Banco?}
    B -- No --> C{¿Nombre parece de banco?}
    C -- No --> D[Descartada]
    C -- Sí --> E[Bitácora: IGNORED]
    B -- Sí --> F[Parser del banco]
    F -- Sin coincidencia --> G[Bitácora: NO_MATCH]
    F -- Excepción --> H[Bitácora: ERROR]
    F -- ParsedTransaction --> I[CategoryInferenceEngine]
    I --> J[Guardar en Room]
    J --> K[Bitácora: SAVED]
```

1. [`ExpenseNotificationListener`](app/src/main/java/com/expensetracker/notifications/ExpenseNotificationListener.kt) recibe `onNotificationPosted` y toma `android.title` y `android.text` de los *extras* de la notificación.
2. Según el paquete elige el parser. El procesamiento corre en una corrutina (`SupervisorJob + Dispatchers.IO`) ligada al ciclo de vida del servicio.
3. El parser aplica una regex sobre el cuerpo (o el título si el cuerpo está vacío). Si no coincide, devuelve `null`.
4. [`CategoryInferenceEngine`](app/src/main/java/com/expensetracker/notifications/CategoryInferenceEngine.kt) busca la primera regla cuyo `keyword` esté contenido (sin distinguir mayúsculas) en el nombre del comercio.
5. Se inserta la transacción en Room usando `sbn.postTime` como fecha, junto con el texto original (`rawNotificationText`) para poder depurar o re-parsear.

### Formatos soportados

| Banco | Formato | Ejemplo |
|---|---|---|
| BBVA | `COMPRA TDC EN <COMERCIO> $<MONTO> <dd> <mes> <HH:mm>h` | `COMPRA TDC EN HEB CHIPINQUE $239.00 10 octubre 13:40h` |
| Hey Banco | `Compra Credito <tarjeta> por $<MONTO> en <COMERCIO><CIUDAD ESTADO>.` | `Compra Credito **6029 por $350.00 en TACOS PRIMO       MONTERREY NL NL.` |

Detalles:

- Los montos aceptan separador de miles con coma y exigen dos decimales (`1,234.50`).
- En Hey Banco el sufijo de ciudad/estado (`MONTERREY NL NLE.`) se recorta con una heurística; si no se detecta, se usa el texto completo. Por eso algunos comercios pueden quedar con el nombre truncado o con residuos.
- Si el banco cambia el texto de sus notificaciones, el parser dejará de coincidir y las notificaciones aparecerán como `NO_MATCH` en la pestaña Debug.

### Categorías y reglas por defecto

| Categoría | Palabras clave |
|---|---|
| Transporte | `uber`, `didi`, `cabify` |
| Supermercado | `walmart`, `soriana`, `chedraui`, `oxxo` |
| Entretenimiento | `netflix`, `spotify`, `steam` |
| Salud | `farmacia`, `doctor`, `hospital` |
| Servicios | `cfe`, `telmex`, `totalplay` |
| Comida | — (sin reglas por defecto) |
| Sin categoría | Fallback (siempre id = 1) |

---

## Privacidad

- Los datos nunca salen del dispositivo: no hay permiso de internet ni servicios en la nube.
- Se guarda el texto original de las notificaciones de compra reconocidas y la bitácora de depuración (incluye título y cuerpo de notificaciones `IGNORED`/`NO_MATCH`/`ERROR`).
- `allowBackup` está habilitado en el manifest; considera deshabilitarlo si no quieres que los datos entren en respaldos de Android.

## Permisos y configuración inicial

El acceso a notificaciones **no es un permiso en tiempo de ejecución**: debes activarlo manualmente en  
**Ajustes → Notificaciones → Acceso a notificaciones → Expense Tracker**.

Al abrir la app, si el acceso no está activo, se muestra un diálogo que te lleva directo a esa pantalla (`Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`).

---

## Pantallas

| Pestaña | Contenido |
|---|---|
| Dashboard (inicio) | Total del periodo, gráfica por categoría, desglose y progreso de presupuestos |
| Transactions | Lista reciente-primero con comercio, monto, categoría, banco y fecha; edición de categoría |
| Budgets | Presupuestos globales y por categoría (semanal/mensual/anual) |
| Categories | Alta, edición y baja de categorías |
| Debug | Bitácora de notificaciones y su resultado |

## Arquitectura y stack

MVVM + capas ligeras, inyección con Hilt y persistencia local con Room.

```
com.expensetracker
├── data/            Entidades Room, DAOs, base de datos, repositorios, módulo Hilt
├── domain/model/    Modelos de dominio (Transaction, Category, Budget, TimePeriod, ...)
├── feature/         dashboard, transactions, budgets, categories, debug (Screen + ViewModel)
├── notifications/   Listener, parsers por banco, motor de inferencia de categoría
└── ui/theme/        Tema Material 3
```

| Tecnología | Versión |
|---|---|
| Kotlin | 2.0.21 |
| Android Gradle Plugin | 8.7.3 |
| Jetpack Compose (BOM) | 2024.12.01 |
| Hilt | 2.51 |
| Room (KSP) | 2.6.1 |
| Navigation Compose | 2.8.5 |
| Vico (`compose-m3`) | 2.0.0-beta.3 |
| Coroutines | 1.9.0 |

`minSdk` 26 · `targetSdk`/`compileSdk` 35 · base de datos Room versión 3.

## Compilar y ejecutar

Requisitos: Android Studio reciente y **JDK 21** para Gradle (Gradle 8.14 no soporta JDK 25, el que puede traer el JBR de Android Studio).

```bash
JAVA_HOME=/ruta/a/jdk-21 ./gradlew assembleDebug
JAVA_HOME=/ruta/a/jdk-21 ./gradlew testDebugUnitTest
```

Notas:

- Las compilaciones **debug** insertan 16 transacciones de demostración la primera vez que se crea la base de datos (desinstala la app para regenerarlas). No se incluyen en release.
- Para probar la captura real necesitas un dispositivo con las apps del banco instaladas y el acceso a notificaciones activado.

## Agregar otro banco

1. Crea una clase que implemente [`BankNotificationParser`](app/src/main/java/com/expensetracker/notifications/BankNotificationParser.kt) (`parse(title, body): ParsedTransaction?`).
2. Regístrala en el mapa `parsers` de `ExpenseNotificationListener`, con el package name de la app.
3. Usa la pestaña **Debug** para ver el texto exacto de las notificaciones y el package name.

## Limitaciones conocidas

- Los parsers dependen del texto exacto de las notificaciones actuales de cada banco.
- Si se elimina una categoría con presupuesto asociado, el presupuesto queda huérfano y se muestra con "—" como nombre.
- El selector de fecha de presupuestos devuelve medianoche UTC; en husos horarios negativos (p. ej. CDMX) la fecha almacenada cae a las 18:00 del día anterior en hora local.
- La pestaña Debug está siempre visible en la barra de navegación (no está limitada a builds debug).
- Existe un único presupuesto por combinación categoría + periodo (índice único).

## Documentación del proceso

El plan de desarrollo por sub-tareas, con decisiones y correcciones posteriores, está en [`expense-tracker-mvp-plan.md`](expense-tracker-mvp-plan.md). Algunos formatos de notificación de ese documento son de la planeación inicial; los formatos vigentes son los de este README.
