package com.duoc.tickets_s3.service;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.model.Ticket;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BoletaProducerServiceTest {

    @Test
    void publicarBoletaEnviaElResumenAlNombreDeColaConfigurado() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        BoletaProducerService service = new BoletaProducerService(
                rabbitTemplate,
                "boletas.prueba");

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

        service.publicarBoleta(ticket);

        var boletaCaptor = forClass(BoletaMessage.class);
        verify(rabbitTemplate).convertAndSend(eq("boletas.prueba"), boletaCaptor.capture());
        BoletaMessage boleta = boletaCaptor.getValue();
        assertEquals(7L, boleta.ticketId());
        assertEquals(42L, boleta.eventoId());
        assertEquals("Festival", boleta.eventoNombre());
        assertEquals("usuario-1", boleta.usuarioId());
        assertEquals("Ana", boleta.titular());
        assertEquals(0, boleta.total().compareTo(new BigDecimal("12500.0")));
        assertNotNull(boleta.fechaEmision());
    }
}
