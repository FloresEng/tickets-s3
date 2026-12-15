package com.duoc.mensajeria_bff.controller;

import com.duoc.mensajeria_bff.dto.BoletaMessage;
import com.duoc.mensajeria_bff.dto.CompraRequest;
import com.duoc.mensajeria_bff.dto.EventoResponse;
import com.duoc.mensajeria_bff.dto.ResultadoConsumo;
import com.duoc.mensajeria_bff.dto.ResumenCompraResponse;
import com.duoc.mensajeria_bff.dto.TicketResponse;
import com.duoc.mensajeria_bff.service.BoletaConsumerService;
import com.duoc.mensajeria_bff.service.BoletaProducerService;
import com.duoc.mensajeria_bff.service.CoreApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MensajeriaBffControllerTest {

    private final CoreApiClient coreApiClient = mock(CoreApiClient.class);
    private final BoletaProducerService producerService = mock(BoletaProducerService.class);
    private final BoletaConsumerService consumerService = mock(BoletaConsumerService.class);
    private final MensajeriaBffController controller =
            new MensajeriaBffController(coreApiClient, producerService, consumerService);

    @Test
    void compraOrquestaTicketsYPublicaUnaBoletaPorEntrada() {
        CompraRequest request = new CompraRequest(5L, "user-1", "Ana", 2, "COMPRAR");
        TicketResponse ticket1 = ticket(11L);
        TicketResponse ticket2 = ticket(12L);
        ResumenCompraResponse summary = new ResumenCompraResponse(
                ticket1.evento(), 2, new BigDecimal("12500"), new BigDecimal("25000"),
                List.of(ticket1, ticket2));
        when(coreApiClient.generarTickets(request, "Bearer token")).thenReturn(summary);

        var response = controller.generarTickets(request, "Bearer token");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(2, response.getBody().tickets().size());
        verify(producerService, org.mockito.Mockito.times(2)).publicarBoleta(any(BoletaMessage.class));
    }

    @Test
    void reservarNoPublicaBoleta() {
        CompraRequest request = new CompraRequest(5L, "user-1", "Ana", 1, "RESERVAR");
        ResumenCompraResponse summary = new ResumenCompraResponse(
                new EventoResponse(5L, "Festival", LocalDate.of(2026, 11, 29), 12500.0),
                1, new BigDecimal("12500"), new BigDecimal("12500"), List.of(ticket(11L)));
        when(coreApiClient.generarTickets(request, "Bearer token")).thenReturn(summary);

        controller.generarTickets(request, "Bearer token");

        verify(producerService, never()).publicarBoleta(any(BoletaMessage.class));
    }

    @Test
    void compraRechazaCantidadCeroAntesDeInvocarElBackend() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.generarTickets(
                        new CompraRequest(5L, "user-1", "Ana", 0, "COMPRAR"),
                        "Bearer token"));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(coreApiClient, never()).generarTickets(any(), any());
    }

    @Test
    void consumoInformaCuandoProgramoUnReintento() {
        ResultadoConsumo result = new ResultadoConsumo(
                ResultadoConsumo.Estado.REINTENTO_PROGRAMADO,
                1,
                "backend_transitorio",
                BoletaMessage.desdeTicket(ticket(11L)));
        when(consumerService.consumirYGuardar("Bearer token")).thenReturn(Optional.of(result));

        var response = controller.consumirBoleta("Bearer token");

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertEquals(ResultadoConsumo.Estado.REINTENTO_PROGRAMADO, response.getBody().estado());
        assertEquals(1, response.getBody().intento());
    }

    private TicketResponse ticket(Long ticketId) {
        EventoResponse evento = new EventoResponse(
                5L, "Festival", LocalDate.of(2026, 11, 29), 12500.0);
        return new TicketResponse(ticketId, evento, "user-1", "Ana", 12500.0, "VENDIDO", null);
    }
}
