package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.service.RevisorTextoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Revisão de textos enquanto a pessoa escreve. Usa POST para que o texto não vá no endereço. */
@RestController
public class TextoApiController {
    private final RevisorTextoService revisor;

    @Autowired
    public TextoApiController(RevisorTextoService revisor) { this.revisor = revisor; }

    @PostMapping("/api/texto/revisar")
    public List<RevisorTextoService.Sugestao> revisar(@RequestParam(defaultValue = "") String texto) {
        return revisor.revisar(texto);
    }
}
