package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.security.UsuarioAutenticado;
import br.com.cozinhaemdia.service.CorretorIngredientes;
import br.com.cozinhaemdia.service.DespensaService;
import br.com.cozinhaemdia.service.PreparoService;
import br.com.cozinhaemdia.service.ReceitaService;
import br.com.cozinhaemdia.service.RegistroReceitaService;
import br.com.cozinhaemdia.service.SugestaoPratoService;
import br.com.cozinhaemdia.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class DespensaController {
    private static final List<String> UNIDADES = List.of("g", "kg", "ml", "l", "unidade", "dente", "colher", "colher de chá", "xícara");

    private final DespensaService despensaService;
    private final UsuarioService usuarios;
    private final CorretorIngredientes corretor;
    private final ReceitaService receitas;
    private final RegistroReceitaService registro;
    private final SugestaoPratoService sugestoes;
    private final Mensagens mensagens;

    @Autowired
    public DespensaController(DespensaService despensaService, UsuarioService usuarios, CorretorIngredientes corretor, ReceitaService receitas,
                              RegistroReceitaService registro, SugestaoPratoService sugestoes, Mensagens mensagens) {
        this.despensaService = despensaService; this.usuarios = usuarios; this.corretor = corretor; this.receitas = receitas;
        this.registro = registro; this.sugestoes = sugestoes; this.mensagens = mensagens;
    }

    @GetMapping("/despensa")
    public String listar(@AuthenticationPrincipal UsuarioAutenticado auth, Model model) {
        model.addAttribute("itens", despensaService.listar(auth.getId()));
        model.addAttribute("unidades", UNIDADES);
        model.addAttribute("sugestoes", corretor.nomesConhecidos());
        model.addAttribute("uso", receitas.usoPorIngrediente(auth.getId()));
        return "despensa";
    }

    @PostMapping("/despensa")
    public String adicionar(@AuthenticationPrincipal UsuarioAutenticado auth, @RequestParam String nome, @RequestParam Double quantidade,
                            @RequestParam String unidade, RedirectAttributes flash) {
        CorretorIngredientes.Correcao correcao = corretor.corrigir(nome);
        try { despensaService.adicionar(usuarios.buscar(auth.getId()), correcao.corrigido(), quantidade, unidade); }
        catch (IllegalArgumentException ex) { flash.addFlashAttribute("erro", mensagens.de(ex)); return "redirect:/despensa"; }
        sugestoes.invalidarCache(auth.getId());
        flash.addFlashAttribute("sucesso", correcao.alterado()
            ? mensagens.get("msg.despensa.adicionado-corrigido", correcao.original(), correcao.corrigido())
            : mensagens.get("msg.despensa.adicionado"));
        return "redirect:/despensa";
    }

    @PostMapping("/despensa/editar")
    public String editar(@AuthenticationPrincipal UsuarioAutenticado auth, @RequestParam Long itemId, @RequestParam Double quantidade,
                         @RequestParam String unidade, RedirectAttributes flash) {
        try {
            despensaService.atualizar(itemId, auth.getId(), quantidade, unidade);
            sugestoes.invalidarCache(auth.getId());
            flash.addFlashAttribute("sucesso", mensagens.get("msg.despensa.atualizado"));
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("erro", mensagens.de(ex)); }
        return "redirect:/despensa";
    }

    @PostMapping("/despensa/remover")
    public String remover(@AuthenticationPrincipal UsuarioAutenticado auth, @RequestParam Long itemId, RedirectAttributes flash) {
        try {
            despensaService.remover(itemId, auth.getId());
            sugestoes.invalidarCache(auth.getId());
            flash.addFlashAttribute("sucesso", mensagens.get("msg.despensa.removido"));
        } catch (IllegalArgumentException ex) { flash.addFlashAttribute("erro", mensagens.de(ex)); }
        return "redirect:/despensa";
    }

    @PostMapping("/despensa/salvar-sugestao")
    public String salvarSugestao(@AuthenticationPrincipal UsuarioAutenticado auth,
                                 @RequestParam String nome,
                                 @RequestParam(defaultValue = "") String descricao,
                                 @RequestParam(defaultValue = "20") Integer tempoPreparoMin,
                                 @RequestParam(defaultValue = "2") Integer porcoes,
                                 @RequestParam(name = "ingNome", defaultValue = "") List<String> ingNomes,
                                 @RequestParam(name = "ingQuantidade", defaultValue = "") List<String> ingQuantidades,
                                 @RequestParam(name = "ingUnidade", defaultValue = "") List<String> ingUnidades,
                                 @RequestParam(name = "etapaTexto", defaultValue = "") List<String> etapaTextos,
                                 RedirectAttributes flash) {
        try {
            List<PreparoService.Etapa> etapas = etapaTextos.stream()
                    .filter(t -> t != null && !t.isBlank())
                    .map(t -> new PreparoService.Etapa(t.trim(), null, null))
                    .toList();
            RegistroReceitaService.Dados dados = new RegistroReceitaService.Dados(
                    nome, descricao, tempoPreparoMin, porcoes, ingNomes, ingQuantidades, ingUnidades);
            RegistroReceitaService.Resultado resultado = registro.criar(
                    usuarios.buscar(auth.getId()), dados, PreparoService.Midia.vazia(), etapas);
            sugestoes.invalidarCache(auth.getId());
            flash.addFlashAttribute("sucesso", mensagens.get("msg.sugestao.salva"));
            return "redirect:/receitas/" + resultado.receita().getId();
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("erro", mensagens.de(ex));
            return "redirect:/despensa";
        }
    }
}
