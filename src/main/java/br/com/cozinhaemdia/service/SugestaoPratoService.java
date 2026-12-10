package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.model.Despensa;
import br.com.cozinhaemdia.model.Receita;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Sugere pratos inéditos a partir da despensa do usuário. */
@Service
public class SugestaoPratoService {
    public record Pedido(String preferencia, List<String> evitar) {}

    public record IngredienteSugerido(String nome, double quantidade, String quantidadeFormatada,
                                      String unidade, String unidadeExibicao, boolean naDespensa) {}

    public record SugestaoPrato(String nome, String descricao, int tempoPreparoMin, String tempoFormatado,
                                int porcoes, String porcoesFormatado,
                                List<IngredienteSugerido> ingredientes, List<String> etapas) {}

    private record CacheEntrada(String assinatura, SugestaoPrato sugestao, Instant expiraEm) {}

    private static final String VERSAO_API = "2023-06-01";
    private static final String FERRAMENTA = "sugerir_prato";
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final long COOLDOWN_PADRAO_MS = 2_000L;
    private static final int MAX_PREFERENCIA = 100;
    private static final int MAX_EVITAR = 15;
    private static final int MAX_PROIBIDOS_PROMPT = 80;
    private static final int LIMITE_MAPAS = 500;
    private static final Pattern PREFIXO_ETAPA = Pattern.compile("^\\d+\\s*[.)\\-:]\\s*");
    private static final Pattern NAO_ALFANUM = Pattern.compile("[^\\p{L}\\p{N}]");
    private static final Pattern QUEBRAS = Pattern.compile("[\\r\\n]+");
    private static final Set<String> CONECTIVOS = Set.of(
            "de", "do", "da", "dos", "das", "com", "em", "ao", "no", "na", "nos", "nas",
            "para", "por", "os", "as", "of", "with", "and", "in", "the", "to");

    private final DespensaService despensa;
    private final ReceitaService receitas;
    private final Mensagens mensagens;
    private final ObjectMapper mapper;
    private final RestClient http;
    private final String apiKey;
    private final String proxyUrl;
    private final boolean modoProxy;
    private final boolean configurado;
    private final String modelo;
    private final int maxTokens;
    private final long cooldownMs;
    private final ArrayNode ferramentasSchema;
    private final ObjectNode escolhaFerramenta;

    private final Map<Long, CacheEntrada> cache = new ConcurrentHashMap<>();
    private final Map<Long, Instant> ultimaChamada = new ConcurrentHashMap<>();

    @Autowired
    public SugestaoPratoService(DespensaService despensa, ReceitaService receitas, Mensagens mensagens,
                                ObjectMapper mapper,
                                @Value("${app.claude.api-key:}") String apiKey,
                                @Value("${app.claude.url:https://api.anthropic.com/v1/messages}") String apiUrl,
                                @Value("${app.claude.proxy-url:}") String proxyUrl,
                                @Value("${app.claude.model:claude-haiku-4-5-20251001}") String modelo,
                                @Value("${app.claude.max-tokens:1024}") int maxTokens,
                                @Value("${app.claude.timeout-segundos:25}") int timeoutSegundos) {
        this(despensa, receitas, mensagens, mapper,
                criarRestClient(escolherUrl(apiKey, apiUrl, proxyUrl), timeoutSegundos),
                apiKey, proxyUrl, modelo, maxTokens, COOLDOWN_PADRAO_MS);
    }

    SugestaoPratoService(DespensaService despensa, ReceitaService receitas, Mensagens mensagens,
                         ObjectMapper mapper, RestClient http, String apiKey, String modelo,
                         int maxTokens, long cooldownMs) {
        this(despensa, receitas, mensagens, mapper, http, apiKey, "", modelo, maxTokens, cooldownMs);
    }

    SugestaoPratoService(DespensaService despensa, ReceitaService receitas, Mensagens mensagens,
                         ObjectMapper mapper, RestClient http, String apiKey, String proxyUrl,
                         String modelo, int maxTokens, long cooldownMs) {
        this.despensa = despensa;
        this.receitas = receitas;
        this.mensagens = mensagens;
        this.mapper = mapper;
        this.http = http;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.proxyUrl = proxyUrl == null ? "" : proxyUrl.trim();
        this.modoProxy = this.apiKey.isBlank();
        this.configurado = !this.apiKey.isBlank() || !this.proxyUrl.isBlank();
        this.modelo = modelo == null || modelo.isBlank() ? "claude-haiku-4-5-20251001" : modelo.trim();
        this.maxTokens = Math.max(200, maxTokens);
        this.cooldownMs = Math.max(0L, cooldownMs);
        this.ferramentasSchema = criarEsquemaFerramenta(mapper);
        this.escolhaFerramenta = mapper.createObjectNode().put("type", "tool").put("name", FERRAMENTA);
    }

    private static String escolherUrl(String apiKey, String apiUrl, String proxyUrl) {
        if (apiKey != null && !apiKey.isBlank()) return apiUrl;
        return proxyUrl != null && !proxyUrl.isBlank() ? proxyUrl.trim() : apiUrl;
    }

    private static RestClient criarRestClient(String apiUrl, int timeoutSegundos) {
        HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(Duration.ofSeconds(Math.max(5, timeoutSegundos)));
        return RestClient.builder().baseUrl(apiUrl).requestFactory(fabrica).build();
    }

    private static ArrayNode criarEsquemaFerramenta(ObjectMapper mapper) {
        ArrayNode tools = mapper.createArrayNode();
        ObjectNode schema = tools.addObject().put("name", FERRAMENTA).putObject("input_schema");
        schema.put("type", "object");
        ObjectNode props = schema.putObject("properties");
        props.putObject("nome").put("type", "string");
        props.putObject("descricao").put("type", "string");
        props.putObject("tempoPreparoMin").put("type", "integer");
        props.putObject("porcoes").put("type", "integer");
        ObjectNode ingItem = props.putObject("ingredientes").put("type", "array").putObject("items");
        ingItem.put("type", "object");
        ObjectNode ingProps = ingItem.putObject("properties");
        ingProps.putObject("nome").put("type", "string");
        ingProps.putObject("quantidade").put("type", "number");
        ingProps.putObject("unidade").put("type", "string");
        ingItem.putArray("required").add("nome").add("quantidade").add("unidade");
        props.putObject("etapas").put("type", "array").putObject("items").put("type", "string");
        schema.putArray("required").add("nome").add("descricao").add("tempoPreparoMin").add("porcoes").add("ingredientes").add("etapas");
        return tools;
    }

    public SugestaoPrato sugerir(Long usuarioId, Pedido pedido) {
        if (!configurado) {
            throw new NegocioException("erro.sugestao.sem-chave",
                    "O serviço de sugestões ainda não foi configurado.");
        }
        List<Despensa> estoque = despensa.listar(usuarioId);
        if (estoque.isEmpty()) {
            throw new NegocioException("erro.sugestao.despensa-vazia",
                    "Adicione ingredientes à despensa antes de pedir uma sugestão.");
        }

        List<Receita> salvas = receitas.listar(usuarioId);
        String preferencia = limparPreferencia(pedido == null ? null : pedido.preferencia());
        List<String> evitar = limparEvitar(pedido == null ? null : pedido.evitar());
        String pratoAnterior = evitar.isEmpty() ? "" : evitar.get(evitar.size() - 1);

        List<String> proibidosCompara = new ArrayList<>(salvas.size() + evitar.size() + 1);
        List<String> proibidosPrompt = new ArrayList<>();
        for (Receita r : salvas) {
            if (r.getNome() == null || r.getNome().isBlank()) continue;
            String nome = r.getNome().trim();
            proibidosCompara.add(nome);
            if (proibidosPrompt.size() < MAX_PROIBIDOS_PROMPT) proibidosPrompt.add(nome);
        }
        proibidosCompara.addAll(evitar);

        boolean emIngles = "en".equalsIgnoreCase(idiomaAtual().getLanguage());
        String assinatura = (emIngles ? "en" : "pt") + "|" + assinarEstoque(estoque) + "|"
                + assinarSalvas(salvas) + "|" + CorretorIngredientes.normalizar(preferencia);

        if (evitar.isEmpty()) {
            CacheEntrada entrada = cache.get(usuarioId);
            if (entrada != null && Instant.now().isBefore(entrada.expiraEm())
                    && entrada.assinatura().equals(assinatura)
                    && !colideComProibido(entrada.sugestao().nome(), proibidosCompara)) {
                return entrada.sugestao();
            }
        }

        aplicarCooldown(usuarioId);
        Set<String> estoqueNorm = mapearEstoqueNormalizado(estoque);

        for (int tentativa = 0; tentativa < 2; tentativa++) {
            SugestaoPrato gerada = chamarApi(
                    estoque, estoqueNorm, proibidosPrompt, pratoAnterior, tentativa > 0, preferencia, emIngles);
            if (!colideComProibido(gerada.nome(), proibidosCompara)) {
                limparMapasExcedentes();
                cache.put(usuarioId, new CacheEntrada(assinatura, gerada, Instant.now().plus(CACHE_TTL)));
                return gerada;
            }
            proibidosCompara.add(gerada.nome());
            proibidosPrompt.add(gerada.nome());
        }

        throw new NegocioException("erro.sugestao.indisponivel",
                "Não encontramos um prato inédito agora. Tente novamente.");
    }

    public void invalidarCache(Long usuarioId) {
        if (usuarioId != null) cache.remove(usuarioId);
    }

    private void aplicarCooldown(Long usuarioId) {
        if (cooldownMs <= 0) return;
        Instant agora = Instant.now();
        boolean[] bloqueado = {false};
        ultimaChamada.compute(usuarioId, (id, anterior) -> {
            if (anterior != null && Duration.between(anterior, agora).toMillis() < cooldownMs) {
                bloqueado[0] = true;
                return anterior;
            }
            return agora;
        });
        if (bloqueado[0]) {
            throw new NegocioException("erro.sugestao.aguarde",
                    "Aguarde alguns segundos antes de pedir outra sugestão.");
        }
    }

    private void limparMapasExcedentes() {
        Instant agora = Instant.now();
        if (cache.size() > LIMITE_MAPAS) {
            cache.entrySet().removeIf(e -> !agora.isBefore(e.getValue().expiraEm()));
        }
        if (ultimaChamada.size() > LIMITE_MAPAS && cooldownMs > 0) {
            ultimaChamada.entrySet().removeIf(e -> Duration.between(e.getValue(), agora).toMillis() >= cooldownMs);
        }
    }

    private SugestaoPrato chamarApi(List<Despensa> estoque, Set<String> estoqueNorm,
                                    List<String> proibidosPrompt, String pratoAnterior,
                                    boolean reforcarContraste, String preferencia, boolean emIngles) {
        String corpo = montarCorpoRequisicao(
                estoque, proibidosPrompt, pratoAnterior, reforcarContraste, preferencia, emIngles);
        String resposta;
        try {
            RestClient.RequestBodySpec requisicao = http.post()
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON);
            if (!modoProxy) {
                requisicao.header("x-api-key", apiKey)
                        .header("anthropic-version", VERSAO_API);
            }
            resposta = requisicao
                    .body(corpo)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException ex) {
            throw new NegocioException("erro.sugestao.servico",
                    "Não foi possível obter uma sugestão no momento. Tente novamente em instantes.");
        }
        return interpretarResposta(resposta, estoqueNorm);
    }

    private String montarCorpoRequisicao(List<Despensa> estoque, List<String> proibidosPrompt,
                                         String pratoAnterior, boolean reforcarContraste,
                                         String preferencia, boolean emIngles) {
        ObjectNode raiz = mapper.createObjectNode();
        raiz.put("model", modelo);
        raiz.put("max_tokens", maxTokens);
        raiz.put("temperature", pratoAnterior.isEmpty() && !reforcarContraste ? 0.4 : 0.85);
        raiz.put("system", emIngles
                ? "Chef assistant. Suggest 1 practical dish using pantry items. Never repeat any dish in Forbidden. Short description, up to 8 ingredients and up to 6 concise steps. Use only units: g, kg, ml, l, unidade, dente, colher, colher de chá, xícara. Reply in English via tool."
                : "Chef prático. Sugira 1 prato usando itens da despensa. Nunca repita pratos em Proibidos. Descrição curta, até 8 ingredientes e até 6 etapas objetivas. Use só unidades: g, kg, ml, l, unidade, dente, colher, colher de chá, xícara. Responda em português via ferramenta.");
        raiz.set("tools", ferramentasSchema);
        raiz.set("tool_choice", escolhaFerramenta);
        raiz.putArray("messages").addObject()
                .put("role", "user")
                .put("content", montarPromptUsuario(
                        estoque, proibidosPrompt, pratoAnterior, reforcarContraste, preferencia, emIngles));
        return raiz.toString();
    }

    private String montarPromptUsuario(List<Despensa> estoque, List<String> proibidosPrompt,
                                       String pratoAnterior, boolean reforcarContraste,
                                       String preferencia, boolean emIngles) {
        StringBuilder sb = new StringBuilder();
        sb.append(emIngles ? "Pantry: " : "Despensa: ");
        for (int i = 0; i < estoque.size(); i++) {
            Despensa d = estoque.get(i);
            if (i > 0) sb.append("; ");
            sb.append(d.getIngrediente().getNome())
              .append(':')
              .append(ReceitaService.paraCampo(d.getQuantidade()))
              .append(' ')
              .append(d.getUnidade());
        }
        if (!proibidosPrompt.isEmpty()) {
            sb.append(emIngles ? "\nForbidden: " : "\nProibidos: ");
            sb.append(String.join(", ", proibidosPrompt));
        }
        if (!pratoAnterior.isEmpty()) {
            sb.append(emIngles
                    ? "\nLast suggested dish (DO NOT repeat or make a similar variation; pick a different dish/style): "
                    : "\nÚltimo prato sugerido (NÃO repetir nem fazer variação parecida; escolha outro tipo de preparo/base): ")
              .append(pratoAnterior);
        }
        if (reforcarContraste) {
            sb.append(emIngles
                    ? "\nChoose a dish from a completely different category."
                    : "\nEscolha um prato de categoria completamente diferente.");
        }
        if (!preferencia.isEmpty()) {
            sb.append(emIngles ? "\nPreference: " : "\nPreferência: ").append(preferencia);
        }
        return sb.toString();
    }

    private SugestaoPrato interpretarResposta(String json, Set<String> estoqueNorm) {
        try {
            if (json == null || json.isBlank()) throw new IllegalArgumentException("Resposta vazia.");
            JsonNode content = mapper.readTree(json).path("content");
            JsonNode entrada = extrairBlocoFerramenta(content);
            if (entrada == null || !entrada.isObject()) {
                throw new IllegalArgumentException("Formato inesperado.");
            }
            return construirSugestao(entrada, estoqueNorm);
        } catch (NegocioException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new NegocioException("erro.sugestao.servico",
                    "Não foi possível obter uma sugestão no momento. Tente novamente em instantes.");
        }
    }

    private JsonNode extrairBlocoFerramenta(JsonNode content) throws Exception {
        if (!content.isArray()) return null;
        for (JsonNode bloco : content) {
            if ("tool_use".equals(bloco.path("type").asText())
                    && FERRAMENTA.equals(bloco.path("name").asText())) {
                return bloco.path("input");
            }
        }
        for (JsonNode bloco : content) {
            if ("text".equals(bloco.path("type").asText())) {
                String txt = bloco.path("text").asText("").trim();
                if (txt.startsWith("{")) return mapper.readTree(txt);
            }
        }
        return null;
    }

    private SugestaoPrato construirSugestao(JsonNode entrada, Set<String> estoqueNorm) {
        String nome = limitar(entrada.path("nome").asText(""), Limites.NOME_RECEITA);
        String descricao = limitar(entrada.path("descricao").asText(""), Limites.DESCRICAO_RECEITA);
        int tempo = Math.max(1, Math.min(Limites.TEMPO_PREPARO_MINUTOS, entrada.path("tempoPreparoMin").asInt(20)));
        int porcoes = Math.max(1, Math.min(Limites.PORCOES, entrada.path("porcoes").asInt(2)));

        Map<String, IngredienteAcumulado> agrupados = new LinkedHashMap<>();
        JsonNode arrIng = entrada.path("ingredientes");
        if (arrIng.isArray()) {
            for (JsonNode item : arrIng) {
                String ingNome = limitar(item.path("nome").asText(""), Limites.NOME_INGREDIENTE);
                if (ingNome.isBlank()) continue;
                double qtd = item.path("quantidade").asDouble(1.0);
                if (!Double.isFinite(qtd) || qtd <= 0) qtd = 1.0;
                if (qtd > Limites.QUANTIDADE_MAXIMA) qtd = Limites.QUANTIDADE_MAXIMA;
                String un = ConversorUnidades.reconhecer(item.path("unidade").asText("unidade")).orElse("unidade");
                String chave = CorretorIngredientes.normalizar(ingNome);
                if (chave.isBlank()) continue;
                IngredienteAcumulado existente = agrupados.get(chave);
                if (existente == null) {
                    agrupados.put(chave, new IngredienteAcumulado(ingNome, qtd, un));
                } else {
                    ConversorUnidades.converter(qtd, un, existente.unidade, ingNome)
                            .ifPresent(convertido -> existente.quantidade = Math.min(
                                    Limites.QUANTIDADE_MAXIMA, existente.quantidade + convertido));
                }
            }
        }

        List<IngredienteSugerido> ingredientes = new ArrayList<>(agrupados.size());
        for (Map.Entry<String, IngredienteAcumulado> e : agrupados.entrySet()) {
            IngredienteAcumulado acc = e.getValue();
            ingredientes.add(new IngredienteSugerido(
                    acc.nome,
                    acc.quantidade,
                    ReceitaService.formatar(acc.quantidade),
                    acc.unidade,
                    mensagens.unidade(acc.unidade, acc.quantidade),
                    estoqueNorm.contains(e.getKey())));
        }

        List<String> etapas = new ArrayList<>();
        JsonNode arrEtapas = entrada.path("etapas");
        if (arrEtapas.isArray()) {
            for (JsonNode e : arrEtapas) {
                String texto = PREFIXO_ETAPA.matcher(e.asText("").trim()).replaceFirst("").trim();
                if (!texto.isBlank()) etapas.add(texto);
            }
        }

        if (nome.isBlank() || ingredientes.isEmpty() || etapas.isEmpty()) {
            throw new NegocioException("erro.sugestao.servico",
                    "Não foi possível obter uma sugestão no momento. Tente novamente em instantes.");
        }
        return new SugestaoPrato(
                nome,
                descricao,
                tempo,
                mensagens.get("unidade.min", tempo),
                porcoes,
                mensagens.get("porcoes.n", porcoes),
                ingredientes,
                etapas);
    }

    static boolean ehMesmoPrato(String a, String b) {
        String na = CorretorIngredientes.normalizar(a);
        String nb = CorretorIngredientes.normalizar(b);
        if (na.isEmpty() || nb.isEmpty()) return false;
        return coincidePrato(na, palavrasSignificativas(na), b);
    }

    private static boolean colideComProibido(String candidato, List<String> proibidos) {
        String na = CorretorIngredientes.normalizar(candidato);
        if (na.isEmpty()) return false;
        Set<String> pa = palavrasSignificativas(na);
        for (String proibido : proibidos) {
            if (coincidePrato(na, pa, proibido)) return true;
        }
        return false;
    }

    private static boolean coincidePrato(String normA, Set<String> palavrasA, String outro) {
        String nb = CorretorIngredientes.normalizar(outro);
        if (nb.isEmpty()) return false;
        if (normA.equals(nb)) return true;
        if (palavrasA.isEmpty()) return false;
        Set<String> pb = palavrasSignificativas(nb);
        if (pb.isEmpty()) return false;

        int intersecao = 0;
        for (String p : palavrasA) {
            if (pb.contains(p)) intersecao++;
        }
        if (intersecao == Math.min(palavrasA.size(), pb.size())) return true;
        int uniao = palavrasA.size() + pb.size() - intersecao;
        return palavrasA.size() >= 2 && pb.size() >= 2 && ((double) intersecao / uniao) >= 0.5;
    }

    private static Set<String> palavrasSignificativas(String textoNormalizado) {
        Set<String> palavras = new HashSet<>();
        for (String token : textoNormalizado.split("\\s+")) {
            String limpo = NAO_ALFANUM.matcher(token).replaceAll("");
            if (limpo.length() >= 2 && !CONECTIVOS.contains(limpo)) {
                palavras.add(limpo);
            }
        }
        return palavras;
    }

    private static Set<String> mapearEstoqueNormalizado(List<Despensa> estoque) {
        Set<String> nomes = new HashSet<>(estoque.size());
        for (Despensa d : estoque) {
            if (d.getIngrediente() != null && d.getIngrediente().getNome() != null) {
                nomes.add(CorretorIngredientes.normalizar(d.getIngrediente().getNome()));
            }
        }
        return nomes;
    }

    private static String assinarEstoque(List<Despensa> estoque) {
        StringBuilder sb = new StringBuilder();
        for (Despensa d : estoque) {
            sb.append(d.getIngrediente().getId()).append(':')
              .append(ReceitaService.paraCampo(d.getQuantidade())).append(':')
              .append(d.getUnidade()).append(';');
        }
        return sb.toString();
    }

    private static String assinarSalvas(List<Receita> salvas) {
        StringBuilder sb = new StringBuilder();
        for (Receita r : salvas) {
            sb.append(r.getId()).append(':').append(r.getNome()).append(';');
        }
        return sb.toString();
    }

    private static String limparPreferencia(String preferencia) {
        if (preferencia == null) return "";
        return limitar(QUEBRAS.matcher(preferencia).replaceAll(" "), MAX_PREFERENCIA);
    }

    private static List<String> limparEvitar(List<String> evitar) {
        List<String> limpos = new ArrayList<>();
        if (evitar == null) return limpos;
        for (String s : evitar) {
            if (s == null) continue;
            String t = limitar(QUEBRAS.matcher(s).replaceAll(" "), Limites.NOME_RECEITA);
            if (!t.isBlank()) limpos.add(t);
            if (limpos.size() >= MAX_EVITAR) break;
        }
        return limpos;
    }

    private static String limitar(String texto, int max) {
        if (texto == null) return "";
        String limpo = texto.trim();
        return limpo.length() <= max ? limpo : limpo.substring(0, max).trim();
    }

    private static Locale idiomaAtual() {
        return LocaleContextHolder.getLocaleContext() == null
                ? Locale.forLanguageTag("pt-BR")
                : LocaleContextHolder.getLocale();
    }

    private static final class IngredienteAcumulado {
        final String nome;
        double quantidade;
        final String unidade;

        IngredienteAcumulado(String nome, double quantidade, String unidade) {
            this.nome = nome;
            this.quantidade = quantidade;
            this.unidade = unidade;
        }
    }
}
