package br.com.cozinhaemdia.config;

import br.com.cozinhaemdia.service.CargaDemonstracaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Dispara a carga dos dados de demonstração quando a aplicação inicia. */
@Component
public class DataInitializer implements CommandLineRunner {
    private final CargaDemonstracaoService carga;

    @Autowired
    public DataInitializer(CargaDemonstracaoService carga) { this.carga = carga; }

    @Override
    public void run(String... args) { carga.carregar(); }
}
