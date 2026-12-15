package com.duoc.mensajeria_bff.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record BoletaMessage(
        Long ticketId,
        Long eventoId,
        String eventoNombre,
        LocalDate eventoFecha,
        String usuarioId,
        String titular,
        BigDecimal total,
        String estado,
        Instant fechaEmision
) {
    public static BoletaMessage desdeTicket(TicketResponse ticket) {
        return new BoletaMessage(
                ticket.id(),
                ticket.evento().id(),
                ticket.evento().nombre(),
                ticket.evento().fecha(),
                ticket.usuarioId(),
                ticket.titular(),
                BigDecimal.valueOf(ticket.precio()),
                ticket.estado(),
                Instant.now());
    }
}
