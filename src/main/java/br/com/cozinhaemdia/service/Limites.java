package br.com.cozinhaemdia.service;

/** Limites dos valores digitados; os tamanhos de texto acompanham as colunas do banco. */
public final class Limites {
    public static final double QUANTIDADE_MAXIMA = 1_000_000_000d;
    public static final int NOME_INGREDIENTE = 100;
    public static final int UNIDADE = 20;
    public static final int NOME_RECEITA = 120;
    public static final int DESCRICAO_RECEITA = 500;
    public static final int TEMPO_PREPARO_MINUTOS = 100_000;
    public static final int PORCOES = 999;

    private Limites() {}

    /** Recusa quantidades nulas, negativas, que não são números ("NaN", "Infinity") ou grandes demais. */
    static void quantidade(Double valor) {
        if (valor == null || !(valor > 0)) throw new NegocioException("erro.quantidade.positiva", "A quantidade deve ser maior que zero.");
        if (valor > QUANTIDADE_MAXIMA) throw new NegocioException("erro.quantidade.grande", "A quantidade informada é grande demais.");
    }

    static void ingrediente(String nome, String unidade) {
        if (nome != null && nome.length() > NOME_INGREDIENTE)
            throw new NegocioException("erro.ingrediente.nome.longo", "O nome do ingrediente deve ter no máximo " + NOME_INGREDIENTE + " caracteres.", NOME_INGREDIENTE);
        if (unidade != null && unidade.length() > UNIDADE)
            throw new NegocioException("erro.unidade.longa", "A unidade deve ter no máximo " + UNIDADE + " caracteres.", UNIDADE);
    }
}
