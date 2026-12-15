package com.duoc.mensajeria_bff.service;

import com.duoc.mensajeria_bff.dto.ActualizarTicketRequest;
import com.duoc.mensajeria_bff.dto.BoletaMessage;
import com.duoc.mensajeria_bff.dto.CompraRequest;
import com.duoc.mensajeria_bff.dto.CrearEventoRequest;
import com.duoc.mensajeria_bff.dto.EventoResponse;
import com.duoc.mensajeria_bff.dto.ResumenCompraResponse;
import com.duoc.mensajeria_bff.dto.TicketResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.function.Supplier;

@Service
public class CoreApiClient {

    private final RestClient restClient;

    public CoreApiClient(
            RestClient.Builder restClientBuilder,
            @Value("${core.api.base-url}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public List<EventoResponse> obtenerEventos(String authorization) {
        return llamar(() -> restClient.get()
                .uri("/api/eventos")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                }));
    }

    public EventoResponse crearEvento(CrearEventoRequest request, String authorization) {
        return llamar(() -> restClient.post()
                .uri("/api/eventos")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .body(request)
                .retrieve()
                .body(EventoResponse.class));
    }

    public ResumenCompraResponse generarTickets(CompraRequest request, String authorization) {
        return llamar(() -> restClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/tickets/generar")
                        .queryParam("eventoId", request.eventoId())
                        .queryParam("usuarioId", request.usuarioId())
                        .queryParam("titular", request.titular())
                        .queryParam("cantidad", request.cantidad())
                        .queryParam("tipoOperacion", request.tipoOperacion())
                        .build())
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve()
                .body(ResumenCompraResponse.class));
    }

    public TicketResponse obtenerTicket(Long ticketId, String authorization) {
        return llamar(() -> restClient.get()
                .uri("/api/tickets/{id}", ticketId)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .retrieve()
                .body(TicketResponse.class));
    }

    public TicketResponse actualizarTicket(
            Long ticketId,
            ActualizarTicketRequest request,
            String authorization) {
        return llamar(() -> restClient.put()
                .uri("/api/tickets/{id}", ticketId)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .body(request)
                .retrieve()
                .body(TicketResponse.class));
    }

    public BoletaMessage guardarBoleta(BoletaMessage message, String authorization) {
        return llamar(() -> restClient.post()
                .uri("/api/boletas/guardar")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .body(message)
                .retrieve()
                .body(BoletaMessage.class));
    }

    private <T> T llamar(Supplier<T> request) {
        try {
            T response = request.get();
            if (response == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "El backend de tickets respondió sin contenido");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(
                    exception.getStatusCode(),
                    "El backend de tickets rechazó la solicitud",
                    exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No fue posible conectar con el backend de tickets",
                    exception);
        }
    }
}
