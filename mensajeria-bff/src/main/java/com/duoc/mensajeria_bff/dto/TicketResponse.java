package com.duoc.mensajeria_bff.dto;

public record TicketResponse(
        Long id,
        EventoResponse evento,
        String usuarioId,
        String titular,
        Double precio,
        String estado,
        String rutaS3
) {
}
