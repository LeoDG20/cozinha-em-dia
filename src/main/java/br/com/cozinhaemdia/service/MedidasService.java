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

    private static final Pattern NUMERO = Pattern.compile("^(\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:[.,]\\d+)?|½|¼|¾|meia|meio|uma|um|half|an|a)(?=\\s|[a-z])\\s*(.*)$");
    private static final Pattern DESTINO = Pattern.compile("^(.*?)(?:^|\\s)(?:em|para|pra|in|to|into)\\s+(.+)$");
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

    /** Interpreta frases como "2 xícaras de farinha em gramas" ou "1 cup of milk to ml". */
    public Optional<Pedido> interpretar(String frase) {
        if (frase == null) return Optional.empty();
        Matcher numero = NUMERO.matcher(frase.trim().toLowerCase().replaceAll("\\s+", " "));
        if (!numero.matches()) return Optional.empty();
        double valor = valorDe(numero.group(1));
        String resto = numero.group(2).trim();

        String para = null;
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
            return valor > 0 ? Optional.of(new Pedido(valor, de.get(), ingrediente, para)) : Optional.empty();
        }
        return Optional.empty();
    }

    private static double valorDe(String texto) {
        switch (texto) {
            case "½", "meia", "meio", "half": return 0.5;
            case "¼": return 0.25;
            case "¾": return 0.75;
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
