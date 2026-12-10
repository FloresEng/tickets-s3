# RabbitMQ y persistencia de boletas en MySQL

## Arquitectura

La aplicación mantiene una sola base de datos MySQL para eventos, tickets y
boletas. En Docker Compose, MySQL corre en un contenedor separado, con volumen
persistente; RabbitMQ corre en otro contenedor y conserva sus datos en el volumen
`rabbitmq_data`.

Al emitir una compra (`COMPRAR`), la aplicación genera el ticket y su PDF, pero
publica el comprobante automáticamente en RabbitMQ. Cuando una reserva pasa a
`VENDIDO`, también se publica su comprobante. Las reservas (`RESERVAR`) no
generan una boleta hasta que se venden. Un endpoint permite reintentar o publicar
manualmente un comprobante vendido y otro endpoint consume los mensajes y los
guarda en la tabla `boletas_compra` de la misma base MySQL.

## Configuración

El `.env` local debe contener las variables existentes de MySQL (`DB_USER`,
`DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`) y las de RabbitMQ:

```dotenv
RABBITMQ_USERNAME=<usuario-rabbitmq>
RABBITMQ_PASSWORD=<contraseña-segura>
RABBITMQ_QUEUE=boletas.compra
RABBITMQ_ERROR_QUEUE=boletas.error
```

No uses las credenciales `guest` en EC2 y no subas `.env` a Git. La configuración
actual utiliza el MySQL del servicio `mysql` de Docker Compose. Este contenedor
separado es el que persiste los datos mediante el volumen `mysql_data`.

Al iniciar la aplicación, `RabbitQueueInitializer` fuerza a Spring AMQP a crear
las dos colas durables si aún no existen: `RABBITMQ_QUEUE` para las boletas y
`RABBITMQ_ERROR_QUEUE` para los mensajes que no se pudieron publicar en la cola
principal. El workflow de despliegue espera y verifica ambas colas antes de finalizar. El productor usa
confirmaciones del broker y mensajes retornados para detectar una cola principal
inexistente o un rechazo de publicación; luego intenta publicar el comprobante
en la cola de errores. Si RabbitMQ no está disponible, tampoco podrá entregar el
mensaje a la cola de errores y el endpoint reportará el error.

Inicia los servicios desde la raíz:

```powershell
docker compose up --build -d
docker compose ps
```

RabbitMQ publica AMQP en localhost:5672 y su consola en
http://localhost:15672. Los puertos no quedan expuestos públicamente.
`docker compose down` conserva ambos volúmenes; no uses `docker compose down -v`
si necesitas mantener los datos. La tabla
`boletas_compra` se crea/actualiza mediante JPA (`spring.jpa.hibernate.ddl-auto`)
al iniciar la aplicación. También puedes crearla manualmente ejecutando
[`boletas_compra.sql`](../src/main/resources/db/mysql/boletas_compra.sql) en
`tickets_db`.

## Prueba con Postman

Todas las llamadas requieren un JWT válido.

1. Envía `POST http://localhost:8082/api/tickets/generar` con
   `eventoId`, `usuarioId`, `titular`, `precio` y `tipoOperacion=RESERVAR`.
   Usa `x-www-form-urlencoded` o parámetros de consulta. La respuesta incluye
   el ID del ticket reservado y todavía no genera un comprobante.
2. Cambia la reserva a venta con `PUT http://localhost:8082/api/tickets/{id}`
   y este cuerpo JSON:

   ```json
   {
     "titular": "Ana",
     "precio": 12500,
     "estado": "VENDIDO"
   }
   ```

   El endpoint guarda el estado y regenera el PDF del ticket con los datos
   actualizados y publica automáticamente el comprobante en RabbitMQ. También
   puedes iniciar el flujo generando directamente con `tipoOperacion=COMPRAR`,
   lo que publica el comprobante automáticamente.
3. Envía `POST http://localhost:8082/api/boletas/enviar/{ticketId}`, usando el
   ID del ticket vendido, solo si necesitas reintentar una publicación o
   enviarla manualmente. Responde `202 Accepted` con el resumen encolado. Este
   endpoint solo acepta tickets vendidos. Si la cola primaria está mal
   configurada o RabbitMQ devuelve un rechazo, el productor intenta guardar ese
   mensaje en `boletas.error`. Para probar el fallback manteniendo RabbitMQ
   disponible, elimina `boletas.compra` desde la consola de administración
   mientras la aplicación sigue activa y envía el comprobante: el broker
   devuelve el mensaje no enrutado y el productor lo publica en `boletas.error`.
   Si se detiene el broker completo, ambos envíos fallan y la API reporta el
   error, sin responder como si el mensaje se hubiera guardado.
4. Envía `POST http://localhost:8082/api/boletas/guardar`, sin cuerpo.
   Responde `200` con la boleta guardada o `204 No Content` si la cola está vacía.
5. Comprueba el registro en MySQL:

   ```sql
   SELECT ticket_id, evento_nombre, titular, total, estado, fecha_emision
   FROM boletas_compra
   ORDER BY fecha_emision DESC;
   ```

6. Prueba `tipoOperacion=RESERVAR` y confirma que el endpoint de envío la rechace
   mientras siga reservada.

El consumidor confirma el mensaje solo después de persistirlo. Si el guardado
falla, lo devuelve a la cola para reintento. El identificador del ticket es la
clave primaria de `boletas_compra`, por lo que un reintento actualiza la misma
boleta en lugar de duplicarla.

## Autorización

Spring Security exige el rol `ADMIN` en todos los endpoints, excepto las rutas
`GET /api/tickets/descargar/**`, que aceptan `USER` o `ADMIN`. El JWT de Azure AD
B2C debe incluir el rol como `extension_role`, `role` o `roles`.

## Métodos principales

- `BoletaProducerService.publicarBoleta`: serializa y publica el resumen.
- `RabbitMqConfig`: declara ambas colas durables al iniciar la aplicación.
- `BoletaConsumerService.consumirYGuardar`: obtiene un mensaje, lo persiste y
  confirma o reencola según el resultado.
- `BoletaCompra.desdeMensaje`: mapea el mensaje a la entidad JPA.
- `BoletaCompraRepository`: persiste la entidad en la base MySQL principal.
