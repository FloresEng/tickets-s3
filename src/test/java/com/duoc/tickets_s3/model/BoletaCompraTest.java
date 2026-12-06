package com.duoc.tickets_s3.model;

import com.duoc.tickets_s3.dto.BoletaMessage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BoletaCompraTest {

    @Test
    void convierteElMensajeDeColaEnUnaBoletaPersistible() {
        Instant fechaEmision = Instant.parse("2026-12-06T20:00:00Z");
        BoletaMessage message = new BoletaMessage(
                7L,
                42L,
                "Festival",
                LocalDate.of(2026, 12, 20),
                "usuario-1",
                "Ana",
                new BigDecimal("12500.00"),
                "VENDIDO",
                fechaEmision);

        BoletaCompra boleta = BoletaCompra.desdeMensaje(message);

        assertEquals(7L, boleta.getTicketId());
        assertEquals(42L, boleta.getEventoId());
        assertEquals("Festival", boleta.getEventoNombre());
        assertEquals(LocalDate.of(2026, 12, 20), boleta.getEventoFecha());
        assertEquals("usuario-1", boleta.getUsuarioId());
        assertEquals("Ana", boleta.getTitular());
        assertEquals(new BigDecimal("12500.00"), boleta.getTotal());
        assertEquals("VENDIDO", boleta.getEstado());
        assertEquals(fechaEmision, boleta.getFechaEmision());
    }
}
