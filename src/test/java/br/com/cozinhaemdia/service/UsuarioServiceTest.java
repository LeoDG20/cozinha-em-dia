package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuarioServiceTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final UsuarioService service = new UsuarioService(usuarios, encoder);

    @Test
    void cadastraNormalizandoOEmailECodificandoASenha() {
        when(usuarios.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        Usuario usuario = service.cadastrar(" Ana ", " Ana@Teste.COM ", "segredo", "segredo");

        assertEquals("ana@teste.com", usuario.getEmail());
        assertTrue(encoder.matches("segredo", usuario.getSenha()));
    }

    @Test
    void recusaSenhasDiferentesEEmailRepetido() {
        assertThrows(NegocioException.class, () -> service.cadastrar("Ana", "a@b.com", "segredo", "outra123"));
        when(usuarios.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);
        assertThrows(NegocioException.class, () -> service.cadastrar("Ana", "a@b.com", "segredo", "segredo"));

        verify(usuarios, never()).save(any());
    }
}
