package com.duoc.tickets_s3.service;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.BoletaCompra;
import com.duoc.tickets_s3.repository.BoletaCompraRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.GetResponse;
import org.springframework.amqp.rabbit.core.ChannelCallback;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class BoletaConsumerService {

    private final RabbitTemplate rabbitTemplate;
    private final BoletaCompraRepository boletaCompraRepository;
    private final ObjectMapper objectMapper;
    private final String queueName;

    public BoletaConsumerService(
            RabbitTemplate rabbitTemplate,
            BoletaCompraRepository boletaCompraRepository,
            ObjectMapper objectMapper,
            @Value("${app.rabbitmq.queue}") String queueName) {
        this.rabbitTemplate = rabbitTemplate;
        this.boletaCompraRepository = boletaCompraRepository;
        this.objectMapper = objectMapper;
        this.queueName = queueName;
    }

    /**
     * Consume una boleta, la guarda en MySQL y confirma el mensaje solo al persistirlo.
     *
     * @return la boleta procesada o vacío si la cola no tenía mensajes
     */
    public Optional<BoletaMessage> consumirYGuardar() {
        return rabbitTemplate.execute((ChannelCallback<Optional<BoletaMessage>>) channel -> {
            GetResponse message = channel.basicGet(queueName, false);
            if (message == null) {
                return Optional.empty();
            }

            long deliveryTag = message.getEnvelope().getDeliveryTag();
            try {
                BoletaMessage boleta = objectMapper.readValue(message.getBody(), BoletaMessage.class);
                boletaCompraRepository.save(BoletaCompra.desdeMensaje(boleta));
                channel.basicAck(deliveryTag, false);
                return Optional.of(boleta);
            } catch (Exception exception) {
                try {
                    channel.basicNack(deliveryTag, false, true);
                } catch (Exception acknowledgementException) {
                    exception.addSuppressed(acknowledgementException);
                }
                if (exception instanceof RuntimeException runtimeException) {
                    throw runtimeException;
                }
                throw new IllegalStateException("No fue posible procesar la boleta de la cola", exception);
            }
        });
    }
}
