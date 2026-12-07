package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.Ticket;
import com.duoc.tickets_s3.service.BoletaConsumerService;
import com.duoc.tickets_s3.service.BoletaProducerService;
import com.duoc.tickets_s3.repository.TicketRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/boletas")
public class BoletaController {

    private final TicketRepository ticketRepository;
    private final BoletaProducerService boletaProducerService;
    private final BoletaConsumerService boletaConsumerService;

    public BoletaController(
            TicketRepository ticketRepository,
            BoletaProducerService boletaProducerService,
            BoletaConsumerService boletaConsumerService) {
        this.ticketRepository = ticketRepository;
        this.boletaProducerService = boletaProducerService;
        this.boletaConsumerService = boletaConsumerService;
    }

    /**
     * Publica la boleta de un ticket vendido en la cola de RabbitMQ.
     */
    @PostMapping("/enviar/{ticketId}")
    public ResponseEntity<BoletaMessage> enviarBoleta(@PathVariable Long ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket no encontrado"));

        if (!"VENDIDO".equalsIgnoreCase(ticket.getEstado())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solo se pueden enviar boletas de tickets vendidos");
        }

        BoletaMessage boleta = boletaProducerService.publicarBoleta(ticket);
        return ResponseEntity.accepted().body(boleta);
    }

    /**
     * Consume y persiste un mensaje; responde 204 si la cola está vacía.
     */
    @PostMapping("/guardar")
    public ResponseEntity<BoletaMessage> guardarBoleta() {
        Optional<BoletaMessage> boleta = boletaConsumerService.consumirYGuardar();
        return boleta.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
