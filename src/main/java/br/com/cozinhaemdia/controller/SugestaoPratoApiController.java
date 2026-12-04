package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.security.UsuarioAutenticado;
import br.com.cozinhaemdia.service.NegocioException;
import br.com.cozinhaemdia.service.SugestaoPratoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Endpoint JSON para sugerir um prato inédito a partir da despensa do usuário autenticado. */
@RestController
public class SugestaoPratoApiController {
    private final SugestaoPratoService sugestoes;
    private final Mensagens mensagens;

    @Autowired
    public SugestaoPratoApiController(SugestaoPratoService sugestoes, Mensagens mensagens) {
        this.sugestoes = sugestoes;
        this.mensagens = mensagens;
    }

    @PostMapping("/api/despensa/sugerir-prato")
    public ResponseEntity<?> sugerir(@AuthenticationPrincipal UsuarioAutenticado auth,
                                     @RequestBody(required = false) SugestaoPratoService.Pedido pedido) {
        try {
            return ResponseEntity.ok(sugestoes.sugerir(auth.getId(), pedido));
        } catch (NegocioException ex) {
            HttpStatus status = switch (ex.getCodigo()) {
                case "erro.sugestao.despensa-vazia" -> HttpStatus.BAD_REQUEST;
                case "erro.sugestao.aguarde" -> HttpStatus.TOO_MANY_REQUESTS;
                default -> HttpStatus.SERVICE_UNAVAILABLE;
            };
            return ResponseEntity.status(status).body(Map.of("erro", mensagens.de(ex)));
        }
    }
}
