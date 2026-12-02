# MileStoneTrek v1.0.0 — Verificación de seguridad y decisión de release

Documento del cierre del Sprint 3. Las filas marcadas «Revisado en el código» se comprobaron leyendo y buscando en el código fuente; las marcadas «Probar» deben comprobarse al ejecutar con Docker Compose (guion del README).

## 1. Verificación de seguridad
| # | Control | Estado | Evidencia |
|---|---|---|---|
| S-01 | Contraseñas guardadas con BCrypt; mínimo 8 caracteres, una mayúscula y un número | Revisado en el código | `SecurityConfig#passwordEncoder`, `AuthController.CLAVE` |
| S-02 | Bloqueo a los 5 intentos fallidos; restablecimiento solo por el Administrador y cambio obligatorio | Revisado en el código · Probar | `Usuario#registrarFallo`, interceptor en `SecurityConfig`; guion Sprint 1 y paso 9 del Sprint 3 |
| S-03 | Cada ruta tiene regla de rol en el servidor, no solo en el menú | Revisado en el código · Probar | `SecurityConfig#filtros`; guion paso 10 |
| S-04 | CSRF activo: todos los formularios que modifican datos usan `th:action` (token automático); el único formulario `GET` es el filtro de auditoría | Revisado en el código | búsqueda de `<form` sin `th:action`: ninguno |
| S-05 | Ningún `GET` modifica datos; no existen rutas `PUT`/`PATCH`/`DELETE` | Revisado en el código | lista de `@GetMapping`/`@PostMapping` |
| S-06 | Sin XSS por plantillas: ningún `th:utext` ni JavaScript en línea con datos | Revisado en el código | búsqueda de `th:utext`, `th:inline`, `[[`: ninguno |
| S-07 | Sin inyección SQL: solo consultas derivadas y JPQL con parámetros nombrados | Revisado en el código | `AuditoriaRepository` usa `:usuario`, `:accion`, `:desde`, `:hasta` |
| S-08 | Historial de eventos y auditoría inmodificables desde la aplicación (entidad `@Immutable`, repositorio sin delete/update, sin rutas de edición) | Revisado en el código · pruebas unitarias | `EventoViajeTest`, `AuditoriaTest` |
| S-09 | Manipulación del historial detectable (contenido, enlace, evento borrado, estado) | Pruebas unitarias · Probar | `AnalisisTest`; guion paso 8 |
| S-10 | La consulta pública solo expone estado básico, sin nombres ni hashes, con código aleatorio (UUID) | Revisado en el código · Probar | `QrController#publico`, `publico.html`; guion paso 5 |
| S-11 | Sin servicios, APIs ni scripts externos: Bootstrap por webjar, QR con ZXing local, sin CDN | Revisado en el código | `pom.xml`, plantillas |
| S-12 | Acceso del Cliente limitado a sus propios viajes | Revisado en el código · Probar | `ClienteController`, `QrController#qr`; guion paso 6 |
| S-13 | Datos ficticios; sin datos personales reales (Ley 1581 de 2012) | Compromiso del equipo | Plan de trabajo |

## 2. Pendientes antes de usar con datos reales
Ninguno de estos puntos bloquea la entrega académica con datos ficticios, pero **sí** deben resolverse antes de producción.

| # | Pendiente | Por qué importa |
|---|---|---|
| P-01 | Cambiar `root`/`root` de MySQL y la clave `Admin1234` del Administrador de demostración, y quitar el recuadro con esas credenciales de `login.html` | Están en el repositorio y en la pantalla de inicio |
| P-02 | Servir por HTTPS (proxy inverso) y marcar la cookie de sesión como `Secure` | Hoy las contraseñas viajan en HTTP |
| P-03 | Proteger la base de datos contra escritura directa: usuario de aplicación sin `UPDATE`/`DELETE` sobre `eventos_viaje` y `auditoria`, o disparadores que lo impidan | La cadena de hashes **detecta** alteraciones pero no las impide; quien tenga acceso a MySQL puede modificar filas (paso 8 del guion) |
| P-04 | Guardar copias o anclar periódicamente el último hash de cada viaje fuera de la base de datos | Un atacante con acceso total podría reconstruir una cadena completa nueva; además, borrar los últimos eventos que no cambian el estado (por ejemplo, un punto de control final) no se detecta con la cadena sola |
| P-05 | Limitar la frecuencia de intentos sobre `/q/{codigo}` y `/login` | Hoy no hay límite; el código UUID hace inviable adivinar un viaje, pero sí se puede hacer fuerza bruta de inicios de sesión por IP |
| P-06 | Mensajes de inicio de sesión que no revelen si una cuenta está pendiente, bloqueada o desactivada | Hoy permiten saber qué correos existen (decisión de usabilidad del Sprint 1) |
| P-07 | Cambiar `spring.jpa.hibernate.ddl-auto=update` por migraciones (Flyway) y `spring.thymeleaf.cache=true` | `update` no es apto para producción; el caché de plantillas mejora el rendimiento |
| P-08 | Ejecutar y firmar el guion de pruebas completo y `mvn test` con MySQL encendido | Lo verificado hasta ahora son pruebas unitarias del modelo y revisión del código |

## 3. Ejecutar con Docker Compose
1. `docker compose up --build` (la primera vez descarga Maven y las dependencias; tarda unos minutos).
2. Esperar el mensaje `Started MileStoneTrekApplication` y abrir http://localhost:8080.
3. Entrar como `admin@milestonetrek.com` / `Admin1234` y seguir el guion del README.
4. Para repetir desde cero: `docker compose down -v` (borra también la base de datos).

## 4. Decisión de release (la toma el Product Owner)
Se completa en la Sprint Review.

| Campo | Valor |
|---|---|
| Versión evaluada | v1.0.0 (Sprint 3) |
| Fecha de la Sprint Review | |
| Historias aceptadas | ☐ HU-01 a HU-05 · ☐ HU-06 a HU-09 · ☐ HU-10 a HU-12 |
| Guion de pruebas ejecutado y aprobado | ☐ Sí ☐ No |
| Decisión | ☐ Publicar · ☐ Publicar con condiciones · ☐ No publicar |
| Condiciones o pendientes aceptados (ver sección 2) | |
| Product Owner: Julián Barney Jaimes Rincón | Firma / fecha: |
