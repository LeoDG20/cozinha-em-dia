package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.service.ConversorUnidades;
import br.com.cozinhaemdia.service.Limites;
import br.com.cozinhaemdia.service.MedidasService;
import br.com.cozinhaemdia.service.ReceitaService;
import br.com.cozinhaemdia.service.TradutorConteudo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Conversão em tempo real, em JSON, usada pela página de medidas enquanto a pessoa digita. */
@RestController
public class MedidasApiController {
    /** Uma equivalência pronta para exibir, no idioma da requisição. */
    public record Linha(String unidade, String rotulo, String quantidade, boolean destaque) {}

    /** Resposta: o que foi entendido e as equivalências; quando não entende, traz só a explicação. */
    public record Resposta(boolean ok, String entendido, String aviso, List<Linha> linhas) {}

    private final MedidasService medidas;
    private final TradutorConteudo conteudo;
    private final Mensagens mensagens;

    @Autowired
    public MedidasApiController(MedidasService medidas, TradutorConteudo conteudo, Mensagens mensagens) {
        this.medidas = medidas; this.conteudo = conteudo; this.mensagens = mensagens;
    }

    @GetMapping("/api/medidas")
    public Resposta converter(@RequestParam(defaultValue = "") String frase) {
        Optional<MedidasService.Pedido> interpretado = medidas.interpretar(frase);
        if (interpretado.isEmpty()) return new Resposta(false, null, mensagens.get("medidas.nao-entendi"), List.of());
        MedidasService.Pedido p = interpretado.get();
        if (p.valor() > Limites.QUANTIDADE_MAXIMA) return new Resposta(false, null, mensagens.get("erro.quantidade.grande"), List.of());

        List<Linha> linhas = new ArrayList<>();
        MedidasService.fatores(p.de(), p.ingrediente()).forEach((unidade, fator) -> {
            if (unidade.equals(p.de())) return;
            double valor = p.valor() * fator;
            linhas.add(new Linha(unidade, mensagens.unidade(unidade, valor), ReceitaService.formatarMedida(valor), unidade.equals(p.para())));
        });

        String entendido = ReceitaService.formatar(p.valor()) + " " + mensagens.unidade(p.de(), p.valor())
                + (p.ingrediente().isEmpty() ? "" : " " + mensagens.get("medidas.de-ingrediente", conteudo.t(p.ingrediente()).toLowerCase(Locale.ROOT)));
        String aviso = null;
        boolean temMassaEVolume = ConversorUnidades.densidade(p.ingrediente()).isPresent();
        if (linhas.isEmpty()) aviso = mensagens.get("medidas.sem-equivalencia");
        else if (!temMassaEVolume) aviso = p.ingrediente().isEmpty()
                ? mensagens.get("erro.medidas.precisa-ingrediente")
                : mensagens.get("medidas.sem-densidade", conteudo.t(p.ingrediente()).toLowerCase(Locale.ROOT));
        return new Resposta(true, entendido, aviso, linhas);
    }
}
