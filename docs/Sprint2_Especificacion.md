# MileStoneTrek — Especificación del Sprint 2 (HU-06 a HU-09)

Requisitos en notación EARS y criterios de aceptación Given/When/Then. Meta del sprint: *el Despachador crea viajes rechazando la sobrecarga, el Conductor registra eventos encadenados con hash, el Supervisor de bodega registra el pesaje y cualquier rol autorizado consulta el historial sin poder editarlo ni borrarlo.*

## Decisiones tomadas al especificar (para aprobar en la Puerta del cambio)
| # | Decisión | Por qué |
|---|---|---|
| D1 | Al crear el viaje el sistema registra automáticamente el evento **Despacho** (evento 1) | El objetivo del producto dice «desde el despacho hasta la entrega»; así el peso declarado queda protegido por el hash |
| D2 | Orden del viaje: cargue → ruta → pesaje en destino y precinto confirmado → entrega | Evita entregas sin pesaje ni precinto y deja el historial completo al cerrarse |
| D3 | Precinto, pesaje en origen, pesaje en destino y precinto confirmado se registran **una sola vez** | Un segundo valor haría ambigua la comparación del Sprint 3 |
| D4 | Administrador, Despachador, Supervisor y Auditor ven todos los viajes; el Conductor, solo los suyos | HU-09 dice «cualquier rol autorizado» |
| D5 | El Cliente no accede a viajes en este sprint | «Ver mis cargas» y el QR son HU-10 (Sprint 3) |
| D6 | Peso en toneladas, mayor que 0, máximo 3 decimales; en pesajes, hasta 200 t | Precisión de kilo; evita valores absurdos |

## HU-06 — Crear viaje (Despachador)
| ID | Requisito (EARS) |
|---|---|
| R-06.1 | **Cuando** el Despachador envíe cliente, camión, conductor, tipo de carga y peso declarado válidos, **el sistema deberá** crear el viaje en estado *Despachado* y registrar el evento 1 *Despacho*. |
| R-06.2 | **Si** el peso declarado es mayor que la capacidad del camión, **entonces el sistema deberá** rechazar el viaje e indicar ambos valores. Un peso igual a la capacidad se admite. |
| R-06.3 | **Si** el cliente no es una cuenta activa con rol Cliente, el conductor no es una cuenta activa con rol Conductor, o el tipo de carga o el peso son inválidos, **entonces el sistema deberá** rechazar el viaje con un mensaje claro. |
| R-06.4 | **Mientras** el usuario no tenga rol Despachador, **el sistema deberá** denegar la creación de viajes. |

- **CA-06.1** Given un camión de 32 t, When el Despachador crea un viaje de 28,5 t, Then el viaje queda *Despachado* y su historial tiene el evento 1 *Despacho*.
- **CA-06.2** Given un camión de 32 t, When declara 40 t, Then se rechaza y no se crea el viaje ni su evento.
- **CA-06.3** Given un camión de 32 t, When declara 32 t, Then se crea; When declara 32,001 t, Then se rechaza.
- **CA-06.4** Given un peso `0`, `-5`, `abc` o `1,2345`, When se envía el formulario, Then se rechaza.
- **CA-06.5** Given un usuario Conductor, When envía `POST /viajes`, Then recibe 403.

## HU-07 — Eventos del viaje con hash encadenado (Conductor)
| ID | Requisito (EARS) |
|---|---|
| R-07.1 | **Cuando** el Conductor asignado registre un evento (cargue, precinto, punto de control, novedad o entrega), **el sistema deberá** guardarlo con número consecutivo, fecha y hora, autor y el hash SHA-256 del evento anterior. |
| R-07.2 | **Mientras** el viaje esté *Despachado*, **el sistema deberá** admitir solo el cargue; el cargue pasa el viaje a *En curso* y no se repite. |
| R-07.3 | **Si** falta el número de precinto (3 a 40 caracteres: letras, números o guion), o falta el texto de un punto de control o novedad, **entonces el sistema deberá** rechazar el evento. |
| R-07.4 | **Cuando** el Conductor registre la entrega, **el sistema deberá** exigir que existan el pesaje en destino y el precinto confirmado, pasar el viaje a *Entregado* y cerrar el historial. |
| R-07.5 | **Si** el Conductor intenta registrar un evento en un viaje que no tiene asignado, o un tipo de evento que no es de su rol, **entonces el sistema deberá** rechazarlo. |

- **CA-07.1** Given un viaje recién creado, When el Conductor registra *Cargue*, Then el evento 2 guarda como hash anterior el hash del evento 1 y el viaje queda *En curso*.
- **CA-07.2** Given un viaje *Despachado*, When el Conductor intenta registrar *Precinto*, Then se rechaza: primero el cargue.
- **CA-07.3** Given un viaje *En curso*, When registra *Punto de control* con «Peaje Papiros», Then se guarda; When lo repite en otro peaje, Then también se guarda.
- **CA-07.4** Given un viaje *En curso* sin pesaje en destino, When el Conductor intenta la *Entrega*, Then se rechaza y la opción no se ofrece en el formulario.
- **CA-07.5** Given un viaje *Entregado*, When se intenta cualquier evento, Then se rechaza.
- **CA-07.6** Given dos eventos encadenados, When se altera un dato del primero, Then su hash recalculado ya no coincide con el guardado ni con el «hash anterior» del segundo.
- **CA-07.7** Given dos Conductores, When uno intenta registrar en el viaje del otro, Then se rechaza.

## HU-08 — Pesaje y confirmación de precinto (Supervisor de bodega)
| ID | Requisito (EARS) |
|---|---|
| R-08.1 | **Cuando** el Supervisor de bodega registre el pesaje en origen o en destino con un peso válido, **el sistema deberá** guardarlo como evento de la cadena de hashes. |
| R-08.2 | **Cuando** el Supervisor confirme el número de precinto, **el sistema deberá** guardarlo como evento de la cadena de hashes. |
| R-08.3 | **Mientras** el Conductor no haya registrado el cargue, **el sistema deberá** rechazar los registros de bodega; el pesaje en destino exige el de origen y la confirmación exige el precinto del Conductor; cada uno se registra una sola vez. |
| R-08.4 | **Mientras** el usuario no tenga rol Supervisor de bodega, **el sistema deberá** denegar el registro de pesajes. |

- **CA-08.1** Given un viaje *En curso*, When el Supervisor registra *Pesaje en origen* 28,450, Then el evento queda con peso 28,450 t y su hash.
- **CA-08.2** Given un viaje sin pesaje en origen, When intenta el *Pesaje en destino*, Then se rechaza.
- **CA-08.3** Given un viaje sin precinto del Conductor, When intenta *Precinto confirmado*, Then se rechaza.
- **CA-08.4** Given un pesaje en origen ya registrado, When intenta otro, Then se rechaza.
- **CA-08.5** Given un peso `0`, vacío o mayor que 200 t, When se envía, Then se rechaza.
- **CA-08.6** Given un usuario Conductor, When envía `POST /viajes/{id}/pesaje`, Then recibe 403.

## HU-09 — Historial inmodificable
| ID | Requisito (EARS) |
|---|---|
| R-09.1 | **Cuando** un rol autorizado abra un viaje, **el sistema deberá** mostrar su historial ordenado por número con fecha y hora, evento, detalle, peso, precinto, autor y hash. |
| R-09.2 | **El sistema no deberá** ofrecer ni aceptar la edición o el borrado de eventos. |
| R-09.3 | **Mientras** el usuario sea Conductor, **el sistema deberá** mostrar solo sus viajes asignados. |

- **CA-09.1** Given un viaje con eventos, When un Auditor lo abre, Then ve la lista completa en orden y sin formularios.
- **CA-09.2** Given cualquier rol, When intenta `PUT`, `PATCH` o `DELETE` sobre un evento, Then no existe la ruta.
- **CA-09.3** Given un evento cargado, When el código intenta actualizarlo o borrarlo, Then la entidad lanza `IllegalStateException`.
- **CA-09.4** Given dos Conductores, When uno abre `/viajes/{id}` de un viaje del otro, Then vuelve a su lista con un aviso.

## Matriz de trazabilidad
| Requisito | Criterios | Prueba | Código |
|---|---|---|---|
| R-06.1, R-06.3 | CA-06.1, CA-06.4 | Manual (guion paso 2); `ViajeTest.parsearToneladas*` | `ViajeController#crear`, `Viaje#parsearToneladas` |
| R-06.2 | CA-06.2, CA-06.3 | `ViajeTest.camionAdmiteHastaSuCapacidadExacta`; manual paso 2 | `Camion#admite` |
| R-06.4 | CA-06.5 | Manual (403 con Conductor) | `SecurityConfig` |
| R-07.1 | CA-07.1, CA-07.6 | `EventoViajeTest.elPrimerEventoParteDelHashInicial`, `cadaEventoGuardaElHashDelAnterior`, `editarUnEventoViejoRompeLaCadena` | `EventoViaje#registrar`, `#calcularHash` |
| R-07.2, R-07.4 | CA-07.2, CA-07.4, CA-07.5 | `ViajeTest.viajeNuevoEmpiezaDespachado...`, `despuesDelCargue...`, `laEntregaExige...` | `Viaje#motivoRechazo`, `#aplicar` |
| R-07.3 | CA-07.3 | `EventoViajeTest.validaLosDatosSegunElTipo` | `EventoViaje#errorDeDatos` |
| R-07.5 | CA-07.7 | Manual (dos conductores) | `EventoController#registrar` |
| R-08.1, R-08.2 | CA-08.1, CA-08.5 | `EventoViajeTest.elPesoYElPrecintoEntranEnElHash`, `validaLosDatosSegunElTipo` | `EventoController#registrarPesaje` |
| R-08.3 | CA-08.2 – CA-08.4 | `ViajeTest.elPesajeDeDestinoExige...`, `precintoYPesajesSoloSeRegistranUnaVez` | `Viaje#motivoRechazo` |
| R-08.4 | CA-08.6 | Manual (403 con Conductor) | `SecurityConfig` |
| R-09.1, R-09.3 | CA-09.1, CA-09.4 | Manual (guion pasos 6 y 7) | `ViajeController#detalle`, `viaje.html` |
| R-09.2 | CA-09.2, CA-09.3 | `EventoViajeTest.elEventoRechazaActualizarYBorrar` | `EventoViaje`, `EventoViajeRepository` |
