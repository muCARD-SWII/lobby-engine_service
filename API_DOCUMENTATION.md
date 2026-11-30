# API Documentation — muCARD Lobby (Salas Service)

> Documento generado a partir del código fuente del repositorio `lobby`
> (`src/main/java/co/edu/uptc/salas_service/`). El repositorio no tiene README; todo lo descrito aquí sale
> del código. Los valores de ejemplo (UUID, códigos, fechas) son ilustrativos; los nombres de campos y los
> mensajes de error son reales.

---

## 1. Descripción del microservicio

El Lobby (nombre interno `salas-service`, descripción OpenAPI: *"Gestión de salas y emparejamiento"*) gestiona
las **salas de espera** previas a una partida:

- Crear una sala para un modo de juego; se genera un **código de invitación** de 6 caracteres.
- Unirse a una sala con ese código.
- Consultar la sala y sus participantes.
- Marcarse como listo.
- Iniciar la partida (solo el creador, con todos los jugadores listos).
- Salir de la sala antes de que inicie.

| Atributo | Valor |
|---|---|
| Lenguaje / framework | Java 21 + Spring Boot 4.1.1 (Spring Web MVC, Spring Data JPA, Validation) |
| Arquitectura | Capas: Controller → Service → Repository |
| Base de datos | PostgreSQL 17 |
| Descubrimiento | Cliente Eureka (Spring Cloud Netflix) |
| Puerto | `8082` |
| Documentación interactiva | Swagger UI de springdoc (`/swagger-ui.html`) |

---

## 2. Resumen de endpoints

Ruta base: `/salas` (`controller/SalaController.java`).

| Método | Ruta | Parámetros | Respuesta OK | Descripción |
|---|---|---|---|---|
| POST | `/salas/crearSala` | Body `CrearSalaDTO` | `201` `SalaRespuestaDTO` | Crear sala (el creador entra automáticamente) |
| POST | `/salas/unirseSala` | Body `UnirseSalaDTO` | `200` `SalaRespuestaDTO` | Unirse con código de invitación |
| GET | `/salas/salaById/{salaId}` | Path `salaId` (UUID) | `200` `SalaRespuestaDTO` | Consultar una sala |
| GET | `/salas/participantes/{salaId}` | Path `salaId` (UUID) | `200` `ParticipanteRespuestaDTO[]` | Listar participantes |
| PUT | `/salas/marcarListo/{salaId}` | Path `salaId`, query `usuarioId` (UUID) | `200` `SalaRespuestaDTO` | Marcarse como listo |
| POST | `/salas/iniciarPartida/{salaId}` | Path `salaId`, query `usuarioId` (UUID) | `200` `SalaRespuestaDTO` | Iniciar la partida |
| DELETE | `/salas/salirSala/{salaId}` | Path `salaId`, query `usuarioId` (UUID) | `204` sin cuerpo | Salir de la sala |
| DELETE | `/salas/salirSalaActiva` | Query `usuarioId` (UUID) | `204` sin cuerpo | Salir de la sala activa del usuario, sin indicar cuál |

Todas las peticiones con cuerpo usan `Content-Type: application/json`.

---

## 3. DTOs

### 3.1 Entrada

**CrearSalaDTO** (`dto/CrearSalaDTO.java`)
| Campo | Tipo | Obligatorio | Validación (Bean Validation) | Mensaje |
|---|---|---|---|---|
| `modoJuego` | enum `ModoJuego` | Sí | `@NotNull` | `El modo de juego es obligatorio` |
| `creadorId` | UUID | Sí | `@NotNull` | `El identificador del creador es obligatorio` |
| `capacidadMaxima` | Integer | Sí | `@NotNull`, `@Min(1)`, `@Max(10)` | `La capacidad máxima es obligatoria` / `La capacidad mínima es 1` / `La capacidad máxima es 10` |

Validación adicional por modo (`SalaService.validarCapacidad`):

| Modo | Mínimo | Máximo |
|---|---|---|
| `SOLO` | 3 | 3 |
| `SIXSEVEN` | 2 | 6 |
| `STOP99` | 2 | 6 |

(El código marca estos límites con un `TODO` para ajustarlos.)

**UnirseSalaDTO** (`dto/UnirseSalaDTO.java`)
| Campo | Tipo | Obligatorio | Validación | Mensaje |
|---|---|---|---|---|
| `codigo` | String | Sí | `@NotBlank` | `El código de invitación es obligatorio` |
| `usuarioId` | UUID | Sí | `@NotNull` | `El identificador del usuario es obligatorio` |

El código se normaliza con `trim().toUpperCase()` antes de buscarlo.

### 3.2 Salida

**SalaRespuestaDTO** (`dto/SalaRespuestaDTO.java`)
| Campo | Tipo | Descripción |
|---|---|---|
| `id` | UUID | Id de la sala |
| `codigo` | String | Código de invitación (6 caracteres del alfabeto `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`) |
| `modoJuego` | enum | `SOLO`, `SIXSEVEN`, `STOP99` |
| `creadorId` | UUID | Usuario creador (puede cambiar si el creador sale) |
| `estado` | enum | `ESPERANDO`, `EN_CURSO`, `FINALIZADA` |
| `capacidadMaxima` | Integer | Capacidad de la sala |
| `fechaCreacion` | LocalDateTime | Sin zona horaria (p. ej. `2026-11-30T10:15:00.123456`) |
| `cantidadParticipantes` | long | Número de participantes actuales |

**ParticipanteRespuestaDTO** (`dto/ParticipanteRespuestaDTO.java`)
| Campo | Tipo | Descripción |
|---|---|---|
| `usuarioId` | UUID | Id del usuario |
| `listo` | boolean | Si está marcado como listo |
| `fechaIngreso` | LocalDateTime | Momento de ingreso |

> No incluye nickname ni nombre del usuario.

**ErrorRespuestaDTO** (`dto/ErrorRespuestaDTO.java`) — usado por `GlobalExceptionHandler`
| Campo | Tipo | Descripción |
|---|---|---|
| `status` | int | Código HTTP |
| `error` | String | Frase del estado HTTP (`Not Found`, `Conflict`, ...) |
| `mensaje` | String | Mensaje del error |
| `timestamp` | LocalDateTime | Momento del error |

### 3.3 Enums

| Enum | Valores |
|---|---|
| `ModoJuego` | `SOLO`, `SIXSEVEN`, `STOP99` |
| `EstadoSala` | `ESPERANDO`, `EN_CURSO`, `FINALIZADA` |

> Ningún flujo del código actual cambia una sala a `FINALIZADA`.

---

## 4. Endpoints en detalle

### 4.1 `POST /salas/crearSala`

Crea la sala con estado `ESPERANDO`, genera un código único y agrega al creador como participante **ya listo**.

**Request**
```http
POST /salas/crearSala HTTP/1.1
Host: localhost:8082
Content-Type: application/json

{
  "modoJuego": "STOP99",
  "creadorId": "3f1c2a7e-8b4d-4c6a-9e2f-1a2b3c4d5e6f",
  "capacidadMaxima": 4
}
```

**Response `201 Created`**
```json
{
  "id": "b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f",
  "codigo": "K7M2QX",
  "modoJuego": "STOP99",
  "creadorId": "3f1c2a7e-8b4d-4c6a-9e2f-1a2b3c4d5e6f",
  "estado": "ESPERANDO",
  "capacidadMaxima": 4,
  "fechaCreacion": "2026-11-30T10:15:00.123456",
  "cantidadParticipantes": 1
}
```

**Errores**
| Código | `mensaje` |
|---|---|
| 400 | Mensajes de validación unidos por `; ` (p. ej. `El modo de juego es obligatorio; La capacidad máxima es obligatoria`) |
| 409 | `Para el modo STOP99 la capacidad debe estar entre 2 y 6` |
| 409 | `El usuario ya está en una sala activa` |

Ejemplo de error:
```json
{
  "status": 409,
  "error": "Conflict",
  "mensaje": "Para el modo SOLO la capacidad debe estar entre 3 y 3",
  "timestamp": "2026-11-30T10:15:02.456789"
}
```

---

### 4.2 `POST /salas/unirseSala`

**Request**
```http
POST /salas/unirseSala HTTP/1.1
Host: localhost:8082
Content-Type: application/json

{
  "codigo": "k7m2qx",
  "usuarioId": "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d"
}
```

**Response `200 OK`**
```json
{
  "id": "b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f",
  "codigo": "K7M2QX",
  "modoJuego": "STOP99",
  "creadorId": "3f1c2a7e-8b4d-4c6a-9e2f-1a2b3c4d5e6f",
  "estado": "ESPERANDO",
  "capacidadMaxima": 4,
  "fechaCreacion": "2026-11-30T10:15:00.123456",
  "cantidadParticipantes": 2
}
```
El nuevo participante entra con `listo = false`.

**Errores**
| Código | `mensaje` |
|---|---|
| 400 | `El código de invitación es obligatorio` / `El identificador del usuario es obligatorio` |
| 404 | `No existe una sala con ese código` |
| 409 | `La sala ya no admite nuevos jugadores` (estado distinto de `ESPERANDO`) |
| 409 | `La sala está llena` |
| 409 | `El usuario ya está en una sala activa` |

---

### 4.3 `GET /salas/salaById/{salaId}`

**Request**
```http
GET /salas/salaById/b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f HTTP/1.1
Host: localhost:8082
```

**Response `200 OK`** — `SalaRespuestaDTO` (mismo formato que en §4.1).

**Errores**
| Código | `mensaje` |
|---|---|
| 404 | `La sala no existe` |

---

### 4.4 `GET /salas/participantes/{salaId}`

**Request**
```http
GET /salas/participantes/b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f HTTP/1.1
Host: localhost:8082
```

**Response `200 OK`**
```json
[
  {
    "usuarioId": "3f1c2a7e-8b4d-4c6a-9e2f-1a2b3c4d5e6f",
    "listo": true,
    "fechaIngreso": "2026-11-30T10:15:00.120001"
  },
  {
    "usuarioId": "9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d",
    "listo": false,
    "fechaIngreso": "2026-11-30T10:16:41.003512"
  }
]
```

**Errores**
| Código | `mensaje` |
|---|---|
| 404 | `La sala no existe` |

---

### 4.5 `PUT /salas/marcarListo/{salaId}?usuarioId={uuid}`

Marca al participante como listo (`listo = true`). No existe operación para desmarcarse.

**Request**
```http
PUT /salas/marcarListo/b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f?usuarioId=9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d HTTP/1.1
Host: localhost:8082
```

**Response `200 OK`** — `SalaRespuestaDTO`.

**Errores**
| Código | `mensaje` |
|---|---|
| 404 | `La sala no existe` |
| 404 | `No perteneces a esta sala` |
| 409 | `La sala ya inició` |

---

### 4.6 `POST /salas/iniciarPartida/{salaId}?usuarioId={uuid}`

Cambia el estado de la sala a `EN_CURSO`. Condiciones (en este orden):
1. `usuarioId` debe ser el `creadorId`.
2. La sala debe estar en `ESPERANDO`.
3. Debe haber al menos el mínimo de jugadores del modo (SOLO 3, SIXSEVEN 2, STOP99 2).
4. Todos los participantes deben estar listos.

**Request**
```http
POST /salas/iniciarPartida/b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f?usuarioId=3f1c2a7e-8b4d-4c6a-9e2f-1a2b3c4d5e6f HTTP/1.1
Host: localhost:8082
```

**Response `200 OK`**
```json
{
  "id": "b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f",
  "codigo": "K7M2QX",
  "modoJuego": "STOP99",
  "creadorId": "3f1c2a7e-8b4d-4c6a-9e2f-1a2b3c4d5e6f",
  "estado": "EN_CURSO",
  "capacidadMaxima": 4,
  "fechaCreacion": "2026-11-30T10:15:00.123456",
  "cantidadParticipantes": 2
}
```

**Errores**
| Código | `mensaje` |
|---|---|
| 403 | `Solo el creador puede iniciar la partida` |
| 404 | `La sala no existe` |
| 409 | `La sala ya inició` |
| 409 | `No hay jugadores suficientes para iniciar` |
| 409 | `Todos los jugadores deben estar listos` |

> ⚠️ **No crea la partida en el Game Engine.** El código contiene únicamente un comentario `TODO` con una
> llamada prevista vía `RestTemplate` a `http://JUEGO-SERVICE/juego/crearPartida`. Esa ruta no existe en el
> Game Engine (su endpoint real es `POST /api/games`).

---

### 4.7 `DELETE /salas/salirSala/{salaId}?usuarioId={uuid}`

Elimina al participante de la sala. Se permite en `ESPERANDO` y en `EN_CURSO` (por ejemplo, si el
jugador dejó la mesa sin que llegara el evento de Kafka).
- Si una sala en `ESPERANDO` queda vacía, **se elimina**; si estaba `EN_CURSO`, queda `FINALIZADA`.
- Si sale el creador de una sala en espera, el rol de creador pasa al participante con `fechaIngreso` más antigua.

**Request**
```http
DELETE /salas/salirSala/b2c4e6f8-1a3b-4c5d-8e7f-9a0b1c2d3e4f?usuarioId=9a8b7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d HTTP/1.1
Host: localhost:8082
```

**Response `204 No Content`** (sin cuerpo).

**Errores**
| Código | `mensaje` |
|---|---|
| 404 | `La sala no existe` |
| 404 | `No perteneces a esta sala` |
| 409 | `La partida de esta sala ya terminó` |

### 4.7.1 `DELETE /salas/salirSalaActiva?usuarioId={uuid}`

Saca al usuario de la sala activa (`ESPERANDO` o `EN_CURSO`) en la que esté, con las mismas reglas de
`salirSala`, sin necesidad de conocer el id de la sala. Sirve para recuperarse del error
`El usuario ya está en una sala activa`. Si no está en ninguna sala, no hace nada.

**Response `204 No Content`** (sin cuerpo).

---

## 5. Códigos de error

Manejados por `exceptions/GlobalExceptionHandler.java` con el formato `ErrorRespuestaDTO`:

| HTTP | Excepción | Uso |
|---|---|---|
| 400 | `MethodArgumentNotValidException` | Fallos de validación del body (`@Valid`) |
| 403 | `PermisoDenegadoException` | Acción reservada al creador |
| 404 | `RecursoNoEncontradoException` | Sala o participante inexistente |
| 409 | `ReglaNegocioException` | Reglas de negocio violadas |

Errores **no** manejados por `GlobalExceptionHandler` (responde Spring con su formato de error por defecto, no
con `ErrorRespuestaDTO`):
- UUID con formato inválido en la ruta o en `usuarioId`.
- Falta el parámetro `usuarioId`.
- JSON mal formado o valor de enum desconocido en `modoJuego`.
- Cualquier excepción no prevista (500).

**Regla global:** un usuario solo puede estar en **una sala activa** (`ESPERANDO` o `EN_CURSO`) a la vez.

---

## 6. Autenticación y autorización

- **No hay autenticación.** El proyecto no incluye Spring Security ni validación de JWT.
- La identidad del usuario la envía el cliente (`creadorId`/`usuarioId` en el body o en el query string).
- La única autorización implementada es de negocio: solo el creador puede iniciar la partida (`403`).
- `@CrossOrigin` sin parámetros en el controlador → se permiten peticiones desde **cualquier origen**.

Para mantener la coherencia entre servicios, el `usuarioId` debería ser el `userId` emitido por Identity
(claim `sub` del JWT), pero el servicio no lo comprueba.

---

## 7. Puerto y configuración

### 7.1 `src/main/resources/application.properties`

| Propiedad | Valor |
|---|---|
| `spring.application.name` | `salas-service` |
| `server.port` | `8082` |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5433/sala_service` |
| `spring.datasource.username` | `root` |
| `spring.datasource.password` | (definida en el archivo) |
| `spring.jpa.hibernate.ddl-auto` | `update` (Hibernate crea/actualiza las tablas) |
| `spring.jpa.show-sql` | `true` |
| `eureka.client.service-url.defaultZone` | `${EUREKA_CLIENT_SERVICEURL_DEFAULTZONE:http://localhost:8761/eureka/}` |
| `eureka.instance.prefer-ip-address` | `true` |

En `docker-compose.yml` se sobrescriben con variables de entorno: `SPRING_DATASOURCE_URL`
(`jdbc:postgresql://postgres-salas:5432/sala_service`), `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, `SPRING_APPLICATION_NAME` y `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE`
(`http://eureka-server:8761/eureka/`).

### 7.2 Base de datos (PostgreSQL)

| Elemento | Valor |
|---|---|
| Imagen | `postgres:17` (contenedor `postgreSQLsalas`) |
| Base | `sala_service` |
| Puerto en el host | `5433` (→ `5432` en el contenedor) |

**Tabla `sala`** (`model/Sala.java`)
| Columna | Tipo / restricción |
|---|---|
| `id` | UUID (PK, generado) |
| `codigo` | varchar(10), único (`uk_sala_codigo`) |
| `modo_juego` | varchar(20), enum como texto |
| `creador_id` | UUID |
| `estado` | varchar(20), enum como texto, por defecto `ESPERANDO` |
| `capacidad_maxima` | integer |
| `fecha_creacion` | timestamp |

**Tabla `participante_sala`** (`model/ParticipanteSala.java`)
| Columna | Tipo / restricción |
|---|---|
| `id` | UUID (PK, generado) |
| `sala_id` | FK → `sala.id` |
| `usuario_id` | UUID |
| `listo` | boolean, por defecto `false` |
| `fecha_ingreso` | timestamp |
| Restricción | Único (`sala_id`, `usuario_id`) — `uk_sala_usuario` |

### 7.3 Ejecución

Requisitos: Java 21, Docker.

**Todo con Docker** (la red `mucard-network` es externa y debe existir):
```bash
docker network create mucard-network
docker compose up --build
```

**Base de datos en Docker y servicio local:**
```bash
docker network create mucard-network
docker compose up -d postgres-salas
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

| Servicio | URL |
|---|---|
| API | `http://localhost:8082` |
| Swagger UI | `http://localhost:8082/swagger-ui.html` |
| OpenAPI JSON | `http://localhost:8082/v3/api-docs` |

El `Dockerfile` compila con Maven (`maven:3.9-eclipse-temurin-21`, `-DskipTests`) y ejecuta con
`eclipse-temurin:21-jre`, exponiendo el puerto `8082`.

---

## 8. Dependencias con otros microservicios

| Servicio | Dirección | Tipo | Estado |
|---|---|---|---|
| **Frontend** | Frontend → Lobby | REST | Implementado (todos los endpoints de §2) |
| **Eureka Server** | Lobby → Eureka | Registro de servicio | Configurado (`@EnableDiscoveryClient`); el servidor Eureka no está en este repositorio |
| **Game Engine** | Lobby → Game Engine | REST | **No implementado.** Existe un `RestTemplate` `@LoadBalanced` configurado pero no se usa; solo un `TODO` en `iniciarPartida` |
| **Identity** | — | — | **Sin integración.** No valida JWT ni consulta usuarios |

**Para integrarse con el Game Engine** (según el contrato de ese servicio), el Lobby debería enviar
`POST /api/games` con `gameId`, `mode` (`SOLO`/`SIXSEVEN`/`STOP99`, mismos valores que `ModoJuego`) y
`players` (`playerId` + `username`). El Game Engine acepta de 2 a 4 jugadores por partida, mientras que el
Lobby permite hasta 6 en `SIXSEVEN` y `STOP99`.
