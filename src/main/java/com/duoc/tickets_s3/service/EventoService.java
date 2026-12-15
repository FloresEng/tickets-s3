package com.duoc.tickets_s3.service;

import com.duoc.tickets_s3.dto.CrearEventoRequest;
import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.repository.EventoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class EventoService {

    private final EventoRepository eventoRepository;

    public EventoService(EventoRepository eventoRepository) {
        this.eventoRepository = eventoRepository;
    }

    public List<Evento> obtenerEventos() {
        return eventoRepository.findAll();
    }

    @Transactional
    public Evento crearEvento(CrearEventoRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los datos del evento son obligatorios");
        }
        if (request.nombre() == null || request.nombre().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre es obligatorio");
        }
        if (request.fecha() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha es obligatoria");
        }
        if (request.precio() == null || !Double.isFinite(request.precio()) || request.precio() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El precio debe ser mayor que cero");
        }

        Evento evento = new Evento();
        evento.setNombre(request.nombre().trim());
        evento.setFecha(request.fecha());
        evento.setPrecio(request.precio());
        return eventoRepository.save(evento);
    }
}
