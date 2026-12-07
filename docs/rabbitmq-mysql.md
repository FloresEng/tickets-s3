# RabbitMQ y persistencia de boletas en MySQL

## Arquitectura

La aplicación mantiene una sola base de datos MySQL para eventos, tickets y
boletas. En Docker Compose, MySQL corre en un contenedor separado, con volumen
persistente; RabbitMQ corre en otro contenedor y conserva sus datos en el volumen
`rabbitmq_data`.

Al emitir una compra (`COMPRAR`), la aplicación genera el ticket y su PDF, pero
no publica el resumen automáticamente. Un endpoint separado encola la boleta y
otro endpoint la consume y guarda en la tabla `boletas_compra` de la misma base
MySQL. Las reservas (`RESERVAR`) no pueden generar una boleta de compra.

## Configuración

El `.env` local debe contener las variables existentes de MySQL (`DB_USER`,
`DB_PASSWORD`, `MYSQL_ROOT_PASSWORD`) y las de RabbitMQ:

```dotenv
RABBITMQ_USERNAME=<usuario-rabbitmq>
RABBITMQ_PASSWORD=<contraseña-segura>
RABBITMQ_QUEUE=boletas.compra
```

No uses las credenciales `guest` en EC2 y no subas `.env` a Git. La configuración
actual utiliza el MySQL del servicio `mysql` de Docker Compose. Este contenedor
separado es el que persiste los datos mediante el volumen `mysql_data`.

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
   el ID del ticket reservado.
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
   actualizados. También puedes iniciar el flujo generando directamente con
   `tipoOperacion=COMPRAR`.
3. Envía `POST http://localhost:8082/api/boletas/enviar/{ticketId}`, usando el
   ID del ticket vendido. Responde `202 Accepted` con el resumen encolado. Este
   endpoint solo acepta tickets vendidos.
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

## Métodos principales

- `BoletaProducerService.publicarBoleta`: serializa y publica el resumen.
- `BoletaConsumerService.consumirYGuardar`: obtiene un mensaje, lo persiste y
  confirma o reencola según el resultado.
- `BoletaCompra.desdeMensaje`: mapea el mensaje a la entidad JPA.
- `BoletaCompraRepository`: persiste la entidad en la base MySQL principal.
