# Cozinha em Dia

Aplicação web desenvolvida como trabalho acadêmico para o cadastro de receitas, o controle da despensa e a verificação de quais pratos podem ser preparados com os ingredientes disponíveis. O sistema segue o padrão MVC, com Java, Spring Boot, Thymeleaf e PostgreSQL.

## Equipe

| Integrante | Conta no GitHub |
|---|---|
| Leonardo De Gobbi | [LeoDG20](https://github.com/LeoDG20) |
| Matheus Molina Baretta | [matheusmolina05](https://github.com/matheusmolina05) |
| Michael Jun Ohara | [butterJun](https://github.com/butterJun) |
| Rafael Sabino Figueiredo | [rafael-blaze](https://github.com/rafael-blaze) |

## Funcionalidades

- Conta de usuário: cadastro, login e logout, com páginas protegidas por Spring Security. As senhas são armazenadas com BCrypt e os formulários possuem proteção contra CSRF.
- Receitas: listagem com busca e filtros, visualização, cadastro, edição e exclusão, com tempo de preparo, porções, ingredientes, quantidades, unidades e modo de preparo em etapas.
- Imagem de capa em cada receita (arquivo ou endereço da internet). Receitas sem foto exibem um espaço neutro no lugar da capa.
- Material de aula: link de videoaula do YouTube, vídeo próprio (MP4 ou WebM, até 60 MB) e foto opcional em cada etapa do preparo.
- Correção automática de ingredientes digitados com erro (por exemplo, `farna` vira `Farinha`), no cadastro de receitas, na despensa e na busca, com sugestões de autocompletar.
- Sugestões para nomes digitados com erro (por exemplo, `xocolate` gera a pergunta "Você quis dizer: Chocolate?"). O algoritmo é local e não usa serviço externo: combina distância de edição de Damerau-Levenshtein, uma chave fonética para o português (`ch` e `x`, `ss`, `ç` e `z`, `h` mudo, `qu` e `k`, vogal final) e a comparação de trechos de três letras. Está em `service/CorretorIngredientes.java`.
- Amigos: a pessoa envia um pedido de amizade pelo e-mail de outro usuário ou manda o próprio link de convite, que pode ser copiado, enviado por outro aplicativo e renovado. Quem abre o link (mesmo depois de criar a conta) pede a amizade, e o dono do link confirma. A página mostra totais, pedidos, busca entre os amigos e pedidos aguardando resposta, e a amizade pode ser desfeita a qualquer momento.
- Compartilhamento de receitas somente entre amigos: na página da receita, uma janela de compartilhamento reúne os amigos em cartões, com busca, seleção de todos, mensagens prontas, contador de caracteres e cópia do link (que só abre para quem tem acesso). O destinatário vê o que falta na própria despensa e pode salvar uma cópia editável. O dono vê com quem a receita foi compartilhada e pode revogar o acesso.
- Comentários: quem pode ver uma receita (o dono e os amigos com quem ela foi compartilhada) pode comentá-la com sugestões. O autor do comentário e o dono da receita podem excluí-lo.
- Adaptação de receitas: o botão "Adaptar" cria uma nova versão, com nome próprio, que já traz copiados ingredientes, etapas, fotos e vídeos. A receita original não é alterada, e a versão indica de qual receita veio.
- Despensa: inclusão de ingredientes, soma de quantidades de itens já existentes (com conversão de unidades), edição da quantidade e da unidade de cada item (a quantidade é convertida quando a unidade é trocada e há equivalência), remoção e contagem de receitas que usam cada ingrediente.
- Lista de mercado: a pessoa escolhe as receitas que pretende preparar e a página mostra apenas o que falta na despensa, somado entre elas e com a indicação das receitas que usam cada item. Ao voltar do mercado, os itens marcados como comprados são somados à despensa.
- Conversor de medidas: a pessoa escreve o pedido em texto livre (por exemplo, `2 xicras de farinha em gramas`, mesmo com erros de digitação) e vê de imediato as equivalências em gramas, quilos, mililitros, litros, xícaras e colheres. Há também o formulário com unidades de origem e destino e as tabelas de referência. Para passar de peso para volume, o conversor usa a densidade aproximada do ingrediente (farinha, açúcar, leite, óleo e outros).
- Comparação: classificação das receitas em disponíveis, parciais ou indisponíveis, com a quantidade que falta de cada ingrediente.
- Receita: ajuste de porções com recálculo das quantidades, escolha da unidade em que os ingredientes são exibidos (para a receita inteira ou para cada item, com a preferência lembrada no navegador), marcação de ingredientes e impressão.
- Revisão de textos: ao escrever nome, descrição, etapas, mensagens e comentários, o sistema aponta palavras que parecem erradas e sugere a grafia correta, aplicada com um clique. A revisão é local, baseada em um vocabulário culinário e nos textos da própria aplicação, e por isso não substitui um corretor ortográfico completo.
- Internacionalização: a interface está disponível em português do Brasil (padrão) e em inglês. O seletor PT/EN fica no cabeçalho e na tela de acesso; a escolha (`?lang=pt-BR` ou `?lang=en`) é guardada em cookie e, sem ela, vale o idioma do navegador. Textos, mensagens de erro, formatos de data e unidades acompanham o idioma. Os ingredientes comuns e as receitas de demonstração também são exibidos em inglês, e ingredientes podem ser digitados em inglês. O banco guarda sempre os nomes em português. Textos escritos pelos usuários não passam por tradução automática.
- Dados de demonstração: dezesseis receitas com fotografia e uma despensa inicial, criadas na primeira execução. Receitas já existentes não são duplicadas.

A comparação considera quantidade e unidade, com conversão automática entre unidades da mesma grandeza: massa (`mg`, `g` e `kg`) e volume (`cl`, `ml`, `l`, `xícara`, `colher` e `colher de chá`). Assim, 1 `kg` na despensa atende uma receita que pede 500 `g`, e 1 `xícara` equivale a 240 `ml`. Entre massa e volume a conversão só ocorre quando o ingrediente tem densidade conhecida (por exemplo, 1 `xícara` de farinha de trigo corresponde a cerca de 120 `g`); sem ela, as quantidades são comparadas apenas na mesma grandeza. As medidas caseiras seguem o padrão brasileiro (xícara de 240 ml, colher de sopa de 15 ml e colher de chá de 5 ml) e as densidades são aproximadas, pois dependem de como o ingrediente é medido. Unidades sem equivalência fixa (`unidade` e `dente`) só são comparadas com elas mesmas. A regra está em `service/ConversorUnidades.java`.

## Tecnologias

- Java 21
- Spring Boot 3.5.7 (Spring Web, Spring Data JPA e Spring Security 6)
- Thymeleaf com a extensão de integração ao Spring Security
- Hibernate ORM e PostgreSQL (16 ou superior)
- Internacionalização com `MessageSource` do Spring (`messages.properties` e `messages_en.properties`)
- Maven Wrapper, que dispensa a instalação do Maven

## Execução local no Windows

### Execução automática (recomendada)

1. Baixe o ZIP do projeto e extraia-o, ou clone o repositório com `git clone`.
2. Na pasta raiz, execute `CozinhaEmDia.exe` com um duplo clique (o arquivo `executar.bat` faz o mesmo).
3. O programa verifica o ambiente e prepara o que for necessário:
   - instala o JDK 21, caso não esteja instalado;
   - instala o PostgreSQL 16, caso não esteja instalado, e cria o usuário e o banco de dados da aplicação;
   - inicia a aplicação com o Maven Wrapper e abre o navegador em `http://localhost:8081`.
4. Entre com a conta de demonstração ou crie uma conta própria na tela de cadastro.

Observações sobre a primeira execução:

- É necessária conexão com a internet, pois são baixados o JDK, o PostgreSQL e as dependências do Maven.
- O Windows solicitará permissão de administrador durante a instalação do JDK e do PostgreSQL.
- Quando o PostgreSQL é instalado pelo programa, o usuário administrador `postgres` recebe a senha `postgres123`. O PostgreSQL passa a funcionar como serviço do Windows, na porta 5432.
- Se o computador já tiver um PostgreSQL instalado, ele é reaproveitado. Caso a senha do usuário `postgres` não seja `postgres123`, o programa solicita a senha para criar o banco da aplicação. Se preferir, crie o banco manualmente (veja "Criação manual do banco").
- Por ser um programa sem assinatura digital, o Windows SmartScreen ou o antivírus pode exibir um aviso. O executável apenas chama o script `scripts/preparar-e-executar.ps1`, cujo código está no repositório (`scripts/lancador/Lancador.cs` e `compilar.bat` permitem recompilá-lo).
- Para apenas verificar o que está instalado, sem instalar nada, execute `CozinhaEmDia.exe -SomenteVerificar`.

Para encerrar a aplicação, use `Ctrl+C` na janela do terminal. O PostgreSQL continua em execução como serviço do Windows.

A aplicação utiliza a porta 8081. Caso esteja ocupada, altere `server.port` em `src/main/resources/application.properties`.

### Execução manual

Requisitos: JDK 21 (`java -version` deve indicar a versão 21) e PostgreSQL 14 ou superior em execução na porta 5432, com o banco criado conforme a seção "Criação manual do banco". O Maven não precisa estar instalado. Em um terminal aberto na pasta raiz do projeto:

```bash
.\mvnw.cmd spring-boot:run
```

Depois, acesse `http://localhost:8081`.

### Conta de demonstração

- E-mail: `demo@cozinha.local`
- Senha: `demo123`

Após o cadastro de uma nova conta, o usuário já é autenticado. As receitas e a despensa de demonstração pertencem apenas à conta de demonstração.

## Execução local no Linux e no macOS

O `CozinhaEmDia.exe` funciona apenas no Windows. Nos demais sistemas, a preparação é feita com os comandos abaixo, executados em um terminal. São necessários o JDK 21 e o PostgreSQL 14 ou superior; o Maven não precisa ser instalado, pois o projeto inclui o Maven Wrapper (`mvnw`).

### 1. Instalação do JDK 21 e do PostgreSQL

**Ubuntu / Debian:**

```bash
sudo apt update
sudo apt install -y openjdk-21-jdk postgresql
sudo systemctl enable --now postgresql
```

**macOS (com [Homebrew](https://brew.sh)):**

```bash
brew install openjdk@21 postgresql@16
brew services start postgresql@16
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
export PATH="$(brew --prefix postgresql@16)/bin:$PATH"
```

No macOS, as duas linhas `export` valem apenas para o terminal atual. Para torná-las permanentes, adicione-as ao arquivo `~/.zshrc`.

Confira a instalação com `java -version` (deve indicar a versão 21) e `psql --version`.

### 2. Criação do usuário e do banco da aplicação

**Ubuntu / Debian** (o superusuário do PostgreSQL é o usuário `postgres` do sistema):

```bash
sudo -u postgres psql -c "CREATE USER cozinha WITH PASSWORD 'cozinha123';"
sudo -u postgres psql -c "CREATE DATABASE cozinha_em_dia OWNER cozinha;"
```

**macOS** (o superusuário do PostgreSQL instalado pelo Homebrew é o próprio usuário logado):

```bash
psql postgres -c "CREATE USER cozinha WITH PASSWORD 'cozinha123';"
psql postgres -c "CREATE DATABASE cozinha_em_dia OWNER cozinha;"
```

Para conferir o acesso, execute `psql -h localhost -U cozinha -d cozinha_em_dia -c "SELECT 1;"` e informe a senha `cozinha123`.

### 3. Execução da aplicação

Na pasta raiz do projeto:

```bash
./mvnw spring-boot:run
```

Na primeira execução, o Maven Wrapper baixa as dependências, o que exige conexão com a internet. Quando o terminal exibir `Started CozinhaEmDiaApplication`, acesse `http://localhost:8081` e entre com a conta de demonstração. Para encerrar, use `Ctrl+C`.

Se aparecer o erro `Permission denied` ao executar o `mvnw`, conceda a permissão de execução com `chmod +x mvnw`.

## Banco de dados

O sistema utiliza PostgreSQL, com os parâmetros abaixo (valores padrão de `application.properties`):

| Parâmetro | Valor |
|---|---|
| Servidor | `localhost:5432` |
| Banco | `cozinha_em_dia` |
| Usuário | `cozinha` |
| Senha | `cozinha123` |

Esses valores podem ser substituídos pelas variáveis de ambiente `DB_URL`, `DB_USER` e `DB_PASSWORD`.

As imagens e os vídeos enviados ficam na pasta `uploads/`, ao lado da aplicação (configurável pela variável `UPLOADS_DIR`), e não são versionados. O banco guarda apenas o nome de cada arquivo.

As tabelas são criadas pelo Hibernate na inicialização (`spring.jpa.hibernate.ddl-auto=update`). Em seguida, a classe `DataInitializer` cadastra a conta de demonstração e os dados de exemplo, caso ainda não existam. Os dados ficam no próprio PostgreSQL e permanecem entre as execuções.

### Criação manual do banco

O `CozinhaEmDia.exe` cria o usuário e o banco automaticamente. Para fazê-lo à mão, execute como superusuário (no `psql` ou no pgAdmin):

```sql
CREATE USER cozinha WITH PASSWORD 'cozinha123';
CREATE DATABASE cozinha_em_dia OWNER cozinha;
```

Para apagar os dados e retornar ao estado inicial, remova e recrie o banco:

```sql
DROP DATABASE cozinha_em_dia;
CREATE DATABASE cozinha_em_dia OWNER cozinha;
```

Os arquivos `database/schema.sql` e `database/sample_data.sql` reproduzem o esquema e os dados de exemplo em SQL, apenas como referência. Eles não precisam ser executados, pois a aplicação já cria as tabelas e os dados. Se forem utilizados, devem ser executados em um banco vazio, porque os identificadores dos dados de exemplo são fixos.

### Consulta ao banco

É possível consultar as tabelas com o `psql`, o pgAdmin (instalado junto com o PostgreSQL) ou o DBeaver, usando os parâmetros da tabela anterior. Por exemplo:

```bash
psql -h localhost -U cozinha -d cozinha_em_dia -c "SELECT id, nome, email FROM usuarios;"
```

## Autenticação

A autenticação é feita com Spring Security e Thymeleaf.

- `config/SecurityConfig.java` define as rotas públicas (`/login`, `/cadastro` e arquivos estáticos), exige autenticação nas demais e configura o login por formulário, o logout (`POST /logout`) e a proteção CSRF.
- `security/CustomUserDetailsService.java` consulta o usuário pelo e-mail na tabela `usuarios`.
- `security/UsuarioAutenticado.java` representa o usuário autenticado e é recebido nos controllers por meio de `@AuthenticationPrincipal`.
- As senhas utilizam `BCryptPasswordEncoder`.
- Os formulários Thymeleaf que usam `th:action` recebem o token CSRF automaticamente. Requisições `POST` sem o token são rejeitadas com o código 403.

## Testes automatizados

No Windows:

```bash
.\mvnw.cmd test
```

No Linux e no macOS:

```bash
./mvnw test
```

Os testes verificam a troca de idioma e a paridade entre as mensagens em português e em inglês, os comentários em receitas, o envio de imagem, vídeo e fotos de etapas, o compartilhamento entre dois usuários, a adaptação de receitas, as sugestões para ingredientes digitados com erro, o fluxo de amigos e o link de convite, a lista de mercado, o conversor de medidas, a revisão de textos, a tradução do conteúdo, as regras de separação das camadas, a busca com correção de digitação, o redirecionamento de rotas protegidas, o login com BCrypt, a rejeição de senha incorreta, o cadastro, o logout, a exigência do token CSRF, a renderização das páginas autenticadas e a validade dos scripts SQL. Eles utilizam um PostgreSQL embutido e descartável, portanto não dependem de nenhuma instalação nem alteram o banco de desenvolvimento.

## Documentação

A modelagem de dados está em [`docs/MODELAGEM.md`](docs/MODELAGEM.md), com entidades, cardinalidades, regras principais e o diagrama entidade-relacionamento. As rotas estão descritas em [`docs/ROTAS_HTTP.md`](docs/ROTAS_HTTP.md).

### Arquitetura

```text
Navegador / Thymeleaf
        ↓ HTTP
   Spring Security
        ↓
     Controller      recebe a requisição e prepara a tela; só conhece Services
        ↓
      Service        regras de negócio e controle de transações
        ↓
     Repository      acesso aos dados
        ↓ JPA / Hibernate
     PostgreSQL
```

Os controladores não acessam repositórios: toda consulta ou alteração passa por uma classe de `service/`, que é quem abre a transação e fala com os repositórios. Os componentes (controladores, serviços e repositórios) são ligados por injeção de dependências do Spring: cada classe declara as dependências em um construtor anotado com `@Autowired`, sem criar objetos com `new`.

### Estrutura do código

```text
src/main/java/br/com/cozinhaemdia/
  config/       Spring Security (SecurityConfig), idioma (InternacionalizacaoConfig, Mensagens) e dados iniciais
  security/     UserDetailsService e usuário autenticado
  controller/   rotas e preparação dos dados para as telas
  model/        entidades JPA
  repository/   interfaces de persistência
  service/      regras de receita, despensa, disponibilidade, busca, mídia, medidas, correção e revisão de textos, tradução, compartilhamento e amizades
src/main/resources/
  templates/    páginas Thymeleaf
  static/css/   estilo da interface
  static/js/    formulários dinâmicos, correção e revisão ao digitar, conversão de unidades e compartilhamento
  messages.properties, messages_en.properties   textos da interface em português e em inglês
  conteudo-en.tsv, vocabulario-*.txt             tradução do conteúdo conhecido e vocabulário da revisão
  application.properties
src/test/java/  testes automatizados
database/       scripts SQL de referência
mvnw, mvnw.cmd, .mvn/   Maven Wrapper
CozinhaEmDia.exe, executar.bat   preparam o ambiente (JDK e PostgreSQL) e iniciam a aplicação
scripts/        script de preparação (PowerShell) e código do lançador
```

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

## Limitações

- O escopo não inclui geração de receitas por inteligência artificial, integração com supermercados, informações nutricionais, controle de validade, avaliações ou serviços externos.
- A interface é um protótipo funcional e não uma versão de produção.
- Uma versão de produção exigiria validações adicionais, ampliação dos testes, tratamento mais completo de erros, densidades de ingredientes mais precisas e o uso de migrações de banco (por exemplo, Flyway) no lugar de `ddl-auto=update`.
