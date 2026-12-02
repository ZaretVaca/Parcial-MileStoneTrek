# MileStoneTrek — Especificación del Sprint 3 (HU-10 a HU-12)

Requisitos en notación EARS y criterios de aceptación Given/When/Then. Meta del sprint: *cada viaje tiene un código QR que muestra su estado sin iniciar sesión, el sistema genera alertas y un semáforo de estado, el Auditor verifica la integridad y consulta la auditoría, y el producto llega con trazabilidad completa.*

## Decisiones tomadas al especificar (para aprobar en la Puerta del cambio)
| # | Decisión | Por qué |
|---|---|---|
| D1 | Semáforo: **rojo** si falla la integridad, el peso difiere más del 1 % o el precinto no coincide; **amarillo** si solo hay novedades; **verde** sin alertas | El plan nombra los tres colores pero no los criterios |
| D2 | Las alertas y el semáforo se **calculan en vivo** a partir de los eventos; no se guardan | Una alerta guardada podría quedar desincronizada o ser alterada |
| D3 | Exactamente 1 % de diferencia **no** alerta; solo «mayor al 1 %» | Es lo que dice el plan |
| D4 | El QR codifica una dirección con un **código aleatorio (UUID)**, no el número del viaje | Con el número, cualquiera podría recorrer los viajes de otros |
| D5 | La consulta pública muestra solo: código, estado, semáforo, carga, peso declarado y recorrido (evento, fecha y ubicación de los puntos de control). **Sin nombres, sin hashes, sin autores** | Ley 1581 de 2012: minimizar datos personales; «estado básico» |
| D6 | El Cliente tiene vistas propias (**Mis cargas**): sus viajes, su estado, su QR y el recorrido sin autores ni hashes | HU-10: «ver mis cargas»; solo lo suyo |
| D7 | Se audita: sesión (éxito, fallo, bloqueo, cierre), registro de cuentas, roles, activar/desactivar, contraseñas, camiones, viajes, eventos y verificaciones. **No** se auditan las consultas, incluida la pública | «Cada operación queda auditada»; las lecturas generarían ruido |
| D8 | Solo el Auditor ve Integridad y Auditoría | Tabla 2: el Auditor «solo consulta» y verifica |
| D9 | El semáforo se muestra también a Despachador, Conductor, Supervisor, Administrador y Cliente | Es información operativa útil; solo la verificación explícita es del Auditor |

## HU-10 — Mis cargas y QR (Cliente / Receptor)
| ID | Requisito (EARS) |
|---|---|
| R-10.1 | **Cuando** el Cliente abra «Mis cargas», **el sistema deberá** listar únicamente los viajes en los que él es el cliente, con su estado y su semáforo. |
| R-10.2 | **Si** el Cliente pide el detalle de un viaje que no es suyo, **entonces el sistema deberá** rechazarlo y volver a su lista con un aviso. |
| R-10.3 | **Cuando** se cree un viaje, **el sistema deberá** asignarle un código público aleatorio y mostrar un código QR (generado con ZXing) que lleve a la consulta pública de ese viaje. |
| R-10.4 | **Cuando** cualquier persona abra la dirección del QR, **el sistema deberá** mostrar el estado básico del viaje sin pedir inicio de sesión (D5). |
| R-10.5 | **Si** el código del QR no existe, **entonces el sistema deberá** responder «no encontrado». |
| R-10.6 | **El sistema no deberá** permitir ninguna operación de escritura desde la consulta pública: solo `GET /q/{codigo}` es público. |
| R-10.7 | **Mientras** el usuario sea Cliente, **el sistema deberá** denegar el acceso a `/viajes`, `/integridad` y `/auditoria`. |

- **CA-10.1** Given Ana con un viaje y Beto con otro, When Ana abre «Mis cargas», Then ve solo el suyo.
- **CA-10.2** Given el viaje de Beto, When Ana abre `/mis-cargas/{id}` de ese viaje, Then vuelve a su lista con un aviso.
- **CA-10.3** Given un viaje, When se abre su detalle, Then se muestra un QR que, al escanearlo, abre `/q/{codigo}` con el estado, sin iniciar sesión.
- **CA-10.4** Given la consulta pública, When se revisa su contenido, Then no aparecen nombres de personas, hashes ni botones de acción.
- **CA-10.5** Given un código inexistente, When se abre `/q/abc`, Then responde 404.
- **CA-10.6** Given una persona sin sesión, When intenta `POST` sobre `/q/{codigo}` o abre `/viajes`, Then no puede (la escritura se rechaza y `/viajes` redirige al inicio de sesión).
- **CA-10.7** Given un viaje del Sprint 2 sin código público, When arranca la aplicación, Then recibe uno.
- **CA-10.8** Given dos viajes, Then sus códigos públicos son distintos y de 36 caracteres.

## HU-11 — Integridad, alertas y semáforo (Auditor)
| ID | Requisito (EARS) |
|---|---|
| R-11.1 | **Cuando** el Auditor pulse «Verificar integridad», **el sistema deberá** recorrer la cadena de hashes (contenido de cada evento, enlace con el anterior, numeración consecutiva y estado del viaje coherente con su historial), mostrar el resultado y dejarlo en la auditoría. |
| R-11.2 | **Si** un evento fue alterado, falta un evento o el estado del viaje no corresponde a su historial, **entonces el sistema deberá** marcar el viaje en rojo e indicar el primer evento afectado. |
| R-11.3 | **Si** el peso en destino difiere más del 1 % del peso en origen, **entonces el sistema deberá** generar una alerta de diferencia de peso (rojo). |
| R-11.4 | **Si** el precinto confirmado no coincide con el registrado al cargar, **entonces el sistema deberá** generar una alerta de precinto distinto (rojo). |
| R-11.5 | **Cuando** haya una novedad registrada, **el sistema deberá** generar una alerta por cada una (amarillo). |
| R-11.6 | **El sistema deberá** mostrar el semáforo de cada viaje según D1: rojo, amarillo o verde. |
| R-11.7 | **Mientras** el usuario no sea Auditor, **el sistema deberá** denegar la verificación y la pantalla de Integridad. |

- **CA-11.1** Given un viaje completo con pesos 28,450 → 28,400 y el mismo precinto, When se analiza, Then es **verde**, íntegro y sin alertas.
- **CA-11.2** Given origen 20,000 y destino 19,800 (1 % exacto), Then no hay alerta; Given destino 19,799 o 20,201, Then alerta de peso y **rojo**.
- **CA-11.3** Given precinto `PR-1` al cargar y `PR-2` al confirmar, Then alerta de precinto distinto y **rojo**.
- **CA-11.4** Given dos novedades, Then hay dos alertas amarillas y el semáforo es **amarillo**.
- **CA-11.5** Given una novedad y un precinto distinto, Then el semáforo es **rojo** y las alertas rojas se listan primero.
- **CA-11.6** Given un viaje con el peso de un evento alterado en la base de datos, When se verifica, Then es **rojo** e indica ese evento.
- **CA-11.7** Given un evento alterado cuyo hash fue recalculado, Then se detecta en el evento siguiente («no enlaza»).
- **CA-11.8** Given un evento intermedio borrado, Then se indica cuál falta; Given la entrega borrada, Then se detecta por el estado del viaje.
- **CA-11.9** Given un Despachador, When envía `POST /viajes/{id}/integridad`, Then recibe 403.

## HU-12 — Auditoría (Auditor)
| ID | Requisito (EARS) |
|---|---|
| R-12.1 | **Cuando** ocurra una operación auditada (D7), **el sistema deberá** registrar fecha y hora, usuario (correo), acción y detalle. |
| R-12.2 | **Cuando** el Auditor filtre por usuario, acción o rango de fechas, **el sistema deberá** mostrar solo los registros que cumplan todos los filtros, del más reciente al más antiguo, hasta 500. El día final se incluye completo. |
| R-12.3 | **Si** la fecha inicial es posterior a la final, **entonces el sistema deberá** mostrar un error y ningún registro. |
| R-12.4 | **El sistema no deberá** permitir editar ni borrar registros de auditoría. |
| R-12.5 | **Mientras** el usuario no sea Auditor, **el sistema deberá** denegar `/auditoria`. |

- **CA-12.1** Given que Pedro crea un viaje, Then existe un registro «Creación de viaje» con su correo y el código del viaje.
- **CA-12.2** Given 5 intentos fallidos con la clave de Ana, Then hay cinco «Intento de sesión fallido» y una «Cuenta bloqueada».
- **CA-12.3** Given registros de varios usuarios, When se filtra `pedro@`, Then solo aparecen los de Pedro (sin distinguir mayúsculas).
- **CA-12.4** Given el filtro de acción «Verificación de integridad», Then solo aparecen verificaciones.
- **CA-12.5** Given desde 20/11 y hasta 25/11, Then se incluyen los registros del 25/11 hasta las 23:59.
- **CA-12.6** Given desde 25/11 y hasta 20/11, Then aparece el error.
- **CA-12.7** Given un registro, When el código intenta actualizarlo o borrarlo, Then lanza `IllegalStateException`.
- **CA-12.8** Given un Conductor, When abre `/auditoria`, Then recibe 403.

## Matriz de trazabilidad
| Requisito | Criterios | Prueba | Código |
|---|---|---|---|
| R-10.1, R-10.2, R-10.7 | CA-10.1, CA-10.2 | Manual (guion 6) | `ClienteController`, `SecurityConfig` |
| R-10.3 | CA-10.3, CA-10.7, CA-10.8 | `AnalisisTest.cadaViajeTieneUnCodigoPublico...`; manual (guion 5); QR decodificado con un lector | `Viaje#codigoPublico`, `QrController#qr`, `MileStoneTrekApplication#codigosPublicos` |
| R-10.4, R-10.5, R-10.6 | CA-10.4 – CA-10.6 | Manual (guion 5) | `QrController#publico`, `publico.html`, `SecurityConfig` |
| R-11.1, R-11.2 | CA-11.6 – CA-11.8 | `AnalisisTest.alterarElContenido...`, `alterarUnEventoYRecalcular...`, `borrarUnEventoIntermedio...`, `borrarLaEntrega...`, `unViajeSinEventos...`, `unEventoCopiado...`; manual (guion 8) | `Viaje#verificarIntegridad`, `IntegridadController#verificar` |
| R-11.3 | CA-11.2 | `AnalisisTest.unaDiferenciaDeExactamenteUnoPorCiento...`, `masDeUnoPorCiento...`, `masPesoEnDestino...` | `Viaje#analizar` |
| R-11.4 | CA-11.3 | `AnalisisTest.unPrecintoDistintoEsRojo` | `Viaje#analizar` |
| R-11.5, R-11.6 | CA-11.1, CA-11.4, CA-11.5 | `AnalisisTest.viajeSinProblemasEsVerde`, `lasNovedadesSonAmarillas...`, `unaAlertaRojaPrevalece...`, `analizaVariosViajes...` | `Analisis`, `Viaje#analizar` |
| R-11.7 | CA-11.9 | Manual (guion 10) | `SecurityConfig` |
| R-12.1 | CA-12.1, CA-12.2 | `AuditoriaTest.registraUsuarioAccionYFecha`; manual (guion 9) | `Auditoria#de` y las llamadas en cada controlador y en `SecurityConfig` |
| R-12.2, R-12.3 | CA-12.3 – CA-12.6 | Manual (guion 9) | `AuditoriaController`, `AuditoriaRepository` |
| R-12.4 | CA-12.7 | `AuditoriaTest.elRegistroRechazaActualizarYBorrar` | `Auditoria`, `AuditoriaRepository` |
| R-12.5 | CA-12.8 | Manual (guion 10) | `SecurityConfig` |
