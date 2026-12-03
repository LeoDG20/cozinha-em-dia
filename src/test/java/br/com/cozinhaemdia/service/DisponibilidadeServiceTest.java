package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.model.Despensa;
import br.com.cozinhaemdia.model.Ingrediente;
import br.com.cozinhaemdia.model.Receita;
import br.com.cozinhaemdia.model.ReceitaIngrediente;
import br.com.cozinhaemdia.repository.DespensaRepository;
import br.com.cozinhaemdia.service.DisponibilidadeService.AnaliseReceita;
import br.com.cozinhaemdia.service.DisponibilidadeService.StatusDisponibilidade;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DisponibilidadeServiceTest {
    private final ReceitaService receitas = mock(ReceitaService.class);
    private final DespensaRepository despensa = mock(DespensaRepository.class);
    private final DisponibilidadeService service = new DisponibilidadeService(receitas, despensa);
    private final Ingrediente farinha = ingrediente(1L, "Farinha");
    private final Ingrediente ovo = ingrediente(2L, "Ovo");

    @Test
    void converteOEstoqueEInformaDisponibilidade() {
        AnaliseReceita analise = analisar(new Despensa(null, farinha, 1.0, "kg"), new Despensa(null, ovo, 3.0, "unidade"));

        assertEquals(StatusDisponibilidade.DISPONIVEL, analise.getStatus());
    }

    @Test
    void informaOQueFaltaNaUnidadeDaReceita() {
        AnaliseReceita analise = analisar(new Despensa(null, farinha, 1.0, "kg"));

        assertEquals(StatusDisponibilidade.PARCIAL, analise.getStatus());
        assertEquals("Ovo", analise.getFaltantes().get(0).getNome());
        assertEquals(2, analise.getFaltantes().get(0).getQuantidadeFaltante(), 0.0001);
    }

    @Test
    void semEstoqueAReceitaFicaIndisponivel() {
        assertEquals(StatusDisponibilidade.INDISPONIVEL, analisar().getStatus());
    }

    private AnaliseReceita analisar(Despensa... estoque) {
        Receita receita = new Receita();
        ReflectionTestUtils.setField(receita, "id", 10L);
        receita.setNome("Bolo");
        when(despensa.findAllByUsuarioIdOrderByIngredienteNomeAsc(5L)).thenReturn(List.of(estoque));
        when(receitas.ingredientesDaReceita(10L)).thenReturn(List.of(
                new ReceitaIngrediente(receita, farinha, 500.0, "g"),
                new ReceitaIngrediente(receita, ovo, 2.0, "unidade")));
        return service.analisarReceita(receita, 5L);
    }

    private static Ingrediente ingrediente(Long id, String nome) {
        Ingrediente ingrediente = new Ingrediente(nome);
        ReflectionTestUtils.setField(ingrediente, "id", id);
        return ingrediente;
    }
}
