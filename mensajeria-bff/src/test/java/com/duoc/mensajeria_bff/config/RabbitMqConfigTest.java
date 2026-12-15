package com.duoc.mensajeria_bff.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RabbitMqConfigTest {

    @Test
    void retryQueueDeadLettersDeVueltaALaColaPrincipal() {
        var retryQueue = new RabbitMqConfig().boletasRetryQueue(
                "boletas.retry", "boletas.compra");

        assertEquals("", retryQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals("boletas.compra", retryQueue.getArguments().get("x-dead-letter-routing-key"));
    }
}
