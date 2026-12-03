package br.com.cozinhaemdia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Sugestões para palavras escritas erradas em textos livres. */
class RevisorTextoServiceTest {
    private final RevisorTextoService revisor = new RevisorTextoService();

    @BeforeEach
    void portugues() { LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR")); }

    @AfterEach
    void limpar() { LocaleContextHolder.resetLocaleContext(); }

    private Map<String, String> primeiras(String texto) {
        return revisor.revisar(texto).stream().collect(Collectors.toMap(s -> s.palavra(), s -> s.sugestoes().get(0)));
    }

    @Test
    void sugereAcentosLetrasTrocadasESonsParecidos() {
        Map<String, String> r = primeiras("Misutre o acucar e a farinah com xocolate e leve ao forno.");
        assertEquals("Misture", r.get("Misutre"));
        assertEquals("açúcar", r.get("acucar"));
        assertEquals("farinha", r.get("farinah"));
        assertEquals("chocolate", r.get("xocolate"));
        assertEquals(4, r.size(), r.toString());
    }

    @Test
    void naoApontaTextoCorreto() {
        List<RevisorTextoService.Sugestao> r = revisor.revisar(
                "1. Bata os ovos com uma pitada de sal. 2. Aqueça o azeite em uma frigideira e cozinhe até firmar. "
                        + "Ficou ótimo, minha família adorou! Contato: pessoa@exemplo.com, https://exemplo.com/receita");
        assertTrue(r.isEmpty(), r.toString());
    }

    @Test
    void usaOVocabularioDoIdiomaDaPagina() {
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        Map<String, String> r = primeiras("Mix the suagr and the flour, then bake the cake.");
        assertEquals("sugar", r.get("suagr"));
        assertEquals(1, r.size(), r.toString());
    }
}
