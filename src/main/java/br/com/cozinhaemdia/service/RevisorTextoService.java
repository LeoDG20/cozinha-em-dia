package br.com.cozinhaemdia.service;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Revisão de textos livres (nome, descrição, etapas e comentários): aponta palavras que parecem erradas e sugere a
 * grafia correta. Não usa serviço externo. O vocabulário reúne as listas {@code vocabulario-*.txt}, o dicionário de
 * conteúdo e os textos da própria interface.
 *
 * <p>Para não incomodar com falsos positivos, só há sugestão quando a palavra difere de uma conhecida apenas nos
 * acentos, por um erro de digitação ou na grafia de um mesmo som; diferenças só na última letra (flexões como
 * "cozinha" e "cozinho") são ignoradas.</p>
 */
@Service
public class RevisorTextoService {
    /** Palavra suspeita, como foi escrita, e as grafias sugeridas. */
    public record Sugestao(String palavra, List<String> sugestoes) {}

    private static final Pattern PALAVRA = Pattern.compile("(?<![\\p{L}\\p{N}@./_-])\\p{L}{4,}(?![\\p{L}\\p{N}@/_]|\\.\\p{L})");
    private static final int MAXIMO_DE_SUGESTOES = 12;

    private record Vocabulario(Set<String> palavras, Map<String, List<String>> porSemAcento, Map<String, Integer> frequencia) {}

    private final Vocabulario portugues = montar("/vocabulario-pt.txt", "/messages.properties", 0, "/ingredientes-comuns.txt");
    private final Vocabulario ingles = montar("/vocabulario-en.txt", "/messages_en.properties", 1, null);

    /** Sugestões para as palavras do texto, no idioma da requisição. */
    public List<Sugestao> revisar(String texto) {
        if (texto == null || texto.isBlank()) return List.of();
        Vocabulario v = TradutorConteudo.emIngles() ? ingles : portugues;
        Map<String, Sugestao> achadas = new LinkedHashMap<>();
        Matcher m = PALAVRA.matcher(texto.length() > 4000 ? texto.substring(0, 4000) : texto);
        while (m.find() && achadas.size() < MAXIMO_DE_SUGESTOES) {
            String palavra = m.group();
            String minuscula = palavra.toLowerCase(Locale.ROOT);
            if (achadas.containsKey(minuscula) || conhecida(v, minuscula)) continue;
            List<String> opcoes = opcoes(v, minuscula, !TradutorConteudo.emIngles());
            if (opcoes.isEmpty()) continue;
            boolean maiuscula = Character.isUpperCase(palavra.charAt(0));
            achadas.put(minuscula, new Sugestao(palavra, opcoes.stream()
                    .map(o -> maiuscula ? Character.toUpperCase(o.charAt(0)) + o.substring(1) : o).toList()));
        }
        return new ArrayList<>(achadas.values());
    }

    private static boolean conhecida(Vocabulario v, String palavra) {
        if (v.palavras().contains(palavra)) return true;
        return palavra.endsWith("s") && v.palavras().contains(palavra.substring(0, palavra.length() - 1));
    }

    private static List<String> opcoes(Vocabulario v, String palavra, boolean fonetica) {
        String base = CorretorIngredientes.normalizar(palavra);
        List<String> soAcento = v.porSemAcento().get(base);
        if (soAcento != null) return soAcento.stream().limit(3).toList();

        String som = fonetica ? CorretorIngredientes.chaveFonetica(base) : null;
        List<String> candidatas = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : v.porSemAcento().entrySet()) {
            String outra = e.getKey();
            if (Math.abs(outra.length() - base.length()) > 2 || outra.length() < 3) continue;
            int distancia = CorretorIngredientes.distancia(base, outra);
            boolean digitacao = distancia == 1 && outra.charAt(0) == base.charAt(0) && !soMudaOFim(base, outra);
            boolean mesmoSom = fonetica && base.length() >= 5 && distancia <= 2 && !soMudaOFim(base, outra)
                    && CorretorIngredientes.chaveFonetica(outra).equals(som);
            if (digitacao || mesmoSom) candidatas.addAll(e.getValue());
        }
        // Muitas candidatas indicam que não há uma correção clara.
        if (candidatas.size() > 4) return List.of();
        candidatas.sort(Comparator.<String>comparingInt(c -> -v.frequencia().getOrDefault(c, 0)).thenComparing(c -> c));
        return candidatas.stream().limit(3).toList();
    }

    /** Verdadeiro quando as duas palavras só diferem depois do penúltimo caractere (provável flexão, não erro). */
    private static boolean soMudaOFim(String a, String b) {
        int comum = 0;
        while (comum < a.length() && comum < b.length() && a.charAt(comum) == b.charAt(comum)) comum++;
        return comum >= Math.min(a.length(), b.length()) - 1 && comum >= Math.max(a.length(), b.length()) - 1;
    }

    private static Vocabulario montar(String lista, String mensagens, int coluna, String extra) {
        Map<String, Integer> frequencia = new HashMap<>();
        contar(ler(lista), frequencia);
        if (extra != null) contar(ler(extra), frequencia);
        for (String linha : ler("/conteudo-en.tsv").split("\\R")) {
            String[] partes = linha.split("\\t");
            if (!linha.startsWith("#") && partes.length == 2) contar(partes[coluna], frequencia);
        }
        Properties textos = new Properties();
        try (InputStream in = RevisorTextoService.class.getResourceAsStream(mensagens);
             Reader leitor = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            textos.load(leitor);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        for (String chave : textos.stringPropertyNames()) contar(textos.getProperty(chave).replace("''", "'"), frequencia);

        Map<String, List<String>> porSemAcento = new LinkedHashMap<>();
        for (String palavra : frequencia.keySet().stream().sorted().toList())
            porSemAcento.computeIfAbsent(CorretorIngredientes.normalizar(palavra), k -> new ArrayList<>()).add(palavra);
        return new Vocabulario(frequencia.keySet(), porSemAcento, frequencia);
    }

    private static void contar(String texto, Map<String, Integer> frequencia) {
        Matcher m = Pattern.compile("\\p{L}{3,}").matcher(texto);
        while (m.find()) frequencia.merge(m.group().toLowerCase(Locale.ROOT), 1, Integer::sum);
    }

    /** Conteúdo de um arquivo de texto distribuído com a aplicação. */
    static String ler(String recurso) {
        try (InputStream in = RevisorTextoService.class.getResourceAsStream(recurso)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
