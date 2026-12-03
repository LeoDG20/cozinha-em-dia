package br.com.cozinhaemdia.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Equivalências entre português e inglês para o conteúdo conhecido do sistema: ingredientes comuns e receitas de
 * demonstração. O banco guarda sempre o português; o dicionário serve para exibir em inglês e para entender o que for
 * digitado em inglês. Textos escritos pelos usuários que não estão no dicionário aparecem como foram digitados.
 */
public final class DicionarioConteudo {
    private static final Map<String, String> INGLES = new HashMap<>();
    /** Nome de ingrediente em inglês (normalizado) para o nome em português. */
    private static final Map<String, String> PORTUGUES = new HashMap<>();
    private static final Map<String, String> INGREDIENTES = new LinkedHashMap<>();

    static { carregar(); }

    private DicionarioConteudo() {}

    /** Tradução do texto exatamente como foi cadastrado; vazio quando não é conteúdo conhecido. */
    public static Optional<String> emIngles(String portugues) {
        return Optional.ofNullable(portugues == null ? null : INGLES.get(portugues.trim()));
    }

    /** Ingrediente em português correspondente ao nome digitado em inglês (aceita plural simples). */
    public static Optional<String> ingredienteEmPortugues(String ingles) {
        String chave = CorretorIngredientes.normalizar(ingles);
        String achado = PORTUGUES.get(chave);
        if (achado == null && chave.endsWith("es")) achado = PORTUGUES.get(chave.substring(0, chave.length() - 2));
        if (achado == null && chave.endsWith("s")) achado = PORTUGUES.get(chave.substring(0, chave.length() - 1));
        return Optional.ofNullable(achado);
    }

    /** Nomes de ingredientes em inglês. */
    public static List<String> ingredientesEmIngles() { return new ArrayList<>(INGREDIENTES.values()); }

    private static void carregar() {
        try (InputStream in = DicionarioConteudo.class.getResourceAsStream("/conteudo-en.tsv");
             BufferedReader leitor = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            boolean ingredientes = false;
            String linha;
            while ((linha = leitor.readLine()) != null) {
                if (linha.startsWith("[")) { ingredientes = linha.startsWith("[ingredientes]"); continue; }
                String[] partes = linha.split("\t");
                if (linha.startsWith("#") || partes.length != 2) continue;
                INGLES.putIfAbsent(partes[0], partes[1]);
                if (ingredientes) {
                    INGREDIENTES.put(partes[0], partes[1]);
                    PORTUGUES.put(CorretorIngredientes.normalizar(partes[1]), partes[0]);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
