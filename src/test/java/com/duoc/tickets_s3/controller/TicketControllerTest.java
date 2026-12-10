package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.dto.ActualizarTicket;
import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.model.Ticket;
import com.duoc.tickets_s3.repository.EventoRepository;
import com.duoc.tickets_s3.repository.TicketRepository;
import com.duoc.tickets_s3.service.BoletaProducerService;
import com.duoc.tickets_s3.service.PdfService;
import com.duoc.tickets_s3.service.StorageService;
import com.duoc.tickets_s3.service.ZipService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.File;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketControllerTest {

    @Test
    void generarCompraPublicaAutomaticamenteElComprobante() throws Exception {
        TicketRepository ticketRepository = mock(TicketRepository.class);
        EventoRepository eventoRepository = mock(EventoRepository.class);
        Evento evento = new Evento();
        evento.setId(42L);
        evento.setNombre("Festival");
        when(eventoRepository.findById(42L)).thenReturn(Optional.of(evento));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket ticket = invocation.getArgument(0);
            ticket.setId(7L);
            return ticket;
        });

        PdfService pdfService = mock(PdfService.class);
        when(pdfService.generarTicketPdf(any(Ticket.class))).thenReturn(new byte[]{1});
        StorageService storageService = mock(StorageService.class);
        when(storageService.guardarEnEfs(eq("ticket_7.pdf"), any(byte[].class)))
                .thenReturn(new File("ticket_7.pdf"));
        BoletaProducerService producerService = mock(BoletaProducerService.class);
        TicketController ticketController = new TicketController(
                ticketRepository,
                eventoRepository,
                pdfService,
                storageService,
                mock(ZipService.class),
                producerService);

        var response = ticketController.generarTicket(
                42L, "usuario-1", "Ana", 12500.0, "COMPRAR");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(producerService).publicarBoleta(response.getBody());
    }

    @Test
    void generarReservaNoPublicaComprobante() throws Exception {
        TicketRepository ticketRepository = mock(TicketRepository.class);
        EventoRepository eventoRepository = mock(EventoRepository.class);
        Evento evento = new Evento();
        evento.setId(42L);
        when(eventoRepository.findById(42L)).thenReturn(Optional.of(evento));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> {
            Ticket ticket = invocation.getArgument(0);
            ticket.setId(7L);
            return ticket;
        });
        PdfService pdfService = mock(PdfService.class);
        when(pdfService.generarTicketPdf(any(Ticket.class))).thenReturn(new byte[]{1});
        StorageService storageService = mock(StorageService.class);
        when(storageService.guardarEnEfs(eq("ticket_7.pdf"), any(byte[].class)))
                .thenReturn(new File("ticket_7.pdf"));
        BoletaProducerService producerService = mock(BoletaProducerService.class);
        TicketController ticketController = new TicketController(
                ticketRepository,
                eventoRepository,
                pdfService,
                storageService,
                mock(ZipService.class),
                producerService);

        var response = ticketController.generarTicket(
                42L, "usuario-1", "Ana", 12500.0, "RESERVAR");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(producerService, never()).publicarBoleta(any(Ticket.class));
    }

    @Test
    void deReservadoAVendido() throws Exception {
        TicketRepository ticketRepository = mock(TicketRepository.class);
        Evento evento = new Evento();
        evento.setId(42L);
        evento.setNombre("Festival");

        Ticket ticket = new Ticket();
        ticket.setId(7L);
        ticket.setEvento(evento);
        ticket.setUsuarioId("usuario-1");
        ticket.setTitular("Ana");
        ticket.setPrecio(12500.0);
        ticket.setEstado("RESERVADO");

        when(ticketRepository.findById(7L)).thenReturn(Optional.of(ticket));
        when(ticketRepository.save(any(Ticket.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PdfService pdfService = mock(PdfService.class);
        when(pdfService.generarTicketPdf(any(Ticket.class))).thenReturn(new byte[]{1});
        StorageService storageService = mock(StorageService.class);
        when(storageService.guardarEnEfs(eq("ticket_7.pdf"), any(byte[].class)))
                .thenReturn(new File("ticket_7.pdf"));
        BoletaProducerService producerService = mock(BoletaProducerService.class);

        TicketController ticketController = new TicketController(
                ticketRepository,
                mock(EventoRepository.class),
                pdfService,
                storageService,
                mock(ZipService.class),
                producerService);

        var updateResponse = ticketController.actualizarTicket(
                7L,
                new ActualizarTicket("Ana", 12500.0, "VENDIDO"));

        assertEquals(HttpStatus.OK, updateResponse.getStatusCode());
        assertEquals("VENDIDO", updateResponse.getBody().getEstado());
        verify(pdfService).generarTicketPdf(ticket);
        verify(storageService).guardarEnEfs("ticket_7.pdf", new byte[]{1});
        verify(producerService).publicarBoleta(ticket);
    }

    @Test
    void actualizarTicketDevuelveErrorSiNoExiste() {
        TicketRepository ticketRepository = mock(TicketRepository.class);
        when(ticketRepository.findById(7L)).thenReturn(Optional.empty());

        TicketController ticketController = new TicketController(
                ticketRepository,
                mock(EventoRepository.class),
                mock(PdfService.class),
                mock(StorageService.class),
                mock(ZipService.class),
                mock(BoletaProducerService.class));

        ResponseStatusException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> ticketController.actualizarTicket(
                        7L,
                        new ActualizarTicket("Ana", 12500.0, "VENDIDO")));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
