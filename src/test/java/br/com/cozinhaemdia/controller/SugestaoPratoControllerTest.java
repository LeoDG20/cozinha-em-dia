package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.model.Receita;
import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.security.UsuarioAutenticado;
import br.com.cozinhaemdia.service.CorretorIngredientes;
import br.com.cozinhaemdia.service.DespensaService;
import br.com.cozinhaemdia.service.NegocioException;
import br.com.cozinhaemdia.service.PreparoService;
import br.com.cozinhaemdia.service.ReceitaService;
import br.com.cozinhaemdia.service.RegistroReceitaService;
import br.com.cozinhaemdia.service.SugestaoPratoService;
import br.com.cozinhaemdia.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SugestaoPratoControllerTest {
    private SugestaoPratoService sugestoes;
    private Mensagens mensagens;
    private UsuarioAutenticado auth;
    private SugestaoPratoApiController apiController;
    private DespensaController despensaController;
    private RegistroReceitaService registro;
    private UsuarioService usuarios;

    @BeforeEach
    void preparar() {
        sugestoes = mock(SugestaoPratoService.class);
        registro = mock(RegistroReceitaService.class);
        usuarios = mock(UsuarioService.class);

        ReloadableResourceBundleMessageSource src = new ReloadableResourceBundleMessageSource();
        src.setBasename("classpath:messages");
        src.setDefaultEncoding("UTF-8");
        src.setAlwaysUseMessageFormat(true);
        src.setFallbackToSystemLocale(false);
        mensagens = new Mensagens(src);

        Usuario u = new Usuario("Michael", "michael@cozinha.local", "hash");
        ReflectionTestUtils.setField(u, "id", 7L);
        auth = new UsuarioAutenticado(u);
        when(usuarios.buscar(7L)).thenReturn(u);

        apiController = new SugestaoPratoApiController(sugestoes, mensagens);
        despensaController = new DespensaController(
                mock(DespensaService.class), usuarios, mock(CorretorIngredientes.class),
                mock(ReceitaService.class), registro, sugestoes, mensagens);
    }

    @Test
    void retornaStatusHttpAdequadoParaCadaErroDeNegocio() {
        when(sugestoes.sugerir(eq(7L), any()))
                .thenThrow(new NegocioException("erro.sugestao.despensa-vazia", "vazia"))
                .thenThrow(new NegocioException("erro.sugestao.aguarde", "aguarde"))
                .thenThrow(new NegocioException("erro.sugestao.servico", "indisponivel"));

        ResponseEntity<?> r1 = apiController.sugerir(auth, null);
        ResponseEntity<?> r2 = apiController.sugerir(auth, null);
        ResponseEntity<?> r3 = apiController.sugerir(auth, null);

        assertEquals(HttpStatus.BAD_REQUEST, r1.getStatusCode());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, r2.getStatusCode());
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, r3.getStatusCode());
        assertTrue(((Map<?, ?>) r1.getBody()).containsKey("erro"));
    }

    @Test
    void salvaSugestaoComoNovaReceitaEInvalidaCache() {
        Receita criada = new Receita();
        ReflectionTestUtils.setField(criada, "id", 42L);
        when(registro.criar(any(Usuario.class), any(), eq(PreparoService.Midia.vazia()), any()))
                .thenReturn(new RegistroReceitaService.Resultado(criada, List.of()));

        RedirectAttributesModelMap flash = new RedirectAttributesModelMap();
        String destino = despensaController.salvarSugestao(
                auth, "Frittata", "Rápida.", 15, 2,
                List.of("Ovo"), List.of("3"), List.of("unidade"),
                List.of("Bata os ovos.", "Asse na frigideira."), flash);

        assertEquals("redirect:/receitas/42", destino);
        assertEquals(mensagens.get("msg.sugestao.salva"), flash.getFlashAttributes().get("sucesso"));
        verify(sugestoes).invalidarCache(7L);
    }

    @Test
    void garanteParidadeDeTraducoesESemMencaoDeIaOuClaudeNaInterface() throws IOException {
        Properties pt = carregar("src/main/resources/messages.properties");
        Properties en = carregar("src/main/resources/messages_en.properties");

        assertEquals(pt.keySet(), en.keySet());

        Pattern termoProibido = Pattern.compile("\\b(IA|AI|Claude|Anthropic)\\b", Pattern.CASE_INSENSITIVE);
        for (String chave : pt.stringPropertyNames()) {
            if (chave.startsWith("sugestao.") || chave.startsWith("msg.sugestao.")
                    || chave.startsWith("erro.sugestao.") || chave.startsWith("js.sugestao")) {
                assertFalse(termoProibido.matcher(pt.getProperty(chave)).find(), "Termo proibido em PT: " + chave);
                assertFalse(termoProibido.matcher(en.getProperty(chave)).find(), "Termo proibido em EN: " + chave);
            }
        }

        String despensaHtml = Files.readString(Path.of("src/main/resources/templates/despensa.html"), StandardCharsets.UTF_8);
        String dispHtml = Files.readString(Path.of("src/main/resources/templates/disponibilidade.html"), StandardCharsets.UTF_8);
        assertFalse(termoProibido.matcher(despensaHtml).find());
        assertFalse(termoProibido.matcher(dispHtml).find());
        assertFalse(mensagens.get("sugestao.botao", Locale.getDefault()).isBlank());
    }

    private static Properties carregar(String caminho) throws IOException {
        Properties props = new Properties();
        try (var reader = new InputStreamReader(Files.newInputStream(Path.of(caminho)), StandardCharsets.UTF_8)) {
            props.load(reader);
        }
        return props;
    }
}
