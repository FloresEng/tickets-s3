package com.duoc.mensajeria_bff.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RabbitMqConfigTest {

    @Test
    void retryQueueDeadLettersDeVueltaALaColaPrincipal() {
        var retryQueue = new RabbitMqConfig().boletasRetryQueue(
                "boletas.retry", "boletas.compra");

        assertEquals("", retryQueue.getArguments().get("x-dead-letter-exchange"));
        assertEquals("boletas.compra", retryQueue.getArguments().get("x-dead-letter-routing-key"));
    }

    @Test
    void declaraYVerificaLasColasAlIniciar() throws Exception {
        RabbitAdmin rabbitAdmin = mock(RabbitAdmin.class);
        when(rabbitAdmin.getQueueProperties("boletas.compra")).thenReturn(new Properties());
        when(rabbitAdmin.getQueueProperties("boletas.retry")).thenReturn(new Properties());
        when(rabbitAdmin.getQueueProperties("boletas.dlq")).thenReturn(new Properties());

        var runner = new RabbitMqConfig().declareAndVerifyQueues(
                rabbitAdmin, "boletas.compra", "boletas.retry", "boletas.dlq");

        runner.run(null);

        verify(rabbitAdmin).initialize();
        verify(rabbitAdmin).getQueueProperties("boletas.compra");
        verify(rabbitAdmin).getQueueProperties("boletas.retry");
        verify(rabbitAdmin).getQueueProperties("boletas.dlq");
    }

    @Test
    void fallaElArranqueSiFaltaUnaCola() {
        RabbitAdmin rabbitAdmin = mock(RabbitAdmin.class);
        when(rabbitAdmin.getQueueProperties("boletas.retry")).thenReturn(null);

        var runner = new RabbitMqConfig().declareAndVerifyQueues(
                rabbitAdmin, "boletas.compra", "boletas.retry", "boletas.dlq");

        assertThrows(IllegalStateException.class, () -> runner.run(null));
    }
}
