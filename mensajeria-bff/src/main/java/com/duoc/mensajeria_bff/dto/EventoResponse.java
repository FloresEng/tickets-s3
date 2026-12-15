package com.duoc.mensajeria_bff.dto;

import java.time.LocalDate;

public record EventoResponse(Long id, String nombre, LocalDate fecha, Double precio) {
}
