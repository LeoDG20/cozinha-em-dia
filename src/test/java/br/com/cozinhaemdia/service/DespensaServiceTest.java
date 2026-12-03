package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.model.Despensa;
import br.com.cozinhaemdia.model.Ingrediente;
import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.repository.DespensaRepository;
import br.com.cozinhaemdia.repository.IngredienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DespensaServiceTest {
    private final DespensaRepository despensa = mock(DespensaRepository.class);
    private final IngredienteRepository ingredientes = mock(IngredienteRepository.class);
    private final DespensaService service = new DespensaService(despensa, ingredientes);
    private final Usuario usuario = new Usuario("Teste", "teste@cozinha.local", "hash");
    private Despensa farinha;

    @BeforeEach
    void preparar() {
        Ingrediente ingrediente = new Ingrediente("Farinha");
        ReflectionTestUtils.setField(usuario, "id", 1L);
        ReflectionTestUtils.setField(ingrediente, "id", 2L);
        farinha = new Despensa(usuario, ingrediente, 200.0, "g");
        when(ingredientes.findByNomeIgnoreCase("Farinha")).thenReturn(Optional.of(ingrediente));
        when(despensa.findByUsuarioIdAndIngredienteId(1L, 2L)).thenReturn(Optional.of(farinha));
    }

    @Test
    void somaConvertendoParaAUnidadeJaCadastrada() {
        service.adicionar(usuario, "Farinha", 1.5, "kg");

        assertEquals(1700, farinha.getQuantidade(), 0.0001);
        verify(despensa).save(farinha);
    }

    @Test
    void recusaUnidadeIncompativelEQuantidadeInvalida() {
        assertThrows(NegocioException.class, () -> service.adicionar(usuario, "Farinha", 1.0, "unidade"));
        assertThrows(NegocioException.class, () -> service.adicionar(usuario, "Farinha", 0.0, "g"));
        assertThrows(NegocioException.class, () -> service.adicionar(usuario, "Farinha", Double.NaN, "g"));

        verify(despensa, never()).save(any());
    }

    @Test
    void naoRemoveItemDeOutroUsuario() {
        when(despensa.findByIdAndUsuarioId(10L, 99L)).thenReturn(Optional.empty());

        assertThrows(NegocioException.class, () -> service.remover(10L, 99L));

        verify(despensa, never()).delete(any());
    }
}
