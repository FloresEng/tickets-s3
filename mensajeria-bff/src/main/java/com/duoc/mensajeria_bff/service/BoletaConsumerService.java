package com.duoc.mensajeria_bff.service;

import com.duoc.mensajeria_bff.dto.BoletaMessage;
import com.duoc.mensajeria_bff.dto.ResultadoConsumo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.GetResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.ChannelCallback;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class BoletaConsumerService {

    private static final Logger logger = LoggerFactory.getLogger(BoletaConsumerService.class);
    private static final String RETRY_COUNT_HEADER = "retry-count";

    private final RabbitTemplate rabbitTemplate;
    private final CoreApiClient coreApiClient;
    private final BoletaProducerService producerService;
    private final ObjectMapper objectMapper;
    private final String queueName;
    private final int maxAttempts;

    public BoletaConsumerService(
            RabbitTemplate rabbitTemplate,
            CoreApiClient coreApiClient,
            BoletaProducerService producerService,
            ObjectMapper objectMapper,
            @Value("${app.rabbitmq.queue}") String queueName,
            @Value("${app.rabbitmq.max-attempts}") int maxAttempts) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("La cantidad máxima de intentos debe ser al menos uno");
        }
        this.rabbitTemplate = rabbitTemplate;
        this.coreApiClient = coreApiClient;
        this.producerService = producerService;
        this.objectMapper = objectMapper;
        this.queueName = queueName;
        this.maxAttempts = maxAttempts;
    }

    public Optional<ResultadoConsumo> consumirYGuardar(String authorization) {
        return rabbitTemplate.execute((ChannelCallback<Optional<ResultadoConsumo>>) channel -> {
            GetResponse delivery = channel.basicGet(queueName, false);
            if (delivery == null) {
                return Optional.empty();
            }

            long deliveryTag = delivery.getEnvelope().getDeliveryTag();
            Map<String, Object> headers = obtenerHeaders(delivery);
            int retryCount = obtenerReintentos(headers);
            int attempt = retryCount + 1;
            if (retryCount >= maxAttempts) {
                return enviarADlq(channel, delivery, headers, retryCount, attempt, "max_attempts");
            }

            BoletaMessage message;
            try {
                message = objectMapper.readValue(delivery.getBody(), BoletaMessage.class);
            } catch (IOException | RuntimeException exception) {
                return enviarADlq(channel, delivery, headers, retryCount, attempt, "invalid_message");
            }

            try {
                coreApiClient.guardarBoleta(message, authorization);
            } catch (ResponseStatusException exception) {
                if (esReintentable(exception) && attempt < maxAttempts) {
                    return programarReintento(
                            channel, deliveryTag, message, headers, retryCount + 1, attempt);
                }
                String reason = esReintentable(exception) ? "max_attempts" : "backend_rejected";
                return enviarADlq(channel, delivery, headers, retryCount, attempt, reason);
            } catch (RuntimeException exception) {
                return enviarADlq(channel, delivery, headers, retryCount, attempt, "processing_error");
            }

            channel.basicAck(deliveryTag, false);
            return Optional.of(new ResultadoConsumo(
                    ResultadoConsumo.Estado.PROCESADA, attempt, null, message));
        });
    }

    private Optional<ResultadoConsumo> programarReintento(
            Channel channel,
            long deliveryTag,
            BoletaMessage message,
            Map<String, Object> headers,
            int nextRetryCount,
            int attempt) {
        try {
            producerService.programarReintento(message, headers, nextRetryCount);
            channel.basicAck(deliveryTag, false);
            logger.info("Boleta {} reenviada a retry queue tras intento {}", message.ticketId(), attempt);
            return Optional.of(new ResultadoConsumo(
                    ResultadoConsumo.Estado.REINTENTO_PROGRAMADO,
                    attempt,
                    "backend_transitorio",
                    message));
        } catch (Exception exception) {
            reencolarOriginal(channel, deliveryTag, exception);
            throw propagar(exception);
        }
    }

    private Optional<ResultadoConsumo> enviarADlq(
            Channel channel,
            GetResponse delivery,
            Map<String, Object> headers,
            int retryCount,
            int attempt,
            String reason) {
        try {
            producerService.enviarADlq(
                    delivery.getBody(),
                    headers,
                    delivery.getProps() == null ? null : delivery.getProps().getContentType(),
                    delivery.getProps() == null ? null : delivery.getProps().getCorrelationId(),
                    reason,
                    retryCount);
            channel.basicAck(delivery.getEnvelope().getDeliveryTag(), false);
            logger.warn("Mensaje de boleta enviado a la DLQ; motivo={}, intentos={}", reason, attempt);
            return Optional.of(new ResultadoConsumo(
                    ResultadoConsumo.Estado.EN_DLQ, attempt, reason, null));
        } catch (Exception exception) {
            reencolarOriginal(channel, delivery.getEnvelope().getDeliveryTag(), exception);
            throw propagar(exception);
        }
    }

    private Map<String, Object> obtenerHeaders(GetResponse delivery) {
        if (delivery.getProps() == null || delivery.getProps().getHeaders() == null) {
            return Map.of();
        }
        return new HashMap<>(delivery.getProps().getHeaders());
    }

    private int obtenerReintentos(Map<String, Object> headers) {
        Object value = headers.get(RETRY_COUNT_HEADER);
        if (value == null) {
            return 0;
        }
        if (value instanceof Number number) {
            return number.intValue() < 0 ? maxAttempts : number.intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException exception) {
            return maxAttempts;
        }
    }

    private boolean esReintentable(ResponseStatusException exception) {
        int status = exception.getStatusCode().value();
        return status == HttpStatus.REQUEST_TIMEOUT.value()
                || status == HttpStatus.TOO_MANY_REQUESTS.value()
                || exception.getStatusCode().is5xxServerError();
    }

    private void reencolarOriginal(Channel channel, long deliveryTag, Exception exception) {
        try {
            channel.basicNack(deliveryTag, false, true);
        } catch (Exception acknowledgementException) {
            exception.addSuppressed(acknowledgementException);
        }
    }

    private RuntimeException propagar(Exception exception) {
        if (exception instanceof RuntimeException runtimeException) {
            return runtimeException;
        }
        return new IllegalStateException("No fue posible procesar la boleta de la cola", exception);
    }
}
