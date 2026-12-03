package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.service.ConversorUnidades;
import br.com.cozinhaemdia.service.CorretorIngredientes;
import br.com.cozinhaemdia.service.Limites;
import br.com.cozinhaemdia.service.MedidasService;
import br.com.cozinhaemdia.service.ReceitaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Conversor de medidas: massa, volume e medidas caseiras (xícara e colheres), com densidade de ingredientes comuns. */
@Controller
public class MedidasController {
    private static final List<String> REFERENCIA = List.of("Farinha de trigo", "Açúcar", "Açúcar mascavo", "Arroz", "Aveia",
            "Amido de milho", "Chocolate em pó", "Queijo ralado", "Manteiga", "Óleo", "Leite", "Mel", "Sal");

    public record Equivalencia(String ingrediente, String xicara, String colher) {}
    public record Resultado(boolean ok, String texto, String aviso) {}

    private final CorretorIngredientes corretor;
    private final Mensagens mensagens;

    @Autowired
    public MedidasController(CorretorIngredientes corretor, Mensagens mensagens) { this.corretor = corretor; this.mensagens = mensagens; }

    @GetMapping("/medidas")
    public String medidas(@RequestParam(required = false) String valor, @RequestParam(defaultValue = "xícara") String de,
                          @RequestParam(defaultValue = "g") String para, @RequestParam(required = false) String ingrediente, Model model) {
        model.addAttribute("unidades", ConversorUnidades.UNIDADES_CONVERSIVEIS);
        model.addAttribute("sugestoes", corretor.nomesConhecidos());
        model.addAttribute("valor", valor == null ? "" : valor);
        model.addAttribute("de", de);
        model.addAttribute("para", para);
        model.addAttribute("ingrediente", ingrediente == null ? "" : ingrediente);
        model.addAttribute("resultado", valor == null || valor.isBlank() ? null : converter(valor, de, para, ingrediente, mensagens));
        model.addAttribute("referencia", referencia());
        return "medidas";
    }

    static Resultado converter(String valorTexto, String de, String para, String ingrediente, Mensagens m) {
        Optional<Double> lido = MedidasService.numero(valorTexto);
        if (lido.isEmpty()) return new Resultado(false, null, m.get("erro.medidas.numero"));
        double valor = lido.get();
        if (!(valor > 0)) return new Resultado(false, null, m.get("erro.quantidade.positiva"));
        if (valor > Limites.QUANTIDADE_MAXIMA) return new Resultado(false, null, m.get("erro.quantidade.grande"));

        String nome = ingrediente == null ? "" : ingrediente.trim();
        Optional<Double> convertido = ConversorUnidades.converter(valor, de, para, nome);
        if (convertido.isEmpty()) {
            boolean precisaIngrediente = ConversorUnidades.converter(valor, de, para).isEmpty() && nome.isEmpty();
            return new Resultado(false, null, precisaIngrediente
                    ? m.get("erro.medidas.precisa-ingrediente")
                    : nome.isEmpty() ? m.get("erro.medidas.sem-conversao", m.unidade(de), m.unidade(para))
                    : m.get("erro.medidas.sem-conversao-ingrediente", m.unidade(de), m.unidade(para), nome));
        }
        String aviso = !nome.isEmpty() && ConversorUnidades.converter(valor, de, para).isEmpty()
                ? m.get("msg.medidas.aproximado") : null;
        String quantidadeOrigem = ReceitaService.formatar(valor) + " " + m.unidade(de, valor)
                + (nome.isEmpty() ? "" : " " + m.get("medidas.de-ingrediente", nome.toLowerCase(Locale.ROOT)));
        return new Resultado(true, quantidadeOrigem + " = " + ReceitaService.formatarMedida(convertido.get()) + " " + m.unidade(para, convertido.get()), aviso);
    }

    private static List<Equivalencia> referencia() {
        List<Equivalencia> lista = new ArrayList<>();
        for (String nome : REFERENCIA) {
            double d = ConversorUnidades.densidade(nome).orElse(1.0);
            lista.add(new Equivalencia(nome, ReceitaService.formatarMedida(240 * d) + " g", ReceitaService.formatarMedida(15 * d) + " g"));
        }
        return lista;
    }
}
