package br.com.cozinhaemdia.config;

import br.com.cozinhaemdia.service.NegocioException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

/** Traduz mensagens e exceções de negócio para o idioma da requisição atual. */
@Component
public class Mensagens {
    private final MessageSource origem;

    @Autowired
    public Mensagens(MessageSource origem) { this.origem = origem; }

    /** Mensagem pelo código, no idioma atual. */
    public String get(String codigo, Object... argumentos) {
        return origem.getMessage(codigo, argumentos, LocaleContextHolder.getLocale());
    }

    /** Nome da unidade (guardada sempre em português) no idioma atual; sem tradução, devolve a própria unidade. */
    public String unidade(String unidade) {
        if (unidade == null) return "";
        return origem.getMessage(chaveUnidade(unidade), null, unidade, LocaleContextHolder.getLocale());
    }

    /** Como {@link #unidade(String)}, no plural quando a quantidade passa de um ("2 xícaras", "3 cloves"). */
    public String unidade(String unidade, Double quantidade) {
        if (unidade == null) return "";
        if (quantidade == null || quantidade <= 1.00001) return unidade(unidade);
        return plural(unidade);
    }

    /** Nome da unidade no plural; unidades sem plural próprio (g, ml) ficam iguais. */
    public String plural(String unidade) {
        if (unidade == null) return "";
        return origem.getMessage(chaveUnidade(unidade) + ".plural", null, unidade(unidade), LocaleContextHolder.getLocale());
    }

    private static String chaveUnidade(String unidade) {
        return "unidade." + java.text.Normalizer.normalize(unidade.trim().toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace(' ', '-');
    }

    /** Texto de uma exceção: traduzido quando ela traz um código, o texto original nos demais casos. */
    public String de(IllegalArgumentException ex) {
        if (ex instanceof NegocioException n)
            return origem.getMessage(n.getCodigo(), n.getArgumentos(), ex.getMessage(), LocaleContextHolder.getLocale());
        return ex.getMessage();
    }
}
