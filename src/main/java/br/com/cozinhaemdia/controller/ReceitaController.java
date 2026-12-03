package br.com.cozinhaemdia.controller;

import br.com.cozinhaemdia.config.Mensagens;
import br.com.cozinhaemdia.model.Compartilhamento;
import br.com.cozinhaemdia.model.Receita;
import br.com.cozinhaemdia.model.ReceitaIngrediente;
import br.com.cozinhaemdia.model.Usuario;
import br.com.cozinhaemdia.security.UsuarioAutenticado;
import br.com.cozinhaemdia.service.AmizadeService;
import br.com.cozinhaemdia.service.BuscaReceitaService;
import br.com.cozinhaemdia.service.ComentarioService;
import br.com.cozinhaemdia.service.ConversorUnidades;
import br.com.cozinhaemdia.service.MedidasService;
import br.com.cozinhaemdia.service.CompartilhamentoService;
import br.com.cozinhaemdia.service.CopiaReceitaService;
import br.com.cozinhaemdia.service.CorretorIngredientes;
import br.com.cozinhaemdia.service.DisponibilidadeService;
import br.com.cozinhaemdia.service.DisponibilidadeService.AnaliseReceita;
import br.com.cozinhaemdia.service.DisponibilidadeService.StatusDisponibilidade;
import br.com.cozinhaemdia.service.PreparoService;
import br.com.cozinhaemdia.service.PreparoService.Etapa;
import br.com.cozinhaemdia.service.PreparoService.Midia;
import br.com.cozinhaemdia.service.ReceitaService;
import br.com.cozinhaemdia.service.RegistroReceitaService;
import br.com.cozinhaemdia.service.RegistroReceitaService.Dados;
import br.com.cozinhaemdia.service.RegistroReceitaService.Resultado;
import br.com.cozinhaemdia.service.UsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.WebUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Controller
public class ReceitaController {
    /** Dados de texto do formulário, devolvidos à tela quando há erro para que nada precise ser digitado de novo. */
    public record Formulario(String nome, String descricao, Integer tempo, Integer porcoes, String imagemUrl, String videoUrl) {}
    public record LinhaIngrediente(String nome, String quantidade, String unidade) {}
    public record LinhaEtapa(String texto, String foto) {}

    private final ReceitaService receitaService;
    private final RegistroReceitaService registro;
    private final DisponibilidadeService disponibilidade;
    private final CompartilhamentoService compartilhamentos;
    private final CorretorIngredientes corretor;
    private final UsuarioService usuarios;
    private final CopiaReceitaService copias;
    private final AmizadeService amizades;
    private final ComentarioService comentarios;
    private final BuscaReceitaService busca;
    private final Mensagens mensagens;

    @Autowired
    public ReceitaController(ReceitaService receitaService, RegistroReceitaService registro, DisponibilidadeService disponibilidade,
                             CompartilhamentoService compartilhamentos, CorretorIngredientes corretor, UsuarioService usuarios,
                             CopiaReceitaService copias, AmizadeService amizades, ComentarioService comentarios,
                             BuscaReceitaService busca, Mensagens mensagens) {
        this.busca = busca;
        this.amizades = amizades; this.comentarios = comentarios; this.mensagens = mensagens;
        this.receitaService = receitaService; this.registro = registro; this.disponibilidade = disponibilidade;
        this.compartilhamentos = compartilhamentos; this.corretor = corretor; this.usuarios = usuarios; this.copias = copias;
    }

    @GetMapping("/receitas")
    public String listar(@AuthenticationPrincipal UsuarioAutenticado auth, @RequestParam(required = false) String q,
                         @RequestParam(required = false) String situacao, Model model) {
        String consulta = q == null ? "" : q.trim();
        StatusDisponibilidade filtro = statusDe(situacao);
        BuscaReceitaService.Resultado resultado = busca.buscar(auth.getId(), consulta, filtro);
        model.addAttribute("analises", resultado.receitas());
        model.addAttribute("total", resultado.total());
        model.addAttribute("compartilhadoCom", compartilhamentos.nomesDosDestinatarios(auth.getId()));
        model.addAttribute("q", consulta);
        model.addAttribute("situacao", filtro == null ? "" : situacao.toLowerCase());
        model.addAttribute("sugestoes", resultado.sugestoes());
        return "receitas";
    }

    @GetMapping("/receitas/nova")
    public String nova(Model model) {
        prepararFormulario(model, null, new Formulario("", "", null, null, "", ""), List.of(new LinhaIngrediente("", "", "")), List.of(new LinhaEtapa("", "")));
        return "receita-form";
    }

    @PostMapping("/receitas")
    public String criar(@AuthenticationPrincipal UsuarioAutenticado auth, HttpServletRequest request,
                        @RequestParam(required = false) String nome, @RequestParam(required = false) String descricao,
                        @RequestParam(required = false) String tempoPreparoMin, @RequestParam(required = false) String porcoes,
                        @RequestParam(required = false) String imagemUrl, @RequestParam(required = false) String videoUrl,
                        Model model, RedirectAttributes flash) {
        Formulario form = new Formulario(nome, descricao, inteiro(tempoPreparoMin), inteiro(porcoes), imagemUrl, videoUrl);
        List<LinhaIngrediente> ingredientes = linhasIngredientes(request);
        List<LinhaEtapa> etapasForm = linhasEtapas(request);
        try {
            Resultado r = registro.criar(usuario(auth), dados(form, ingredientes), midia(request, form), etapas(request));
            avisar(flash, mensagens.get("msg.receita.cadastrada"), r);
            return "redirect:/receitas/" + r.receita().getId();
        } catch (IllegalArgumentException ex) {
            model.addAttribute("erro", mensagens.de(ex));
            prepararFormulario(model, null, form, ingredientes, etapasForm);
            return "receita-form";
        }
    }

    @GetMapping("/receitas/{id}")
    public String detalhe(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, Model model, RedirectAttributes flash) {
        Receita receita = compartilhamentos.visivelPara(id, auth.getId()).orElse(null);
        if (receita == null) { flash.addFlashAttribute("erro", mensagens.get("erro.receita.nao-encontrada")); return "redirect:/receitas"; }
        boolean dono = receita.getUsuario().getId().equals(auth.getId());
        model.addAttribute("receita", receita);
        List<ReceitaIngrediente> itens = receitaService.ingredientesDaReceita(id);
        Map<Long, Map<String, Double>> fatores = new LinkedHashMap<>();
        for (ReceitaIngrediente item : itens) fatores.put(item.getId(), MedidasService.fatores(item.getUnidade(), item.getIngrediente().getNome()));
        model.addAttribute("itens", itens);
        model.addAttribute("fatores", fatores);
        model.addAttribute("unidadesDeExibicao", ConversorUnidades.UNIDADES_CONVERSIVEIS);
        model.addAttribute("analise", disponibilidade.analisarReceita(receita, auth.getId()));
        model.addAttribute("passos", busca.passos(receita));
        model.addAttribute("dono", dono);
        model.addAttribute("meuId", auth.getId());
        model.addAttribute("comentarios", comentarios.listar(id, auth.getId()));
        if (dono) {
            List<Compartilhamento> enviadas = compartilhamentos.enviadasDa(id);
            model.addAttribute("destinatarios", enviadas);
            java.util.Set<Long> jaTem = new java.util.HashSet<>();
            for (Compartilhamento c : enviadas) jaTem.add(c.getDestino().getId());
            List<AmizadeService.Amigo> todosAmigos = amizades.amigos(auth.getId());
            model.addAttribute("totalAmigos", todosAmigos.size());
            model.addAttribute("amigosParaCompartilhar", todosAmigos.stream().filter(a -> !jaTem.contains(a.usuario().getId())).toList());
        } else {
            Optional<Compartilhamento> recebido = compartilhamentos.recebidas(auth.getId()).stream().filter(c -> c.getReceita().getId().equals(id)).findFirst();
            model.addAttribute("recebido", recebido.orElse(null));
        }
        return "receita-detalhe";
    }

    @GetMapping("/receitas/{id}/editar")
    public String editar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, Model model, RedirectAttributes flash) {
        Receita receita = receitaService.buscar(id, auth.getId()).orElse(null);
        if (receita == null) { flash.addFlashAttribute("erro", mensagens.get("erro.receita.nao-encontrada")); return "redirect:/receitas"; }
        List<LinhaIngrediente> ingredientes = new ArrayList<>();
        for (ReceitaIngrediente item : receitaService.ingredientesDaReceita(id))
            ingredientes.add(new LinhaIngrediente(item.getIngrediente().getNome(), ReceitaService.formatarExato(item.getQuantidade()), item.getUnidade()));
        List<LinhaEtapa> etapas = new ArrayList<>();
        for (BuscaReceitaService.Passo p : busca.passos(receita)) etapas.add(new LinhaEtapa(p.texto(), p.foto() == null ? "" : p.foto()));
        if (etapas.isEmpty()) etapas.add(new LinhaEtapa("", ""));
        Formulario form = new Formulario(receita.getNome(), receita.getDescricao(), receita.getTempoPreparoMin(), receita.getPorcoes(),
                receita.getImagemUrl() == null ? "" : receita.getImagemUrl(), receita.getVideoUrl() == null ? "" : receita.getVideoUrl());
        prepararFormulario(model, receita, form, ingredientes, etapas);
        return "receita-form";
    }

    @PostMapping("/receitas/{id}/editar")
    public String atualizar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, HttpServletRequest request,
                            @RequestParam(required = false) String nome, @RequestParam(required = false) String descricao,
                            @RequestParam(required = false) String tempoPreparoMin, @RequestParam(required = false) String porcoes,
                            @RequestParam(required = false) String imagemUrl, @RequestParam(required = false) String videoUrl,
                            Model model, RedirectAttributes flash) {
        Receita receita = receitaService.buscar(id, auth.getId()).orElse(null);
        if (receita == null) { flash.addFlashAttribute("erro", mensagens.get("erro.receita.nao-encontrada")); return "redirect:/receitas"; }
        Formulario form = new Formulario(nome, descricao, inteiro(tempoPreparoMin), inteiro(porcoes), imagemUrl, videoUrl);
        List<LinhaIngrediente> ingredientes = linhasIngredientes(request);
        List<LinhaEtapa> etapasForm = linhasEtapas(request);
        try {
            Resultado r = registro.atualizar(receita, usuario(auth), dados(form, ingredientes), midia(request, form), etapas(request));
            avisar(flash, mensagens.get("msg.receita.atualizada"), r);
            return "redirect:/receitas/" + id;
        } catch (IllegalArgumentException ex) {
            model.addAttribute("erro", mensagens.de(ex));
            prepararFormulario(model, receita, form, ingredientes, etapasForm);
            return "receita-form";
        }
    }

    @PostMapping("/receitas/{id}/excluir")
    public String excluir(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        Receita receita = receitaService.buscar(id, auth.getId()).orElse(null);
        if (receita != null) { registro.excluir(receita); flash.addFlashAttribute("sucesso", mensagens.get("msg.receita.excluida")); }
        return "redirect:/receitas";
    }

    @PostMapping("/receitas/{id}/compartilhar")
    public String compartilhar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth,
                               @RequestParam(required = false) String email, @RequestParam(required = false) List<Long> amigo,
                               @RequestParam(required = false) String mensagem, RedirectAttributes flash) {
        Receita receita = receitaService.buscar(id, auth.getId()).orElse(null);
        if (receita == null) { flash.addFlashAttribute("erro", mensagens.get("erro.receita.nao-encontrada")); return "redirect:/receitas"; }
        CompartilhamentoService.Envio envio = compartilhamentos.compartilharComVarios(receita, usuario(auth), amigo, email, mensagem);
        if (envio.vazio()) { flash.addFlashAttribute("erro", mensagens.get("erro.compartilhar.nenhum-amigo")); return "redirect:/receitas/" + id; }
        if (!envio.nomes().isEmpty()) flash.addFlashAttribute("sucesso", mensagens.get("msg.compartilhar.ok", String.join(", ", envio.nomes())));
        if (!envio.erros().isEmpty()) flash.addFlashAttribute("erro", String.join(" ", envio.erros().stream().map(mensagens::de).toList()));
        return "redirect:/receitas/" + id;
    }

    @PostMapping("/receitas/{id}/salvar-copia")
    public String salvarCopia(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth, RedirectAttributes flash) {
        try {
            Receita copia = compartilhamentos.salvarCopia(id, usuario(auth));
            flash.addFlashAttribute("sucesso", mensagens.get("msg.copia.salva"));
            return "redirect:/receitas/" + copia.getId();
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("erro", mensagens.de(ex));
            return "redirect:/compartilhadas";
        }
    }

    /** Cria uma versão adaptada (cópia completa com outro nome) para o usuário editar sem alterar a receita original. */
    @PostMapping("/receitas/{id}/adaptar")
    public String adaptar(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado auth,
                          @RequestParam(required = false) String nome, RedirectAttributes flash) {
        Receita origem = compartilhamentos.visivelPara(id, auth.getId()).orElse(null);
        if (origem == null) { flash.addFlashAttribute("erro", mensagens.get("erro.receita.nao-encontrada")); return "redirect:/receitas"; }
        try {
            Receita versao = copias.adaptar(origem, usuario(auth), nome);
            flash.addFlashAttribute("sucesso", mensagens.get("msg.copia.adaptada", origem.getNome()));
            return "redirect:/receitas/" + versao.getId() + "/editar";
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("erro", mensagens.de(ex));
            return "redirect:/receitas/" + id;
        }
    }

    private void prepararFormulario(Model model, Receita receita, Formulario form, List<LinhaIngrediente> ingredientes, List<LinhaEtapa> etapas) {
        model.addAttribute("edicao", receita != null);
        model.addAttribute("receita", receita);
        model.addAttribute("formAction", receita == null ? "/receitas" : "/receitas/" + receita.getId() + "/editar");
        model.addAttribute("form", form);
        model.addAttribute("linhasIngredientes", ingredientes.isEmpty() ? List.of(new LinhaIngrediente("", "", "")) : ingredientes);
        model.addAttribute("linhasEtapas", etapas.isEmpty() ? List.of(new LinhaEtapa("", "")) : etapas);
        model.addAttribute("sugestoes", corretor.nomesConhecidos());
    }

    private static void avisar(RedirectAttributes flash, String mensagem, Resultado r) {
        flash.addFlashAttribute("sucesso", mensagem);
        if (!r.avisos().isEmpty()) flash.addFlashAttribute("avisos", r.avisos());
    }

    private static Dados dados(Formulario f, List<LinhaIngrediente> ingredientes) {
        List<String> nomes = new ArrayList<>(), quantidades = new ArrayList<>(), unidades = new ArrayList<>();
        for (LinhaIngrediente l : ingredientes) { nomes.add(l.nome()); quantidades.add(l.quantidade()); unidades.add(l.unidade()); }
        return new Dados(f.nome(), f.descricao(), f.tempo(), f.porcoes(), nomes, quantidades, unidades);
    }

    private static Midia midia(HttpServletRequest request, Formulario f) {
        return new Midia(arquivo(request, "imagem"), f.imagemUrl(), "on".equals(request.getParameter("removerImagem")) || "true".equals(request.getParameter("removerImagem")),
                f.videoUrl(), arquivo(request, "video"), "on".equals(request.getParameter("removerVideo")) || "true".equals(request.getParameter("removerVideo")));
    }

    /** Cada linha de etapa tem uma chave própria (etapaChave) que identifica seus campos: texto, foto nova e foto atual. */
    private static List<Etapa> etapas(HttpServletRequest request) {
        List<Etapa> etapas = new ArrayList<>();
        for (String chave : chaves(request)) {
            String atual = request.getParameter("etapaFotoAtual_" + chave);
            etapas.add(new Etapa(request.getParameter("etapaTexto_" + chave), arquivo(request, "etapaFoto_" + chave),
                    atual == null || atual.isBlank() ? null : atual.trim()));
        }
        return etapas;
    }

    private static List<String> chaves(HttpServletRequest request) {
        List<String> chaves = new ArrayList<>();
        for (String c : valores(request, "etapaChave")) if (c.matches("\\w{1,20}")) chaves.add(c);
        return chaves;
    }

    private static List<LinhaIngrediente> linhasIngredientes(HttpServletRequest request) {
        List<String> nomes = valores(request, "ingNome"), quantidades = valores(request, "ingQtd"), unidades = valores(request, "ingUn");
        List<LinhaIngrediente> linhas = new ArrayList<>();
        for (int i = 0; i < Math.max(nomes.size(), Math.max(quantidades.size(), unidades.size())); i++)
            linhas.add(new LinhaIngrediente(item(nomes, i), item(quantidades, i), item(unidades, i)));
        return linhas;
    }

    private static List<LinhaEtapa> linhasEtapas(HttpServletRequest request) {
        List<LinhaEtapa> linhas = new ArrayList<>();
        for (String chave : chaves(request)) {
            String texto = request.getParameter("etapaTexto_" + chave), atual = request.getParameter("etapaFotoAtual_" + chave);
            linhas.add(new LinhaEtapa(texto == null ? "" : texto, atual == null ? "" : atual));
        }
        return linhas;
    }

    private static StatusDisponibilidade statusDe(String situacao) {
        if (situacao == null) return null;
        return switch (situacao.toLowerCase()) {
            case "disponivel" -> StatusDisponibilidade.DISPONIVEL;
            case "parcial" -> StatusDisponibilidade.PARCIAL;
            case "indisponivel" -> StatusDisponibilidade.INDISPONIVEL;
            default -> null;
        };
    }

    private static Integer inteiro(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try { return Integer.valueOf(texto.trim()); }
        catch (NumberFormatException e) { return null; }
    }

    private static List<String> valores(HttpServletRequest request, String nome) {
        String[] v = request.getParameterValues(nome);
        return v == null ? List.of() : Arrays.asList(v);
    }

    private static String item(List<String> lista, int indice) {
        return indice < lista.size() && lista.get(indice) != null ? lista.get(indice) : "";
    }

    private static MultipartFile arquivo(HttpServletRequest request, String nome) {
        MultipartHttpServletRequest m = WebUtils.getNativeRequest(request, MultipartHttpServletRequest.class);
        return m == null ? null : m.getFile(nome);
    }

    private static List<MultipartFile> arquivos(HttpServletRequest request, String nome) {
        MultipartHttpServletRequest m = WebUtils.getNativeRequest(request, MultipartHttpServletRequest.class);
        return m == null ? List.of() : m.getFiles(nome);
    }

    private Usuario usuario(UsuarioAutenticado a) { return usuarios.buscar(a.getId()); }
}
