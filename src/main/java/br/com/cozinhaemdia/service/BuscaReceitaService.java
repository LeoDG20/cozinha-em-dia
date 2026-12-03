package br.com.cozinhaemdia.service;

import br.com.cozinhaemdia.model.EtapaReceita;
import br.com.cozinhaemdia.model.Receita;
import br.com.cozinhaemdia.model.ReceitaIngrediente;
import br.com.cozinhaemdia.service.DisponibilidadeService.AnaliseReceita;
import br.com.cozinhaemdia.service.DisponibilidadeService.StatusDisponibilidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Consulta das receitas do usuário: busca tolerante a erros de digitação, filtro por situação e passos do preparo. */
@Service
@Transactional(readOnly = true)
public class BuscaReceitaService {
    /** Receitas que atendem à consulta, total cadastrado e, quando nada é encontrado, grafias prováveis. */
    public record Resultado(List<AnaliseReceita> receitas, int total, List<String> sugestoes) {}

    /** Etapa exibida na página da receita. */
    public record Passo(int ordem, String texto, String foto) {}

    private final DisponibilidadeService disponibilidade;
    private final ReceitaService receitas;
    private final CorretorIngredientes corretor;

    @Autowired
    public BuscaReceitaService(DisponibilidadeService disponibilidade, ReceitaService receitas, CorretorIngredientes corretor) {
        this.disponibilidade = disponibilidade; this.receitas = receitas; this.corretor = corretor;
    }

    public Resultado buscar(Long usuarioId, String consulta, StatusDisponibilidade filtro) {
        List<AnaliseReceita> todas = new ArrayList<>(disponibilidade.analisar(usuarioId));
        todas.sort((a, b) -> a.getReceita().getNome().compareToIgnoreCase(b.getReceita().getNome()));
        List<AnaliseReceita> exibidas = new ArrayList<>();
        for (AnaliseReceita a : todas) {
            if (filtro != null && a.getStatus() != filtro) continue;
            if (!consulta.isEmpty() && !corresponde(consulta, a.getReceita())) continue;
            exibidas.add(a);
        }
        List<String> sugestoes = exibidas.isEmpty() && !consulta.isEmpty() ? sugestoes(consulta, todas) : List.of();
        return new Resultado(exibidas, todas.size(), sugestoes);
    }

    /** Etapas cadastradas; receitas antigas, sem etapas, têm o modo de preparo dividido em passos. */
    public List<Passo> passos(Receita receita) {
        List<Passo> passos = new ArrayList<>();
        if (!receita.getEtapas().isEmpty()) {
            for (EtapaReceita e : receita.getEtapas()) passos.add(new Passo(e.getOrdem(), e.getDescricao(), e.getImagemArquivo()));
        } else {
            int ordem = 0;
            for (String texto : PreparoService.dividirModoPreparo(receita.getModoPreparo())) passos.add(new Passo(++ordem, texto, null));
        }
        return passos;
    }

    private boolean corresponde(String consulta, Receita receita) {
        if (casa(consulta, receita.getNome())) return true;
        if (receita.getDescricao() != null && casa(consulta, receita.getDescricao())) return true;
        for (ReceitaIngrediente item : receitas.ingredientesDaReceita(receita.getId()))
            if (casa(consulta, item.getIngrediente().getNome())) return true;
        return false;
    }

    /** Procura no texto cadastrado e na tradução dele, para que a busca funcione nos dois idiomas. */
    private static boolean casa(String consulta, String texto) {
        return CorretorIngredientes.correspondeBusca(consulta, texto)
                || DicionarioConteudo.emIngles(texto).map(t -> CorretorIngredientes.correspondeBusca(consulta, t)).orElse(false);
    }

    private static String noIdioma(String texto) {
        return TradutorConteudo.emIngles() ? DicionarioConteudo.emIngles(texto).orElse(texto) : texto;
    }

    /** Nomes de receitas e de ingredientes parecidos com o termo que não trouxe resultado. */
    private List<String> sugestoes(String consulta, List<AnaliseReceita> todas) {
        List<String> candidatos = new ArrayList<>();
        for (AnaliseReceita a : todas) candidatos.add(noIdioma(a.getReceita().getNome()));
        for (String nome : corretor.nomesConhecidos()) candidatos.add(noIdioma(nome));
        List<String> sugestoes = new ArrayList<>();
        CorretorIngredientes.Correcao c = corretor.corrigir(consulta);
        if (c.alterado()) sugestoes.add(noIdioma(c.corrigido()));
        for (String nome : CorretorIngredientes.maisParecidos(consulta, candidatos, 4)) if (!sugestoes.contains(nome)) sugestoes.add(nome);
        return sugestoes.subList(0, Math.min(4, sugestoes.size()));
    }
}
