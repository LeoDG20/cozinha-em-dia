package br.com.cozinhaemdia.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Formas de escrever um pedido de conversão que antes eram lidas de maneira errada. */
class InterpretacaoDeMedidasTest {
    private final MedidasService medidas = new MedidasService(new CorretorSemBanco());

    @BeforeEach
    void portugues() { LocaleContextHolder.setLocale(Locale.forLanguageTag("pt-BR")); }

    @AfterEach
    void limpar() { LocaleContextHolder.resetLocaleContext(); }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "2 xícaras de chá de farinha          ; 2    ; xícara ; farinha     ; ",
            "1.000 g de açúcar em xícaras         ; 1000 ; g      ; açúcar      ; xícara",
            "500 ml de leite em pó em xícaras     ; 500  ; ml     ; leite em pó ; xícara",
            "1 e meia xícara de leite             ; 1.5  ; xícara ; leite       ; ",
            "1 xícara e meia de arroz             ; 1.5  ; xícara ; arroz       ; ",
            "uma xícara e meia de arroz           ; 1.5  ; xícara ; arroz       ; ",
            "1½ xícara de arroz                   ; 1.5  ; xícara ; arroz       ; ",
            "xícara de farinha                    ; 1    ; xícara ; farinha     ; ",
            "quantas gramas tem 1 xícara de açúcar; 1    ; xícara ; açúcar      ; g",
            "3 colheres (sopa) de óleo            ; 3    ; colher ; óleo        ; ",
            "2 colheres de sobremesa de açúcar    ; 20   ; ml     ; açúcar      ; ",
    })
    void entendeOPedido(String frase, double valor, String de, String ingrediente, String para) {
        MedidasService.Pedido p = medidas.interpretar(frase).orElseThrow();
        assertEquals(valor, p.valor(), 0.0001);
        assertEquals(de, p.de());
        assertEquals(ingrediente, p.ingrediente().toLowerCase(Locale.ROOT));
        assertEquals(para, p.para());
    }

    @Test
    void naoUsaADensidadeDeOutroProduto() {
        assertEquals(0.50, ConversorUnidades.densidade("Leite em pó").orElseThrow());
        assertEquals(0.40, ConversorUnidades.densidade("farinha de amêndoa").orElseThrow());
        assertTrue(ConversorUnidades.densidade("doce de leite").isEmpty());
        assertTrue(ConversorUnidades.densidade("farinha de grão-de-bico").isEmpty());
        assertEquals(1.03, ConversorUnidades.densidade("Leite integral").orElseThrow());
    }

    @Test
    void quantidadesPequenasNaoViramZero() {
        assertEquals("0,005", ReceitaService.formatarMedida(0.005));
        assertEquals("0,0042", ReceitaService.formatarMedida(0.0042));
        assertEquals("1,33", ReceitaService.formatarMedida(1.3333));
        assertEquals("1000", ReceitaService.formatarMedida(1000.2));
        assertEquals("0.005", ReceitaService.paraCampo(0.005));
    }

    @Test
    void leNumerosDoFormulario() {
        assertEquals(1000, MedidasService.numero("1.000").orElseThrow());
        assertEquals(1.5, MedidasService.numero("1 1/2").orElseThrow());
        assertEquals(2.5, MedidasService.numero("2,5").orElseThrow());
        assertTrue(MedidasService.numero("dois").isEmpty());
    }

    /** O corretor consulta o banco; aqui basta devolver o nome como foi escrito. */
    private static final class CorretorSemBanco extends CorretorIngredientes {
        CorretorSemBanco() { super(null); }

        @Override
        public Correcao corrigir(String nome) { return new Correcao(nome, nome, false); }
    }
}
