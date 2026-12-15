package com.duoc.mensajeria_bff.dto;

public record CompraRequest(
        Long eventoId,
        String usuarioId,
        String titular,
        int cantidad,
        String tipoOperacion
) {
}
