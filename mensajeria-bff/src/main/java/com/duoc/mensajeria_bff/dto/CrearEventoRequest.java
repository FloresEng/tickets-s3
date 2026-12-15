package com.duoc.mensajeria_bff.dto;

import java.time.LocalDate;

public record CrearEventoRequest(String nombre, LocalDate fecha, Double precio) {
}
