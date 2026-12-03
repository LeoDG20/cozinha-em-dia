package br.com.cozinhaemdia;

import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.repository.UsuarioRepository;
import br.com.cozinhaemdia.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Entradas que antes derrubavam uma tela, eram gravadas erradas ou revelavam dados de outra conta. */
@SpringBootTest
@AutoConfigureMockMvc
class EntradasInvalidasTest {
    @Autowired MockMvc mvc;
    @Autowired UsuarioService usuarios;
    @Autowired UsuarioRepository repositorio;
    @Autowired UserDetailsService detalhes;
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) throws Exception {
        BancoPostgresDeTeste.configurar(registro);
    }

    private Usuario conta(String nome, String email) {
        return repositorio.findByEmailIgnoreCase(email).orElseGet(() -> usuarios.cadastrar(nome, email, "segredo1", "segredo1"));
    }

    private RequestPostProcessor como(Usuario u) {
        return user(detalhes.loadUserByUsername(u.getEmail()));
    }

    private int contar(String sql, Object... argumentos) {
        return jdbc.queryForObject(sql, Integer.class, argumentos);
    }

    private MockHttpServletRequestBuilder receita(String url, String nome, String quantidade) {
        return post(url).param("nome", nome).param("ingNome", "sal").param("ingQtd", quantidade).param("ingUn", "g")
                .param("etapaChave", "1").param("etapaTexto_1", "Misture tudo.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"NaN", "Infinity", "1e308", "0", "-1"})
    void despensaRecusaQuantidadeImpossivel(String quantidade) throws Exception {
        Usuario u = conta("Pessoa Despensa", "despensa@entradas.local");
        mvc.perform(post("/despensa").with(csrf()).with(como(u)).param("nome", "arroz").param("quantidade", quantidade).param("unidade", "g"))
                .andExpect(redirectedUrl("/despensa")).andExpect(flash().attributeExists("erro"));
        assertEquals(0, contar("select count(*) from despensa where usuario_id = ?", u.getId()));
        mvc.perform(get("/despensa").with(como(u))).andExpect(status().isOk());
    }

    @Test
    void textosMaioresQueAColunaViramMensagemENaoErroDoServidor() throws Exception {
        Usuario u = conta("Pessoa Textos", "textos@entradas.local");
        String longo = "x".repeat(501);
        mvc.perform(post("/despensa").with(csrf()).with(como(u)).param("nome", longo).param("quantidade", "1").param("unidade", "g"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/despensa").with(csrf()).with(como(u)).param("nome", "sal").param("quantidade", "1").param("unidade", longo))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(receita("/receitas", longo, "1").with(csrf()).with(como(u)))
                .andExpect(status().isOk()).andExpect(model().attributeExists("erro"));
        mvc.perform(receita("/receitas", "Descrição longa", "1").param("descricao", longo).with(csrf()).with(como(u)))
                .andExpect(status().isOk()).andExpect(model().attributeExists("erro"));
        mvc.perform(receita("/receitas", "Sem porções", "1").param("porcoes", "0").with(csrf()).with(como(u)))
                .andExpect(status().isOk()).andExpect(model().attributeExists("erro"));
        mvc.perform(receita("/receitas", "Nome com caractere \0 nulo", "1").with(csrf()).with(como(u))).andExpect(status().isBadRequest());
        assertEquals(0, contar("select count(*) from receitas where usuario_id = ?", u.getId()));

        String senha = "é".repeat(40);
        mvc.perform(post("/cadastro").with(csrf()).param("nome", "Senha Longa").param("email", "senha@entradas.local")
                        .param("senha", senha).param("confirmarSenha", senha))
                .andExpect(status().isOk()).andExpect(content().string(containsString("até 72 caracteres")));
    }

    @Test
    void quantidadeDaReceitaEntendeMilharEFracaoENaoEArredondadaNaEdicao() throws Exception {
        Usuario u = conta("Pessoa Receita", "receita@entradas.local");
        mvc.perform(receita("/receitas", "Milhar", "1.000").with(csrf()).with(como(u))).andExpect(status().is3xxRedirection());
        mvc.perform(receita("/receitas", "Fina", "0,125").with(csrf()).with(como(u))).andExpect(status().is3xxRedirection());
        mvc.perform(receita("/receitas", "Fracao", "1 1/2").with(csrf()).with(como(u))).andExpect(status().is3xxRedirection());
        mvc.perform(receita("/receitas", "Nada", "NaN").with(csrf()).with(como(u))).andExpect(model().attributeExists("erro"));

        String sql = "select ri.quantidade from receita_ingredientes ri join receitas r on r.id = ri.receita_id where r.usuario_id = ? and r.nome = ?";
        assertEquals(1000.0, jdbc.queryForObject(sql, Double.class, u.getId(), "Milhar"));
        assertEquals(1.5, jdbc.queryForObject(sql, Double.class, u.getId(), "Fracao"));
        Long fina = jdbc.queryForObject("select id from receitas where usuario_id = ? and nome = 'Fina'", Long.class, u.getId());
        mvc.perform(get("/receitas/" + fina + "/editar").with(como(u))).andExpect(content().string(containsString("value=\"0,125\"")));
    }

    @Test
    void itemUnicoDoMercadoComVirgulaNoNomeNaoEDividido() throws Exception {
        Usuario u = conta("Pessoa Mercado", "mercado@entradas.local");
        mvc.perform(post("/mercado/comprar").with(csrf()).with(como(u)).param("item", "2.0|kg|Arroz, tipo 1"))
                .andExpect(flash().attributeExists("sucesso")).andExpect(flash().attributeCount(1));
        assertEquals(1, contar("select count(*) from despensa d join ingredientes i on i.id = d.ingrediente_id "
                + "where d.usuario_id = ? and i.nome = 'Arroz, tipo 1'", u.getId()));
    }

    @Test
    void unidadeForaDaListaContinuaSelecionadaNaDespensa() throws Exception {
        Usuario u = conta("Pessoa Lata", "lata@entradas.local");
        mvc.perform(post("/despensa").with(csrf()).with(como(u)).param("nome", "milho").param("quantidade", "2").param("unidade", "lata"))
                .andExpect(flash().attributeExists("sucesso"));
        mvc.perform(get("/despensa").with(como(u)))
                .andExpect(content().string(containsString("<option value=\"lata\" selected")));
    }

    @Test
    void identificadorDeQuemNaoEAmigoNaoRevelaONome() throws Exception {
        Usuario dona = conta("Dona da Receita", "dona@entradas.local");
        Usuario estranho = conta("Nome Reservado", "estranho@entradas.local");
        mvc.perform(receita("/receitas", "Segredo", "1").with(csrf()).with(como(dona))).andExpect(status().is3xxRedirection());
        Long id = jdbc.queryForObject("select id from receitas where usuario_id = ?", Long.class, dona.getId());

        mvc.perform(post("/receitas/" + id + "/compartilhar").with(csrf()).with(como(dona)).param("amigo", estranho.getId().toString()))
                .andExpect(flash().attribute("erro", not(containsString("Nome Reservado"))));
        assertEquals(0, contar("select count(*) from compartilhamentos where receita_id = ?", id));
    }

    @Test
    void conversorRecusaValoresEnormesETabelaDeReferenciaETraduzida() throws Exception {
        Usuario u = conta("Pessoa Medidas", "medidas@entradas.local");
        mvc.perform(get("/api/medidas").param("frase", "999999999999 g de farinha").with(como(u)))
                .andExpect(jsonPath("$.ok").value(false));
        mvc.perform(get("/medidas").param("valor", "999999999999").with(como(u)))
                .andExpect(content().string(containsString("grande demais")));
        mvc.perform(get("/medidas").param("lang", "en").with(como(u)))
                .andExpect(content().string(containsString("<td>Brown sugar</td>")))
                .andExpect(content().string(not(containsString("<td>Açúcar mascavo</td>"))));
    }
}
