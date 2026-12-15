package com.duoc.tickets_s3.dto;

import java.time.LocalDate;

public record CrearEventoRequest(
        String nombre,
        LocalDate fecha,
        Double precio
) {
}
