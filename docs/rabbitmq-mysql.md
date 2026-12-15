# BFF de mensajería, reintentos y DLQ

## Arquitectura

El sistema se divide en dos aplicaciones Spring Boot:

- `tickets-s3` (`8082`) administra eventos, tickets, PDFs y la persistencia de
  boletas en MySQL.
- `mensajeria-bff` (`8083`) expone la API para el frontend, llama al backend de
  tickets y es el único servicio que publica y consume mensajes de RabbitMQ.

El BFF propaga el JWT recibido al invocar `tickets-s3`. Al consumir una boleta,
confirma el mensaje solo después de que el backend confirme su persistencia.
Ante un error transitorio (HTTP 408, 429 o 5xx), programa un reintento con 1,5
segundos de espera. Se permiten **tres intentos totales**: el procesamiento
inicial y hasta dos reintentos. Mensajes inválidos, errores permanentes y
mensajes que agotan los intentos se apartan en la DLQ.

| Cola | Uso |
|---|---|
| `boletas.compra` | Mensajes pendientes de procesamiento |
| `boletas.retry` | Reintentos con expiración de 1,5 segundos; RabbitMQ los devuelve a la cola principal |
| `boletas.dlq` | Mensajes inválidos, errores permanentes o intentos agotados |

El productor espera confirmación de RabbitMQ al publicar. Si la publicación no
se confirma, informa el error y no responde como si el mensaje se hubiera
encolado. Ya no existe la cola fallback `boletas.error`; no era consumida ni
reprocesada por el sistema.

En una compra, el backend genera los tickets antes de que el BFF publique las
boletas. Si RabbitMQ no confirma la publicación, la API informa un error, pero
los tickets podrían ya existir. Verifica el resultado antes de repetir la
compra para evitar generar tickets duplicados; cuando se conozca el ID del
ticket, un ADMIN puede reenviar su boleta con el endpoint indicado abajo.

RabbitMQ publica AMQP en localhost:5672 y su consola en
http://localhost:15672. MySQL publica el puerto 3307 y guarda sus datos en el
volumen `mysql_data`; RabbitMQ conserva los suyos en `rabbitmq_data`.

## Configuración e inicio

El `.env` local debe incluir las credenciales de MySQL (`DB_USER`,
`DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`), RabbitMQ (`RABBITMQ_USERNAME`,
`RABBITMQ_PASSWORD`) y AWS S3 (`AWS_S3_BUCKET`). No uses las credenciales
`guest` en EC2 ni subas `.env` a Git.

Las variables opcionales de RabbitMQ son:

```dotenv
RABBITMQ_QUEUE=boletas.compra
RABBITMQ_RETRY_QUEUE=boletas.retry
RABBITMQ_DLQ=boletas.dlq
RABBITMQ_RETRY_DELAY_MS=1500
RABBITMQ_MAX_ATTEMPTS=3
```

Inicia todo desde la raíz:

```powershell
docker compose up --build -d
docker compose ps
```

El backend queda en `http://localhost:8082` y el BFF en
`http://localhost:8083`. Al iniciar, el BFF fuerza la declaración y verifica
las tres colas durables; si alguna falta o RabbitMQ no está disponible, el
arranque falla explícitamente para que Docker lo reinicie. La tabla
`boletas_compra` se administra mediante JPA (`spring.jpa.hibernate.ddl-auto`)
en la base `tickets_db`.

Si RabbitMQ ya tenía un volumen persistente, puede quedar allí una cola antigua
`boletas.error` con mensajes previos. La aplicación ya no la declara ni la usa,
pero no la elimina automáticamente para evitar pérdida de datos: inspecciónala
en RabbitMQ Management y elimínala manualmente solo cuando esté vacía o sus
mensajes se hayan resuelto.

## API para el frontend

Todas las llamadas requieren un JWT válido de Azure AD B2C. Usa las rutas del
BFF como entrada del frontend:

### Consultar eventos

```http
GET http://localhost:8083/bff/eventos
Authorization: Bearer <token>
```

### Crear evento (ADMIN)

```http
POST http://localhost:8083/bff/eventos
Authorization: Bearer <token>
Content-Type: application/json

{
  "nombre": "Festival",
  "fecha": "2026-11-29",
  "precio": 12500
}
```

### Generar compra o reserva

```http
POST http://localhost:8083/bff/tickets/generar
Authorization: Bearer <token>
Content-Type: application/json

{
  "eventoId": 1,
  "usuarioId": "usuario-1",
  "titular": "Ana",
  "cantidad": 2,
  "tipoOperacion": "COMPRAR"
}
```

El BFF llama al backend para generar los tickets. Si la operación es
`COMPRAR`, publica una boleta por ticket; `RESERVAR` no publica. La respuesta
incluye evento, cantidad, precio unitario, total y tickets.

### Cambiar una reserva a vendida (ADMIN)

```http
PUT http://localhost:8083/bff/tickets/7
Authorization: Bearer <token>
Content-Type: application/json

{
  "titular": "Ana",
  "precio": 12500,
  "estado": "VENDIDO"
}
```

El BFF consulta el estado anterior y publica una boleta solo si el ticket acaba
de pasar a `VENDIDO`.

### Reenviar boleta (ADMIN)

```http
POST http://localhost:8083/bff/boletas/enviar/7
Authorization: Bearer <token>
```

Solo acepta tickets vendidos.

### Consumir y persistir una boleta (ADMIN)

```http
POST http://localhost:8083/bff/boletas/consumir
Authorization: Bearer <token>
```

Responde `200` con estado `PROCESADA`, `202 Accepted` con estado
`REINTENTO_PROGRAMADO` si se programó otro intento, o `202 Accepted` con estado
`EN_DLQ` si el mensaje quedó apartado para revisión. El cuerpo incluye el número
de intento y el motivo. Si la cola está vacía, responde `204 No Content`. El ID
del ticket es la clave primaria de `boletas_compra`, por lo que un reintento de
persistencia actualiza la boleta existente.

## Demostrar los reintentos y la DLQ

Para comprobar los tres intentos, simula una caída del backend de tickets, no
del BFF ni de RabbitMQ:

1. Con todos los servicios activos, crea una compra con
   `POST /bff/tickets/generar` y `tipoOperacion: "COMPRAR"`. Usa un evento
   existente y confirma que la publicación terminó correctamente.
2. Detén solo el backend:

   ```powershell
   docker compose stop app
   ```

3. Mientras el BFF y RabbitMQ siguen activos, llama a
   `POST /bff/boletas/consumir` con un JWT de `ADMIN`. El backend no responderá
   y el BFF programará el primer reintento. La respuesta debe tener estado
   `REINTENTO_PROGRAMADO` e `intento: 1`.
4. Espera al menos 2 segundos y vuelve a llamar el mismo endpoint. Repite una
   vez más, esperando 2 segundos entre cada llamada. La segunda respuesta debe
   indicar `REINTENTO_PROGRAMADO`; la tercera debe indicar `EN_DLQ`,
   `intento: 3` y motivo `max_attempts`.
5. Comprueba que la cola `boletas.dlq` tiene un mensaje:

   ```powershell
   docker compose exec rabbitmq rabbitmqctl list_queues name messages_ready
   ```

   También puedes abrir http://localhost:15672, seleccionar `boletas.dlq` y
   consultar el mensaje. Si lo inspeccionas desde la consola, usa una opción
   que lo reencole para no eliminarlo durante la demostración.
6. Restaura el backend:

   ```powershell
   docker compose start app
   ```

No detengas `mensajeria-bff`: su endpoint debe permanecer disponible para
consumir y programar los reintentos. Tampoco detengas RabbitMQ, porque es quien
mantiene las colas y devuelve los mensajes expirados desde `boletas.retry`.

## Ejecutar las pruebas

Desde la raíz del repositorio:

```powershell
mvn clean package
mvn -f mensajeria-bff/pom.xml clean package
docker compose config --quiet
```

Las pruebas del BFF cubren la publicación confirmada, el fallo explícito al no
confirmarse una publicación, el TTL y retorno desde retry, la reencolación en
caso de fallo al publicar, los errores permanentes y el paso a DLQ al agotar
los tres intentos.

## Autorización

El BFF permite consultar eventos y generar tickets a `USER` o `ADMIN`. La
creación de eventos, modificación de tickets y operaciones administrativas de
boletas requieren `ADMIN`. El JWT puede incluir el rol en `extension_role`,
`role` o `roles`. El backend también valida el token propagado por el BFF.
