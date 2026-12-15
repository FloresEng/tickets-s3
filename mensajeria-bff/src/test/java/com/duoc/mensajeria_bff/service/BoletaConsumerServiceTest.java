package com.duoc.mensajeria_bff.service;

import com.duoc.mensajeria_bff.dto.BoletaMessage;
import com.duoc.mensajeria_bff.dto.ResultadoConsumo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Envelope;
import com.rabbitmq.client.GetResponse;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.ChannelCallback;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BoletaConsumerServiceTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final CoreApiClient coreApiClient = mock(CoreApiClient.class);
    private final BoletaProducerService producerService = mock(BoletaProducerService.class);
    private final Channel channel = mock(Channel.class);
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final BoletaConsumerService service = new BoletaConsumerService(
            rabbitTemplate, coreApiClient, producerService, objectMapper, "boletas.test", 3);

    @Test
    void confirmaMensajeSoloDespuesDePersistirlo() throws Exception {
        BoletaMessage message = message();
        givenDelivery(objectMapper.writeValueAsBytes(message), Map.of());
        when(coreApiClient.guardarBoleta(message, "Bearer token")).thenReturn(message);

        Optional<ResultadoConsumo> result = service.consumirYGuardar("Bearer token");

        assertEquals(ResultadoConsumo.Estado.PROCESADA, result.orElseThrow().estado());
        assertEquals(1, result.orElseThrow().intento());
        var order = inOrder(coreApiClient, channel);
        order.verify(coreApiClient).guardarBoleta(message, "Bearer token");
        order.verify(channel).basicAck(21L, false);
        verify(channel, never()).basicNack(21L, false, true);
    }

    @Test
    void programaReintentoTrasErrorTransitorio() throws Exception {
        BoletaMessage message = message();
        Map<String, Object> headers = Map.of("traceId", "trace-1");
        givenDelivery(objectMapper.writeValueAsBytes(message), headers);
        when(coreApiClient.guardarBoleta(message, "Bearer token"))
                .thenThrow(new ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_GATEWAY, "Backend no disponible"));

        ResultadoConsumo result = service.consumirYGuardar("Bearer token").orElseThrow();

        assertEquals(ResultadoConsumo.Estado.REINTENTO_PROGRAMADO, result.estado());
        assertEquals(1, result.intento());
        verify(producerService).programarReintento(message, headers, 1);
        verify(channel).basicAck(21L, false);
        verify(channel, never()).basicNack(21L, false, true);
    }

    @Test
    void enviaErroresPermanentesALaDlq() throws Exception {
        BoletaMessage message = message();
        byte[] body = objectMapper.writeValueAsBytes(message);
        givenDelivery(body, Map.of());
        when(coreApiClient.guardarBoleta(message, "Bearer token"))
                .thenThrow(new ResponseStatusException(
                        org.springframework.http.HttpStatus.BAD_REQUEST, "Mensaje rechazado"));

        ResultadoConsumo result = service.consumirYGuardar("Bearer token").orElseThrow();

        assertEquals(ResultadoConsumo.Estado.EN_DLQ, result.estado());
        verify(producerService).enviarADlq(
                body, Map.of(), "application/json", "correlation-1", "backend_rejected", 0);
        verify(channel).basicAck(21L, false);
    }

    @Test
    void enviaALaDlqAlAgotarLosTresIntentos() throws Exception {
        BoletaMessage message = message();
        byte[] body = objectMapper.writeValueAsBytes(message);
        Map<String, Object> headers = Map.of("retry-count", 2);
        givenDelivery(body, headers);
        when(coreApiClient.guardarBoleta(message, "Bearer token"))
                .thenThrow(new ResponseStatusException(
                        org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "Backend no disponible"));

        ResultadoConsumo result = service.consumirYGuardar("Bearer token").orElseThrow();

        assertEquals(ResultadoConsumo.Estado.EN_DLQ, result.estado());
        assertEquals(3, result.intento());
        assertEquals("max_attempts", result.motivo());
        verify(producerService).enviarADlq(
                body, headers, "application/json", "correlation-1", "max_attempts", 2);
        verify(producerService, never()).programarReintento(any(), any(), anyInt());
        verify(channel).basicAck(21L, false);
    }

    @Test
    void enviaMensajeInvalidoALaDlqSinLlamarAlBackend() throws Exception {
        byte[] body = "{malformed".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        givenDelivery(body, Map.of());

        ResultadoConsumo result = service.consumirYGuardar("Bearer token").orElseThrow();

        assertEquals(ResultadoConsumo.Estado.EN_DLQ, result.estado());
        verify(producerService).enviarADlq(
                body, Map.of(), "application/json", "correlation-1", "invalid_message", 0);
        verify(coreApiClient, never()).guardarBoleta(any(), any());
    }

    @Test
    void respondeVacioSiLaColaNoTieneMensajes() throws Exception {
        when(rabbitTemplate.execute(any(ChannelCallback.class))).thenAnswer(invocation -> {
            ChannelCallback<?> callback = invocation.getArgument(0);
            when(channel.basicGet("boletas.test", false)).thenReturn(null);
            return callback.doInRabbit(channel);
        });

        assertEquals(Optional.empty(), service.consumirYGuardar("Bearer token"));
        verify(coreApiClient, never()).guardarBoleta(any(), any());
    }

    private void givenDelivery(byte[] body, Map<String, Object> headers) throws Exception {
        GetResponse delivery = mock(GetResponse.class);
        Envelope envelope = mock(Envelope.class);
        AMQP.BasicProperties properties = new AMQP.BasicProperties.Builder()
                .headers(headers)
                .contentType("application/json")
                .correlationId("correlation-1")
                .build();
        when(delivery.getEnvelope()).thenReturn(envelope);
        when(envelope.getDeliveryTag()).thenReturn(21L);
        when(delivery.getBody()).thenReturn(body);
        when(delivery.getProps()).thenReturn(properties);
        when(rabbitTemplate.execute(any(ChannelCallback.class))).thenAnswer(invocation -> {
            ChannelCallback<?> callback = invocation.getArgument(0);
            when(channel.basicGet("boletas.test", false)).thenReturn(delivery);
            return callback.doInRabbit(channel);
        });
    }

    private BoletaMessage message() {
        return new BoletaMessage(
                7L, 42L, "Festival", null, "user-1", "Ana",
                new BigDecimal("12500"), "VENDIDO", Instant.parse("2026-12-14T12:00:00Z"));
    }
}
