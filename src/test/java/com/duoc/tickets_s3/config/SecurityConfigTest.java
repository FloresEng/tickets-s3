package com.duoc.tickets_s3.config;

import com.duoc.tickets_s3.repository.EventoRepository;
import com.duoc.tickets_s3.repository.TicketRepository;
import com.duoc.tickets_s3.service.PdfService;
import com.duoc.tickets_s3.service.BoletaProducerService;
import com.duoc.tickets_s3.service.StorageService;
import com.duoc.tickets_s3.service.ZipService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = com.duoc.tickets_s3.controller.TicketController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TicketRepository ticketRepository;

    @MockBean
    private EventoRepository eventoRepository;

    @MockBean
    private PdfService pdfService;

    @MockBean
    private StorageService storageService;

    @MockBean
    private ZipService zipService;

    @MockBean
    private BoletaProducerService boletaProducerService;

    @Test
    void usuarioPuedeUsarElEndpointDeDescarga() throws Exception {
        mockMvc.perform(get("/api/tickets/descargar/usuario/usuario-1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void usuarioNoPuedeUsarEndpointsAdministrativos() throws Exception {
        mockMvc.perform(get("/api/tickets/stats/evento/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }
}
