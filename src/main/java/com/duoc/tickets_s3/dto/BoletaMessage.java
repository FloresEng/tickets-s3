package com.duoc.tickets_s3.dto;

import com.duoc.tickets_s3.model.Ticket;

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
        Instant fechaEmision) {

    /**
     * Construye el mensaje de compra con los datos del ticket y su evento.
     */
    public static BoletaMessage desdeTicket(Ticket ticket) {
        return new BoletaMessage(
                ticket.getId(),
                ticket.getEvento().getId(),
                ticket.getEvento().getNombre(),
                ticket.getEvento().getFecha(),
                ticket.getUsuarioId(),
                ticket.getTitular(),
                BigDecimal.valueOf(ticket.getPrecio()),
                ticket.getEstado(),
                Instant.now());
    }
}
