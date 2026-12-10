package com.duoc.tickets_s3.service;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.model.Ticket;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BoletaProducerServiceTest {

    @Test
    void publicarBoletaEnviaElResumenAlNombreDeColaConfigurado() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate,
                "boletas.prueba",
                "boletas.error-prueba");
        confirmarPublicaciones(rabbitTemplate, true);

        service.publicarBoleta(ticket());

        var boletaCaptor = forClass(BoletaMessage.class);
        verify(rabbitTemplate).convertAndSend(
                eq(""),
                eq("boletas.prueba"),
                boletaCaptor.capture(),
                any(CorrelationData.class));
        BoletaMessage boleta = boletaCaptor.getValue();
        assertEquals(7L, boleta.ticketId());
        assertEquals(42L, boleta.eventoId());
        assertEquals("Festival", boleta.eventoNombre());
        assertEquals("usuario-1", boleta.usuarioId());
        assertEquals("Ana", boleta.titular());
        assertEquals(0, boleta.total().compareTo(new BigDecimal("12500.0")));
        assertNotNull(boleta.fechaEmision());
    }

    @Test
    void publicarBoletaReintentaEnLaColaDeErroresSiLaColaPrincipalRechazaElMensaje() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate,
                "boletas.prueba",
                "boletas.error-prueba");
        AtomicInteger attempt = new AtomicInteger();
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            boolean accepted = attempt.getAndIncrement() > 0;
            correlationData.getFuture().complete(new CorrelationData.Confirm(accepted, "nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(""),
                anyString(),
                any(BoletaMessage.class),
                any(CorrelationData.class));

        service.publicarBoleta(ticket());

        verify(rabbitTemplate).convertAndSend(
                eq(""),
                eq("boletas.prueba"),
                any(BoletaMessage.class),
                any(CorrelationData.class));
        verify(rabbitTemplate).convertAndSend(
                eq(""),
                eq("boletas.error-prueba"),
                any(BoletaMessage.class),
                any(CorrelationData.class));
    }

    private void confirmarPublicaciones(RabbitTemplate rabbitTemplate, boolean accepted) {
        doAnswer(invocation -> {
            CorrelationData correlationData = invocation.getArgument(3);
            correlationData.getFuture().complete(new CorrelationData.Confirm(accepted, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(
                eq(""),
                anyString(),
                any(BoletaMessage.class),
                any(CorrelationData.class));
    }

    private Ticket ticket() {
        Evento evento = new Evento();
        evento.setId(42L);
        evento.setNombre("Festival");
        Ticket ticket = new Ticket();
        ticket.setId(7L);
        ticket.setEvento(evento);
        ticket.setUsuarioId("usuario-1");
        ticket.setTitular("Ana");
        ticket.setPrecio(12500.0);
        ticket.setEstado("VENDIDO");
        return ticket;
    }
}
