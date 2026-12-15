package com.duoc.tickets_s3.component;

import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.repository.EventoRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataInserterTest {

    @Test
    void corrigeElPrecioDeEventosPrecargadosCuandoYaExisteEnCero() throws Exception {
        EventoRepository repository = mock(EventoRepository.class);
        Evento evento = new Evento();
        evento.setId(1L);
        evento.setNombre("A Perfect Circle");
        evento.setFecha(LocalDate.of(2026, 11, 29));
        evento.setPrecio(0.0);
        when(repository.findByNombre("A Perfect Circle")).thenReturn(Optional.of(evento));
        when(repository.findByNombre("Los Tres")).thenReturn(Optional.empty());

        new DataInserter(repository).run();

        assertEquals(64000.0, evento.getPrecio());
        verify(repository).save(evento);
        verify(repository).save(argThat(saved -> "Los Tres".equals(saved.getNombre())
                && saved.getPrecio() == 32000.0));
    }

    @Test
    void conservaPrecioPositivoYaConfigurado() throws Exception {
        EventoRepository repository = mock(EventoRepository.class);
        Evento evento = new Evento();
        evento.setId(1L);
        evento.setNombre("A Perfect Circle");
        evento.setPrecio(70000.0);
        when(repository.findByNombre("A Perfect Circle")).thenReturn(Optional.of(evento));
        when(repository.findByNombre("Los Tres")).thenReturn(Optional.of(existingEvent("Los Tres", 32000.0)));

        new DataInserter(repository).run();

        assertEquals(70000.0, evento.getPrecio());
        verify(repository, never()).save(any(Evento.class));
    }

    private Evento existingEvent(String nombre, double precio) {
        Evento evento = new Evento();
        evento.setId(2L);
        evento.setNombre(nombre);
        evento.setPrecio(precio);
        return evento;
    }
}
