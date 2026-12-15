package com.duoc.mensajeria_bff.controller;

import com.duoc.mensajeria_bff.dto.ActualizarTicketRequest;
import com.duoc.mensajeria_bff.dto.BoletaMessage;
import com.duoc.mensajeria_bff.dto.CompraRequest;
import com.duoc.mensajeria_bff.dto.CrearEventoRequest;
import com.duoc.mensajeria_bff.dto.EventoResponse;
import com.duoc.mensajeria_bff.dto.ResultadoConsumo;
import com.duoc.mensajeria_bff.dto.ResumenCompraResponse;
import com.duoc.mensajeria_bff.dto.TicketResponse;
import com.duoc.mensajeria_bff.service.BoletaConsumerService;
import com.duoc.mensajeria_bff.service.BoletaProducerService;
import com.duoc.mensajeria_bff.service.CoreApiClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/bff")
public class MensajeriaBffController {

    private final CoreApiClient coreApiClient;
    private final BoletaProducerService producerService;
    private final BoletaConsumerService consumerService;

    public MensajeriaBffController(
            CoreApiClient coreApiClient,
            BoletaProducerService producerService,
            BoletaConsumerService consumerService) {
        this.coreApiClient = coreApiClient;
        this.producerService = producerService;
        this.consumerService = consumerService;
    }

    @GetMapping("/eventos")
    public ResponseEntity<List<EventoResponse>> obtenerEventos(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return ResponseEntity.ok(coreApiClient.obtenerEventos(authorization));
    }

    @PostMapping("/eventos")
    public ResponseEntity<EventoResponse> crearEvento(
            @RequestBody CrearEventoRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(coreApiClient.crearEvento(request, authorization));
    }

    @PostMapping("/tickets/generar")
    public ResponseEntity<ResumenCompraResponse> generarTickets(
            @RequestBody CompraRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        validarCompra(request);
        CompraRequest normalizedRequest = new CompraRequest(
                request.eventoId(),
                request.usuarioId().trim(),
                request.titular().trim(),
                request.cantidad(),
                request.tipoOperacion().trim().toUpperCase());
        ResumenCompraResponse summary = coreApiClient.generarTickets(normalizedRequest, authorization);

        if ("COMPRAR".equals(normalizedRequest.tipoOperacion())) {
            summary.tickets().forEach(ticket ->
                    producerService.publicarBoleta(BoletaMessage.desdeTicket(ticket)));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(summary);
    }

    @PutMapping("/tickets/{ticketId}")
    public ResponseEntity<TicketResponse> actualizarTicket(
            @PathVariable Long ticketId,
            @RequestBody ActualizarTicketRequest request,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        TicketResponse previous = coreApiClient.obtenerTicket(ticketId, authorization);
        TicketResponse updated = coreApiClient.actualizarTicket(ticketId, request, authorization);

        if (!"VENDIDO".equalsIgnoreCase(previous.estado())
                && "VENDIDO".equalsIgnoreCase(updated.estado())) {
            producerService.publicarBoleta(BoletaMessage.desdeTicket(updated));
        }
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/boletas/enviar/{ticketId}")
    public ResponseEntity<BoletaMessage> enviarBoleta(
            @PathVariable Long ticketId,
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        TicketResponse ticket = coreApiClient.obtenerTicket(ticketId, authorization);
        if (!"VENDIDO".equalsIgnoreCase(ticket.estado())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Solo se pueden enviar boletas de tickets vendidos");
        }
        return ResponseEntity.accepted()
                .body(producerService.publicarBoleta(BoletaMessage.desdeTicket(ticket)));
    }

    @PostMapping("/boletas/consumir")
    public ResponseEntity<ResultadoConsumo> consumirBoleta(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        Optional<ResultadoConsumo> result = consumerService.consumirYGuardar(authorization);
        return result.map(outcome -> ResponseEntity
                        .status(outcome.estado() == ResultadoConsumo.Estado.PROCESADA
                                ? HttpStatus.OK
                                : HttpStatus.ACCEPTED)
                        .body(outcome))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    private void validarCompra(CompraRequest request) {
        if (request == null
                || request.eventoId() == null
                || request.usuarioId() == null || request.usuarioId().isBlank()
                || request.titular() == null || request.titular().isBlank()
                || request.cantidad() <= 0
                || request.tipoOperacion() == null
                || (!request.tipoOperacion().trim().equalsIgnoreCase("COMPRAR")
                    && !request.tipoOperacion().trim().equalsIgnoreCase("RESERVAR"))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datos de compra inválidos");
        }
    }
}
