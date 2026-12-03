package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.model.Receita;
import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.repository.IngredienteRepository;
import br.com.cozinhaemdia.repository.ReceitaIngredienteRepository;
import br.com.cozinhaemdia.repository.ReceitaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReceitaServiceTest {
    private final ReceitaRepository receitas = mock(ReceitaRepository.class);
    private final ReceitaIngredienteRepository itens = mock(ReceitaIngredienteRepository.class);
    private final ReceitaService service = new ReceitaService(receitas, itens, mock(IngredienteRepository.class));
    private final Usuario usuario = new Usuario("Teste", "teste@cozinha.local", "hash");

    @Test
    void criaAReceitaComOsIngredientes() {
        when(receitas.save(any(Receita.class))).thenAnswer(chamada -> chamada.getArgument(0));

        Receita receita = service.criar(usuario, "  Bolo  ", null, "Misture tudo.", 40, 8, "Ovo | 2 | unidade\nFarinha | 150,5 | g");

        assertEquals("Bolo", receita.getNome());
        verify(itens).saveAll(anyList());
    }

    @ParameterizedTest
    @CsvSource(delimiter = ';', value = {
            "Ovo 2 unidade; erro.receita.linha.formato",
            "Ovo | dois | unidade; erro.receita.linha.qtd-invalida",
            "Ovo | 0 | unidade; erro.receita.linha.qtd-positiva",
            "''; erro.receita.sem-ingredientes"
    })
    void recusaListaDeIngredientesInvalida(String texto, String codigo) {
        NegocioException erro = assertThrows(NegocioException.class,
                () -> service.criar(usuario, "Bolo", null, "Misture tudo.", 10, 1, texto));

        assertEquals(codigo, erro.getCodigo());
        verify(receitas, never()).save(any());
    }
}
