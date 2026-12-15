package com.duoc.mensajeria_bff.dto;

public record ResultadoConsumo(Estado estado, int intento, String motivo, BoletaMessage boleta) {

    public enum Estado {
        PROCESADA,
        REINTENTO_PROGRAMADO,
        EN_DLQ
    }
}
