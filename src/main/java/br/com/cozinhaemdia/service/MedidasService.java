package br.com.cozinhaemdia.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Equivalências entre medidas: calcula quanto vale uma unidade em todas as outras (para a pessoa escolher em qual quer
 * ver) e interpreta pedidos escritos livremente, como "2 xicaras de farinha em gramas", tolerando erros de digitação.
 */
@Service
@Transactional(readOnly = true)
public class MedidasService {
    /** Pedido de conversão extraído de uma frase. {@code para} é nulo quando a pessoa não disse a unidade desejada. */
    public record Pedido(double valor, String de, String ingrediente, String para) {}

    private static final Pattern NUMERO = Pattern.compile("^(\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:[.,]\\d+)?|meia|meio|uma|um|half|an|a)(?=\\s|[a-z])\\s*(.*)$");
    /** "quantas gramas tem 1 xícara de açúcar" e "how many grams in 1 cup of sugar": a unidade desejada vem antes. */
    private static final Pattern PERGUNTA = Pattern.compile("^(?:quant[oa]s?|how many)\\s+(.+?)\\s+(?:tem em|há em|ha em|são|sao|tem|há|ha|em|dá|are in|is in|in)\\s+(.+)$");
    private static final Pattern DESTINO = Pattern.compile("^(.*)(?:^|\\s)(?:em|para|pra|in|to|into)\\s+(.+)$");
    private static final Pattern LIGACAO = Pattern.compile("^(?:de|do|da|of)\\s+");

    private final CorretorIngredientes corretor;

    @Autowired
    public MedidasService(CorretorIngredientes corretor) { this.corretor = corretor; }

    /** Nome do ingrediente como o sistema o conhece (corrige erros de digitação e aceita inglês). */
    public String ingredienteConhecido(String nome) {
        return nome == null || nome.isBlank() ? "" : corretor.corrigir(nome).corrigido();
    }

    /**
     * Quanto vale uma {@code unidade} do ingrediente em cada unidade para a qual há conversão, começando pela própria.
     * Unidades sem equivalência (unidade, dente) devolvem apenas elas mesmas.
     */
    public static Map<String, Double> fatores(String unidade, String ingrediente) {
        Map<String, Double> fatores = new LinkedHashMap<>();
        String origem = ConversorUnidades.normalizar(unidade);
        fatores.put(unidade, 1.0);
        for (String destino : ConversorUnidades.UNIDADES_CONVERSIVEIS) {
            if (destino.equals(origem)) continue;
            ConversorUnidades.converter(1, origem, destino, ingrediente).ifPresent(v -> fatores.put(destino, v));
        }
        return fatores;
    }

    private static final int FRASE_MAXIMA = 200;

    /** Interpreta frases como "2 xícaras de farinha em gramas" ou "1 cup of milk to ml". */
    public Optional<Pedido> interpretar(String frase) {
        if (frase == null || frase.length() > FRASE_MAXIMA) return Optional.empty();
        String texto = preparar(frase);
        String para = null;
        Matcher pergunta = PERGUNTA.matcher(texto);
        if (pergunta.matches()) {
            Optional<String> unidade = ConversorUnidades.reconhecer(pergunta.group(1));
            if (unidade.isPresent()) { para = unidade.get(); texto = pergunta.group(2); }
        }
        // "xícara de farinha", sem número, vale como uma xícara.
        if (!NUMERO.matcher(texto).matches() && ConversorUnidades.reconhecer(texto.split(" ")[0]).isPresent()) texto = "1 " + texto;

        Matcher numero = NUMERO.matcher(texto);
        if (!numero.matches()) return Optional.empty();
        double valor = valorDe(numero.group(1));
        String resto = numero.group(2).trim();

        Matcher destino = DESTINO.matcher(resto);
        if (destino.matches()) {
            Optional<String> unidade = ConversorUnidades.reconhecer(destino.group(2).trim());
            if (unidade.isPresent()) { para = unidade.get(); resto = destino.group(1).trim(); }
        }

        // A unidade pode ter até três palavras ("colher de chá"); tenta o trecho mais longo primeiro.
        String[] palavras = resto.split(" ");
        for (int tamanho = Math.min(3, palavras.length); tamanho > 0; tamanho--) {
            String trecho = String.join(" ", java.util.Arrays.copyOfRange(palavras, 0, tamanho));
            Optional<String> de = ConversorUnidades.reconhecer(trecho);
            if (de.isEmpty()) continue;
            String sobra = String.join(" ", java.util.Arrays.copyOfRange(palavras, tamanho, palavras.length)).trim();
            String ingrediente = ingredienteConhecido(LIGACAO.matcher(sobra).replaceFirst(""));
            String unidade = de.get();
            // A colher de sobremesa (10 ml) não é uma unidade do sistema: o pedido é tratado em mililitros.
            Matcher sobremesa = SOBREMESA.matcher(sobra);
            if (unidade.equals("colher") && sobremesa.find()) {
                unidade = "ml";
                valor *= 10;
                ingrediente = ingredienteConhecido(LIGACAO.matcher(sobra.substring(sobremesa.end()).trim()).replaceFirst(""));
            }
            return valor > 0 ? Optional.of(new Pedido(valor, unidade, ingrediente, para)) : Optional.empty();
        }
        return Optional.empty();
    }

    /** Uniformiza a escrita: pontuação, frações em um só caractere, separador de milhar e "e meia". */
    private static String preparar(String frase) {
        String texto = frase.trim().toLowerCase()
                .replaceAll("[()?!]", " ")
                .replace("½", " 1/2").replace("¼", " 1/4").replace("¾", " 3/4").replace("⅓", " 1/3").replace("⅔", " 2/3")
                .replaceAll("\\s+", " ").trim();
        texto = semMilhar(texto);
        texto = texto.replaceFirst("^(?:converta|converter|convert|quanto é|quanto e|quanto vale)\\s+", "");
        texto = texto.replaceFirst("^(\\d+|um|uma) (?:e mei[ao]|and a half)\\b", "$1.5");
        texto = texto.replaceFirst("^(\\d+|um|uma|a|an|one) (.+?) (?:e mei[ao]|and a half)\\b", "$1.5 $2");
        return texto.replaceFirst("^(?:um|uma|a|an|one)\\.5\\b", "1.5");
    }

    private static final Pattern SOBREMESA = Pattern.compile("^(?:de )?sobremesa\\b");

    /** "1.000" em português e "1,000" em inglês são mil, não um. */
    private static String semMilhar(String texto) {
        char separador = TradutorConteudo.emIngles() ? ',' : '.';
        return Pattern.compile("(?<![\\d.,])[1-9]\\d{0,2}(?:\\" + separador + "\\d{3})+(?!\\d)").matcher(texto)
                .replaceAll(m -> m.group().replace(String.valueOf(separador), ""));
    }

    /** Número digitado em um formulário: aceita vírgula, milhar e frações ("1 1/2"). Vazio quando não é um número. */
    public static Optional<Double> numero(String digitado) {
        if (digitado == null || digitado.length() > FRASE_MAXIMA) return Optional.empty();
        String texto = preparar(digitado);
        if (!texto.matches("-?\\d+(?:[.,]\\d+)?|(?:\\d+ )?\\d+/\\d+")) return Optional.empty();
        return Optional.of(valorDe(texto));
    }

    private static double valorDe(String texto) {
        switch (texto) {
            case "meia", "meio", "half": return 0.5;
            case "um", "uma", "a", "an": return 1;
            default:
        }
        double total = 0;
        for (String parte : texto.split(" ")) {
            if (parte.contains("/")) {
                String[] f = parte.split("/");
                double divisor = Double.parseDouble(f[1]);
                if (divisor == 0) return 0;
                total += Double.parseDouble(f[0]) / divisor;
            } else total += Double.parseDouble(parte.replace(',', '.'));
        }
        return total;
    }
}
