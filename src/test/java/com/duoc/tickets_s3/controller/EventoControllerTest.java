package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.dto.CrearEventoRequest;
import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.repository.EventoRepository;
import com.duoc.tickets_s3.service.EventoService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventoControllerTest {

    @Test
    void crearEventoGuardaNombreFechaYPrecio() {
        EventoRepository repository = mock(EventoRepository.class);
        when(repository.save(any(Evento.class))).thenAnswer(invocation -> {
            Evento evento = invocation.getArgument(0);
            evento.setId(1L);
            return evento;
        });
        EventoController controller = new EventoController(new EventoService(repository));

        var response = controller.crearEvento(
                new CrearEventoRequest(" Festival ", LocalDate.of(2026, 11, 29), 64000.0));

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("Festival", response.getBody().getNombre());
        assertEquals(LocalDate.of(2026, 11, 29), response.getBody().getFecha());
        assertEquals(64000.0, response.getBody().getPrecio());
    }

    @Test
    void crearEventoRechazaPrecioNoPositivo() {
        EventoController controller = new EventoController(new EventoService(mock(EventoRepository.class)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.crearEvento(
                        new CrearEventoRequest("Festival", LocalDate.of(2026, 11, 29), 0.0)));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }
}
