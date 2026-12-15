
package com.duoc.tickets_s3.component;

import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.repository.EventoRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class DataInserter implements CommandLineRunner {

    private final EventoRepository eventoRepository;

    public DataInserter(EventoRepository eventoRepository) {
        this.eventoRepository = eventoRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        asegurarEvento("A Perfect Circle", LocalDate.of(2026, 11, 29), 64000.0);
        asegurarEvento("Los Tres", LocalDate.of(2026, 11, 14), 32000.0);

        System.out.println(">>> Eventos disponibles verificados correctamente.");
    }

    private void asegurarEvento(String nombre, LocalDate fecha, double precioPredeterminado) {
        Evento evento = eventoRepository.findByNombre(nombre).orElseGet(() -> {
            Evento nuevoEvento = new Evento();
            nuevoEvento.setNombre(nombre);
            nuevoEvento.setFecha(fecha);
            nuevoEvento.setPrecio(precioPredeterminado);
            return nuevoEvento;
        });

        if (evento.getId() == null
                || evento.getPrecio() == null
                || evento.getPrecio() <= 0) {
            evento.setPrecio(precioPredeterminado);
            eventoRepository.save(evento);
        }
    }
}
