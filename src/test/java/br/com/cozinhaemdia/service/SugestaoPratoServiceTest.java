package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.model.Despensa;
import br.com.cozinhaemdia.model.Ingrediente;
import br.com.cozinhaemdia.model.Receita;
import br.com.cozinhaemdia.model.Usuario;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Locale;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SugestaoPratoServiceTest {
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String CHAVE_TESTE = "chave-teste-mock";

    private DespensaService despensa;
    private ReceitaService receitas;
    private Mensagens mensagens;
    private ObjectMapper mapper;
    private MockRestServiceServer servidor;
    private SugestaoPratoService service;
    private List<Despensa> estoquePadrao;

    @BeforeEach
    void preparar() {
        Locale ptBr = Locale.forLanguageTag("pt-BR");
        LocaleContextHolder.setLocale(ptBr);
        despensa = mock(DespensaService.class);
        receitas = mock(ReceitaService.class);
        StaticMessageSource origem = new StaticMessageSource();
        origem.addMessage("unidade.unidade", ptBr, "unidade");
        origem.addMessage("unidade.unidade.plural", ptBr, "unidades");
        origem.addMessage("unidade.g", ptBr, "g");
        origem.addMessage("unidade.colher", ptBr, "colher");
        origem.addMessage("unidade.colher.plural", ptBr, "colheres");
        origem.addMessage("unidade.min", ptBr, "{0} min");
        origem.addMessage("porcoes.n", ptBr, "{0,choice,1#{0} porção|1<{0} porções}");
        mensagens = new Mensagens(origem);
        mapper = new ObjectMapper();

        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        servidor = MockRestServiceServer.bindTo(builder).build();
        service = new SugestaoPratoService(despensa, receitas, mensagens, mapper,
                builder.build(), CHAVE_TESTE, "claude-haiku-4-5-20251001", 1024, 0L);

        Usuario u = new Usuario("Teste", "teste@cozinha.local", "hash");
        ReflectionTestUtils.setField(u, "id", 1L);
        Ingrediente arroz = new Ingrediente("Arroz");
        ReflectionTestUtils.setField(arroz, "id", 10L);
        Ingrediente ovo = new Ingrediente("Ovo");
        ReflectionTestUtils.setField(ovo, "id", 11L);
        estoquePadrao = List.of(
                new Despensa(u, arroz, 500.0, "g"),
                new Despensa(u, ovo, 4.0, "unidade")
        );

        Receita salva = new Receita();
        ReflectionTestUtils.setField(salva, "id", 99L);
        salva.setNome("Omelete Simples");

        when(despensa.listar(1L)).thenReturn(estoquePadrao);
        when(receitas.listar(1L)).thenReturn(List.of(salva));
    }

    @AfterEach
    void limparLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void sugerePratoIneditoNormalizandoUnidadesEDeduplicandoIngredientes() {
        String resposta = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Arroz Frito com Ovo",
                      "descricao": "Prato rápido de frigideira.",
                      "tempoPreparoMin": 15,
                      "porcoes": 2,
                      "ingredientes": [
                        {"nome": "Arroz", "quantidade": 200, "unidade": "gramas"},
                        {"nome": "Arroz", "quantidade": 0.5, "unidade": "kg"},
                        {"nome": "Ovo", "quantidade": 2, "unidade": "unidades"},
                        {"nome": "Sal", "quantidade": 1, "unidade": "pitada"}
                      ],
                      "etapas": [
                        "1. Aqueça uma frigideira com um fio de óleo.",
                        "2. Refogue o arroz e misture o ovo batido."
                      ]
                    }
                  }]
                }
                """;

        servidor.expect(once(), requestTo(API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-api-key", CHAVE_TESTE))
                .andExpect(header("anthropic-version", "2023-06-01"))
                .andExpect(jsonPath("$.model").value("claude-haiku-4-5-20251001"))
                .andExpect(jsonPath("$.max_tokens").value(1024))
                .andExpect(jsonPath("$.tool_choice.name").value("sugerir_prato"))
                .andExpect(jsonPath("$.messages[0].content", containsString("Omelete Simples")))
                .andRespond(withSuccess(resposta, MediaType.APPLICATION_JSON));

        SugestaoPratoService.SugestaoPrato prato = service.sugerir(1L, new SugestaoPratoService.Pedido("rápido", null));

        servidor.verify();
        assertEquals("Arroz Frito com Ovo", prato.nome());
        assertEquals("15 min", prato.tempoFormatado());
        assertEquals("2 porções", prato.porcoesFormatado());
        assertEquals(3, prato.ingredientes().size());
        assertEquals(700.0, prato.ingredientes().get(0).quantidade(), 0.001);
        assertEquals("g", prato.ingredientes().get(0).unidade());
        assertTrue(prato.ingredientes().get(0).naDespensa());
        assertEquals("unidade", prato.ingredientes().get(2).unidade());
        assertFalse(prato.ingredientes().get(2).naDespensa());
        assertEquals("Aqueça uma frigideira com um fio de óleo.", prato.etapas().get(0));
    }

    @Test
    void tentaNovamenteQuandoModeloRepeteReceitaJaSalva() {
        String repetida = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Omelete Simples",
                      "descricao": "Repetida.",
                      "tempoPreparoMin": 10,
                      "porcoes": 1,
                      "ingredientes": [{"nome": "Ovo", "quantidade": 2, "unidade": "unidade"}],
                      "etapas": ["Bata e frite."]
                    }
                  }]
                }
                """;
        String inedita = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Bolinho de Arroz",
                      "descricao": "Crocante.",
                      "tempoPreparoMin": 20,
                      "porcoes": 2,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 300, "unidade": "g"}],
                      "etapas": ["Misture e asse."]
                    }
                  }]
                }
                """;

        servidor.expect(once(), requestTo(API_URL)).andRespond(withSuccess(repetida, MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(API_URL)).andRespond(withSuccess(inedita, MediaType.APPLICATION_JSON));

        SugestaoPratoService.SugestaoPrato prato = service.sugerir(1L, null);

        servidor.verify();
        assertEquals("Bolinho de Arroz", prato.nome());
    }

    @Test
    void recusaQuandoTodasAsTentativasRepetemPratoSalvo() {
        String repetida = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Omelete Simples",
                      "descricao": "Repetida.",
                      "tempoPreparoMin": 10,
                      "porcoes": 1,
                      "ingredientes": [{"nome": "Ovo", "quantidade": 2, "unidade": "unidade"}],
                      "etapas": ["Bata e frite."]
                    }
                  }]
                }
                """;

        servidor.expect(times(2), requestTo(API_URL)).andRespond(withSuccess(repetida, MediaType.APPLICATION_JSON));

        NegocioException erro = assertThrows(NegocioException.class, () -> service.sugerir(1L, null));
        assertEquals("erro.sugestao.indisponivel", erro.getCodigo());
        servidor.verify();
    }

    @Test
    void reutilizaCacheParaMesmaDespensaEEnviaEvitarAoPedirOutra() {
        String primeiro = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Arroz Mexido",
                      "descricao": "Simples.",
                      "tempoPreparoMin": 12,
                      "porcoes": 1,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 150, "unidade": "g"}],
                      "etapas": ["Refogue tudo."]
                    }
                  }]
                }
                """;
        String segundo = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Sopa de Arroz",
                      "descricao": "Leve.",
                      "tempoPreparoMin": 25,
                      "porcoes": 2,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 100, "unidade": "g"}],
                      "etapas": ["Cozinhe em caldo."]
                    }
                  }]
                }
                """;

        servidor.expect(once(), requestTo(API_URL))
                .andExpect(jsonPath("$.messages[0].content", not(containsString("Arroz Mexido"))))
                .andRespond(withSuccess(primeiro, MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(API_URL))
                .andExpect(jsonPath("$.messages[0].content", containsString("Arroz Mexido")))
                .andRespond(withSuccess(segundo, MediaType.APPLICATION_JSON));

        SugestaoPratoService.SugestaoPrato p1 = service.sugerir(1L, new SugestaoPratoService.Pedido("", List.of()));
        SugestaoPratoService.SugestaoPrato p1Cache = service.sugerir(1L, new SugestaoPratoService.Pedido("", List.of()));
        SugestaoPratoService.SugestaoPrato p2 = service.sugerir(1L, new SugestaoPratoService.Pedido("", List.of("Arroz Mexido")));

        servidor.verify();
        assertEquals("Arroz Mexido", p1.nome());
        assertEquals("Arroz Mexido", p1Cache.nome());
        assertEquals("Sopa de Arroz", p2.nome());
    }

    @Test
    void aplicaCooldownEntreChamadasExternas() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        MockRestServiceServer srv = MockRestServiceServer.bindTo(builder).build();
        SugestaoPratoService comCooldown = new SugestaoPratoService(despensa, receitas, mensagens, mapper,
                builder.build(), CHAVE_TESTE, "claude-haiku-4-5-20251001", 1024, 60_000L);

        String resposta = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Arroz Dourado",
                      "descricao": "Simples.",
                      "tempoPreparoMin": 15,
                      "porcoes": 2,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 200, "unidade": "g"}],
                      "etapas": ["Refogue."]
                    }
                  }]
                }
                """;
        srv.expect(once(), requestTo(API_URL)).andRespond(withSuccess(resposta, MediaType.APPLICATION_JSON));

        comCooldown.sugerir(1L, null);
        NegocioException erro = assertThrows(NegocioException.class,
                () -> comCooldown.sugerir(1L, new SugestaoPratoService.Pedido("leve", List.of("Arroz Dourado"))));

        assertEquals("erro.sugestao.aguarde", erro.getCodigo());
        srv.verify();
    }

    @Test
    void validaChaveAusenteDespensaVaziaEFalhaHttp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        SugestaoPratoService semChave = new SugestaoPratoService(despensa, receitas, mensagens, mapper,
                builder.build(), "   ", "claude-haiku-4-5-20251001", 1024, 0L);

        NegocioException erroChave = assertThrows(NegocioException.class, () -> semChave.sugerir(1L, null));
        assertEquals("erro.sugestao.sem-chave", erroChave.getCodigo());

        when(despensa.listar(2L)).thenReturn(List.of());
        NegocioException erroVazia = assertThrows(NegocioException.class, () -> service.sugerir(2L, null));
        assertEquals("erro.sugestao.despensa-vazia", erroVazia.getCodigo());

        servidor.expect(once(), requestTo(API_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        NegocioException erroApi = assertThrows(NegocioException.class, () -> service.sugerir(1L, null));
        assertEquals("erro.sugestao.servico", erroApi.getCodigo());
        servidor.verify();
    }

    @Test
    void detectaMesmoPratoComOrdemTrocadaOuVariacaoProxima() {
        assertTrue(SugestaoPratoService.ehMesmoPrato(
                "Frango Refogado com Tomate e Batata",
                "Frango Refogado com Batata e Tomate"));
        assertTrue(SugestaoPratoService.ehMesmoPrato(
                "Frango Refogado com Tomate e Batata",
                "Frango Ensopado com Tomate e Batata"));
        assertFalse(SugestaoPratoService.ehMesmoPrato(
                "Frango Refogado com Tomate e Batata",
                "Arroz de Forno Cremoso"));
    }

    @Test
    void aoSugerirOutroPratoAumentaTemperaturaERecusaVariacaoParecida() {
        String variacaoParecida = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Frango Refogado com Batata e Tomate",
                      "descricao": "Quase igual ao anterior.",
                      "tempoPreparoMin": 25,
                      "porcoes": 2,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 200, "unidade": "g"}],
                      "etapas": ["Refogue tudo."]
                    }
                  }]
                }
                """;
        String pratoDiferente = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Risoto Simples de Legumes",
                      "descricao": "Cremoso e diferente.",
                      "tempoPreparoMin": 30,
                      "porcoes": 2,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 250, "unidade": "g"}],
                      "etapas": ["Cozinhe o arroz aos poucos."]
                    }
                  }]
                }
                """;

        servidor.expect(once(), requestTo(API_URL))
                .andExpect(jsonPath("$.temperature").value(0.85))
                .andExpect(jsonPath("$.messages[0].content", containsString("Frango Refogado com Tomate e Batata")))
                .andRespond(withSuccess(variacaoParecida, MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(API_URL))
                .andExpect(jsonPath("$.temperature").value(0.85))
                .andRespond(withSuccess(pratoDiferente, MediaType.APPLICATION_JSON));

        SugestaoPratoService.SugestaoPrato outro = service.sugerir(
                1L, new SugestaoPratoService.Pedido("", List.of("Frango Refogado com Tomate e Batata")));

        servidor.verify();
        assertEquals("Risoto Simples de Legumes", outro.nome());
    }

    @Test
    void usaModoProxySemEnviarChaveQuandoApiKeyEstaVazia() {
        String proxyUrl = "https://cozinha-em-dia-proxy.cozinha-em-dia-mj.workers.dev";
        RestClient.Builder builder = RestClient.builder().baseUrl(proxyUrl);
        MockRestServiceServer srv = MockRestServiceServer.bindTo(builder).build();
        SugestaoPratoService viaProxy = new SugestaoPratoService(despensa, receitas, mensagens, mapper,
                builder.build(), "", proxyUrl, "claude-haiku-4-5-20251001", 1024, 0L);

        String resposta = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Arroz de Forno Rápido",
                      "descricao": "Simples via proxy.",
                      "tempoPreparoMin": 20,
                      "porcoes": 2,
                      "ingredientes": [{"nome": "Arroz", "quantidade": 200, "unidade": "g"}],
                      "etapas": ["Asse por 15 minutos."]
                    }
                  }]
                }
                """;
        srv.expect(once(), requestTo(proxyUrl))
                .andExpect(method(HttpMethod.POST))
                .andExpect(headerDoesNotExist("x-api-key"))
                .andRespond(withSuccess(resposta, MediaType.APPLICATION_JSON));

        SugestaoPratoService.SugestaoPrato prato = viaProxy.sugerir(1L, null);

        srv.verify();
        assertEquals("Arroz de Forno Rápido", prato.nome());
    }

    @Test
    void priorizaChavePropriaQuandoChaveEProxyEstaoDefinidos() {
        String proxyUrl = "https://cozinha-em-dia-proxy.cozinha-em-dia-mj.workers.dev";
        RestClient.Builder builder = RestClient.builder().baseUrl(API_URL);
        MockRestServiceServer srv = MockRestServiceServer.bindTo(builder).build();
        SugestaoPratoService direto = new SugestaoPratoService(despensa, receitas, mensagens, mapper,
                builder.build(), CHAVE_TESTE, proxyUrl, "claude-haiku-4-5-20251001", 1024, 0L);

        String resposta = """
                {
                  "content": [{
                    "type": "tool_use",
                    "name": "sugerir_prato",
                    "input": {
                      "nome": "Omelete Especial",
                      "descricao": "Via chave própria.",
                      "tempoPreparoMin": 10,
                      "porcoes": 1,
                      "ingredientes": [{"nome": "Ovo", "quantidade": 2, "unidade": "unidade"}],
                      "etapas": ["Frite em fogo baixo."]
                    }
                  }]
                }
                """;
        srv.expect(once(), requestTo(API_URL))
                .andExpect(header("x-api-key", CHAVE_TESTE))
                .andRespond(withSuccess(resposta, MediaType.APPLICATION_JSON));

        SugestaoPratoService.SugestaoPrato prato = direto.sugerir(1L, null);

        srv.verify();
        assertEquals("Omelete Especial", prato.nome());
    }
}
