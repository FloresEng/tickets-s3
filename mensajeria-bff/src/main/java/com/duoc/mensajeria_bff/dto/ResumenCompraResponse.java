package com.duoc.mensajeria_bff.dto;

import java.math.BigDecimal;
import java.util.List;

public record ResumenCompraResponse(
        EventoResponse evento,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal total,
        List<TicketResponse> tickets
) {
}
