package com.duoc.tickets_s3.dto;

import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.model.Ticket;

import java.math.BigDecimal;
import java.util.List;

public record ResumenCompra(
        Evento evento,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal total,
        List<Ticket> tickets
) {
}
