package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.BoletaCompra;
import com.duoc.tickets_s3.repository.BoletaCompraRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BoletaControllerTest {

    private final BoletaCompraRepository boletaCompraRepository = mock(BoletaCompraRepository.class);
    private final BoletaController controller = new BoletaController(boletaCompraRepository);

    @Test
    void guardarBoletaPersisteElMensajeRecibido() {
        BoletaMessage message = new BoletaMessage(
                7L, 42L, "Festival", null, "usuario-1", "Ana",
                new BigDecimal("12500"), "VENDIDO", Instant.now());
        when(boletaCompraRepository.save(org.mockito.ArgumentMatchers.any(BoletaCompra.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = controller.guardarBoleta(message);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(message, response.getBody());
        verify(boletaCompraRepository).save(org.mockito.ArgumentMatchers.argThat(
                saved -> saved.getTicketId().equals(7L)
                        && saved.getTotal().compareTo(new BigDecimal("12500")) == 0));
    }
}
