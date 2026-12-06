package com.duoc.tickets_s3.model;

import com.duoc.tickets_s3.dto.BoletaMessage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "boletas_compra")
@Data
public class BoletaCompra {

    @Id
    @Column(name = "ticket_id")
    private Long ticketId;

    @Column(name = "evento_id", nullable = false)
    private Long eventoId;

    @Column(name = "evento_nombre", nullable = false, length = 200)
    private String eventoNombre;

    @Column(name = "evento_fecha")
    private LocalDate eventoFecha;

    @Column(name = "usuario_id", nullable = false)
    private String usuarioId;

    @Column(name = "titular", nullable = false)
    private String titular;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "estado", nullable = false, length = 30)
    private String estado;

    @Column(name = "fecha_emision", nullable = false)
    private Instant fechaEmision;

    /**
     * Construye la entidad persistible desde el mensaje recibido de RabbitMQ.
     */
    public static BoletaCompra desdeMensaje(BoletaMessage message) {
        BoletaCompra boleta = new BoletaCompra();
        boleta.setTicketId(message.ticketId());
        boleta.setEventoId(message.eventoId());
        boleta.setEventoNombre(message.eventoNombre());
        boleta.setEventoFecha(message.eventoFecha());
        boleta.setUsuarioId(message.usuarioId());
        boleta.setTitular(message.titular());
        boleta.setTotal(message.total());
        boleta.setEstado(message.estado());
        boleta.setFechaEmision(message.fechaEmision());
        return boleta;
    }
}
