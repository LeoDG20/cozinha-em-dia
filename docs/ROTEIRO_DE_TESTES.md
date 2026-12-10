# Roteiro de testes

Este roteiro serve para conferir o sistema na mão, uma funcionalidade de cada vez, e para rodar os testes automáticos. Os resultados valem para o banco recém-criado, com os dados de demonstração.

## Antes de começar

Abra o sistema pelo `CozinhaEmDia.exe` (ou com `./mvnw spring-boot:run`) e acesse `http://localhost:8081`. Há duas contas prontas, ambas com a senha `demo123`:

| Conta | E-mail |
|---|---|
| Demonstração | `demo@cozinha.local` |
| Fulana, já amiga da conta de demonstração | `fulana@cozinha.local` |

Para usar as duas ao mesmo tempo, abra a Fulana em uma janela anônima.

A conta de demonstração começa com 16 receitas, 13 itens na despensa e uma amiga. Duas receitas já podem ser feitas: Omelete de queijo e Macarrão alho e óleo.

## 1. Conta e acesso

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 1.1 | Entrar com a conta de demonstração. | O painel abre com "Olá, Conta demonstração" e avisa que 2 receitas estão prontas. |
| 1.2 | Entrar com uma senha errada. | Aparece "E-mail ou senha inválidos." |
| 1.3 | Sem entrar, abrir `/receitas`. | O sistema leva para o login. |
| 1.4 | Em **Cadastre-se**, digitar duas senhas diferentes. | Aparece "As senhas não coincidem." |
| 1.5 | Criar conta com o e-mail `demo@cozinha.local`. | Aparece "Já existe uma conta com esse e-mail." |
| 1.6 | Criar uma conta com dados válidos. | A conta é criada, o painel abre e a pessoa já está logada. Receitas e despensa começam vazias. |
| 1.7 | Clicar em **Sair**. | O login abre com "Você saiu da sua conta." |

## 2. Receitas

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 2.1 | Em **Nova receita**, preencher nome, tempo, porções e uma etapa. No ingrediente, digitar `farna`, 200 e g. | Ao sair do campo, `farna` vira `Farinha` e a correção é indicada. |
| 2.2 | Salvar. | Aparece "Receita cadastrada com sucesso." e a página da receita abre. |
| 2.3 | Tentar salvar uma receita com o mesmo ingrediente em duas linhas. | O sistema recusa e pede para juntar as quantidades em uma linha. |
| 2.4 | Editar a receita criada, trocar o nome e salvar. | Aparece "Receita atualizada." |
| 2.5 | Na página de uma receita, usar os botões de porções. | As quantidades mudam na mesma proporção. **Voltar ao original** desfaz. |
| 2.6 | Em **Receitas**, buscar `queijo`. | Aparecem as receitas com queijo no nome, na descrição ou nos ingredientes. |
| 2.7 | Excluir a receita criada e confirmar. | Aparece "Receita excluída." e ela some da lista. |

## 3. Despensa

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 3.1 | Adicionar `Arroz`, 1, kg. | A quantidade é somada à que já existe (1000 g) e o total passa a equivaler a 2 kg. |
| 3.2 | Adicionar `Arroz`, 1, l. | O sistema recusa, porque a unidade não é compatível com a do item. |
| 3.3 | Adicionar `batta`. | O nome vira `Batata` e a mensagem avisa da correção. |
| 3.4 | Mudar a quantidade de um item e clicar em **Salvar**. | Aparece "Ingrediente atualizado." |
| 3.5 | Remover um item e confirmar. | Aparece "Ingrediente removido." |

## 4. O que dá para fazer

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 4.1 | Abrir **Omelete de queijo**. | Aparece "Você tem tudo para preparar agora." |
| 4.2 | Abrir **Frango com arroz**. | A página avisa que falta frango: a receita pede 350 g e a despensa tem 250 g, então faltam 100 g. |
| 4.3 | Em **Receitas**, filtrar por **Posso fazer agora**. | Só aparecem as receitas que a despensa cobre por inteiro. |
| 4.4 | Filtrar por **Faltam poucos itens**. | Aparecem as receitas em que a despensa cobre só parte dos ingredientes. |
| 4.5 | Abrir **Comparação detalhada**. | As receitas aparecem em três grupos (pode preparar agora, falta pouco e faltam vários ingredientes), com o que falta em cada uma. |

## 5. Lista de mercado

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 5.1 | Abrir **Mercado**. | Vêm marcadas as receitas em que falta algo, e a lista soma o que comprar de cada ingrediente. |
| 5.2 | Marcar ou desmarcar receitas e clicar em **Atualizar lista**. | A lista muda de acordo com a escolha. |
| 5.3 | Clicar em **Comprei: adicionar marcados à despensa**. | A mensagem diz quantos itens foram somados e as quantidades novas aparecem na despensa. |

## 6. Conversor de medidas

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 6.1 | Em **Despensa**, abrir **Conversor de medidas**. | Aparecem o campo de texto, as medidas caseiras e a tabela de ingredientes. |
| 6.2 | Digitar `2 xícaras de farinha`. | O resultado mostra 240 g e 480 ml, entre outras unidades. |
| 6.3 | Nos campos, converter de xícara para g sem informar o ingrediente. | O sistema pede o ingrediente. |

## 7. Amigos, compartilhamento e comentários

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 7.1 | Com a conta de demonstração, abrir **Amigos**. | Fulana está na lista. |
| 7.2 | Abrir **Omelete de queijo**, clicar em **Compartilhar**, escolher Fulana e confirmar. | Aparece "Receita compartilhada com Fulana." |
| 7.3 | Com a Fulana, abrir **Amigos** e **Receitas recebidas**. | A Omelete aparece como nova, com o nome de quem enviou. |
| 7.4 | Abrir a receita, escrever um comentário e clicar em **Comentar**. | Aparece "Comentário publicado." |
| 7.5 | Excluir o comentário. | Aparece "Comentário excluído." |
| 7.6 | Clicar em **Salvar na minha conta**. | Aparece "A receita foi salva na sua conta. Agora você pode editá-la." e a receita entra nas receitas da Fulana. |
| 7.7 | Em uma receita, abrir **Adaptar esta receita** e clicar em **Criar versão**. | Uma cópia com o novo nome é criada e o formulário de edição abre. A original não muda. |
| 7.8 | Com uma conta nova, enviar pedido de amizade para `demo@cozinha.local` e aceitar na conta de demonstração. | O envio mostra "Pedido enviado" e, depois do aceite, aparece "Agora você e ... são amigos." |

## 8. Idiomas

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 8.1 | Clicar em **EN** no topo. | Menus, botões, mensagens, unidades e as receitas de demonstração passam para o inglês. |
| 8.2 | Navegar por duas páginas e recarregar. | Continua em inglês, porque a escolha fica em um cookie. |
| 8.3 | Clicar em **PT**. | Tudo volta ao português. |

## 9. Sugestão de pratos

Precisa de internet.

| Nº | O que fazer | O que deve acontecer |
|---|---|---|
| 9.1 | Em **Despensa**, clicar em **Sugerir um prato** e depois em **Sugerir prato**. | Aparece um prato com descrição, ingredientes (na despensa ou adicionais) e modo de preparo. |
| 9.2 | Clicar em **Salvar nas minhas receitas**. | Aparece "Sugestão salva nas suas receitas." e a receita entra na lista. |
| 9.3 | Com uma conta nova, de despensa vazia, pedir uma sugestão. | O sistema pede para adicionar ingredientes antes. |

## 10. Testes automáticos

São testes de unidade com JUnit 5 e Mockito. Não usam banco nem internet e cobrem os serviços de receitas, despensa, disponibilidade, conversão de unidades, usuários e sugestão de pratos.

```powershell
.\mvnw.cmd test
```

No Linux e no macOS, `./mvnw test`. O esperado são 32 testes sem falhas (`BUILD SUCCESS`). O workflow `.github/workflows/ci.yml` roda os mesmos testes a cada envio ao GitHub.
