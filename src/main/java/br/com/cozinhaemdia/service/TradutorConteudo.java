package br.com.cozinhaemdia.service;

import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;

/** Exibe o conteúdo conhecido no idioma da requisição. Nas páginas é usado como {@code @conteudo}. */
@Service("conteudo")
public class TradutorConteudo {
    public static boolean emIngles() { return "en".equals(LocaleContextHolder.getLocale().getLanguage()); }

    /** O texto no idioma atual; sem tradução conhecida, o próprio texto. */
    public String t(String texto) {
        if (texto == null || !emIngles()) return texto;
        return DicionarioConteudo.emIngles(texto).orElse(texto);
    }

    /** Lista de nomes no idioma atual, separados por vírgula. */
    public String lista(List<String> nomes) {
        return String.join(", ", nomes.stream().map(this::t).toList());
    }
}
