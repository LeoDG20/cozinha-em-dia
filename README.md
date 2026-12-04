# Cozinha em Dia

Aplicação web para cadastrar receitas, controlar a despensa e saber o que dá para preparar. Trabalho acadêmico feito com Java 21, Spring Boot, Spring Security, Thymeleaf e PostgreSQL.

## Equipe

| Integrante | Conta no GitHub |
|---|---|
| Leonardo De Gobbi | [LeoDG20](https://github.com/LeoDG20) |
| Matheus Molina Baretta | [matheusmolina05](https://github.com/matheusmolina05) |
| Michael Jun Ohara | [butterJun](https://github.com/butterJun) |
| Rafael Sabino Figueiredo | [rafael-blaze](https://github.com/rafael-blaze) |

## Funcionalidades

- Cadastro e login.
- Receitas com busca, filtros, foto, vídeo, etapas e ajuste de porções.
- Despensa com conversão de unidades e sugestão de pratos inéditos.
- Indicação das receitas disponíveis, parciais e indisponíveis.
- Lista de mercado e conversor de medidas.
- Amigos, compartilhamento de receitas, comentários e versões adaptadas.
- Correção de ingredientes e de textos digitados com erro.
- Interface em português e inglês.

## Como executar

### Windows

Dê dois cliques em `CozinhaEmDia.exe`. Ele instala o JDK 21 e o PostgreSQL, se necessário, cria o banco, inicia a aplicação e abre o navegador. A primeira execução precisa de internet e de permissão de administrador. Se o Windows exibir um aviso, é porque o programa não tem assinatura digital.

Com o JDK e o banco já instalados:

```powershell
.\mvnw.cmd spring-boot:run
```

### Linux e macOS

Instale o JDK 21 e o PostgreSQL 14 ou superior, crie o banco (abaixo) e execute:

```bash
./mvnw spring-boot:run
```

### Acesso

Endereço: `http://localhost:8081`

Conta de demonstração: `demo@cozinha.local`, senha `demo123`.

Para habilitar a sugestão de pratos a partir da despensa, defina a variável de ambiente `CLAUDE_API_KEY` (ou adicione `CLAUDE_API_KEY=...` em um arquivo `.env` na raiz do projeto). No GitHub Actions, o workflow em `.github/workflows/ci.yml` lê `CLAUDE_API_KEY` de **Secrets** e `CLAUDE_MODEL` de **Variables** (`Settings > Secrets and variables > Actions`).

## Banco de dados

O executável cria o banco sozinho. Para criar à mão, rode como superusuário do PostgreSQL:

```sql
CREATE USER cozinha WITH PASSWORD 'cozinha123';
CREATE DATABASE cozinha_em_dia OWNER cozinha;
```

As tabelas e os dados de exemplo são criados na primeira execução. Para usar outro banco, defina `DB_URL`, `DB_USER` e `DB_PASSWORD`. Os arquivos enviados ficam em `uploads/`.

## Testes

```powershell
.\mvnw.cmd test
```

No Linux e no macOS, use `./mvnw test`.

## Estrutura

O código segue as camadas controller, service e repository, com injeção de dependências por construtor. As transações ficam nos services.

```text
src/main/java/br/com/cozinhaemdia/
  config/       segurança, idioma e dados iniciais
  security/     autenticação
  controller/   rotas e telas
  service/      regras de negócio
  repository/   acesso ao banco
  model/        entidades
src/main/resources/   telas, estilos, scripts e traduções
src/test/java/        testes
database/             scripts SQL de referência
```

Mais detalhes em [modelagem](docs/MODELAGEM.md) e [rotas](docs/ROTAS_HTTP.md).

## Créditos das fotografias

As fotografias das receitas de demonstração são arquivos de licença livre do Wikimedia Commons. Elas não ficam no repositório: a aplicação as carrega diretamente de `commons.wikimedia.org` (endereço `Special:FilePath`) e, por isso, precisa de acesso à internet para exibi-las. Sem conexão, a receita exibe o espaço neutro no lugar da foto.

| Arquivo | Autoria | Licença |
|---|---|---|
| Omelet With Fixings.jpg | Stripey the crab | CC BY-SA 3.0 |
| Spaghetti aglio e olio KB.jpg | Bairuilong | CC BY-SA 4.0 |
| Liat Portal for Foodie Disorder - Grilled chicken with rice and vegetables.jpg | HaJunkiyada | CC BY-SA 4.0 |
| Foodiesfeed.com pouring-honey-on-pancakes-with-walnuts.jpg | Mae Mu | CC0 |
| Banana bread cut into slices.jpg | Shisma | CC BY 4.0 |
| Lentil salad (29308018298).jpg | Joey Doll | CC BY 2.0 |
| Pao de queijo brasil.jpg | Acfariac | CC BY-SA 4.0 |
| Brigadeiros.jpg | Rodrigogomesonetwo | CC BY-SA 4.0 |
| Bolo de cenoura com chocolate e granulado.jpg | Sintegrity | CC BY-SA 4.0 |
| Prato com arroz e feijão, frango grelhado, batata frita, salada e ovo frito como adicionais.jpg | Tet | CC0 |
| Lasagna 2022.jpg | Derk29 | CC BY-SA 4.0 |
| Traditional Vegetable Soup from Argentina.jpg | Horacio Cambeiro | CC BY-SA 3.0 |
| MashedPotatoes.jpg | Renee Comet (Instituto Nacional do Câncer dos EUA) | Domínio público |
| Farofa de ovo.jpg | Melsj | CC BY-SA 4.0 |
| Pudim de leite (3544235183).jpg | Marcelo Träsel | CC BY-SA 2.0 |
| Beef Stroganoff-03.jpg | V 2 | CC BY 2.0 |

As páginas de cada arquivo no Wikimedia Commons trazem o texto completo da licença e a autoria original.
