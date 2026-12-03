package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.model.*;
import br.com.cozinhaemdia.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ReceitaService {
    private final ReceitaRepository receitas;
    private final ReceitaIngredienteRepository receitaIngredientes;
    private final IngredienteRepository ingredientes;
    @Autowired
    public ReceitaService(ReceitaRepository receitas, ReceitaIngredienteRepository receitaIngredientes, IngredienteRepository ingredientes) {
        this.receitas = receitas; this.receitaIngredientes = receitaIngredientes; this.ingredientes = ingredientes;
    }
    public List<Receita> listar(Long usuarioId) { return receitas.findAllByUsuarioIdOrderByNomeAsc(usuarioId); }
    public long contar(Long usuarioId) { return receitas.countByUsuarioId(usuarioId); }

    /** Em quantas receitas do usuário cada ingrediente aparece (chave: identificador do ingrediente). */
    public Map<Long, Long> usoPorIngrediente(Long usuarioId) {
        Map<Long, Long> uso = new HashMap<>();
        for (Object[] linha : receitaIngredientes.contarUsoPorIngrediente(usuarioId)) uso.put((Long) linha[0], ((Number) linha[1]).longValue());
        return uso;
    }

    public Optional<Receita> buscar(Long id, Long usuarioId) { return receitas.findByIdAndUsuarioId(id, usuarioId); }

    @Transactional
    public Receita criar(Usuario usuario, String nome, String descricao, String modoPreparo, Integer tempo, Integer porcoes, String textoIngredientes) {
        Receita r = new Receita(); preencher(r, usuario, nome, descricao, modoPreparo, tempo, porcoes);
        List<LinhaIngrediente> linhas = interpretarIngredientes(textoIngredientes);
        validarReceita(r, linhas);
        Receita salva = receitas.save(r);
        salvarIngredientes(salva, linhas);
        return salva;
    }
    @Transactional
    public Receita atualizar(Receita r, Usuario usuario, String nome, String descricao, String modoPreparo, Integer tempo, Integer porcoes, String textoIngredientes) {
        List<LinhaIngrediente> linhas = interpretarIngredientes(textoIngredientes);
        preencher(r, usuario, nome, descricao, modoPreparo, tempo, porcoes);
        validarReceita(r, linhas);
        Receita salva = receitas.save(r);
        receitaIngredientes.deleteAllByReceitaId(salva.getId());
        receitaIngredientes.flush();
        salvarIngredientes(salva, linhas);
        return salva;
    }
    @Transactional
    public void excluir(Receita r) {
        receitaIngredientes.deleteAllByReceitaId(r.getId());
        receitas.delete(r);
    }
    @Transactional(readOnly = true)
    public List<ReceitaIngrediente> ingredientesDaReceita(Long receitaId) { return receitaIngredientes.findAllByReceitaIdOrderByIdAsc(receitaId); }
    public String textoIngredientes(Receita r) {
        List<ReceitaIngrediente> itens = ingredientesDaReceita(r.getId());
        StringJoiner joiner = new StringJoiner("\n");
        for (ReceitaIngrediente item : itens) joiner.add(item.getIngrediente().getNome() + " | " + formatar(item.getQuantidade()) + " | " + item.getUnidade());
        return joiner.toString();
    }
    private void preencher(Receita r, Usuario usuario, String nome, String descricao, String modo, Integer tempo, Integer porcoes) {
        r.setUsuario(usuario); r.setNome(nome == null ? "" : nome.trim()); r.setDescricao(descricao == null ? "" : descricao.trim());
        r.setModoPreparo(modo == null ? "" : modo.trim()); r.setTempoPreparoMin(tempo); r.setPorcoes(porcoes);
    }
    private void validarReceita(Receita r, List<LinhaIngrediente> linhas) {
        if (r.getNome().isBlank()) throw new NegocioException("erro.receita.nome.vazio", "Informe o nome da receita.");
        if (r.getNome().length() > Limites.NOME_RECEITA)
            throw new NegocioException("erro.receita.nome.longo", "O nome da receita deve ter no máximo " + Limites.NOME_RECEITA + " caracteres.", Limites.NOME_RECEITA);
        if (r.getDescricao().length() > Limites.DESCRICAO_RECEITA)
            throw new NegocioException("erro.receita.descricao.longa", "A descrição deve ter no máximo " + Limites.DESCRICAO_RECEITA + " caracteres.", Limites.DESCRICAO_RECEITA);
        if (foraDoIntervalo(r.getTempoPreparoMin(), Limites.TEMPO_PREPARO_MINUTOS))
            throw new NegocioException("erro.receita.tempo", "O tempo de preparo deve ser de pelo menos 1 minuto.");
        if (foraDoIntervalo(r.getPorcoes(), Limites.PORCOES))
            throw new NegocioException("erro.receita.porcoes", "O número de porções deve ficar entre 1 e " + Limites.PORCOES + ".", Limites.PORCOES);
        if (r.getModoPreparo().isBlank()) throw new NegocioException("erro.receita.modo.vazio", "Informe o modo de preparo.");
        if (linhas.isEmpty()) throw new NegocioException("erro.receita.sem-ingredientes", "Adicione pelo menos um ingrediente.");
        Set<String> nomes = new HashSet<>();
        for (LinhaIngrediente l : linhas) if (!nomes.add(l.nome().toLowerCase(Locale.ROOT))) throw new NegocioException("erro.receita.ingrediente.repetido", "O ingrediente '"+l.nome()+"' aparece mais de uma vez. Agrupe as quantidades em uma linha.", l.nome());
    }
    private List<LinhaIngrediente> interpretarIngredientes(String texto) {
        List<LinhaIngrediente> linhas = new ArrayList<>();
        if (texto == null || texto.isBlank()) return linhas;
        int numero = 0;
        for (String linha : texto.split("\\R")) {
            numero++;
            if (linha.isBlank()) continue;
            String[] partes = linha.split("\\|", -1);
            if (partes.length != 3) throw new NegocioException("erro.receita.linha.formato", "Linha " + numero + ": use Nome do ingrediente | quantidade | unidade.", numero);
            String nome = partes[0].trim(), unidade = partes[2].trim().toLowerCase(Locale.ROOT);
            if (nome.isBlank() || unidade.isBlank()) throw new NegocioException("erro.receita.linha.vazia", "Linha " + numero + ": preencha nome, quantidade e unidade.", numero);
            Limites.ingrediente(nome, unidade);
            // Aceita vírgula, separador de milhar e frações ("1 1/2"), como o conversor de medidas.
            final int linhaAtual = numero;
            double qtd = MedidasService.numero(partes[1]).orElseThrow(() ->
                    new NegocioException("erro.receita.linha.qtd-invalida", "Linha " + linhaAtual + ": quantidade inválida.", linhaAtual));
            if (qtd > Limites.QUANTIDADE_MAXIMA) throw new NegocioException("erro.quantidade.grande", "A quantidade informada é grande demais.");
            if (!(qtd > 0)) throw new NegocioException("erro.receita.linha.qtd-positiva", "Linha " + numero + ": a quantidade deve ser maior que zero.", numero);
            linhas.add(new LinhaIngrediente(nome, qtd, unidade));
        }
        return linhas;
    }
    private void salvarIngredientes(Receita r, List<LinhaIngrediente> linhas) {
        List<ReceitaIngrediente> itens = new ArrayList<>();
        for (LinhaIngrediente linha : linhas) {
            Ingrediente ing = ingredientes.findByNomeIgnoreCase(linha.nome()).orElseGet(() -> ingredientes.save(new Ingrediente(linha.nome())));
            itens.add(new ReceitaIngrediente(r, ing, linha.quantidade(), linha.unidade()));
        }
        receitaIngredientes.saveAll(itens);
    }
    private static boolean foraDoIntervalo(Integer valor, int maximo) {
        return valor != null && (valor < 1 || valor > maximo);
    }

    /** Quantidade para o formulário de receita: sem separador de milhar e sem o arredondamento da exibição. */
    public static String formatarExato(Double valor) {
        String texto = paraCampo(valor);
        return "en".equals(idiomaAtual().getLanguage()) ? texto : texto.replace('.', ',');
    }

    public static String formatar(Double valor) {
        if (valor == null) return "0";
        if (Math.abs(valor - Math.rint(valor)) < 0.00001) return String.valueOf((long)Math.rint(valor));
        return String.format(idiomaAtual(), "%.2f", valor).replaceAll("0+$", "").replaceAll("[,.]$", "");
    }
    /**
     * Resultado de uma conversão: inteiro a partir de 100, duas casas a partir de 1 e, abaixo disso, dois algarismos
     * significativos, para que quantidades pequenas (0,005 l) não apareçam como zero.
     */
    public static String formatarMedida(double valor) {
        if (!Double.isFinite(valor)) return "";
        if (valor >= 100) return String.valueOf(Math.round(valor));
        java.math.BigDecimal numero = java.math.BigDecimal.valueOf(valor);
        numero = valor >= 1 ? numero.setScale(2, java.math.RoundingMode.HALF_UP) : numero.round(new java.math.MathContext(2));
        String texto = numero.stripTrailingZeros().toPlainString();
        return "en".equals(idiomaAtual().getLanguage()) ? texto : texto.replace('.', ',');
    }

    /** Quantidade no formato aceito por campos numéricos (ponto decimal, até quatro casas). */
    public static String paraCampo(Double valor) {
        if (valor == null || !Double.isFinite(valor)) return "";
        return java.math.BigDecimal.valueOf(valor).setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** Idioma da requisição em andamento; fora de uma requisição, português do Brasil. */
    private static Locale idiomaAtual() {
        return LocaleContextHolder.getLocaleContext() == null ? Locale.forLanguageTag("pt-BR") : LocaleContextHolder.getLocale();
    }
    private record LinhaIngrediente(String nome, double quantidade, String unidade) {}
}
