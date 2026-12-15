# SoporteHub

Mesa de ayuda multiempresa desarrollada con **Java 21 y Spring Boot 4.1.1**. Cada organización administra sus usuarios, categorías, tiempos de resolución y reglas de asignación. Los clientes reportan incidencias y el equipo de soporte puede asignarlas, registrar avances, solicitar información y documentar la solución.

La interfaz web utiliza Thymeleaf. El equipo probó la API REST con Postman y obtuvo los resultados esperados en las solicitudes evaluadas. **Quedó pendiente completar la integración de la API REST con la aplicación.**

Cada desarrollador instaló Docker en su equipo para levantar SoporteHub y sus servicios de forma local. Las instrucciones de esta documentación corresponden al entorno de desarrollo.

[Instalación](#instalación) · [Demo](#demo) · [Tickets](#tickets) · [API REST](#api-rest) · [Arquitectura](#arquitectura) · [Pruebas](#pruebas) · [Diagnóstico](#diagnóstico)

## Instalación

### Consideraciones de configuración del entorno local

Cada integrante del equipo instaló Docker y configuró las variables de entorno en su propia máquina. Al reproducir el entorno, comprueba qué puertos tienes disponibles y desde dónde se ejecuta Spring Boot. Por ejemplo, si el backend corre en Docker, se conecta a PostgreSQL mediante `postgres:5432`. Si corre en tu terminal, utiliza `localhost:5433` con los puertos publicados por Compose.

La guía describe una configuración de desarrollo local. El despliegue en producción quedó fuera del alcance de esta versión.

Ejecuta los comandos desde la raíz del repositorio, donde están [pom.xml](pom.xml) y [docker-compose.yml](docker-compose.yml). Los ejemplos usan Bash en Linux, Docker con Compose v2, OpenSSL y curl. Para ejecutar todo con Docker, la imagen de compilación ya incluye Maven y Java.

> [!WARNING]
> Usa una base de datos local y desechable para la primera ejecución. Flyway está activo y la migración V5 crea cuentas con una contraseña conocida, incluida una con privilegios globales. Compose publica los puertos de desarrollo y trae credenciales fijas para pgAdmin. Mantén este entorno aislado.

### 1. Preparar las variables

El archivo `.env` está excluido de Git. Este bloque crea uno con credenciales aleatorias si todavía no existe. Si ya tienes uno, revisa sus valores antes de continuar.

```bash
if [ ! -e .env ]; then
  (
    umask 077
    set -e
    dbpass=$(openssl rand -hex 24)
    secret=$(openssl rand -hex 32)
    cat > .env <<EOF
DB_NAME=soportehub_db
DB_USER=soportehub
DB_PASSWORD=$dbpass
POSTGRES_DB=soportehub_db
POSTGRES_USER=soportehub
POSTGRES_PASSWORD=$dbpass
DB_HOST=postgres
DB_PORT=5432
REDIS_HOST=redis
REDIS_PORT=6379
PORT=8081
JWT_SECRET=$secret
APP_BASE_URL=http://localhost:8081
COOKIE_SECURE=false
RATE_LIMIT_ENABLED=true
RESEND_API_KEY=
EOF
  )
fi
```

| Variables | Uso |
| --- | --- |
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Base y credenciales que lee Spring. Deben coincidir con `POSTGRES_DB`, `POSTGRES_USER` y `POSTGRES_PASSWORD` al inicializar PostgreSQL. |
| `DB_HOST`, `DB_PORT` | [application.yaml](src/main/resources/application.yaml) construye la URL JDBC con estos valores y `DB_NAME`. Cambiar solo `DB_URL` no modifica esa URL. |
| `REDIS_HOST`, `REDIS_PORT` | Compose fija `redis:6379` para la aplicación. Desde el equipo anfitrión se usa `localhost:6380`. |
| `PORT`, `APP_BASE_URL` | Compose fija el puerto de la aplicación en 8081. La URL base se usa en los enlaces de invitación y debe ser accesible para el destinatario. |
| `JWT_SECRET` | Se requieren al menos 32 bytes UTF-8. Mantén la misma clave entre reinicios para que los tokens emitidos sigan siendo válidos. |
| `COOKIE_SECURE`, `RATE_LIMIT_ENABLED` | Para HTTP local usa `false` en la primera. En HTTPS configura `true`. La segunda activa los límites de solicitudes de la API. |
| `RESEND_API_KEY`, `RESEND_FROM` | Configuración opcional de correo. El remitente predeterminado es `SoporteHub <onboarding@resend.dev>`. Si defines un remitente con espacios en Bash, usa comillas. |

### 2. Levantar todos los servicios

En la versión del repositorio revisada, el archivo de construcción está guardado como `dockerfile` y Compose solicita `Dockerfile`. Además, el chequeo de la imagen apunta a `/api/v1/public/health` y el controlador expone `/api/v1/health`. Si tu copia conserva estas diferencias, los dos comandos con `sed` ajustan los archivos locales antes de construir la imagen en Linux.

```bash
if [ -f dockerfile ] && [ ! -f Dockerfile ]; then
  sed -i 's/dockerfile: Dockerfile/dockerfile: dockerfile/' docker-compose.yml
fi
sed -i 's|/api/v1/public/health|/api/v1/health|g' dockerfile
docker compose config --quiet
docker compose up -d --build
docker compose ps
docker compose logs --tail=80 -f soportehub
```

Pulsa `Ctrl+C` para salir del seguimiento de registros. Los contenedores continúan en segundo plano. Cuando termine el arranque, abre [el inicio de sesión](http://localhost:8081/login) o ejecuta lo siguiente.

```bash
curl -i http://localhost:8081/api/v1/health
docker compose exec redis redis-cli ping
docker compose exec postgres sh -c 'pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

La primera consulta devuelve `service`, `status` y `timestamp`. El controlador responde con `UP` de forma fija. Los otros comandos permiten comprobar Redis (`PONG`) y PostgreSQL por separado.

| Servicio | Desde el equipo | Desde la red de Compose |
| --- | --- | --- |
| Spring Boot | [localhost:8081](http://localhost:8081/login) | `soportehub:8081` |
| PostgreSQL 16 Alpine | `localhost:5433` | `postgres:5432` |
| Redis 7 Alpine | `localhost:6380` | `redis:6379` |
| pgAdmin | [localhost:5050](http://localhost:5050) | `pgadmin:80` |

Para entrar a pgAdmin, consulta `PGADMIN_DEFAULT_EMAIL` y `PGADMIN_DEFAULT_PASSWORD` en Compose. Registra un servidor con host `postgres`, puerto `5432` y las credenciales de PostgreSQL del archivo `.env`.

### Alternativa con Java en el equipo

Instala JDK 21. Puedes mantener PostgreSQL y Redis en Docker y ejecutar el backend desde la terminal. Carga únicamente un `.env` de confianza y compatible con Bash. El bloque exporta las variables y luego sustituye los destinos internos por los puertos publicados.

```bash
docker compose up -d postgres redis
docker compose stop soportehub
set -a
source ./.env
set +a
export DB_HOST=localhost DB_PORT=5433 REDIS_HOST=localhost REDIS_PORT=6380
java -version
chmod +x mvnw
./mvnw spring-boot:run
```

El [Maven Wrapper](.mvn/wrapper/maven-wrapper.properties) intenta descargar Maven 3.10.0 en el primer uso. Si la distribución no se descarga, revisa la URL y la conectividad o usa Maven instalado con `mvn spring-boot:run`. La imagen de construcción usa Maven 3.9.6.

Para detener el proceso local pulsa `Ctrl+C`. Para retirar los contenedores y conservar los volúmenes de PostgreSQL y Redis, ejecuta `docker compose down`. Evita añadir `-v` si necesitas conservar los datos.

## Demo

La [migración V5](src/main/resources/db/migration/V5__seed_demo_data.sql) carga dos empresas, nueve usuarios, cuatro categorías, ocho políticas de resolución y diez tickets. La contraseña compartida **solo para la demo local** es `Soporte123*`.

| Rol | Transportes del Istmo | Clínica Santa Ana | Pantalla inicial |
| --- | --- | --- | --- |
| `COMPANY_ADMIN` | `admin@istmo.pa` | `admin@santaana.pa` | `/queue` |
| `SUPERVISOR` | `supervisor@istmo.pa` | `supervisor@santaana.pa` | `/queue` |
| `AGENT` | `agente@istmo.pa` | `agente@santaana.pa` | `/inbox` |
| `REQUESTER` | `cliente@istmo.pa` | `cliente@santaana.pa` | `/my-tickets` |

La cuenta `superadmin@soportehub.pa` tiene el rol `SUPER_ADMIN`, carece de empresa asignada y entra en `/organizations`. Su función es registrar organizaciones e invitar al primer administrador de cada una.

### Recorrido por la interfaz

1. Entra como `cliente@istmo.pa`. En `/tickets/new`, selecciona **Flota y GPS**, describe el incidente y guarda. Anota el UUID que aparece en `/tickets/{id}`.
2. Cierra sesión y entra como `supervisor@istmo.pa`. Busca el ticket en `/queue` y asígnalo al agente. La cola muestra primero los casos sin asignar y ordena por vencimiento dentro de cada grupo.
3. Entra como `agente@istmo.pa`. Abre `/inbox`, inicia el trabajo, agrega una nota interna y publica un comentario para el cliente. Al resolver, explica la solución.
4. Vuelve a entrar como cliente. Comprueba que el comentario público sea visible y la nota interna quede oculta. Si el problema persiste, usa la opción de reapertura.
5. Entra como `supervisor@santaana.pa` e intenta consultar el mismo UUID. El resultado esperado es `404`. El número visible de un ticket puede repetirse en empresas distintas.

### Administración e invitaciones

Desde `/users`, el administrador de empresa invita a otro administrador, supervisor, agente o solicitante. Desde `/settings` administra categorías, horas de resolución y estrategia de asignación mediante los formularios `/settings/categories`, `/settings/sla` y `/settings/strategy`.

La invitación crea un usuario `INVITED` y guarda en Redis un token de un solo uso durante **48 horas**. Después de confirmar la transacción, el sistema procesa el correo. El destinatario abre `/invitation/{token}`, escribe y confirma una contraseña de al menos ocho caracteres y activa su cuenta.

Si `RESEND_API_KEY` está vacía, el contenido del correo aparece en los registros de la aplicación. Para una prueba local, abre el enlace desde una ventana privada. Trata los registros como información sensible.

## Tickets

Cada ticket tiene un UUID, un número consecutivo por organización, solicitante, categoría, prioridad y fecha límite. La categoría debe pertenecer a la empresa activa. El asunto y la descripción son obligatorios. La base admite hasta 200 y 4000 caracteres respectivamente.

```mermaid
stateDiagram-v2
    [*] --> OPEN
    OPEN --> ASSIGNED : Asignar
    ASSIGNED --> IN_PROGRESS : Iniciar
    IN_PROGRESS --> WAITING_CUSTOMER : Pedir información
    WAITING_CUSTOMER --> IN_PROGRESS : Retomar
    IN_PROGRESS --> RESOLVED : Documentar solución
    RESOLVED --> IN_PROGRESS : Reabrir en 7 días
    RESOLVED --> CLOSED : Cerrar
```

- El administrador de empresa y el supervisor pueden asignar un agente activo. Una reasignación conserva el estado y deja constancia en el historial. No se puede reasignar un caso resuelto o cerrado.
- El supervisor o el agente asignado pueden cambiar el estado. Para resolver se exige una explicación. El historial registra autor, fecha, estado previo, destino y motivo.
- El administrador de empresa, el supervisor y el solicitante propietario pueden reabrir un caso resuelto durante los siete días siguientes a la resolución. Un ticket cerrado es definitivo.
- Supervisores, agentes y solicitantes pueden comentar. El solicitante solo accede a sus casos y sus comentarios siempre son públicos dentro del ticket. Los tickets cerrados no admiten comentarios.

### Asignación y plazos

| Estrategia | Comportamiento al crear el ticket |
| --- | --- |
| `MANUAL` | El caso queda abierto hasta que se le asigne un agente. Es la opción inicial. |
| `ROUND_ROBIN` | Rota entre los agentes ordenados usando el número del ticket y la cantidad de candidatos. |
| `LEAST_LOADED` | Elige al agente con menos tickets abiertos en la empresa. |

Si no hay candidatos, la asignación automática deja el caso sin agente. El plazo de resolución (SLA) se calcula al crear el ticket. Si se omite la prioridad, se usa `MEDIUM`.

| Prioridad | Horas configuradas por V5 | Horas si falta la política |
| --- | ---: | ---: |
| `LOW` | 72 | 72 |
| `MEDIUM` | 48 | 24 |
| `HIGH` | 16 | 8 |
| `URGENT` | 4 | 2 |

Un caso aparece vencido si ha pasado la fecha límite y sigue sin resolverse ni cerrarse. Reabrirlo conserva la fecha límite original.

## API REST

### Estado de la integración

El equipo realizó pruebas funcionales en **Postman** durante el desarrollo. Todas las solicitudes evaluadas devolvieron los resultados esperados. **La integración de la API REST con el resto de la aplicación quedó pendiente.** Las pruebas directas en Postman permitieron comprobar el comportamiento de los endpoints evaluados de forma independiente.

Las rutas de esta guía corresponden a los controladores de la versión revisada. Los ejemplos permiten repetir las comprobaciones en otro equipo.

La URL base local es `http://localhost:8081`. Usa el UUID del ticket en `{id}`. Los cuerpos de las operaciones REST se envían con `Content-Type: application/json`.

> [!IMPORTANT]
> `ApiAuthController` declara `POST /api/v1/auth/login`, pero `SecurityConfig` permite acceso anónimo a `/api/auth/login`. Para probar esta versión sin modificar Java, inicia sesión mediante el formulario `POST /login` y reutiliza la cookie. Para habilitar el login JSON anónimo, alinea la ruta pública de seguridad con la del controlador.

### Probar con curl o Postman

Este ejemplo inicia sesión como solicitante, consulta sus casos, crea uno en la categoría **Flota y GPS** de V5 y cierra sesión. Usa un archivo temporal para las cookies.

```bash
base=http://localhost:8081
jar=$(mktemp)
curl -i -c "$jar" "$base/login" \
  --data-urlencode 'email=cliente@istmo.pa' \
  --data-urlencode 'password=Soporte123*'

curl -i -b "$jar" "$base/api/v1/tickets/my-tickets?status=OPEN&page=0&size=10"

curl -i -b "$jar" "$base/api/v1/tickets" \
  -H 'Content-Type: application/json' \
  -d '{
    "categoryId":"c0000000-0000-0000-0000-000000000011",
    "subject":"GPS sin señal",
    "description":"El vehículo 12 dejó de reportar su ubicación.",
    "priority":"HIGH"
  }'

curl -i -b "$jar" -X POST "$base/api/v1/auth/logout"
rm -f "$jar"
```

En Postman selecciona **Body → x-www-form-urlencoded** para `/login` y envía `email` y `password`. Verifica que se guarde `SH_TOKEN` y mantén el mismo host en todas las solicitudes. Para crear o modificar tickets cambia a **Body → raw → JSON**. Si dispones del token, también puedes usar **Authorization → Bearer Token**. La cabecera tiene prioridad sobre la cookie.

### Rutas implementadas

| Método | Ruta | Entrada o resultado |
| --- | --- | --- |
| GET | `/api/v1/health` | Estado básico público del proceso. |
| POST | `/api/v1/auth/login` | `email`, `password`. Devuelve `token` y cookie si llega al controlador. Ver advertencia anterior. |
| POST | `/api/v1/auth/logout` | Revoca el token y limpia la cookie. `204`. |
| GET | `/api/v1/tickets/queue` | Cola de la empresa para administrador y supervisor. |
| GET | `/api/v1/tickets/inbox` | Casos asignados al usuario actual. Admite agente, supervisor y administrador de empresa. |
| GET | `/api/v1/tickets/my-tickets` | Casos creados por el solicitante autenticado. |
| GET | `/api/v1/tickets/tickets/{id}` | Detalle, comentarios visibles e historial. La repetición de `tickets` proviene del mapeo actual. |
| POST | `/api/v1/tickets` | `categoryId`, `subject`, `description`, `priority`. Devuelve `201` con el campo `id`. |
| POST | `/api/v2/tickets/{id}/assign` | `agentId` y `reason`. Devuelve `204`. |
| POST | `/api/v2/tickets/{id}/comments` | `body` e `internal` (booleano). Devuelve `204`. |
| POST | `/api/v1/tickets/{id}/status` | `target` y `reason`. Devuelve `204`. |
| POST | `/api/v1/tickets/{id}/reopen` | `reason`. Devuelve `204`. |

Los tres listados aceptan `status` en mayúsculas, `page` desde cero y `size` entre 1 y 50. Por defecto devuelven la primera página con 10 elementos. La respuesta contiene `content`, `page`, `size` y `total`. Para obtener la cantidad de páginas, redondea `total / size` hacia arriba.

Ejemplos de cuerpos JSON para continuar con el caso creado, usando la cuenta adecuada en cada paso.

| Acción | Cuerpo |
| --- | --- |
| Asignar al agente de Transportes del Istmo | `{"agentId":"b0000000-0000-0000-0000-000000000013","reason":"Revisar GPS"}` |
| Iniciar trabajo | `{"target":"IN_PROGRESS"}` |
| Agregar nota interna | `{"body":"Pendiente de validación técnica","internal":true}` |
| Resolver | `{"target":"RESOLVED","reason":"Se restableció la conexión del equipo"}` |
| Reabrir | `{"reason":"La señal volvió a perderse"}` |

## Arquitectura

El código parte de [com.soportehub.backend](src/main/java/com/soportehub/backend). Para los tickets se aplica **CQRS**. Los comandos que modifican datos usan el modelo de dominio y JPA. Las consultas construyen vistas mediante SQL y JDBC. Ambos caminos comparten la misma base PostgreSQL.

```mermaid
flowchart TD
    W[Formularios Thymeleaf] --> S[Spring Security]
    A[Clientes REST] --> S
    S --> C[Controladores]
    C --> M[Comandos de tickets]
    C --> Q[Consultas de tickets]
    M --> D[Dominio y JPA]
    D --> P[(PostgreSQL)]
    Q --> R[(Redis)]
    Q --> J[Lecturas JDBC]
    J --> P
    M --> E[Evento tras confirmar cambios]
    E --> R
```

| Directorio | Responsabilidad |
| --- | --- |
| `interfaces/web` y `interfaces/rest` | Controladores de páginas y API. |
| `application/dto` y `application/service` | Datos de entrada y salida, autenticación, comandos, consultas, estrategias y eventos. |
| `domain` | Entidades, fábrica de tickets, transiciones, excepciones y contratos de persistencia y correo. |
| `infrastructure` | Seguridad, configuración, repositorios JPA, Redis e integración con Resend. |
| `organization`, `user`, `role`, `invitation` | Administración de empresas, usuarios, roles, configuración y activación de cuentas. |
| [templates](src/main/resources/templates) y [static](src/main/resources/static) | Plantillas HTML, fragmentos comunes y CSS. Los textos están en [messages.properties](src/main/resources/messages.properties). |

Para seguir una creación de principio a fin, empieza en `TicketApiController.create`, continúa en `CreateTicketCommandHandler.handle` y revisa `TicketFactory` y `Ticket`. El repositorio guarda el caso y se publica `TicketChangedEvent`. Tras confirmar la transacción, `TicketCacheInvalidationHandler` invalida los listados de la organización.

### Persistencia

[Flyway](src/main/resources/db/migration) aplica las migraciones pendientes al iniciar Spring. Para cambios posteriores agrega una versión nueva y conserva los scripts ya aplicados.

| Versión | Contenido |
| --- | --- |
| V1 | `organizations`, `roles`, `users`, `user_roles` y `categories`. El correo es único en toda la plataforma. |
| V2 | `tickets`, `ticket_comments` y `ticket_status_history`. La pareja organización y número es única. |
| V3 | `sla_policies` para los tiempos por empresa y prioridad. |
| V4 | Índice por empresa, agente, estado y vencimiento para consultar la bandeja. |
| V5 | Datos de demostración. Se ejecuta en una base nueva con la configuración actual, sin requerir un perfil especial. |

Para revisar las migraciones instaladas en el contenedor de desarrollo, ejecuta lo siguiente.

```bash
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank"'
```

### Autenticación y aislamiento entre empresas

- `AuthService` valida que la cuenta esté activa y compara la contraseña mediante BCrypt.
- `JweTokenService` genera un JWT firmado como JWS con HS256 y luego lo cifra como JWE con `dir` y A256GCM mediante Nimbus JOSE + JWT. La vigencia configurada es de 60 minutos.
- `JwtAuthenticationFilter` valida el token y comprueba su revocación. Spring Security trabaja sin sesión HTTP de servidor. La cookie `SH_TOKEN` usa `HttpOnly` y `SameSite=Strict`.
- `TenantContext` conserva la organización del usuario durante la solicitud. Los casos de uso consultan por organización y aplican restricciones adicionales para solicitantes. El cliente no elige la empresa en el JSON de creación.
- `JwtBoundCsrfTokenRepository` usa el campo `_csrf` o la cabecera `X-CSRF-TOKEN` para formularios protegidos. La configuración excluye `/api/**`, `/login`, `/logout` e `/invitation/**`. Revisa estas exclusiones antes de publicar la API con autenticación por cookie.

### Redis

| Función | Duración o límite |
| --- | --- |
| Intentos fallidos por correo | 5 fallos en una ventana de 15 minutos. El acceso correcto reinicia el contador. |
| Invitaciones | 48 horas. Al consumir el token se recupera y elimina su valor. |
| Revocación al salir | El identificador `jti` permanece registrado hasta el vencimiento original del token. |
| Caché de listados | 30 segundos, con claves por organización, consulta, filtros y página. |
| Solicitudes a `/api/**` | 60 por minuto por IP sin autenticar o 300 por minuto por usuario autenticado. |
| Solicitudes GET a los tres listados | Límite adicional de 20 por minuto por usuario autenticado. |

Los contadores usan scripts Lua en Redis. El filtro informa `X-RateLimit-Limit` y `X-RateLimit-Remaining`. Cuando se supera el límite devuelve `429` con `Retry-After`. Si Redis no responde, el filtro de solicitudes registra una advertencia y deja pasar la petición. Las invitaciones pueden fallar con `503`.

## Pruebas

### Pruebas funcionales con Postman

El equipo ejecutó las solicitudes en su entorno local y confirmó que los casos probados funcionaron correctamente. La integración completa de la API REST sigue pendiente. La lista de comprobación de esta página sirve para repetir pruebas en una instalación nueva.

### Prueba automatizada

La suite incluida contiene una prueba de carga del contexto de Spring (`contextLoads`). La construcción de la imagen usa `-DskipTests`. Para ejecutar la prueba y empaquetar, prepara las variables y servicios de la alternativa local con una base de desarrollo. Una carga de contexto puede ejecutar migraciones.

```bash
./mvnw test
./mvnw clean package
```

Lista de comprobación manual para complementar la prueba de arranque.

- [ ] El formulario de acceso redirige a la pantalla correspondiente a cada rol.
- [ ] La creación devuelve `201` y la consulta de detalle reconoce el UUID devuelto.
- [ ] Un supervisor de otra empresa recibe `404` para ese UUID.
- [ ] Un solicitante no ve las notas internas.
- [ ] Resolver sin motivo devuelve `422` y el estado permanece sin cambios.
- [ ] El historial conserva las reasignaciones y los cambios de estado.
- [ ] Después de cerrar sesión, el token anterior deja de dar acceso a las rutas protegidas.

## Diagnóstico

Los siguientes escenarios sirven para diagnosticar una instalación local. Antes de cambiar archivos, compara los valores de tu equipo con los de Compose.

| Síntoma | Qué revisar |
| --- | --- |
| Docker no encuentra el archivo de construcción | Comprueba las mayúsculas del nombre y la referencia `build.dockerfile` en Compose. |
| El backend se reinicia | Revisa `docker compose logs --tail=100 soportehub`. Verifica `JWT_SECRET`, el host y las credenciales del volumen existente. Cambiar el archivo `.env` no reinicializa PostgreSQL. |
| Maven no reconoce variables | Exporta las variables en la misma terminal que ejecuta el wrapper. Si usas un IDE, configura su entorno de ejecución. |
| Aparece HTML en Postman | Desactiva temporalmente el seguimiento de redirecciones. Comprueba el login por formulario, el host y la cookie. |
| `401` o redirección al login | Revisa la vigencia del token y elimina cualquier cabecera Bearer antigua que tenga prioridad sobre la cookie. |
| `403` | Comprueba el rol, el agente asignado y, para formularios protegidos, el token CSRF. |
| `404` | Verifica el UUID, la empresa, la propiedad del caso y la ruta de detalle con `tickets/tickets`. |
| `422` | Lee `message` en la respuesta de negocio. Comprueba la transición, el motivo de resolución y los campos obligatorios. |
| `429` | Distingue entre intentos fallidos de acceso y el límite de solicitudes. Respeta `Retry-After` cuando esté presente. |
| `503` al invitar | Comprueba la conexión a Redis y vuelve a revisar el estado de la invitación. |

## Antes de publicar

- Mantén `.env`, claves de Resend, cookies y registros fuera del repositorio. Revisa `app.log` y `log.txt` antes de compartir el código. Si ya están versionados, añadirlos a `.gitignore` por sí solo no los retira del historial.
- Para un entorno real, separa la carga de demostración de las migraciones de producción antes de inicializar la base. Sustituye las credenciales fijas de pgAdmin y limita la exposición de los servicios de datos.
- Configura HTTPS, `COOKIE_SECURE=true`, la URL pública de invitaciones y un remitente autorizado. Evita registrar enlaces de activación en entornos compartidos.
- Unifica las rutas de autenticación, detalle y salud con sus consumidores y añade pruebas de integración para permisos, aislamiento entre empresas y ciclo de vida del ticket.

