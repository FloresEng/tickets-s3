package com.duoc.mensajeria_bff.service;

import com.duoc.mensajeria_bff.dto.BoletaMessage;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BoletaProducerServiceTest {

    @Test
    void publicaLaBoletaEnLaColaConfigurada() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate, "boletas.test", "boletas.retry-test", "boletas.dlq-test", 1500);
        confirmarPublicaciones(rabbitTemplate);
        BoletaMessage message = message();

        service.publicarBoleta(message);

        var captor = forClass(BoletaMessage.class);
        verify(rabbitTemplate).convertAndSend(
                eq(""), eq("boletas.test"), captor.capture(), any(CorrelationData.class));
        assertEquals(message, captor.getValue());
    }

    @Test
    void propagaElErrorSiRabbitNoConfirmaLaPublicacion() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate, "boletas.test", "boletas.retry-test", "boletas.dlq-test", 1500);
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(false, "nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(""), eq("boletas.test"), any(BoletaMessage.class), any(CorrelationData.class));

        assertThrows(AmqpException.class, () -> service.publicarBoleta(message()));

        verify(rabbitTemplate).convertAndSend(
                eq(""), eq("boletas.test"), any(BoletaMessage.class), any(CorrelationData.class));
    }

    @Test
    void publicaElMensajeOriginalEnLaDlqConElMotivo() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate, "boletas.test", "boletas.retry-test", "boletas.dlq-test", 1500);
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(
                eq(""), eq("boletas.dlq-test"), any(Message.class), any(CorrelationData.class));

        service.enviarADlq(
                "{bad".getBytes(StandardCharsets.UTF_8),
                Map.of("source", "test"),
                "application/json",
                "correlation-1",
                "invalid_message",
                0);

        var captor = forClass(Message.class);
        verify(rabbitTemplate).send(
                eq(""), eq("boletas.dlq-test"), captor.capture(), any(CorrelationData.class));
        assertEquals("{bad", new String(captor.getValue().getBody(), StandardCharsets.UTF_8));
        assertEquals("invalid_message", captor.getValue().getMessageProperties().getHeaders().get("dlq_reason"));
        assertEquals(0, captor.getValue().getMessageProperties().getHeaders().get("retry-count"));
    }

    @Test
    void enviaReintentoPreservandoHeadersYContador() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate, "boletas.test", "boletas.retry-test", "boletas.dlq-test", 1500);
        doAnswer(invocation -> {
            MessagePostProcessor postProcessor = invocation.getArgument(3);
            CorrelationData correlationData = invocation.getArgument(4);
            Message retry = postProcessor.postProcessMessage(new Message(
                    "{}".getBytes(StandardCharsets.UTF_8),
                    new org.springframework.amqp.core.MessageProperties()));
            assertEquals("trace-1", retry.getMessageProperties().getHeaders().get("traceId"));
            assertEquals(1, retry.getMessageProperties().getHeaders().get("retry-count"));
            assertEquals("1500", retry.getMessageProperties().getExpiration());
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(""), eq("boletas.retry-test"), eq(message()),
                any(MessagePostProcessor.class), any(CorrelationData.class));

        service.programarReintento(message(), Map.of("traceId", "trace-1"), 1);

        verify(rabbitTemplate).convertAndSend(
                eq(""), eq("boletas.retry-test"), eq(message()),
                any(MessagePostProcessor.class), any(CorrelationData.class));
    }

    private void confirmarPublicaciones(RabbitTemplate rabbitTemplate) {
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(""), anyString(), any(BoletaMessage.class), any(CorrelationData.class));
    }

    private BoletaMessage message() {
        return new BoletaMessage(
                7L, 42L, "Festival", null, "user-1", "Ana",
                new BigDecimal("12500"), "VENDIDO", Instant.parse("2026-12-14T12:00:00Z"));
    }
}
