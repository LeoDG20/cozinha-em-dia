package br.com.cozinhaemdia;

import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.repository.UsuarioRepository;
import br.com.cozinhaemdia.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Link de convite: acesso, pedido de amizade e retorno ao link depois do login ou do cadastro. */
@SpringBootTest
@AutoConfigureMockMvc
class ConviteTest {
    @Autowired MockMvc mvc;
    @Autowired UsuarioService usuarios;
    @Autowired UsuarioRepository repositorio;
    @Autowired UserDetailsService detalhes;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) throws Exception {
        BancoPostgresDeTeste.configurar(registro);
    }

    private Usuario conta(String email) {
        return repositorio.findByEmailIgnoreCase(email)
                .orElseGet(() -> usuarios.cadastrar("Pessoa " + email.split("@")[0], email, "segredo1", "segredo1"));
    }

    private RequestPostProcessor como(Usuario u) {
        return user(detalhes.loadUserByUsername(u.getEmail()));
    }

    @Test
    void oLinkMostraQuemConvidouEEnviaOPedido() throws Exception {
        Usuario anfitria = conta("anfitria@convite.local");
        Usuario visita = conta("visita@convite.local");
        String codigo = usuarios.codigoDeConvite(anfitria.getId());
        assertEquals(codigo, usuarios.codigoDeConvite(anfitria.getId()));

        mvc.perform(get("/amigos").with(como(anfitria))).andExpect(content().string(containsString("/convite/" + codigo)));
        mvc.perform(get("/convite/" + codigo).with(como(anfitria))).andExpect(content().string(containsString("seu próprio link")));
        mvc.perform(get("/convite/" + codigo).with(como(visita))).andExpect(content().string(containsString("Pedir amizade")));
        mvc.perform(post("/convite/" + codigo).with(como(visita))).andExpect(status().isForbidden());
        mvc.perform(post("/convite/" + codigo).with(csrf()).with(como(visita)))
                .andExpect(redirectedUrl("/amigos")).andExpect(flash().attributeExists("sucesso"));
        mvc.perform(get("/convite/" + codigo).with(como(visita))).andExpect(content().string(containsString("Aguarde a confirmação")));
        mvc.perform(get("/amigos").with(como(anfitria))).andExpect(content().string(containsString("visita@convite.local")));
    }

    @Test
    void renovarOCodigoInvalidaOLinkAnterior() throws Exception {
        Usuario anfitria = conta("renova@convite.local");
        String antigo = usuarios.codigoDeConvite(anfitria.getId());
        mvc.perform(post("/amigos/link/renovar").with(csrf()).with(como(anfitria))).andExpect(redirectedUrl("/amigos"));
        assertNotEquals(antigo, usuarios.codigoDeConvite(anfitria.getId()));
        mvc.perform(get("/convite/" + antigo).with(como(conta("outra@convite.local"))))
                .andExpect(status().isOk()).andExpect(content().string(containsString("não é mais válido")));
    }

    @Test
    void depoisDoLoginOuDoCadastroAPessoaVoltaAoLink() throws Exception {
        Usuario anfitria = conta("volta@convite.local");
        conta("existente@convite.local");
        String caminho = "/convite/" + usuarios.codigoDeConvite(anfitria.getId());

        MockHttpSession login = (MockHttpSession) mvc.perform(get(caminho))
                .andExpect(status().is3xxRedirection()).andReturn().getRequest().getSession(false);
        mvc.perform(post("/login").session(login).param("email", "existente@convite.local").param("senha", "segredo1").with(csrf()))
                .andExpect(redirectedUrlPattern("**" + caminho + "*"));

        MockHttpSession cadastro = (MockHttpSession) mvc.perform(get(caminho)).andReturn().getRequest().getSession(false);
        mvc.perform(post("/cadastro").session(cadastro).param("nome", "Nova Pessoa").param("email", "nova@convite.local")
                        .param("senha", "segredo1").param("confirmarSenha", "segredo1").with(csrf()))
                .andExpect(redirectedUrl(caminho));
    }
}
