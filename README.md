# Cozinha em Dia

Aplicação web para cadastrar receitas, controlar a despensa e descobrir quais pratos dá para preparar com o que se tem em casa. Trabalho da disciplina Tópicos em Engenharia de Software (UFSCar), desenvolvido em Java 21 com Spring Boot, seguindo o padrão MVC: páginas em Thymeleaf, controladores, classes de domínio e persistência com JPA em um banco PostgreSQL.

## Para a avaliação

| O que | Onde |
|---|---|
| Executar o sistema | [Como executar](#como-executar): dois cliques em `CozinhaEmDia.exe` (Windows) ou `./mvnw spring-boot:run` |
| Acesso com dados de teste | [Acesso](#acesso): conta `demo@cozinha.local`, senha `demo123`, com receitas, despensa e uma amiga já cadastradas |
| Roteiro de testes manuais | [docs/ROTEIRO_DE_TESTES.md](docs/ROTEIRO_DE_TESTES.md) |
| Testes automáticos | [Testes](#testes): `./mvnw test` |
| Modelagem do banco e diagrama | [docs/MODELAGEM.md](docs/MODELAGEM.md) |
| Rotas HTTP | [docs/ROTAS_HTTP.md](docs/ROTAS_HTTP.md) |
| Arquitetura MVC | [Arquitetura (MVC)](#arquitetura-mvc) |
| Idiomas | Português e inglês, com troca pelos botões **PT** e **EN** no topo das páginas |

## Equipe

| Integrante | Conta no GitHub |
|---|---|
| Leonardo De Gobbi | [LeoDG20](https://github.com/LeoDG20) |
| Matheus Molina Baretta | [matheusmolina05](https://github.com/matheusmolina05) |
| Michael Jun Ohara | [butterJun](https://github.com/butterJun) |
| Rafael Sabino Figueiredo | [rafael-blaze](https://github.com/rafael-blaze) |

## Funcionalidades

Principais:

- **Conta de usuário:** cadastro, login e logout, com senha criptografada (BCrypt) e páginas protegidas pelo Spring Security.
- **Receitas:** cadastro, edição, exclusão e busca, com ingredientes, quantidades, modo de preparo em etapas, foto, vídeo e ajuste de porções.
- **Despensa:** registro dos ingredientes que a pessoa tem em casa, com soma de quantidades e conversão de unidades (por exemplo, 1 kg atende uma receita que pede 500 g).
- **O que dá para fazer:** cada receita é classificada como disponível, parcial ou indisponível, mostrando o que falta de cada ingrediente.

Complementares:

- Sugestão de pratos inéditos a partir da despensa, com opção de salvar nas receitas.
- Lista de mercado com o que falta para as receitas escolhidas.
- Conversor de medidas caseiras (xícaras, colheres, gramas e mililitros).
- Amigos, compartilhamento de receitas, comentários e versões adaptadas de uma receita.
- Correção de ingredientes digitados com erro (por exemplo, `farna` vira `Farinha`).
- Interface em português e inglês.

## Como executar

### Windows

1. Baixe o projeto (botão **Code → Download ZIP**) e extraia a pasta.
2. Dê dois cliques em `CozinhaEmDia.exe`. Ele instala o JDK 21 e o PostgreSQL, se ainda não existirem, cria o banco, inicia a aplicação e abre o navegador.
3. Na primeira vez, o processo leva alguns minutos e precisa de internet e de permissão de administrador.

Observações:

- Como o programa não tem assinatura digital, o Windows pode exibir o aviso "O Windows protegeu o computador". Clique em **Mais informações** e depois em **Executar assim mesmo**. O `executar.bat` faz o mesmo que o `.exe`.
- Se o Firewall do Windows perguntar sobre o acesso à rede, pode clicar em **Cancelar**. O site funciona normalmente em `localhost`.
- Para encerrar, feche a janela do terminal ou use `Ctrl+C`. Nas próximas execuções nada é instalado de novo, e o site abre em menos de um minuto.

Quem já tem o JDK 21 e o banco configurados pode rodar direto pelo terminal:

```powershell
.\mvnw.cmd spring-boot:run
```

### Linux e macOS

Instale o JDK 21 e o PostgreSQL 14 ou superior. No Ubuntu/Debian:

```bash
sudo apt install -y openjdk-21-jdk postgresql
sudo -u postgres psql -c "CREATE USER cozinha WITH PASSWORD 'cozinha123';"
sudo -u postgres psql -c "CREATE DATABASE cozinha_em_dia OWNER cozinha;"
./mvnw spring-boot:run
```

No macOS, o PostgreSQL pode ser instalado com `brew install postgresql@16`, e os comandos `CREATE` são executados com `psql postgres -c "..."`.

### Acesso

Quando o terminal mostrar `Started CozinhaEmDiaApplication`, abra `http://localhost:8081` e entre com a conta de demonstração:

- E-mail: `demo@cozinha.local`
- Senha: `demo123`

Para testar o compartilhamento de receitas, há uma segunda conta, já amiga da primeira, com a mesma senha: `fulana@cozinha.local`. Abra-a em uma janela anônima.

Também é possível criar uma conta nova na tela de cadastro.

A sugestão de pratos a partir da despensa funciona automaticamente após o clone por meio do proxy configurado em `application.properties` (cujo código está em `proxy/cloudflare-worker/`). Caso queira usar uma chave própria diretamente, copie `.env.example` para `.env` e preencha `CLAUDE_API_KEY` (ou defina a variável de ambiente). No GitHub Actions, o workflow em `.github/workflows/ci.yml` lê `CLAUDE_API_KEY` de **Secrets** e `CLAUDE_MODEL` de **Variables** (`Settings > Secrets and variables > Actions`).

## Banco de dados

A aplicação usa PostgreSQL com os valores abaixo, que podem ser trocados pelas variáveis de ambiente `DB_URL`, `DB_USER` e `DB_PASSWORD`:

| Parâmetro | Valor |
|---|---|
| Servidor | `localhost:5432` |
| Banco | `cozinha_em_dia` |
| Usuário | `cozinha` |
| Senha | `cozinha123` |

As tabelas são criadas pelo Hibernate na primeira execução, junto com a conta e as receitas de demonstração. As fotos e os vídeos enviados ficam na pasta `uploads/`. O modelo de dados e o diagrama entidade-relacionamento estão em [docs/MODELAGEM.md](docs/MODELAGEM.md).

## Arquitetura (MVC)

| Camada | Pasta | Papel |
|---|---|---|
| **View** | `src/main/resources/templates/` | Páginas Thymeleaf que o usuário vê |
| **Controller** | `controller/` | Recebe as requisições, chama os serviços e escolhe a página |
| **Model** | `model/` | Entidades JPA (Usuário, Receita, Ingrediente, Despensa etc.) |
| Service | `service/` | Regras de negócio e transações |
| Repository | `repository/` | Acesso ao banco com Spring Data JPA |

Os controladores não acessam o banco diretamente: tudo passa por um service, que usa os repositories. As dependências são injetadas pelo construtor.

```text
src/main/java/br/com/cozinhaemdia/
  config/       segurança, idioma e dados iniciais
  security/     autenticação
  controller/   rotas e telas
  service/      regras de negócio
  repository/   acesso ao banco
  model/        entidades
src/test/java/  testes
database/       scripts SQL de referência
docs/           modelagem, rotas HTTP e roteiro de testes
```

As rotas do sistema estão descritas em [docs/ROTAS_HTTP.md](docs/ROTAS_HTTP.md).

## Testes

Os testes unitários usam JUnit 5 e Mockito e não precisam de banco de dados. Eles cobrem os serviços principais:

| Teste | O que verifica |
|---|---|
| `ReceitaServiceTest` | Criação de receitas e recusa de ingredientes inválidos |
| `DespensaServiceTest` | Soma de quantidades com conversão, unidades incompatíveis e acesso só aos itens do próprio usuário |
| `DisponibilidadeServiceTest` | Classificação das receitas e cálculo do que falta |
| `ConversorUnidadesTest` | Conversões de massa e volume e uso da densidade dos ingredientes |
| `UsuarioServiceTest` | Cadastro com e-mail normalizado, senha criptografada e recusa de e-mail repetido |
| `SugestaoPratoServiceTest` | Sugestão de pratos inéditos, economia via cache/cooldown, conversão de unidades e proteção contra repetição |
| `SugestaoPratoControllerTest` | Status HTTP de erro, salvamento da sugestão e paridade de traduções PT/EN |

Para rodar:

```powershell
.\mvnw.cmd test
```

No Linux e no macOS, use `./mvnw test`.

Para conferir o sistema manualmente, funcionalidade por funcionalidade, siga o [roteiro de testes](docs/ROTEIRO_DE_TESTES.md).

## Créditos das fotografias

As fotos das receitas de demonstração vêm do Wikimedia Commons, com licenças livres, e são carregadas pela internet (sem conexão, a receita aparece sem foto).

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
