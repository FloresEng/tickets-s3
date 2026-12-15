package com.duoc.mensajeria_bff.service;

import com.duoc.mensajeria_bff.dto.BoletaMessage;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class BoletaProducerService {

    private static final long CONFIRM_TIMEOUT_SECONDS = 10;

    private final RabbitTemplate rabbitTemplate;
    private final String queueName;
    private final String retryQueueName;
    private final String deadLetterQueueName;
    private final int retryDelayMs;

    public BoletaProducerService(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.queue}") String queueName,
            @Value("${app.rabbitmq.retry-queue}") String retryQueueName,
            @Value("${app.rabbitmq.dead-letter-queue}") String deadLetterQueueName,
            @Value("${app.rabbitmq.retry-delay-ms}") int retryDelayMs) {
        if (retryDelayMs < 1) {
            throw new IllegalArgumentException("El intervalo entre reintentos debe ser positivo");
        }
        this.rabbitTemplate = rabbitTemplate;
        this.queueName = queueName;
        this.retryQueueName = retryQueueName;
        this.deadLetterQueueName = deadLetterQueueName;
        this.retryDelayMs = retryDelayMs;
    }

    public BoletaMessage publicarBoleta(BoletaMessage boleta) {
        enviarYConfirmar(queueName, boleta);
        return boleta;
    }

    private void enviarYConfirmar(String targetQueue, BoletaMessage boleta) {
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.convertAndSend("", targetQueue, boleta, correlationData);
        confirmar(correlationData, targetQueue);
    }

    public void programarReintento(
            BoletaMessage boleta,
            Map<String, Object> headers,
            int retryCount) {
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.convertAndSend("", retryQueueName, boleta, message -> {
            message.getMessageProperties().getHeaders().putAll(headers);
            message.getMessageProperties().setHeader("retry-count", retryCount);
            message.getMessageProperties().setExpiration(Integer.toString(retryDelayMs));
            return message;
        }, correlationData);
        confirmar(correlationData, retryQueueName);
    }

    public void enviarADlq(
            byte[] body,
            Map<String, Object> headers,
            String contentType,
            String correlationId,
            String reason,
            int retryCount) {
        MessageProperties properties = new MessageProperties();
        properties.getHeaders().putAll(headers);
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        if (contentType != null) {
            properties.setContentType(contentType);
        }
        if (correlationId != null) {
            properties.setCorrelationId(correlationId);
        }
        properties.setHeader("dlq_reason", reason);
        properties.setHeader("retry-count", retryCount);

        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.send(
                "",
                deadLetterQueueName,
                new Message(body, properties),
                correlationData);
        confirmar(correlationData, deadLetterQueueName);
    }

    private void confirmar(CorrelationData correlationData, String targetQueue) {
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
