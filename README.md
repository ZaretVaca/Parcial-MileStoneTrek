# MileStoneTrek — Sprint 3 (QR, alertas y semáforo, integridad y auditoría) · versión final

Java 21 · Spring Boot 4.1 · Spring Security · Spring Data JPA · MySQL 8 · Thymeleaf + Bootstrap (webjar, sin CDN) · ZXing (QR, dentro de la aplicación).
Arquitectura: monolito MVC de dos capas (controlador y repositorio). No hay `@Service`; las reglas viven en los controladores y en métodos de las entidades.

## Ejecutar con Docker Compose
    docker compose up --build
Abrir http://localhost:8080 — Administrador de demostración: `admin@milestonetrek.com` / `Admin1234`.

Para que el QR se pueda escanear con un celular, la dirección codificada debe ser alcanzable desde el celular (no `localhost`):

    BASE_URL=http://192.168.1.20:8080 docker compose up --build        # Linux/Mac
    $env:BASE_URL="http://192.168.1.20:8080"; docker compose up --build  # PowerShell

Si no se define `BASE_URL`, el QR usa la dirección con la que abriste la página.

## Ejecutar sin Docker
Requiere JDK 21, Maven y un MySQL en localhost:3306 (usuario `root`, clave `root`; se puede cambiar con `DB_URL`, `DB_USER`, `DB_PASSWORD`; el QR usa `BASE_URL`).
    mvn spring-boot:run

Las tablas nuevas (`auditoria`) y la columna `viajes.codigo_publico` se crean solas (`ddl-auto=update`); los viajes del Sprint 2 reciben su código público al arrancar. No hay que migrar nada a mano.

## Historias del Sprint 3
| HU | Qué hace | Dónde |
|---|---|---|
| HU-10 Cliente y QR | El Cliente ve solo sus cargas y su estado; cada viaje tiene un QR que abre una consulta pública de solo lectura | `ClienteController`, `QrController`, `mis-cargas.html`, `carga.html`, `publico.html` |
| HU-11 Integridad, alertas y semáforo | El Auditor verifica la cadena de hashes; el sistema genera alertas (peso > 1 %, precinto distinto, novedades) y un semáforo verde/amarillo/rojo | `Viaje#verificarIntegridad` / `#analizar`, `Analisis`, `IntegridadController`, `integridad.html` |
| HU-12 Auditoría | El Auditor consulta y filtra la auditoría por usuario, acción y fechas | `Auditoria`, `AuditoriaRepository`, `AuditoriaController`, `auditoria.html` |

Especificación EARS, criterios y matriz de trazabilidad: [`docs/Sprint3_Especificacion.md`](docs/Sprint3_Especificacion.md) (y [`docs/Sprint2_Especificacion.md`](docs/Sprint2_Especificacion.md)).
Verificación de seguridad, pendientes antes de producción y formato de decisión de release: [`docs/Sprint3_Verificacion_y_Release.md`](docs/Sprint3_Verificacion_y_Release.md).

## Quién ve qué
| Rol | Menú | Puede |
|---|---|---|
| Administrador | Usuarios, Camiones, Viajes | Gestionar cuentas y camiones; consultar viajes |
| Despachador | Camiones, Viajes | Crear viajes; ver todos con historial, semáforo, alertas y QR |
| Conductor | Mis viajes | Ver solo sus viajes y registrar sus eventos |
| Supervisor de bodega | Pesaje y precinto | Registrar pesaje y confirmación de precinto |
| Cliente | Mis cargas | Ver solo sus cargas, su estado y su QR (sin hashes ni nombres de otras personas) |
| Auditor | Viajes, Integridad, Auditoría | Consultar todo, verificar integridad y filtrar la auditoría |
| Cualquier persona con el QR | — (sin sesión) | Ver el estado básico de ese viaje; nada más |

## Semáforo y alertas
| Condición | Alerta | Semáforo |
|---|---|---|
| La cadena de hashes no es íntegra (contenido alterado, evento borrado, enlace roto, estado que no corresponde al historial) | Integridad | Rojo |
| El peso en destino difiere **más del 1 %** del peso en origen (exactamente 1 % no alerta) | Diferencia de peso | Rojo |
| El precinto confirmado en destino no coincide con el registrado al cargar | Precinto distinto | Rojo |
| Hay novedades registradas por el Conductor (una alerta por novedad) | Novedad | Amarillo |
| Ninguna de las anteriores | — | Verde |

Las alertas y el semáforo **no se guardan**: se calculan siempre a partir de los eventos, así nunca quedan desincronizados. El botón «Verificar integridad» muestra el resultado detallado y deja la verificación en la auditoría.

## Qué se audita
Inicio y cierre de sesión, intentos fallidos y bloqueos, registro de cuentas, asignación de roles, activar/desactivar cuentas, restablecer y cambiar contraseñas, registro de camiones, creación de viajes, cada evento del viaje y cada verificación de integridad. Las consultas (incluida la pública del QR) no se auditan. La tabla `auditoria` es de solo agregar: entidad `@Immutable`, repositorio sin delete ni update.

## Guion de prueba
Parte del guion del Sprint 2 (usuarios `pedro@`, `luis@`, `marta@milestonetrek.com`, `ana@gmail.com`, camión `SXY123`). Además, registrar `beto@gmail.com` (Cliente) y un Auditor: `sara@milestonetrek.com` con rol Auditor.

1. **Viaje verde.** Completar un viaje de Ana con pesaje en origen 28,450, destino 28,400 y el mismo precinto → semáforo **Verde**.
2. **Peso (rojo).** Otro viaje con origen 20,000 y destino 19,700 (1,5 %) → alerta *Diferencia de peso*, **Rojo**. Con destino 19,800 (exactamente 1 %) no alerta.
3. **Precinto (rojo).** Precinto `PR-1` al cargar y `PR-2` al confirmar → alerta *Precinto distinto*, **Rojo**.
4. **Novedad (amarillo).** Un Conductor registra la novedad «Llanta baja» → **Amarillo**.
5. **QR.** En el detalle de un viaje, escanear el QR con el celular (misma red; ver `BASE_URL`) o pulsar «Abrir consulta pública» → se ve el estado sin iniciar sesión. Comprobar que no aparecen nombres ni hashes.
6. **Cliente.** Entrar como Ana: **Mis cargas** solo muestra sus viajes. Abrir la carga de otro cliente por URL → vuelve a la lista con un aviso. Como Beto, ver que no aparecen los viajes de Ana.
7. **Integridad.** Entrar como Sara → **Integridad**: todos los viajes con su semáforo → «Verificar integridad» en un viaje íntegro muestra «Cadena íntegra».
8. **Manipulación.** Alterar un dato directamente en la base de datos (en un viaje de prueba) y volver a verificar:
       docker compose exec db mysql -uroot -proot milestonetrek -e "UPDATE eventos_viaje SET peso_ton = 10 WHERE viaje_id = 1 AND tipo = 'PESAJE_ORIGEN';"
   El viaje pasa a **Rojo** y el mensaje indica el evento alterado.
9. **Auditoría.** Como Sara → **Auditoría**: ver los inicios de sesión, los registros y las verificaciones. Filtrar por usuario `pedro@`, por acción *Creación de viaje* y por rango de fechas. Fallar 5 veces la clave de Ana y ver *Intento fallido* y *Cuenta bloqueada*.
10. Como Pedro, Luis o Ana, abrir `/auditoria` y `/integridad` → 403.

## Pruebas automáticas
    mvn test -Dtest='ViajeTest,EventoViajeTest,AnalisisTest,AuditoriaTest'
Son pruebas unitarias del modelo (hash encadenado, reglas del viaje, semáforo y alertas, detección de manipulación, inmutabilidad de la auditoría); **no necesitan MySQL**.
`MileStoneTrekApplicationTests` (de Initializr) levanta el contexto completo y necesita MySQL encendido; sin base de datos, ejecuta con `-DskipTests`.

## Notas
- Paquete base: `com.milestonetrek` (subpaquetes `controller`, `model`, `repository`).
- El menú por rol se arma con `th:if`; la seguridad real está en `SecurityConfig`.
- Datos ficticios. La cadena de hashes **detecta** alteraciones, no las impide: quien tenga acceso directo a la base de datos puede modificar filas (por eso el paso 8 funciona). Ver pendientes antes de producción.
