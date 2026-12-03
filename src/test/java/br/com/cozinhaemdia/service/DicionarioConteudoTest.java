package br.com.cozinhaemdia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Conteúdo conhecido em inglês: exibição e entendimento do que é digitado. */
class DicionarioConteudoTest {

    @AfterEach
    void limpar() { LocaleContextHolder.resetLocaleContext(); }

    @Test
    void todoIngredienteComumTemTraducao() throws IOException {
        String comuns = new String(getClass().getResourceAsStream("/ingredientes-comuns.txt").readAllBytes(), StandardCharsets.UTF_8);
        List<String> semTraducao = comuns.lines().map(String::trim).filter(l -> !l.isEmpty())
                .filter(l -> DicionarioConteudo.emIngles(l).isEmpty()).toList();
        assertTrue(semTraducao.isEmpty(), "ingredientes sem tradução: " + semTraducao);
    }

    @Test
    void entendeNomesEmInglesComOuSemPlural() {
        assertEquals(Optional.of("Arroz"), DicionarioConteudo.ingredienteEmPortugues("rice"));
        assertEquals(Optional.of("Ovo"), DicionarioConteudo.ingredienteEmPortugues("Eggs"));
        assertEquals(Optional.of("Tomate"), DicionarioConteudo.ingredienteEmPortugues("tomatoes"));
        assertEquals(Optional.of("Farinha de trigo"), DicionarioConteudo.ingredienteEmPortugues("wheat flour"));
        assertEquals(Optional.empty(), DicionarioConteudo.ingredienteEmPortugues("xyz"));
    }

    @Test
    void soTraduzQuandoAInterfaceEstaEmIngles() {
        TradutorConteudo tradutor = new TradutorConteudo();
        LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR"));
        assertEquals("Arroz e feijão", tradutor.t("Arroz e feijão"));
        LocaleContextHolder.setLocale(Locale.ENGLISH);
        assertEquals("Rice and beans", tradutor.t("Arroz e feijão"));
        assertEquals("Receita da vovó", tradutor.t("Receita da vovó"));
        assertEquals("Rice, Beans", tradutor.lista(List.of("Arroz", "Feijão")));
    }
}
