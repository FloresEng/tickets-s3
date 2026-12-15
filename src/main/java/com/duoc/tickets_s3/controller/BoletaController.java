package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.model.BoletaCompra;
import com.duoc.tickets_s3.repository.BoletaCompraRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/boletas")
public class BoletaController {

    private final BoletaCompraRepository boletaCompraRepository;

    public BoletaController(BoletaCompraRepository boletaCompraRepository) {
        this.boletaCompraRepository = boletaCompraRepository;
    }

    @PostMapping("/guardar")
    public ResponseEntity<BoletaMessage> guardarBoleta(@RequestBody BoletaMessage message) {
        boletaCompraRepository.save(BoletaCompra.desdeMensaje(message));
        return ResponseEntity.ok(message);
    }
}
