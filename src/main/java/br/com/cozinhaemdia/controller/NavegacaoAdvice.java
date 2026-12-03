package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.security.UsuarioAutenticado;
import br.com.cozinhaemdia.service.AmizadeService;
import br.com.cozinhaemdia.service.CompartilhamentoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.function.ToLongFunction;

@ControllerAdvice
public class NavegacaoAdvice {
    private final CompartilhamentoService compartilhamentos;
    private final AmizadeService amizades;

    @Autowired
    public NavegacaoAdvice(CompartilhamentoService compartilhamentos, AmizadeService amizades) {
        this.compartilhamentos = compartilhamentos; this.amizades = amizades;
    }

    /**
     * Dados que o banco recusa (um caractere nulo, ou o mesmo cadastro enviado duas vezes ao mesmo tempo)
     * levam à página de erro como pedido inválido, e não como falha do servidor.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String dadosRecusados(DataIntegrityViolationException ex) {
        org.slf4j.LoggerFactory.getLogger(NavegacaoAdvice.class).warn("Dados recusados pelo banco: {}", ex.getMostSpecificCause().getMessage());
        return "error";
    }

    @ModelAttribute("caminho")
    public String caminho(HttpServletRequest request) { return request.getRequestURI(); }

    @ModelAttribute("pedidosAmizade")
    public long pedidosAmizade() { return daPessoa(amizades::quantidadeDePedidosRecebidos); }

    @ModelAttribute("novasCompartilhadas")
    public long novasCompartilhadas() { return daPessoa(compartilhamentos::novasRecebidas); }

    @ModelAttribute("novidadesAmigos")
    public long novidadesAmigos(@ModelAttribute("pedidosAmizade") long pedidos, @ModelAttribute("novasCompartilhadas") long receitas) {
        return pedidos + receitas;
    }

    private static long daPessoa(ToLongFunction<Long> contagem) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof UsuarioAutenticado u ? contagem.applyAsLong(u.getId()) : 0;
    }
}
