package com.duoc.tickets_s3.service;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.Ticket;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class BoletaProducerService {

    private final RabbitTemplate rabbitTemplate;
    private final String queueName;

    public BoletaProducerService(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.queue}") String queueName) {
        this.rabbitTemplate = rabbitTemplate;
        this.queueName = queueName;
    }

    /**
     * Convierte el ticket en un resumen y lo publica en la cola configurada.
     */
    public BoletaMessage publicarBoleta(Ticket ticket) {
        BoletaMessage boleta = BoletaMessage.desdeTicket(ticket);
        rabbitTemplate.convertAndSend(queueName, boleta);
        return boleta;
    }
}
