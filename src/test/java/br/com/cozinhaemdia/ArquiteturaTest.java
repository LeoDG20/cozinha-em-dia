package br.com.cozinhaemdia;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras de camadas do projeto: controladores só conhecem serviços, serviços controlam transações e tudo é injetado. */
class ArquiteturaTest {
    private static final String RAIZ = "br.com.cozinhaemdia";

    private static List<Class<?>> componentes(String pacote) throws ClassNotFoundException {
        ClassPathScanningCandidateComponentProvider busca = new ClassPathScanningCandidateComponentProvider(false);
        busca.addIncludeFilter(new AnnotationTypeFilter(Component.class));
        busca.addIncludeFilter(new AnnotationTypeFilter(org.springframework.web.bind.annotation.ControllerAdvice.class));
        List<Class<?>> classes = new ArrayList<>();
        for (var definicao : busca.findCandidateComponents(pacote)) classes.add(Class.forName(definicao.getBeanClassName()));
        return classes;
    }

    private static boolean usaRepositorio(Class<?> classe) {
        for (Field campo : classe.getDeclaredFields())
            if (campo.getType().getPackageName().equals(RAIZ + ".repository")) return true;
        return false;
    }

    @Test
    void controladoresNaoAcessamRepositorios() throws Exception {
        List<Class<?>> controladores = componentes(RAIZ + ".controller");
        assertTrue(controladores.size() >= 10, "esperava encontrar os controladores");
        for (Class<?> c : controladores) {
            assertTrue(!usaRepositorio(c), c.getSimpleName() + " acessa um repositório direto; use um serviço");
            for (Constructor<?> construtor : c.getDeclaredConstructors())
                for (Class<?> tipo : construtor.getParameterTypes())
                    assertTrue(!tipo.getPackageName().equals(RAIZ + ".repository"), c.getSimpleName() + " recebe um repositório");
        }
    }

    @Test
    void apenasServicosAcessamRepositorios() throws Exception {
        for (Class<?> c : componentes(RAIZ))
            if (usaRepositorio(c))
                assertTrue(c.getPackageName().equals(RAIZ + ".service"), c.getName() + " usa repositório fora da camada de serviço");
    }

    @Test
    void servicosQueAcessamOBancoControlamATransacao() throws Exception {
        for (Class<?> c : componentes(RAIZ + ".service")) {
            if (!usaRepositorio(c) || c.isAnnotationPresent(Transactional.class)) continue;
            for (Method m : c.getDeclaredMethods())
                if (java.lang.reflect.Modifier.isPublic(m.getModifiers()) && !m.isSynthetic())
                    assertTrue(m.isAnnotationPresent(Transactional.class), c.getSimpleName() + "." + m.getName() + " acessa o banco sem transação");
        }
    }

    @Test
    void dependenciasSaoInjetadasPeloConstrutorAnotado() throws Exception {
        for (Class<?> c : componentes(RAIZ)) {
            if (c.getPackageName().startsWith(RAIZ + ".repository")) continue;
            Constructor<?>[] construtores = c.getDeclaredConstructors();
            boolean temDependencias = java.util.Arrays.stream(construtores).anyMatch(k -> k.getParameterCount() > 0);
            if (!temDependencias || c.isMemberClass()) continue;
            assertTrue(java.util.Arrays.stream(construtores).anyMatch(k -> k.isAnnotationPresent(Autowired.class)),
                    c.getSimpleName() + " tem dependências sem @Autowired");
        }
    }
}
