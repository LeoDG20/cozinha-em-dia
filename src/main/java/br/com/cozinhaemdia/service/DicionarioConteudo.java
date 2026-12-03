package br.com.cozinhaemdia.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Tradução do conteúdo conhecido. O banco guarda sempre o português. */
public final class DicionarioConteudo {
    private static final Map<String, String> INGLES = new HashMap<>();
    private static final Map<String, String> PORTUGUES = new HashMap<>();
    private static final Map<String, String> INGREDIENTES = new LinkedHashMap<>();

    static { carregar(); }

    private DicionarioConteudo() {}

    public static Optional<String> emIngles(String portugues) {
        return Optional.ofNullable(portugues == null ? null : INGLES.get(portugues.trim()));
    }

    public static Optional<String> ingredienteEmPortugues(String ingles) {
        String chave = CorretorIngredientes.normalizar(ingles);
        String achado = PORTUGUES.get(chave);
        if (achado == null && chave.endsWith("es")) achado = PORTUGUES.get(chave.substring(0, chave.length() - 2));
        if (achado == null && chave.endsWith("s")) achado = PORTUGUES.get(chave.substring(0, chave.length() - 1));
        return Optional.ofNullable(achado);
    }

    public static List<String> ingredientesEmIngles() { return new ArrayList<>(INGREDIENTES.values()); }

    private static void carregar() {
        boolean ingredientes = false;
        for (String linha : RevisorTextoService.ler("/conteudo-en.tsv").split("\\R")) {
            if (linha.startsWith("[")) { ingredientes = linha.startsWith("[ingredientes]"); continue; }
            String[] partes = linha.split("\t");
            if (linha.startsWith("#") || partes.length != 2) continue;
            INGLES.putIfAbsent(partes[0], partes[1]);
            if (ingredientes) {
                INGREDIENTES.put(partes[0], partes[1]);
                PORTUGUES.put(CorretorIngredientes.normalizar(partes[1]), partes[0]);
            }
        }
    }
}
