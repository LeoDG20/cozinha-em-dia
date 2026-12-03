package br.com.cozinhaemdia.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConversorUnidadesTest {

    @ParameterizedTest
    @CsvSource({"1, kg, g, 1000", "1.5, l, ml, 1500", "2, xícara, ml, 480", "3, colher de chá, colher, 1", "2, quilos, gramas, 2000"})
    void converteUnidadesDaMesmaGrandeza(double valor, String origem, String destino, double esperado) {
        assertEquals(esperado, ConversorUnidades.converter(valor, origem, destino).orElseThrow(), 0.0001);
    }

    @Test
    void passaDeVolumeParaMassaSomenteComDensidadeConhecida() {
        assertEquals(240, ConversorUnidades.converter(2, "xícara", "g", "Farinha de trigo").orElseThrow(), 0.0001);
        assertTrue(ConversorUnidades.converter(2, "xícara", "g", "Ingrediente desconhecido").isEmpty());
        assertTrue(ConversorUnidades.converter(1, "unidade", "g").isEmpty());
    }
}
