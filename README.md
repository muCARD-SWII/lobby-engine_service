# Lobby (salas-service) - muCARD

Servicio de **salas de juego** de muCARD. Permite crear una sala, unirse con un código de invitación, marcarse listo, iniciar la partida (que se crea en el Game Engine) y salir de la sala. También mantiene las **estadísticas** de cada jugador (partidas, victorias, rachas e historial) a partir de los eventos de partida que llegan por Kafka.

- Puerto: `8082`
- Swagger UI: http://127.0.0.1:8082/swagger-ui.html (JSON de OpenAPI en `/v3/api-docs`)

## Bounded context

Este servicio es dueño de tres cosas:

1. **Salas**: creación, código de invitación, participantes, estado (`ESPERANDO`, `EN_CURSO`, `FINALIZADA`) y regla de que un usuario solo esté en una sala activa a la vez.
2. **Inicio de partida**: valida las reglas del lobby (creador, jugadores mínimos, todos listos) y pide al Game Engine que cree la partida. El id de la partida es el id de la sala.
3. **Estadísticas**: resultados por jugador, abandonos y cálculo de victorias y rachas.

Lo que **no** hace: no juega ni calcula la lógica de las partidas (eso es el Game Engine) y no gestiona usuarios ni identidad (los ids de usuario llegan desde fuera). En el código no existe emparejamiento automático: solo hay unión por código de invitación.

## Arquitectura real

- Monolito Spring Boot (Java 21, Spring Boot 4.1.1) con un solo módulo.
- Capas: `controller` -> `service` -> `repository` (Spring Data JPA sobre PostgreSQL 17). Además hay un consumidor Kafka (`EventosPartidaListener`) y un cliente HTTP al Game Engine (`GameEngineClient`).
- **No es hexagonal.** No hay puertos (interfaces) ni adaptadores formales: los servicios dependen directamente de los repositorios JPA y de la clase concreta `GameEngineClient`, y las entidades JPA también contienen lógica de dominio (por ejemplo `Sala.agregarParticipante`). El listener de Kafka llama a los servicios directamente.
- **Sin autenticación.** No hay Spring Security. Los endpoints reciben el `usuarioId` en la ruta, la query o el cuerpo y lo dan por bueno. CORS está abierto (`@CrossOrigin` en los controllers). Por eso el servicio debe quedar en una red privada (en Docker se publica solo en `127.0.0.1`; el acceso remoto va por Tailscale desde el frontend).
- Esquema de base de datos manejado por Hibernate (`spring.jpa.hibernate.ddl-auto=update`). No hay Flyway ni Liquibase.
- Registro en Eureka habilitado por defecto (`EUREKA_CLIENT_SERVICEURL_DEFAULTZONE`, por defecto `http://localhost:8761/eureka/`). En Docker se desactiva con `EUREKA_CLIENT_ENABLED=false`. El cliente al Game Engine usa una URL directa, no el nombre del servicio.

## Endpoints REST

Las rutas no tienen prefijo (no hay `context-path`). Los errores de negocio devuelven un cuerpo `{status, error, mensaje, timestamp}`. Los errores de validación (`@Valid`) y de parámetros mal formados devuelven 400.

### Gestión de salas (`/salas`)

| Método | Ruta | Descripción | Parámetros |
|---|---|---|---|
| POST | `/salas/crearSala` | Crea una sala en `ESPERANDO`; el creador entra listo. Capacidad: `SOLO` exactamente 3; `SIXSEVEN` y `STOP99` de 2 a 4. Responde 201. | Cuerpo: `modoJuego`, `creadorId`, `capacidadMaxima` (1-10), `apodo` (opcional, máx. 20) |
| POST | `/salas/unirseSala` | Une al usuario a la sala con el código de invitación (sin distinguir mayúsculas ni espacios). | Cuerpo: `codigo`, `usuarioId`, `apodo` (opcional) |
| GET | `/salas/salaById/{salaId}` | Datos de la sala, incluida la cantidad de participantes. | Ruta: `salaId` (UUID) |
| GET | `/salas/participantes/{salaId}` | Participantes de la sala (apodo, listo, fecha de ingreso). | Ruta: `salaId` |
| PUT | `/salas/marcarListo/{salaId}` | Marca al participante como listo (solo en `ESPERANDO`). | Ruta: `salaId`; query: `usuarioId` |
| POST | `/salas/iniciarPartida/{salaId}` | Solo el creador, con jugadores suficientes y todos listos. Crea la partida en el Game Engine; si la acepta, la sala pasa a `EN_CURSO`. | Ruta: `salaId`; query: `usuarioId` |
| DELETE | `/salas/salirSala/{salaId}` | Sale de la sala (en espera o en curso). Responde 204. | Ruta: `salaId`; query: `usuarioId` |
| DELETE | `/salas/salirSalaActiva` | Sale de la sala activa del usuario sin indicar cuál. Idempotente (204 aunque no esté en ninguna). | Query: `usuarioId` |

### Estadísticas (`/estadisticas`)

| Método | Ruta | Descripción | Parámetros |
|---|---|---|---|
| GET | `/estadisticas/{usuarioId}` | Totales y desglose por modo. Si no ha jugado, todo es 0. | Ruta: `usuarioId` |
| GET | `/estadisticas/{usuarioId}/historial` | Partidas terminadas, las más recientes primero. | Ruta: `usuarioId`; query: `modo` (opcional, `SOLO`, `SIXSEVEN`, `STOP99`), `limite` (opcional, se ajusta a 1-50; por defecto 10) |

Definiciones: **victoria** = terminar en posición 1; todo lo demás (incluidos abandonar o ser eliminado) es **derrota**. **Racha actual** = victorias seguidas en las partidas más recientes. **Mejor racha** = la racha más larga del historial.

### Códigos de error por caso

- 400: datos inválidos, UUID mal formado, parámetro obligatorio ausente, `modo` o `limite` con tipo incorrecto.
- 403: solo en `iniciarPartida`, si el usuario no es el creador.
- 404: la sala no existe, o el usuario no pertenece a la sala (`marcarListo`, `salirSala`, `iniciarPartida`), o el código de invitación no existe.
- 409: regla de negocio (sala ya iniciada, sala llena, capacidad inválida para el modo, usuario ya en una sala activa, faltan jugadores o no todos están listos, sala ya finalizada al salir).
- 502: el Game Engine rechazó la partida (también si la clave interna no es válida).
- 503: no se pudo conectar con el Game Engine o no respondió a tiempo (timeouts de 3 s de conexión y 5 s de lectura por defecto).

## Eventos Kafka que consume

- Topic: `mucard.game.lifecycle` (configurable con `lobby.eventos-partida.topic`).
- Consumer group: `lobby`, `auto-offset-reset=earliest`.
- Se puede desactivar el consumidor con `LOBBY_EVENTOS_PARTIDA=false`.

| Tipo de evento | Efecto |
|---|---|
| `GameFinished` | Guarda el resultado de cada jugador (posición, puntaje solo en SixSeven) y pasa la sala a `FINALIZADA`. |
| `PlayerAbandoned` | Anota el abandono (cuenta como derrota) y libera al jugador de la sala. |
| `PlayerEliminated` | Libera al jugador de la sala (Stop99). |
| Otros (p. ej. `GameStarted`) | Se ignoran. |

Las operaciones son idempotentes ante mensajes repetidos. Los eventos mal formados o con un `gameId` que no es una sala del Lobby se ignoran con un log.

## Modelo de datos

| Tabla | Contenido | Restricciones principales |
|---|---|---|
| `sala` | Id, código de invitación, modo, creador, estado, capacidad, fecha de creación | `codigo` único |
| `participante_sala` | Sala, usuario, apodo (máx. 20), listo, fecha de ingreso | único (`sala_id`, `usuario_id`) |
| `resultado_partida` | Partida, usuario, modo, posición, total de jugadores, gano, abandono, puntaje, fecha de fin | único (`partida_id`, `usuario_id`); índice (`usuario_id`, `fecha_fin`) |
| `abandono_partida` | Partida, usuario que abandonó | único (`partida_id`, `usuario_id`) |

Enums: `EstadoSala` (`ESPERANDO`, `EN_CURSO`, `FINALIZADA`) y `ModoJuego` (`SOLO`, `SIXSEVEN`, `STOP99`).

## Variables de entorno

Se toman de `.env` (plantilla en `.env.example`). **No subas `.env` al repositorio.** Cambia los valores `CAMBIAR_PASSWORD` y `MISMO_VALOR...` antes de usarlo.

| Variable | Obligatoria | Para qué |
|---|---|---|
| `POSTGRES_USER` / `POSTGRES_PASSWORD` | Sí | Usuario y contraseña del contenedor PostgreSQL (`sala_service`). |
| `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | Sí | Credenciales con las que el servicio se conecta a la base. Deben coincidir con las de arriba. |
| `GAME_ENGINE_URL` | Sí | URL del Game Engine. En Docker se sobrescribe a `http://game-engine:8000`. Sin valor, el servicio no arranca. |
| `GAME_ENGINE_INTERNAL_KEY` | Sí | Clave que se envía en el header `X-Internal-Key`. Debe ser igual a la clave interna del Game Engine. |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Sí | Brokers de Kafka. En Docker se sobrescribe a `kafka:9092`. Para ejecución local, `localhost:29092`. |
| `SPRING_DATASOURCE_URL` | No | Se fija en `application.properties` a `localhost:5433`; Docker lo sobrescribe. |
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | No | URL de Eureka (por defecto `http://localhost:8761/eureka/`). |
| `EUREKA_CLIENT_ENABLED` | No | Pon `false` para no registrarse en Eureka (Docker lo hace). |
| `LOBBY_EVENTOS_PARTIDA` | No | `true` (por defecto) o `false` para desactivar el consumidor Kafka. |

## Cómo levantarlo con Docker

El `docker-compose.yml` levanta el Lobby y su PostgreSQL (`postgres:17`). Usa la red externa `mucard-net`, donde también deben estar el Game Engine (`game-engine:8000`) y Kafka (`kafka:9092`), que se levantan desde el repositorio de `game-engine_service`.

```bash
# Una sola vez, para crear la red compartida
docker network create mucard-net

# Configuración local
cp .env.example .env
# edita .env: contraseñas y GAME_ENGINE_INTERNAL_KEY

# Construir y levantar
docker compose up -d --build
```

Puertos publicados solo en el host local: API y Swagger en `127.0.0.1:8082`, PostgreSQL en `127.0.0.1:5433`.

## Swagger, salud y métricas

- Swagger UI: http://127.0.0.1:8082/swagger-ui.html
- OpenAPI JSON: http://127.0.0.1:8082/v3/api-docs
- Salud: http://127.0.0.1:8082/health (Actuator; base path `/`)
- Métricas Prometheus: http://127.0.0.1:8082/metrics (Micrometer, mapeado de `/actuator/prometheus` a `/metrics`)

Solo se exponen `health` y `prometheus`. No hay `/actuator/...`.

## Monitoreo (referencia)

Según el equipo, el stack de monitoreo vive en el Game Engine: Prometheus en `127.0.0.1:9090` y Grafana en `127.0.0.1:3000`. Esto no se verificó desde este repositorio; la configuración de scrape de este servicio (su `/metrics`) no está aquí.

## Desarrollo local

- Requiere Java 21. Para ejecutar fuera de Docker hacen falta PostgreSQL en `localhost:5433` (base `sala_service`), Kafka en `localhost:29092` y el Game Engine en `GAME_ENGINE_URL`.
- Tests: `./mvnw test`. Hay 29 casos en `src/test` (servicios, listener de Kafka y arranque del contexto).

## Pendientes y decisiones del equipo

- Autenticación: definir cómo se identifica al usuario (token de Identity o confianza en la red).
- Credenciales de la base duplicadas en `POSTGRES_*` y `SPRING_DATASOURCE_*`; pueden desincronizarse.
- `RestTemplateConfig` (RestTemplate con `@LoadBalanced`) no lo usa ninguna clase.
- `salirSala` en `EN_CURSO` no notifica al Game Engine.
- Si `PlayerAbandoned` llega después de `GameFinished`, el resultado no queda marcado como abandono.
- El error 502 devuelve al cliente el cuerpo de respuesta del Game Engine.
- Esquema con `ddl-auto=update` y `show-sql=true`; para producción conviene migraciones y `validate`.
