(function () {
  'use strict';

  // Textos da interface vindos do servidor (window.TEXTOS), já no idioma escolhido; {0}, {1}... recebem os argumentos.
  function traduzir(chave) {
    var modelo = (window.TEXTOS && window.TEXTOS[chave]) || '';
    var args = Array.prototype.slice.call(arguments, 1);
    return modelo.replace(/\{(\d+)\}/g, function (_, i) { return args[i] === undefined ? '' : args[i]; });
  }

  function normalizar(texto) {
    return (texto || '').toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/\s+/g, ' ').trim();
  }

  // Destaca no menu a página atual.
  var caminho = location.pathname.replace(/\/$/, '') || '/';
  document.querySelectorAll('.main-nav a').forEach(function (a) {
    var alvo = (a.getAttribute('href') || '').replace(/\/$/, '') || '/';
    if (alvo === caminho || (alvo !== '/' && caminho.indexOf(alvo + '/') === 0)) a.classList.add('active');
    else if (a.getAttribute('data-tambem') && caminho.indexOf(a.getAttribute('data-tambem')) === 0) a.classList.add('active');
  });

  // Confirmação antes de ações destrutivas.
  document.addEventListener('submit', function (e) {
    var msg = e.target.getAttribute('data-confirmar');
    if (msg && !window.confirm(msg)) e.preventDefault();
  });

  // Ampliação das fotos das etapas.
  var caixa = document.createElement('div');
  caixa.className = 'lightbox';
  caixa.innerHTML = '<img alt="">';
  document.body.appendChild(caixa);
  caixa.addEventListener('click', function () { caixa.classList.remove('aberto'); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') caixa.classList.remove('aberto'); });
  document.querySelectorAll('img[data-ampliar]').forEach(function (img) {
    img.addEventListener('click', function () {
      caixa.querySelector('img').src = img.src;
      caixa.classList.add('aberto');
    });
  });

  // Prévia de arquivos escolhidos e verificação do tamanho.
  document.addEventListener('change', function (e) {
    var campo = e.target;
    if (!campo.matches || !campo.matches('input[type=file]')) return;
    var f = campo.files && campo.files[0];
    if (campo.hasAttribute('data-limite') && f) {
      var limite = parseInt(campo.getAttribute('data-limite'), 10);
      if (f.size > limite) {
        window.alert(traduzir('arquivoGrande', f.name, Math.round(limite / 1048576)));
        campo.value = '';
        return;
      }
    }
    var alvo = document.getElementById(campo.getAttribute('data-previa') || '');
    if (alvo && f && f.type.indexOf('image/') === 0) { alvo.src = URL.createObjectURL(f); alvo.hidden = false; }
  });

  // Linhas dinâmicas do formulário de receita.
  var contador = Date.now();
  function numerar(lista) {
    lista.querySelectorAll('.num').forEach(function (n, i) { n.textContent = i + 1; });
  }
  document.addEventListener('click', function (e) {
    var add = e.target.closest && e.target.closest('[data-adicionar]');
    if (add) {
      var lista = document.getElementById(add.getAttribute('data-lista'));
      var modelo = document.getElementById(add.getAttribute('data-modelo'));
      if (!lista || !modelo) return;
      var envoltorio = document.createElement('div');
      envoltorio.innerHTML = modelo.innerHTML.replace(/__CHAVE__/g, String(++contador)).trim();
      var linha = envoltorio.firstElementChild;
      lista.appendChild(linha);
      numerar(lista);
      var primeiro = linha.querySelector('input[type=text],textarea');
      if (primeiro) primeiro.focus();
      ligarVerificacao(linha);
      return;
    }
    var rem = e.target.closest && e.target.closest('[data-remover-linha]');
    if (rem) {
      var alvo = rem.closest('[data-linha]');
      var pai = alvo.parentElement;
      if (pai.querySelectorAll('[data-linha]').length > 1) { pai.removeChild(alvo); numerar(pai); }
      else { alvo.querySelectorAll('input[type=text],input[type=number],textarea').forEach(function (c) { c.value = ''; }); }
      return;
    }
    var tirar = e.target.closest && e.target.closest('[data-tirar-foto]');
    if (tirar) {
      var bloco = tirar.closest('[data-linha]');
      var atual = bloco.querySelector('input[type=hidden][name^=etapaFotoAtual_]');
      if (atual) atual.value = '';
      var miniatura = bloco.querySelector('img');
      if (miniatura) miniatura.hidden = true;
      tirar.hidden = true;
    }
  });

  // Verificação do nome do ingrediente: corrige erros evidentes e oferece alternativas quando há dúvida.
  function limparSugestoes(campo) {
    var pai = campo.parentElement;
    pai.querySelectorAll('.dica-correcao, .sugestoes-digitacao').forEach(function (n) { n.remove(); });
  }
  function mostrarAlternativas(campo, rotulo, nomes, original) {
    var area = document.createElement('div');
    area.className = 'sugestoes-digitacao';
    var texto = document.createElement('span');
    texto.textContent = rotulo;
    area.appendChild(texto);
    nomes.forEach(function (nome) {
      var b = document.createElement('button');
      b.type = 'button';
      b.textContent = nome;
      b.addEventListener('click', function () {
        campo.value = nome;
        limparSugestoes(campo);
        var dica = document.createElement('span');
        dica.className = 'dica-correcao';
        dica.textContent = traduzir('usando', nome);
        campo.parentElement.appendChild(dica);
        campo.dispatchEvent(new Event('change', { bubbles: true }));
      });
      area.appendChild(b);
    });
    if (original) {
      var manter = document.createElement('button');
      manter.type = 'button';
      manter.className = 'manter';
      manter.textContent = traduzir('manter', original);
      manter.addEventListener('click', function () { limparSugestoes(campo); });
      area.appendChild(manter);
    }
    campo.parentElement.appendChild(area);
  }
  function ligarVerificacao(raiz) {
    raiz.querySelectorAll('input.js-ingrediente').forEach(function (campo) {
      if (campo.getAttribute('data-ligado')) return;
      campo.setAttribute('data-ligado', '1');
      campo.addEventListener('input', function () { limparSugestoes(campo); });
      campo.addEventListener('blur', function () {
        var valor = campo.value.trim();
        if (valor.length < 2) return;
        fetch('/api/ingredientes/verificar?nome=' + encodeURIComponent(valor), { headers: { 'Accept': 'application/json' }, credentials: 'same-origin' })
          .then(function (r) { return r.ok ? r.json() : null; })
          .then(function (v) {
            if (!v || campo.value.trim() !== valor) return;
            limparSugestoes(campo);
            if (v.conhecido) { if (v.corrigido && v.corrigido !== valor) campo.value = v.corrigido; return; }
            if (v.alterado) {
              campo.value = v.corrigido;
              var dica = document.createElement('span');
              dica.className = 'dica-correcao';
              dica.textContent = traduzir('corrigido', v.original, v.corrigido);
              campo.parentElement.appendChild(dica);
              var outras = (v.sugestoes || []).filter(function (n) { return n !== v.corrigido; });
              if (outras.length) mostrarAlternativas(campo, traduzir('ouEntao'), outras, null);
            } else if (v.sugestoes && v.sugestoes.length) {
              mostrarAlternativas(campo, traduzir('quisDizer'), v.sugestoes, v.original);
            }
          })
          .catch(function () { /* a correção também é feita no servidor ao salvar */ });
      });
    });
  }
  ligarVerificacao(document);

  // Filtro de linhas de uma tabela pelo texto digitado (sem acentos).
  document.querySelectorAll('input[data-filtrar]').forEach(function (campo) {
    var linhas = document.querySelectorAll(campo.getAttribute('data-filtrar'));
    var aviso = document.getElementById(campo.getAttribute('data-sem-resultado') || '');
    campo.addEventListener('input', function () {
      var termo = normalizar(campo.value), visiveis = 0;
      linhas.forEach(function (l) {
        var mostrar = !termo || normalizar(l.getAttribute('data-texto') || l.textContent).indexOf(termo) >= 0;
        l.hidden = !mostrar;
        if (mostrar) visiveis++;
      });
      if (aviso) aviso.hidden = visiveis > 0;
    });
  });

  // Ajuste de porções e de unidades na página da receita.
  document.querySelectorAll('[data-escala]').forEach(function (caixaEscala) {
    var base = parseFloat(caixaEscala.getAttribute('data-base')) || 1;
    var atual = base;
    var saida = caixaEscala.querySelector('output');
    var idioma = document.documentElement.lang || 'pt-BR';
    var inteiro = new Intl.NumberFormat(idioma, { maximumFractionDigits: 0 });
    var decimal = new Intl.NumberFormat(idioma, { maximumFractionDigits: 2 });
    var pequeno = new Intl.NumberFormat(idioma, { maximumSignificantDigits: 2 });
    var CASEIRAS = ['xícara', 'colher', 'colher de chá'];
    var FRACOES = [[0, ''], [0.25, '¼'], [1 / 3, '⅓'], [0.5, '½'], [2 / 3, '⅔'], [0.75, '¾'], [1, '']];
    // Xícaras e colheres aparecem em frações quando a diferença é pequena; o resto, em decimais que não zeram.
    function escrever(valor, unidade) {
      if (valor >= 100) return inteiro.format(valor);
      if (CASEIRAS.indexOf(unidade) >= 0 && valor >= 0.2) {
        var todo = Math.floor(valor), resto = valor - todo;
        var perto = FRACOES.reduce(function (a, b) { return Math.abs(b[0] - resto) < Math.abs(a[0] - resto) ? b : a; });
        var aproximado = todo + perto[0];
        if (aproximado > 0 && Math.abs(aproximado - valor) / valor <= 0.05) {
          if (perto[0] === 1) todo += 1;
          return (todo ? inteiro.format(todo) : '') + perto[1];
        }
      }
      return valor >= 1 ? decimal.format(valor) : pequeno.format(valor);
    }
    function desenhar() {
      if (saida) saida.textContent = atual;
      caixaEscala.querySelectorAll('[data-qtd]').forEach(function (el) {
        var linha = el.parentElement;
        var escolha = linha.querySelector('.un-escolha');
        var opcao = escolha ? escolha.options[escolha.selectedIndex] : null;
        var quantidade = parseFloat(el.getAttribute('data-qtd')) * atual / base;
        var valor = quantidade * (opcao ? parseFloat(opcao.getAttribute('data-fator')) : 1);
        el.textContent = escrever(valor, opcao ? opcao.getAttribute('data-unidade') : '');
        // Cada opção tem o próprio singular ou plural, conforme o valor que a quantidade teria nela.
        var textos = escolha ? Array.prototype.slice.call(escolha.options) : linha.querySelectorAll('.un');
        Array.prototype.forEach.call(textos, function (o) {
          var nela = quantidade * (parseFloat(o.getAttribute('data-fator')) || 1);
          o.textContent = o.getAttribute(nela > 1.00001 ? 'data-plural' : 'data-singular');
        });
      });
      var original = caixaEscala.querySelector('[data-original]');
      if (original) original.hidden = atual === base;
    }
    function escolherUnidade(unidade) {
      caixaEscala.querySelectorAll('.un-escolha').forEach(function (escolha) {
        var tem = Array.prototype.some.call(escolha.options, function (o) { return o.value === unidade; });
        escolha.value = tem ? unidade : escolha.options[0].value;
      });
      caixaEscala.querySelectorAll('[data-unidade-geral] .chip').forEach(function (chip) {
        chip.classList.toggle('ativo', chip.getAttribute('data-un') === unidade);
      });
      desenhar();
    }
    caixaEscala.querySelectorAll('[data-unidade-geral] .chip').forEach(function (chip) {
      chip.addEventListener('click', function () {
        var unidade = chip.getAttribute('data-un');
        try { localStorage.setItem('unidadePreferida', unidade); } catch (e) { /* preferência opcional */ }
        escolherUnidade(unidade);
      });
    });
    caixaEscala.querySelectorAll('.un-escolha').forEach(function (escolha) { escolha.addEventListener('change', desenhar); });
    try {
      var preferida = localStorage.getItem('unidadePreferida');
      if (preferida) escolherUnidade(preferida);
    } catch (e) { /* sem armazenamento local, fica na unidade original */ }
    caixaEscala.querySelectorAll('[data-passo]').forEach(function (b) {
      b.addEventListener('click', function () {
        atual = Math.min(999, Math.max(1, atual + parseInt(b.getAttribute('data-passo'), 10)));
        desenhar();
      });
    });
    var voltar = caixaEscala.querySelector('[data-original]');
    if (voltar) voltar.addEventListener('click', function () { atual = base; desenhar(); });
  });

  // Revisão de textos: aponta palavras que parecem erradas abaixo do campo; um clique troca pela sugestão.
  var ignoradas = {};
  var esperas = new WeakMap();
  function painelDeRevisao(campo) {
    var proximo = campo.nextElementSibling;
    if (proximo && proximo.classList.contains('revisao')) return proximo;
    var painel = document.createElement('div');
    painel.className = 'revisao';
    painel.setAttribute('aria-live', 'polite');
    campo.insertAdjacentElement('afterend', painel);
    return painel;
  }
  function trocarPalavra(campo, errada, certa) {
    var padrao = new RegExp('(^|[^\\p{L}])' + errada + '(?![\\p{L}])', 'u');
    campo.value = campo.value.replace(padrao, function (_, antes) { return antes + certa; });
  }
  function revisar(campo) {
    var texto = campo.value;
    var painel = painelDeRevisao(campo);
    if (texto.trim().length < 4) { painel.textContent = ''; return; }
    fetch('/api/texto/revisar', {
      method: 'POST', credentials: 'same-origin',
      headers: { 'Accept': 'application/json', 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8', 'X-CSRF-TOKEN': (window.TEXTOS || {}).csrf || '' },
      body: 'texto=' + encodeURIComponent(texto)
    })
      .then(function (r) { return r.ok ? r.json() : []; })
      .then(function (achados) {
        if (campo.value !== texto) return;
        painel.textContent = '';
        achados = achados.filter(function (a) { return !ignoradas[a.palavra.toLowerCase()]; });
        if (!achados.length) return;
        var titulo = document.createElement('span');
        titulo.className = 'revisao-titulo';
        titulo.textContent = traduzir('revisao');
        painel.appendChild(titulo);
        achados.forEach(function (achado) {
          var grupo = document.createElement('span');
          grupo.className = 'revisao-item';
          var errada = document.createElement('s');
          errada.textContent = achado.palavra;
          grupo.appendChild(errada);
          achado.sugestoes.forEach(function (sugestao) {
            var botao = document.createElement('button');
            botao.type = 'button';
            botao.className = 'chip';
            botao.textContent = sugestao;
            botao.addEventListener('click', function () {
              trocarPalavra(campo, achado.palavra, sugestao);
              revisar(campo);
            });
            grupo.appendChild(botao);
          });
          var ignorar = document.createElement('button');
          ignorar.type = 'button';
          ignorar.className = 'link-botao';
          ignorar.textContent = traduzir('ignorar');
          ignorar.addEventListener('click', function () {
            ignoradas[achado.palavra.toLowerCase()] = true;
            grupo.remove();
            if (!painel.querySelector('.revisao-item')) painel.textContent = '';
          });
          grupo.appendChild(ignorar);
          painel.appendChild(grupo);
        });
      })
      .catch(function () { /* a revisão é um auxílio; sem ela o formulário funciona normalmente */ });
  }
  document.addEventListener('input', function (e) {
    var campo = e.target;
    if (!campo.matches || !campo.matches('[data-revisar]')) return;
    clearTimeout(esperas.get(campo));
    esperas.set(campo, setTimeout(function () { revisar(campo); }, 700));
  });

  // Diálogos: abrir pelo botão, fechar pelo "x" ou clicando fora.
  document.addEventListener('click', function (e) {
    var abrir = e.target.closest && e.target.closest('[data-abrir]');
    if (abrir) {
      var alvo = document.querySelector(abrir.getAttribute('data-abrir'));
      if (alvo && alvo.showModal) alvo.showModal();
      return;
    }
    var dialogo = e.target.closest && e.target.closest('dialog');
    if (!dialogo) return;
    if (e.target.closest('[data-fechar]')) { dialogo.close(); return; }
    if (e.target === dialogo) {
      var r = dialogo.getBoundingClientRect();
      if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) dialogo.close();
    }
  });

  // Compartilhamento: contagem de amigos marcados, selecionar todos, frases prontas e limite da mensagem.
  document.querySelectorAll('form[data-compartilhar]').forEach(function (form) {
    var botao = form.querySelector('button[type="submit"]');
    var rotulo = form.querySelector('.rotulo-envio');
    var original = rotulo.textContent;
    var mensagem = form.querySelector('textarea[name="mensagem"]');
    var contador = form.querySelector('.contador-letras');
    function atualizar() {
      var marcados = form.querySelectorAll('input[name="amigo"]:checked').length;
      botao.disabled = marcados === 0;
      rotulo.textContent = marcados ? traduzir('compartilharCom', marcados) : original;
      contador.textContent = mensagem.value.length + '/' + mensagem.maxLength;
    }
    form.addEventListener('keydown', function (e) {
      if (e.key === 'Enter' && e.target.type === 'search') e.preventDefault();
    });
    form.addEventListener('change', atualizar);
    form.addEventListener('input', atualizar);
    form.addEventListener('click', function (e) {
      if (e.target.closest('[data-selecionar-todos]')) {
        var visiveis = Array.prototype.filter.call(form.querySelectorAll('.amigo-escolha'), function (c) { return !c.hidden; })
          .map(function (c) { return c.querySelector('input'); });
        var marcar = visiveis.some(function (c) { return !c.checked; });
        visiveis.forEach(function (c) { c.checked = marcar; });
        atualizar();
      }
      var frase = e.target.closest('[data-frase]');
      if (frase) {
        mensagem.value = (mensagem.value ? mensagem.value.trim() + ' ' : '') + frase.textContent.trim();
        mensagem.value = mensagem.value.slice(0, mensagem.maxLength);
        mensagem.dispatchEvent(new Event('input', { bubbles: true }));
      }
    });
    atualizar();
  });

  // Links de convite e de receita: endereço completo, copiar e enviar por outro aplicativo.
  document.querySelectorAll('[data-copiar-valor]').forEach(function (botao) {
    var campo = document.querySelector(botao.getAttribute('data-copiar-valor'));
    if (!campo) return;
    campo.value = new URL(campo.value, window.location.href).href;
    var original = botao.textContent;
    botao.addEventListener('click', function () {
      function pronto() {
        botao.textContent = traduzir('linkCopiado');
        setTimeout(function () { botao.textContent = original; }, 2000);
      }
      campo.select();
      if (navigator.clipboard) navigator.clipboard.writeText(campo.value).then(pronto);
      else if (document.execCommand('copy')) pronto();
    });
  });
  document.querySelectorAll('[data-enviar-link]').forEach(function (botao) {
    if (!navigator.share) return;
    botao.hidden = false;
    botao.addEventListener('click', function () {
      var campo = document.querySelector(botao.getAttribute('data-enviar-link'));
      navigator.share({ title: botao.getAttribute('data-titulo'), url: new URL(campo.value, window.location.href).href })
        .catch(function () { /* a pessoa fechou a janela de envio */ });
    });
  });

  // Despensa: ao trocar a unidade de um item, converte a quantidade quando existe equivalência.
  // A conta parte sempre do último valor informado, para que várias trocas seguidas não acumulem arredondamentos.
  document.querySelectorAll('select.converte-quantidade').forEach(function (escolha) {
    var campo = escolha.form.querySelector('input[name=quantidade]');
    if (!campo) return;
    var base = { quantidade: parseFloat(campo.value), opcao: escolha.options[escolha.selectedIndex] };
    var aviso = null;
    function avisar(texto) {
      if (aviso) { aviso.remove(); aviso = null; }
      if (!texto) return;
      aviso = document.createElement('small');
      aviso.className = 'aviso-unidade';
      aviso.setAttribute('role', 'status');
      aviso.textContent = texto;
      escolha.form.appendChild(aviso);
    }
    campo.addEventListener('input', function () {
      base = { quantidade: parseFloat(campo.value), opcao: escolha.options[escolha.selectedIndex] };
      avisar('');
    });
    escolha.addEventListener('change', function () {
      var nova = escolha.options[escolha.selectedIndex];
      // Os fatores são relativos à unidade gravada; a razão entre dois deles converte de uma unidade para a outra.
      var de = parseFloat(base.opcao.getAttribute('data-fator')), para = parseFloat(nova.getAttribute('data-fator'));
      if (nova === base.opcao) { campo.value = base.quantidade || ''; avisar(''); }
      else if (de > 0 && para > 0 && base.quantidade > 0) {
        campo.value = Math.max(0.0001, Number((base.quantidade * para / de).toFixed(4)));
        avisar('');
      } else { campo.value = ''; avisar(traduzir('novaQuantidade')); }
    });
  });

  // Conversor por frase: o resultado aparece enquanto a pessoa digita.
  document.querySelectorAll('[data-conversor-rapido]').forEach(function (caixa) {
    var campo = caixa.querySelector('input');
    var area = caixa.querySelector('.conversao-viva');
    var espera, ultima = '';
    function consultar() {
      var frase = campo.value.trim();
      ultima = frase;
      if (!frase) { area.hidden = true; return; }
      fetch('/api/medidas?frase=' + encodeURIComponent(frase), { headers: { 'Accept': 'application/json' }, credentials: 'same-origin' })
        .then(function (r) { return r.ok ? r.json() : null; })
        .then(function (d) {
          if (!d || frase !== ultima) return;
          area.hidden = false;
          area.querySelector('.entendido').textContent = d.entendido || '';
          area.querySelector('.aviso').textContent = d.aviso || '';
          var grade = area.querySelector('.equivalencias');
          grade.textContent = '';
          d.linhas.forEach(function (l) {
            var cartao = document.createElement('div');
            cartao.className = 'equivalencia' + (l.destaque ? ' destaque' : '');
            var numero = document.createElement('b');
            numero.textContent = l.quantidade;
            var nome = document.createElement('span');
            nome.textContent = l.rotulo;
            cartao.appendChild(numero);
            cartao.appendChild(nome);
            grade.appendChild(cartao);
          });
        })
        .catch(function () { area.hidden = true; });
    }
    campo.addEventListener('input', function () { clearTimeout(espera); espera = setTimeout(consultar, 250); });
    caixa.querySelectorAll('.exemplos .chip').forEach(function (chip) {
      chip.addEventListener('click', function () { campo.value = chip.textContent; consultar(); });
    });
  });

  // Copiar a lista de compras e imprimir.
  document.addEventListener('click', function (e) {
    var copiar = e.target.closest && e.target.closest('[data-copiar]');
    if (copiar) {
      var itens = document.querySelectorAll(copiar.getAttribute('data-copiar') + ' li');
      var texto = Array.prototype.map.call(itens, function (li) { return '- ' + li.getAttribute('data-linha-texto'); }).join('\n');
      var original = copiar.textContent;
      var pronto = function () { copiar.textContent = traduzir('copiada'); setTimeout(function () { copiar.textContent = original; }, 1800); };
      if (navigator.clipboard) navigator.clipboard.writeText(texto).then(pronto);
      return;
    }
    if (e.target.closest && e.target.closest('[data-imprimir]')) window.print();
  });

  // Formulários que se enviam ao marcar uma opção, e "marcar todas".
  document.addEventListener('change', function (e) {
    var form = e.target.closest && e.target.closest('form[data-auto-enviar]');
    if (form && e.target.type === 'checkbox') form.submit();
  });
  document.addEventListener('click', function (e) {
    var todos = e.target.closest && e.target.closest('[data-marcar-todos]');
    if (!todos) return;
    var form = document.querySelector(todos.getAttribute('data-marcar-todos'));
    if (!form) return;
    var caixas = form.querySelectorAll('input[type=checkbox]');
    var algumaDesmarcada = Array.prototype.some.call(caixas, function (c) { return !c.checked; });
    caixas.forEach(function (c) { c.checked = algumaDesmarcada; });
    form.submit();
  });

  // Ao abrir "Adaptar receita", o cursor já fica no campo do nome.
  document.querySelectorAll('details.adaptar').forEach(function (d) {
    d.addEventListener('toggle', function () {
      var campo = d.querySelector('input[name=nome]');
      if (d.open && campo) { campo.focus(); campo.select(); }
    });
  });

  // Sugestão de prato inédito a partir da despensa.
  var dialogoSugestao = document.getElementById('dialogo-sugestao');
  if (dialogoSugestao) {
    var campoPref = document.getElementById('sugestao-preferencia');
    var btnGerar = document.getElementById('btn-gerar-sugestao');
    var btnOutra = document.getElementById('btn-outra-sugestao');
    var avisoErro = document.getElementById('sugestao-erro');
    var avisoCarregando = document.getElementById('sugestao-carregando');
    var areaResultado = document.getElementById('sugestao-resultado');
    var elNome = document.getElementById('sugestao-nome');
    var elDesc = document.getElementById('sugestao-descricao');
    var elMeta = document.getElementById('sugestao-meta');
    var elIngredientes = document.getElementById('sugestao-ingredientes');
    var elEtapas = document.getElementById('sugestao-etapas');
    var elOcultos = document.getElementById('sugestao-campos-ocultos');
    var emAndamento = false;

    function adicionarOculto(alvo, nome, valor) {
      var input = document.createElement('input');
      input.type = 'hidden';
      input.name = nome;
      input.value = valor == null ? '' : String(valor);
      alvo.appendChild(input);
    }

    function definirCarregando(ativo) {
      emAndamento = ativo;
      btnGerar.disabled = ativo;
      if (btnOutra) btnOutra.disabled = ativo;
      avisoCarregando.hidden = !ativo;
      dialogoSugestao.setAttribute('aria-busy', ativo ? 'true' : 'false');
    }

    function preencherResultado(prato) {
      elNome.textContent = prato.nome || '';
      elDesc.textContent = prato.descricao || '';
      elDesc.hidden = !prato.descricao;
      elMeta.textContent = [prato.tempoFormatado, prato.porcoesFormatado].filter(Boolean).join(' · ');

      var fragIng = document.createDocumentFragment();
      var fragOcultos = document.createDocumentFragment();
      adicionarOculto(fragOcultos, 'nome', prato.nome);
      adicionarOculto(fragOcultos, 'descricao', prato.descricao || '');
      adicionarOculto(fragOcultos, 'tempoPreparoMin', prato.tempoPreparoMin);
      adicionarOculto(fragOcultos, 'porcoes', prato.porcoes);

      (prato.ingredientes || []).forEach(function (ing) {
        var li = document.createElement('li');
        var texto = document.createElement('span');
        texto.textContent = ing.nome + ' — ' + ing.quantidadeFormatada + ' ' + ing.unidadeExibicao;
        var selo = document.createElement('span');
        selo.className = 'situacao ' + (ing.naDespensa ? 'available' : 'partial');
        selo.textContent = traduzir(ing.naDespensa ? 'sugestaoNaDespensa' : 'sugestaoExtra');
        li.appendChild(texto);
        li.appendChild(selo);
        fragIng.appendChild(li);

        adicionarOculto(fragOcultos, 'ingNome', ing.nome);
        adicionarOculto(fragOcultos, 'ingQuantidade', ing.quantidade);
        adicionarOculto(fragOcultos, 'ingUnidade', ing.unidade);
      });

      var fragEtapas = document.createDocumentFragment();
      (prato.etapas || []).forEach(function (passo) {
        var li = document.createElement('li');
        li.textContent = passo;
        fragEtapas.appendChild(li);
        adicionarOculto(fragOcultos, 'etapaTexto', passo);
      });

      elIngredientes.textContent = '';
      elIngredientes.appendChild(fragIng);
      elEtapas.textContent = '';
      elEtapas.appendChild(fragEtapas);
      elOcultos.textContent = '';
      elOcultos.appendChild(fragOcultos);
      areaResultado.hidden = false;
    }

    function solicitarSugestao(novaOpcao) {
      if (emAndamento) return;
      var anterior = novaOpcao && elNome.textContent ? elNome.textContent.trim() : '';
      avisoErro.hidden = true;
      definirCarregando(true);

      fetch('/api/despensa/sugerir-prato', {
        method: 'POST',
        credentials: 'same-origin',
        headers: {
          'Accept': 'application/json',
          'Content-Type': 'application/json',
          'X-CSRF-TOKEN': (window.TEXTOS || {}).csrf || ''
        },
        body: JSON.stringify({
          preferencia: campoPref ? campoPref.value.trim() : '',
          evitar: anterior ? [anterior] : []
        })
      })
        .then(function (r) {
          return r.json().catch(function () { return {}; }).then(function (dados) {
            return { ok: r.ok, dados: dados };
          });
        })
        .then(function (res) {
          if (!res.ok || !res.dados || !res.dados.nome) {
            avisoErro.textContent = (res.dados && res.dados.erro) || traduzir('sugestaoErro');
            avisoErro.hidden = false;
            return;
          }
          preencherResultado(res.dados);
        })
        .catch(function () {
          avisoErro.textContent = traduzir('sugestaoErro');
          avisoErro.hidden = false;
        })
        .finally(function () {
          definirCarregando(false);
        });
    }

    dialogoSugestao.querySelectorAll('[data-sugestao-pref]').forEach(function (chip) {
      chip.addEventListener('click', function () {
        if (!campoPref) return;
        campoPref.value = chip.textContent.trim();
        campoPref.focus();
      });
    });
    if (campoPref) {
      campoPref.addEventListener('keydown', function (e) {
        if (e.key === 'Enter') { e.preventDefault(); solicitarSugestao(false); }
      });
    }
    if (btnGerar) btnGerar.addEventListener('click', function () { solicitarSugestao(false); });
    if (btnOutra) btnOutra.addEventListener('click', function () { solicitarSugestao(true); });
    if (location.hash === '#sugerir' && dialogoSugestao.showModal) dialogoSugestao.showModal();
  }
})();
