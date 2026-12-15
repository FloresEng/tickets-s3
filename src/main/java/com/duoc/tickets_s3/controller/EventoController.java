
package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.model.Evento;
import com.duoc.tickets_s3.dto.CrearEventoRequest;
import com.duoc.tickets_s3.service.EventoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/eventos")
public class EventoController {

    private final EventoService eventoService;

    public EventoController(EventoService eventoService) {
        this.eventoService = eventoService;
    }

    @GetMapping
    public ResponseEntity<List<Evento>> obtenerEventos() {
        return ResponseEntity.ok(eventoService.obtenerEventos());
    }

    @PostMapping
    public ResponseEntity<Evento> crearEvento(@RequestBody CrearEventoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventoService.crearEvento(request));
    }
}
