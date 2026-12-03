package br.com.cozinhaemdia;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Respostas usadas pela interface enquanto a pessoa digita: conversão de medidas e revisão de textos. */
@SpringBootTest
@AutoConfigureMockMvc
class ApisDeApoioTest {
    @Autowired MockMvc mvc;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) throws Exception {
        BancoPostgresDeTeste.configurar(registro);
    }

    @Test
    @WithUserDetails("demo@cozinha.local")
    void converteUmPedidoEscritoComErros() throws Exception {
        mvc.perform(get("/api/medidas").param("frase", "2 xicras de farinah em gramas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.entendido", containsString("farinha")));
    }

    @Test
    @WithUserDetails("demo@cozinha.local")
    void sugereCorrecoesParaOTextoEnviado() throws Exception {
        mvc.perform(post("/api/texto/revisar").param("texto", "Misture o acucar").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].palavra").value("acucar"))
                .andExpect(jsonPath("$[0].sugestoes[0]").value("açúcar"));
    }

    @Test
    @WithUserDetails("demo@cozinha.local")
    void revisaoExigeTokenCsrf() throws Exception {
        mvc.perform(post("/api/texto/revisar").param("texto", "Misture o acucar")).andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("demo@cozinha.local")
    void formulariosMarcamOsCamposRevisados() throws Exception {
        mvc.perform(get("/receitas/nova")).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-revisar")))
                .andExpect(content().string(containsString("csrf: \"")));
    }
}
