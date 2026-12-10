package com.duoc.tickets_s3.service;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.Ticket;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class BoletaProducerService {

    private static final Logger logger = LoggerFactory.getLogger(BoletaProducerService.class);
    private static final long CONFIRM_TIMEOUT_SECONDS = 10;

    private final RabbitTemplate rabbitTemplate;
    private final String queueName;
    private final String errorQueueName;

    public BoletaProducerService(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.queue}") String queueName,
            @Value("${app.rabbitmq.error-queue}") String errorQueueName) {
        this.rabbitTemplate = rabbitTemplate;
        this.queueName = queueName;
        this.errorQueueName = errorQueueName;
    }

    /**
     * Publica la boleta en la cola principal y la desvía a la cola de errores si
     * el broker rechaza el mensaje o no encuentra una cola de destino.
     */
    public BoletaMessage publicarBoleta(Ticket ticket) {
        BoletaMessage boleta = BoletaMessage.desdeTicket(ticket);
        try {
            enviarYConfirmar(queueName, boleta);
        } catch (AmqpException exception) {
            logger.warn("No se pudo publicar la boleta {} en la cola {}; se intentará la cola {}",
                    boleta.ticketId(), queueName, errorQueueName, exception);
            enviarYConfirmar(errorQueueName, boleta);
        }
        return boleta;
    }

    private void enviarYConfirmar(String targetQueue, BoletaMessage boleta) {
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.convertAndSend("", targetQueue, boleta, correlationData);

        try {
            CorrelationData.Confirm confirm = correlationData.getFuture()
                    .get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!confirm.isAck()) {
                throw new AmqpException("RabbitMQ rechazó el mensaje: " + confirm.getReason());
            }
            if (correlationData.getReturned() != null) {
                throw new AmqpException("RabbitMQ no pudo enrutar el mensaje a la cola " + targetQueue);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Se interrumpió la confirmación de publicación en RabbitMQ", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new AmqpException("No se confirmó la publicación en la cola " + targetQueue, exception);
        }
    }
}
