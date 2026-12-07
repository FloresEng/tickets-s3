package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.model.Ticket;
import com.duoc.tickets_s3.repository.TicketRepository;
import com.duoc.tickets_s3.service.BoletaConsumerService;
import com.duoc.tickets_s3.service.BoletaProducerService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BoletaControllerTest {

    private final TicketRepository ticketRepository = mock(TicketRepository.class);
    private final BoletaProducerService producerService = mock(BoletaProducerService.class);
    private final BoletaController controller = new BoletaController(
            ticketRepository,
            producerService,
            mock(BoletaConsumerService.class));

    @Test
    void enviarBoletaPublicaUnTicketVendido() {
        Ticket ticket = ticket("VENDIDO");
        when(ticketRepository.findById(7L)).thenReturn(Optional.of(ticket));

        var response = controller.enviarBoleta(7L);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        verify(producerService).publicarBoleta(ticket);
    }

    @Test
    void enviarBoletaRechazaTicketsNoVendidos() {
        when(ticketRepository.findById(7L)).thenReturn(Optional.of(ticket("RESERVADO")));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.enviarBoleta(7L));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(producerService, never()).publicarBoleta(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void enviarBoletaDevuelveNoEncontradoSiNoExisteElTicket() {
        when(ticketRepository.findById(7L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.enviarBoleta(7L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(producerService, never()).publicarBoleta(org.mockito.ArgumentMatchers.any());
    }

    private Ticket ticket(String estado) {
        Evento evento = new Evento();
        evento.setId(42L);
        evento.setNombre("Festival");

        Ticket ticket = new Ticket();
        ticket.setId(7L);
        ticket.setEvento(evento);
        ticket.setUsuarioId("usuario-1");
        ticket.setTitular("Ana");
        ticket.setPrecio(12500.0);
        ticket.setEstado(estado);
        return ticket;
    }
}
