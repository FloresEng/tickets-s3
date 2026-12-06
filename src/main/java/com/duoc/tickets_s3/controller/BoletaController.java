package com.duoc.tickets_s3.controller;

import com.duoc.tickets_s3.dto.BoletaMessage;
import com.duoc.tickets_s3.service.BoletaConsumerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/api/boletas")
public class BoletaController {

    private final BoletaConsumerService boletaConsumerService;

    public BoletaController(BoletaConsumerService boletaConsumerService) {
        this.boletaConsumerService = boletaConsumerService;
    }

    /**
     * Consume y persiste un mensaje; responde 204 si la cola está vacía.
     */
    @PostMapping("/consumir")
    public ResponseEntity<BoletaMessage> consumirBoleta() {
        Optional<BoletaMessage> boleta = boletaConsumerService.consumirYGuardar();
        return boleta.map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
