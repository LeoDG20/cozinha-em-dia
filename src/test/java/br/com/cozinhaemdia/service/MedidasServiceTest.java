package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.repository.IngredienteRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Escolha de unidades, conversão por frase e unidades digitadas com erro. */
class MedidasServiceTest {
    private final MedidasService medidas = new MedidasService(new CorretorIngredientes(Mockito.mock(IngredienteRepository.class)));

    @Test
    void entendeFraseComErroDeDigitacao() {
        MedidasService.Pedido p = medidas.interpretar("2 xicras de farinah de trigo em gramas").orElseThrow();
        assertEquals(2.0, p.valor());
        assertEquals("xícara", p.de());
        assertEquals("Farinha de trigo", p.ingrediente());
        assertEquals("g", p.para());
    }

    @Test
    void entendeFracoesInglesEFraseSemDestino() {
        assertEquals(1.5, medidas.interpretar("1 1/2 colher de chá de sal").orElseThrow().valor());
        assertEquals(0.5, medidas.interpretar("meia xícara de leite").orElseThrow().valor());
        MedidasService.Pedido ingles = medidas.interpretar("1 cup of milk to ml").orElseThrow();
        assertEquals("xícara", ingles.de());
        assertEquals("Leite", ingles.ingrediente());
        assertEquals("ml", ingles.para());
        assertNull(medidas.interpretar("500g de açúcar").orElseThrow().para());
        assertTrue(medidas.interpretar("farinha").isEmpty());
        assertTrue(medidas.interpretar("2 pitadas de sal").isEmpty());
    }

    @Test
    void fatoresIncluemPesoQuandoOIngredienteTemDensidade() {
        Map<String, Double> farinha = MedidasService.fatores("xícara", "Farinha de trigo");
        assertEquals(120.0, farinha.get("g"), 0.001);
        assertEquals(240.0, farinha.get("ml"), 0.001);
        assertEquals("xícara", farinha.keySet().iterator().next());
        assertEquals(1, MedidasService.fatores("dente", "Alho").size());
        assertTrue(!MedidasService.fatores("xícara", "Ingrediente raro").containsKey("g"));
    }

    @Test
    void reconheceUnidadesEscritasDeVariasFormas() {
        assertEquals(Optional.of("xícara"), ConversorUnidades.reconhecer("xicra"));
        assertEquals(Optional.of("colher"), ConversorUnidades.reconhecer("colehr"));
        assertEquals(Optional.of("g"), ConversorUnidades.reconhecer("gramaz"));
        assertEquals(Optional.of("xícara"), ConversorUnidades.reconhecer("Cups"));
        assertEquals(Optional.empty(), ConversorUnidades.reconhecer("pitada"));
        assertEquals(Optional.empty(), ConversorUnidades.reconhecer("lata"));
    }
}
