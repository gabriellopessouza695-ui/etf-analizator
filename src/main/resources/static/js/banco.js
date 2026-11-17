/*
 * Página "Banco de dados": cadastro e consulta das tabelas do PostgreSQL
 * pelos endpoints /v1/db/** (JDBC puro no back-end).
 */
(function () {
  "use strict";

  var API = "/v1/db";

  var state = {
    mercados: [],
    gestoras: [],
    indices: [],
    setores: [],
    etfsTodos: [],
    ativosTodos: [],
    etfSel: null,
    investidorSel: null,
    carteiraSel: null
  };

  var forms = {};

  // =====================================================================
  // Utilidades
  // =====================================================================

  function $(id) { return document.getElementById(id); }

  async function api(method, path, body) {
    var opts = { method: method, headers: {} };
    if (body !== undefined) {
      opts.headers["Content-Type"] = "application/json";
      opts.body = JSON.stringify(body);
    }
    var res = await fetch(API + path, opts);
    if (res.status === 204) { return null; }
    var data = null;
    try { data = await res.json(); } catch (_e) { /* corpo vazio */ }
    if (!res.ok) {
      throw new Error((data && data.message) || ("HTTP " + res.status));
    }
    return data;
  }

  function esc(v) {
    if (v === null || v === undefined) { return ""; }
    return String(v)
      .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;").replace(/'/g, "&#39;");
  }

  function num(v, casas) {
    if (v === null || v === undefined || v === "") { return "—"; }
    var n = Number(v);
    if (!isFinite(n)) { return esc(v); }
    return n.toLocaleString("pt-BR", {
      minimumFractionDigits: casas === undefined ? 2 : casas,
      maximumFractionDigits: casas === undefined ? 2 : casas
    });
  }

  function qtd(v) {
    if (v === null || v === undefined) { return "—"; }
    return Number(v).toLocaleString("pt-BR", { maximumFractionDigits: 6 });
  }

  function data(iso) {
    if (!iso) { return "—"; }
    var p = String(iso).split("-");
    return p.length === 3 ? p[2] + "/" + p[1] + "/" + p[0] : esc(iso);
  }

  function hoje() {
    var d = new Date();
    d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
    return d.toISOString().slice(0, 10);
  }

  function cpf(v) {
    return v && v.length === 11
      ? v.slice(0, 3) + "." + v.slice(3, 6) + "." + v.slice(6, 9) + "-" + v.slice(9)
      : esc(v);
  }

  function sinal(v) {
    if (v === null || v === undefined) { return "—"; }
    var cls = Number(v) > 0 ? "up" : Number(v) < 0 ? "down" : "";
    return '<span class="' + cls + '">' + (Number(v) > 0 ? "+" : "") + num(v) + " %</span>";
  }

  var flashTimer = null;
  function flash(msg, erro) {
    var el = $("db-flash");
    el.textContent = msg;
    el.className = "db-flash" + (erro ? " db-flash--error" : "");
    el.hidden = false;
    clearTimeout(flashTimer);
    flashTimer = setTimeout(function () { el.hidden = true; }, erro ? 9000 : 4000);
  }

  async function executar(acao, sucesso) {
    try {
      await acao();
      if (sucesso) { flash(sucesso); }
      return true;
    } catch (err) {
      flash(err.message, true);
      return false;
    }
  }

  // =====================================================================
  // Formulários genéricos
  // =====================================================================
  //
  // campo = { name, label, type: text|number|date|select|email, required,
  //           options: [{value,label}] ou function(), int, step, placeholder,
  //           value: padrão (ou function), showIf: function(valores) }

  function opcoes(campo) {
    var lista = typeof campo.options === "function" ? campo.options() : (campo.options || []);
    var html = campo.required ? "" : '<option value="">—</option>';
    return html + lista.map(function (o) {
      return '<option value="' + esc(o.value) + '">' + esc(o.label) + "</option>";
    }).join("");
  }

  function campoHtml(campo) {
    var id = "f-" + campo.form + "-" + campo.name;
    var req = campo.required ? ' <span class="req">*</span>' : "";
    var controle;
    if (campo.type === "select") {
      controle = '<select id="' + id + '" name="' + campo.name + '">' + opcoes(campo) + "</select>";
    } else {
      controle = '<input id="' + id + '" name="' + campo.name + '" type="' + (campo.type || "text") + '"'
        + (campo.step ? ' step="' + campo.step + '"' : "")
        + (campo.placeholder ? ' placeholder="' + esc(campo.placeholder) + '"' : "")
        + (campo.maxlength ? ' maxlength="' + campo.maxlength + '"' : "")
        + ">";
    }
    return '<label class="db-field" data-field="' + campo.name + '">'
      + '<span class="db-field__label">' + esc(campo.label) + req + "</span>" + controle + "</label>";
  }

  function valoresBrutos(formEl) {
    var v = {};
    Array.prototype.forEach.call(formEl.elements, function (el) {
      if (el.name) { v[el.name] = el.value; }
    });
    return v;
  }

  function aplicarVisibilidade(form) {
    var brutos = valoresBrutos(form.el);
    form.campos.forEach(function (c) {
      var label = form.el.querySelector('[data-field="' + c.name + '"]');
      var visivel = !c.showIf || c.showIf(brutos);
      label.hidden = !visivel;
      label.querySelector("input,select").required = !!c.required && visivel;
    });
  }

  function preencherPadroes(form) {
    form.campos.forEach(function (c) {
      if (c.value === undefined) { return; }
      var el = form.el.elements[c.name];
      el.value = typeof c.value === "function" ? c.value() : c.value;
    });
    aplicarVisibilidade(form);
  }

  function lerFormulario(form) {
    var brutos = valoresBrutos(form.el);
    var dados = {};
    form.campos.forEach(function (c) {
      if (c.showIf && !c.showIf(brutos)) { return; }
      var v = brutos[c.name];
      if (v === "" || v === undefined) {
        dados[c.name] = null;
      } else if (c.type === "number") {
        dados[c.name] = Number(v);
      } else if (c.int) {
        dados[c.name] = parseInt(v, 10);
      } else {
        dados[c.name] = v.trim();
      }
    });
    return dados;
  }

  function criarFormulario(idForm, campos, rotulo, aoEnviar) {
    var el = $(idForm);
    campos.forEach(function (c) { c.form = idForm; });
    el.innerHTML = campos.map(campoHtml).join("")
      + '<button type="submit" class="db-btn">' + esc(rotulo) + "</button>";
    var form = { el: el, campos: campos };
    el.addEventListener("change", function () { aplicarVisibilidade(form); });
    el.addEventListener("submit", async function (e) {
      e.preventDefault();
      var botao = el.querySelector("button[type=submit]");
      botao.disabled = true;
      var ok = await executar(function () { return aoEnviar(lerFormulario(form)); });
      botao.disabled = false;
      if (ok) {
        el.reset();
        preencherPadroes(form);
      }
    });
    preencherPadroes(form);
    forms[idForm] = form;
    return form;
  }

  /** Recarrega as opções de um <select> de formulário, preservando a escolha. */
  function atualizarSelect(idForm, nome) {
    var form = forms[idForm];
    if (!form) { return; }
    var campo = form.campos.filter(function (c) { return c.name === nome; })[0];
    var el = form.el.elements[nome];
    var atual = el.value;
    el.innerHTML = opcoes(campo);
    el.value = atual;
    if (el.value === "" && campo.required && el.options.length) {
      el.selectedIndex = 0;
    }
  }

  // =====================================================================
  // Tabelas genéricas
  // =====================================================================
  //
  // colunas = [{ label, key | html: function(linha), num }]
  // opts = { vazio, aoClicar(linha), selecionado(linha), aoExcluir(linha) }

  function tabela(idEl, colunas, linhas, opts) {
    opts = opts || {};
    var el = $(idEl);
    if (!linhas || linhas.length === 0) {
      el.innerHTML = '<p class="db-empty">' + esc(opts.vazio || "Nenhum registro.") + "</p>";
      return;
    }
    var head = colunas.map(function (c) {
      return '<th class="' + (c.num ? "num" : "") + '">' + esc(c.label) + "</th>";
    }).join("") + (opts.aoExcluir ? "<th></th>" : "");

    var body = linhas.map(function (linha, i) {
      var cls = [];
      if (opts.aoClicar) { cls.push("is-clickable"); }
      if (opts.selecionado && opts.selecionado(linha)) { cls.push("is-selected"); }
      var tds = colunas.map(function (c) {
        var conteudo = c.html ? c.html(linha) : esc(linha[c.key]);
        return '<td class="' + (c.num ? "num" : "") + (c.mono ? " mono" : "") + '">' + conteudo + "</td>";
      }).join("");
      if (opts.aoExcluir) {
        tds += '<td><button type="button" class="db-del" data-del="' + i + '" title="Excluir">✕</button></td>';
      }
      return '<tr class="' + cls.join(" ") + '" data-i="' + i + '">' + tds + "</tr>";
    }).join("");

    el.innerHTML = "<table><thead><tr>" + head + "</tr></thead><tbody>" + body + "</tbody></table>";

    el.onclick = function (e) {
      var del = e.target.closest("[data-del]");
      if (del) {
        e.stopPropagation();
        opts.aoExcluir(linhas[Number(del.getAttribute("data-del"))]);
        return;
      }
      var tr = e.target.closest("tr[data-i]");
      if (tr && opts.aoClicar) { opts.aoClicar(linhas[Number(tr.getAttribute("data-i"))]); }
    };
  }

  function confirmarExclusao(descricao, acao, recarregar) {
    if (!window.confirm("Excluir " + descricao + "?")) { return; }
    executar(acao, "Excluído: " + descricao).then(function (ok) { if (ok) { recarregar(); } });
  }

  // =====================================================================
  // Opções compartilhadas
  // =====================================================================

  function opMercados() {
    return state.mercados.map(function (m) { return { value: m.sigla, label: m.sigla + " — " + m.nome }; });
  }
  function opGestoras() {
    return state.gestoras.map(function (g) { return { value: g.idGestora, label: g.nome }; });
  }
  function opIndices() {
    return state.indices.map(function (i) { return { value: i.idIndice, label: i.nome }; });
  }
  function opSetores() {
    return state.setores.map(function (s) { return { value: s.idSetor, label: s.nome }; });
  }
  function opEtfs() {
    return state.etfsTodos.map(function (e) {
      return { value: e.idEtf, label: e.ticker + " (" + e.siglaMercado + ") — " + e.nome };
    });
  }
  function opAtivos() {
    return state.ativosTodos.map(function (a) {
      return { value: a.idAtivo, label: a.ticker + " (" + a.siglaMercado + ") — " + a.nome };
    });
  }
  function lista(valores) {
    return valores.map(function (v) { return { value: v[0], label: v[1] }; });
  }

  // =====================================================================
  // Catálogo: mercados, gestoras, índices, setores
  // =====================================================================

  async function carregarMercados() {
    state.mercados = await api("GET", "/mercados");
    var filtro = $("filtro-etf-mercado");
    filtro.innerHTML = '<option value="">Todos</option>' + state.mercados.map(function (m) {
      return '<option value="' + esc(m.sigla) + '">' + esc(m.sigla + " — " + m.nome) + "</option>";
    }).join("");
    ["form-indice", "form-etf", "form-ativo"].forEach(function (f) { atualizarSelect(f, "siglaMercado"); });
  }

  async function carregarGestoras() {
    state.gestoras = await api("GET", "/gestoras");
    tabela("tabela-gestoras", [
      { label: "Gestora", key: "nome" },
      { label: "País", key: "pais" },
      { label: "ETFs", key: "quantidadeEtfs", num: true }
    ], state.gestoras, {
      aoExcluir: function (g) {
        confirmarExclusao("a gestora " + g.nome, function () {
          return api("DELETE", "/gestoras/" + g.idGestora);
        }, carregarGestoras);
      }
    });
    atualizarSelect("form-etf", "idGestora");
  }

  async function carregarIndices() {
    state.indices = await api("GET", "/indices");
    tabela("tabela-indices", [
      { label: "Índice", key: "nome" },
      { label: "Provedor", key: "provedor" },
      { label: "Mercado", key: "siglaMercado", mono: true }
    ], state.indices);
    atualizarSelect("form-etf", "idIndice");
  }

  async function carregarSetores() {
    state.setores = await api("GET", "/setores");
    tabela("tabela-setores", [
      { label: "Setor", key: "nome" },
      { label: "Ativos", key: "quantidadeAtivos", num: true }
    ], state.setores);
    atualizarSelect("form-ativo", "idSetor");
  }

  function montarCatalogo() {
    criarFormulario("form-gestora", [
      { name: "nome", label: "Nome", required: true },
      { name: "pais", label: "País", required: true, value: "Brasil" },
      { name: "identificadorRegistro", label: "CNPJ / registro", placeholder: "opcional" },
      { name: "site", label: "Site", placeholder: "https://…" }
    ], "Cadastrar gestora", async function (d) {
      await api("POST", "/gestoras", d);
      flash("Gestora cadastrada: " + d.nome);
      await carregarGestoras();
    });

    criarFormulario("form-indice", [
      { name: "nome", label: "Nome", required: true },
      { name: "provedor", label: "Provedor", required: true, placeholder: "B3, MSCI…" },
      { name: "siglaMercado", label: "Mercado", type: "select", required: true, options: opMercados }
    ], "Cadastrar índice", async function (d) {
      await api("POST", "/indices", d);
      flash("Índice cadastrado: " + d.nome);
      await carregarIndices();
    });

    criarFormulario("form-setor", [
      { name: "nome", label: "Nome", required: true }
    ], "Cadastrar setor", async function (d) {
      await api("POST", "/setores", d);
      flash("Setor cadastrado: " + d.nome);
      await carregarSetores();
    });
  }

  // =====================================================================
  // ETFs e detalhe (composição, cotações, proventos)
  // =====================================================================

  async function carregarEtfs() {
    state.etfsTodos = await api("GET", "/etfs");
    var filtro = $("filtro-etf-mercado").value;
    var linhas = state.etfsTodos.filter(function (e) { return !filtro || e.siglaMercado === filtro; });
    tabela("tabela-etfs", [
      { label: "Ticker", key: "ticker", mono: true },
      { label: "Nome", key: "nome" },
      { label: "Mercado", key: "siglaMercado" },
      { label: "Gestora", key: "nomeGestora" },
      { label: "Índice", html: function (e) { return esc(e.nomeIndice || "Gestão ativa"); } },
      { label: "Taxa a.a.", num: true, html: function (e) { return e.taxaAdministracao == null ? "—" : num(e.taxaAdministracao, 3) + " %"; } }
    ], linhas, {
      aoClicar: abrirEtf,
      selecionado: function (e) { return state.etfSel && state.etfSel.idEtf === e.idEtf; },
      aoExcluir: function (e) {
        confirmarExclusao("o ETF " + e.ticker + " (com cotações, proventos e composição)", function () {
          return api("DELETE", "/etfs/" + e.idEtf);
        }, function () {
          if (state.etfSel && state.etfSel.idEtf === e.idEtf) { fecharEtf(); }
          carregarEtfs();
        });
      }
    });
    atualizarSelect("form-transacao", "idEtf");
  }

  function abrirEtf(etf) {
    state.etfSel = etf;
    $("etf-detalhe-titulo").textContent = etf.ticker + " · " + etf.nome + " (" + etf.siglaMercado + ", " + etf.moeda + ")";
    $("etf-detalhe").hidden = false;
    carregarEtfs();
    carregarComposicao();
    carregarCotacoes();
    carregarProventos();
    $("etf-detalhe").scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function fecharEtf() {
    state.etfSel = null;
    $("etf-detalhe").hidden = true;
    carregarEtfs();
  }

  async function carregarComposicao() {
    var etf = state.etfSel;
    var itens = await api("GET", "/etfs/" + etf.idEtf + "/composicao");
    var total = itens.reduce(function (s, i) { return s + Number(i.pesoPercentual); }, 0);
    tabela("tabela-composicao", [
      { label: "Ativo", key: "ticker", mono: true },
      { label: "Nome", key: "nome" },
      { label: "Setor", key: "setor" },
      { label: "Peso", num: true, html: function (i) { return num(i.pesoPercentual, 2) + " %"; } },
      { label: "Ref.", html: function (i) { return data(i.dataReferencia); } }
    ], itens, {
      vazio: "Sem composição cadastrada.",
      aoExcluir: function (i) {
        confirmarExclusao(i.ticker + " da composição", function () {
          return api("DELETE", "/etfs/" + etf.idEtf + "/composicao/" + i.idAtivo + "?dataReferencia=" + i.dataReferencia);
        }, carregarComposicao);
      }
    });
    if (itens.length) {
      $("tabela-composicao").insertAdjacentHTML("beforeend",
        '<p class="db-empty">Soma dos pesos: ' + num(total, 2) + " % (o banco barra acima de 100 %).</p>");
      forms["form-composicao"].el.elements.dataReferencia.value = itens[0].dataReferencia;
    }
  }

  async function carregarCotacoes() {
    var cotacoes = await api("GET", "/etfs/" + state.etfSel.idEtf + "/cotacoes?limite=30");
    tabela("tabela-cotacoes", [
      { label: "Data", html: function (c) { return data(c.data); } },
      { label: "Abertura", num: true, html: function (c) { return num(c.abertura); } },
      { label: "Máx.", num: true, html: function (c) { return num(c.maxima); } },
      { label: "Mín.", num: true, html: function (c) { return num(c.minima); } },
      { label: "Fech.", num: true, html: function (c) { return "<strong>" + num(c.fechamento) + "</strong>"; } },
      { label: "Volume", num: true, html: function (c) { return c.volume == null ? "—" : Number(c.volume).toLocaleString("pt-BR"); } }
    ], cotacoes, { vazio: "Sem cotações. Use “Importar do Yahoo” ou lance manualmente." });
  }

  async function carregarProventos() {
    var etf = state.etfSel;
    var proventos = await api("GET", "/etfs/" + etf.idEtf + "/proventos");
    tabela("tabela-proventos", [
      { label: "Tipo", key: "tipo" },
      { label: "Data-com", html: function (p) { return data(p.dataCom); } },
      { label: "Pagamento", html: function (p) { return data(p.dataPagamento); } },
      { label: "Valor/cota", num: true, html: function (p) { return num(p.valorPorCota, 4); } }
    ], proventos, {
      vazio: "Sem proventos cadastrados.",
      aoExcluir: function (p) {
        confirmarExclusao("o provento de " + data(p.dataCom), function () {
          return api("DELETE", "/proventos/" + p.idProvento);
        }, carregarProventos);
      }
    });
  }

  function montarEtfs() {
    criarFormulario("form-etf", [
      { name: "ticker", label: "Ticker", required: true, placeholder: "BOVA11", maxlength: 12 },
      { name: "nome", label: "Nome", required: true },
      { name: "siglaMercado", label: "Mercado", type: "select", required: true, options: opMercados },
      { name: "idGestora", label: "Gestora", type: "select", required: true, int: true, options: opGestoras },
      { name: "idIndice", label: "Índice (vazio = gestão ativa)", type: "select", int: true, options: opIndices },
      { name: "taxaAdministracao", label: "Taxa adm. (% a.a.)", type: "number", step: "0.001" },
      { name: "dataInicio", label: "Início", type: "date" }
    ], "Cadastrar ETF", async function (d) {
      await api("POST", "/etfs", d);
      flash("ETF cadastrado: " + d.ticker.toUpperCase() + ". Ele já aparece no painel de mercado.");
      await carregarEtfs();
    });

    criarFormulario("form-composicao", [
      { name: "idAtivo", label: "Ativo", type: "select", required: true, int: true, options: opAtivos },
      { name: "pesoPercentual", label: "Peso (%)", type: "number", step: "0.001", required: true },
      { name: "dataReferencia", label: "Data de referência", type: "date", required: true, value: hoje }
    ], "Incluir na composição", async function (d) {
      await api("POST", "/etfs/" + state.etfSel.idEtf + "/composicao", d);
      flash("Ativo incluído na composição de " + state.etfSel.ticker);
      await carregarComposicao();
    });

    criarFormulario("form-cotacao", [
      { name: "data", label: "Data", type: "date", required: true, value: hoje },
      { name: "fechamento", label: "Fechamento", type: "number", step: "0.0001", required: true },
      { name: "abertura", label: "Abertura", type: "number", step: "0.0001" },
      { name: "maxima", label: "Máxima", type: "number", step: "0.0001" },
      { name: "minima", label: "Mínima", type: "number", step: "0.0001" },
      { name: "volume", label: "Volume", type: "number", step: "1" }
    ], "Lançar cotação", async function (d) {
      await api("POST", "/etfs/" + state.etfSel.idEtf + "/cotacoes", d);
      flash("Cotação lançada para " + state.etfSel.ticker);
      await carregarCotacoes();
    });

    criarFormulario("form-provento", [
      { name: "tipo", label: "Tipo", type: "select", required: true,
        options: lista([["RENDIMENTO", "Rendimento"], ["DIVIDENDO", "Dividendo"], ["JCP", "JCP"]]) },
      { name: "dataCom", label: "Data-com", type: "date", required: true },
      { name: "dataPagamento", label: "Pagamento", type: "date" },
      { name: "valorPorCota", label: "Valor por cota", type: "number", step: "0.000001", required: true }
    ], "Cadastrar provento", async function (d) {
      await api("POST", "/etfs/" + state.etfSel.idEtf + "/proventos", d);
      flash("Provento cadastrado para " + state.etfSel.ticker);
      await carregarProventos();
    });

    $("filtro-etf-mercado").addEventListener("change", carregarEtfs);
    $("etf-detalhe-fechar").addEventListener("click", fecharEtf);
    $("btn-importar").addEventListener("click", async function () {
      var botao = this;
      var etf = state.etfSel;
      botao.disabled = true;
      botao.textContent = "Importando…";
      await executar(async function () {
        var r = await api("POST", "/etfs/" + etf.idEtf + "/cotacoes/importar?range=" + $("importar-range").value);
        flash(r.cotacoesGravadas + " cotações de " + r.ticker + " gravadas (inseridas ou atualizadas) em uma transação.");
        await carregarCotacoes();
      });
      botao.disabled = false;
      botao.textContent = "Importar do Yahoo";
    });
  }

  // =====================================================================
  // Ativos (superclasse + subclasses)
  // =====================================================================

  var buscaTimer = null;

  async function carregarAtivos() {
    var tipo = $("filtro-ativo-tipo").value;
    var busca = $("filtro-ativo-busca").value.trim();
    var params = new URLSearchParams();
    if (tipo) { params.set("tipo", tipo); }
    if (busca) { params.set("busca", busca); }
    var ativos = await api("GET", "/ativos" + (params.toString() ? "?" + params : ""));
    if (!tipo && !busca) {
      state.ativosTodos = ativos;
      atualizarSelect("form-composicao", "idAtivo");
    }
    tabela("tabela-ativos", [
      { label: "Ticker", key: "ticker", mono: true },
      { label: "Nome", key: "nome" },
      { label: "Tipo", html: function (a) { return '<span class="db-tag">' + esc(a.tipoAtivo) + "</span>"; } },
      { label: "Mercado", key: "siglaMercado" },
      { label: "Setor", key: "nomeSetor" },
      { label: "Subclasse", html: function (a) {
          if (a.tipoAtivo === "ACAO") { return "Classe " + esc(a.classe) + (a.cnpjEmissor ? " · CNPJ " + esc(a.cnpjEmissor) : ""); }
          if (a.tipoAtivo === "TITULO") {
            return esc(a.emissor) + " · " + esc(a.indexador) + " " + num(a.taxa, 3) + " % · venc. " + data(a.dataVencimento);
          }
          return "—";
        } }
    ], ativos, {
      vazio: "Nenhum ativo encontrado.",
      aoExcluir: function (a) {
        confirmarExclusao("o ativo " + a.ticker, function () {
          return api("DELETE", "/ativos/" + a.idAtivo);
        }, carregarAtivos);
      }
    });
  }

  function montarAtivos() {
    function eAcao(v) { return v.tipoAtivo === "ACAO"; }
    function eTitulo(v) { return v.tipoAtivo === "TITULO"; }

    criarFormulario("form-ativo", [
      { name: "ticker", label: "Ticker", required: true, maxlength: 20 },
      { name: "nome", label: "Nome", required: true },
      { name: "tipoAtivo", label: "Tipo", type: "select", required: true, value: "ACAO",
        options: lista([["ACAO", "Ação"], ["TITULO", "Título de renda fixa"], ["OUTRO", "Outro (cripto, commodity, caixa)"]]) },
      { name: "siglaMercado", label: "Mercado", type: "select", required: true, options: opMercados },
      { name: "idSetor", label: "Setor", type: "select", int: true, options: opSetores },
      { name: "classe", label: "Classe da ação", type: "select", required: true, showIf: eAcao,
        options: lista([["ON", "ON"], ["PN", "PN"], ["UNIT", "UNIT"], ["ORD", "ORD (exterior)"], ["ADR", "ADR"]]) },
      { name: "cnpjEmissor", label: "CNPJ do emissor", showIf: eAcao, placeholder: "14 dígitos (opcional)" },
      { name: "emissor", label: "Emissor", required: true, showIf: eTitulo, placeholder: "Tesouro Nacional" },
      { name: "indexador", label: "Indexador", type: "select", required: true, showIf: eTitulo,
        options: lista([["IPCA", "IPCA"], ["PRE", "Prefixado"], ["SELIC", "Selic"], ["CDI", "CDI"], ["IGPM", "IGP-M"]]) },
      { name: "taxa", label: "Taxa (% a.a.)", type: "number", step: "0.001", required: true, showIf: eTitulo },
      { name: "dataVencimento", label: "Vencimento", type: "date", required: true, showIf: eTitulo }
    ], "Cadastrar ativo", async function (d) {
      await api("POST", "/ativos", d);
      flash("Ativo cadastrado: " + d.ticker.toUpperCase());
      $("filtro-ativo-tipo").value = "";
      $("filtro-ativo-busca").value = "";
      await carregarAtivos();
      await carregarSetores();
    });

    $("filtro-ativo-tipo").addEventListener("change", carregarAtivos);
    $("filtro-ativo-busca").addEventListener("input", function () {
      clearTimeout(buscaTimer);
      buscaTimer = setTimeout(carregarAtivos, 250);
    });
  }

  // =====================================================================
  // Investidores, carteiras e transações
  // =====================================================================

  async function carregarInvestidores() {
    var investidores = await api("GET", "/investidores");
    tabela("tabela-investidores", [
      { label: "Nome", key: "nome" },
      { label: "CPF", html: function (i) { return cpf(i.cpf); } },
      { label: "E-mail", key: "email" },
      { label: "Perfil", key: "perfilRisco" },
      { label: "Carteiras", key: "quantidadeCarteiras", num: true }
    ], investidores, {
      aoClicar: selecionarInvestidor,
      selecionado: function (i) { return state.investidorSel && state.investidorSel.idInvestidor === i.idInvestidor; },
      aoExcluir: function (i) {
        confirmarExclusao("o investidor " + i.nome + " (com carteiras e transações)", function () {
          return api("DELETE", "/investidores/" + i.idInvestidor);
        }, function () {
          if (state.investidorSel && state.investidorSel.idInvestidor === i.idInvestidor) {
            state.investidorSel = null;
            fecharCarteira();
            mostrarCarteiras();
          }
          carregarInvestidores();
        });
      }
    });
  }

  function selecionarInvestidor(inv) {
    state.investidorSel = inv;
    fecharCarteira();
    carregarInvestidores();
    mostrarCarteiras();
  }

  async function mostrarCarteiras() {
    var inv = state.investidorSel;
    $("form-carteira").hidden = !inv;
    $("carteiras-hint").hidden = !!inv;
    if (!inv) {
      $("carteiras-titulo").textContent = "Carteiras";
      $("tabela-carteiras").innerHTML = "";
      return;
    }
    $("carteiras-titulo").textContent = "Carteiras de " + inv.nome;
    var carteiras = await api("GET", "/carteiras?investidor=" + inv.idInvestidor);
    tabela("tabela-carteiras", [
      { label: "Carteira", key: "nome" },
      { label: "Descrição", key: "descricao" },
      { label: "Criada em", html: function (c) { return data(c.dataCriacao); } },
      { label: "Transações", key: "quantidadeTransacoes", num: true }
    ], carteiras, {
      vazio: "Nenhuma carteira. Crie a primeira acima.",
      aoClicar: abrirCarteira,
      selecionado: function (c) { return state.carteiraSel && state.carteiraSel.idCarteira === c.idCarteira; },
      aoExcluir: function (c) {
        confirmarExclusao("a carteira " + c.nome + " (com as transações)", function () {
          return api("DELETE", "/carteiras/" + c.idCarteira);
        }, function () {
          if (state.carteiraSel && state.carteiraSel.idCarteira === c.idCarteira) { fecharCarteira(); }
          mostrarCarteiras();
          carregarInvestidores();
        });
      }
    });
  }

  function abrirCarteira(c) {
    state.carteiraSel = c;
    $("carteira-detalhe-titulo").textContent = "Carteira " + c.nome + " · " + c.nomeInvestidor;
    $("carteira-detalhe").hidden = false;
    mostrarCarteiras();
    carregarMovimento();
    $("carteira-detalhe").scrollIntoView({ behavior: "smooth", block: "start" });
  }

  function fecharCarteira() {
    state.carteiraSel = null;
    $("carteira-detalhe").hidden = true;
  }

  async function carregarMovimento() {
    var id = state.carteiraSel.idCarteira;
    var resultados = await Promise.all([
      api("GET", "/carteiras/" + id + "/transacoes"),
      api("GET", "/carteiras/" + id + "/posicao"),
      api("GET", "/carteiras/" + id + "/exposicao-setorial")
    ]);

    tabela("tabela-transacoes", [
      { label: "Data", html: function (t) { return data(t.data); } },
      { label: "Tipo", html: function (t) {
          return '<span class="db-tag db-tag--' + esc(t.tipo) + '">' + (t.tipo === "C" ? "Compra" : "Venda") + "</span>";
        } },
      { label: "ETF", key: "ticker", mono: true },
      { label: "Qtd.", num: true, html: function (t) { return qtd(t.quantidade); } },
      { label: "Preço", num: true, html: function (t) { return num(t.precoUnitario); } },
      { label: "Taxas", num: true, html: function (t) { return num(t.taxas); } },
      { label: "Total", num: true, html: function (t) {
          return num(Number(t.quantidade) * Number(t.precoUnitario) + (t.tipo === "C" ? 1 : -1) * Number(t.taxas));
        } }
    ], resultados[0], {
      vazio: "Nenhuma transação ainda.",
      aoExcluir: function (t) {
        confirmarExclusao("a transação de " + data(t.data) + " (" + t.ticker + ")", function () {
          return api("DELETE", "/transacoes/" + t.idTransacao);
        }, aposMovimento);
      }
    });

    tabela("tabela-posicao", [
      { label: "ETF", key: "ticker", mono: true },
      { label: "Qtd.", num: true, html: function (p) { return qtd(p.quantidade); } },
      { label: "Preço médio", num: true, html: function (p) { return num(p.precoMedioCompra); } },
      { label: "Última", num: true, html: function (p) { return num(p.ultimaCotacao); } },
      { label: "Valor", num: true, html: function (p) { return num(p.valorMercado); } },
      { label: "Resultado", num: true, html: function (p) { return sinal(p.resultadoPercentual); } }
    ], resultados[1], { vazio: "Carteira sem posição." });

    tabela("tabela-exposicao", [
      { label: "Setor", key: "setor" },
      { label: "Exposição", num: true, html: function (e) { return num(e.exposicao); } },
      { label: "%", num: true, html: function (e) { return num(e.percentual) + " %"; } }
    ], resultados[2], { vazio: "Sem posição ou sem composição cadastrada para os ETFs." });
  }

  function aposMovimento() {
    carregarMovimento();
    mostrarCarteiras();
  }

  function montarInvestidores() {
    criarFormulario("form-investidor", [
      { name: "nome", label: "Nome", required: true },
      { name: "cpf", label: "CPF", required: true, placeholder: "somente números", maxlength: 14 },
      { name: "email", label: "E-mail", type: "email", required: true },
      { name: "perfilRisco", label: "Perfil de risco", type: "select", required: true, value: "MODERADO",
        options: lista([["CONSERVADOR", "Conservador"], ["MODERADO", "Moderado"], ["ARROJADO", "Arrojado"]]) }
    ], "Cadastrar investidor", async function (d) {
      await api("POST", "/investidores", d);
      flash("Investidor cadastrado: " + d.nome);
      await carregarInvestidores();
    });

    criarFormulario("form-carteira", [
      { name: "nome", label: "Nome da carteira", required: true },
      { name: "descricao", label: "Descrição" },
      { name: "dataCriacao", label: "Criada em", type: "date", value: hoje }
    ], "Criar carteira", async function (d) {
      await api("POST", "/investidores/" + state.investidorSel.idInvestidor + "/carteiras", d);
      flash("Carteira criada: " + d.nome);
      await mostrarCarteiras();
      await carregarInvestidores();
    });

    criarFormulario("form-transacao", [
      { name: "idEtf", label: "ETF", type: "select", required: true, int: true, options: opEtfs },
      { name: "tipo", label: "Operação", type: "select", required: true, options: lista([["C", "Compra"], ["V", "Venda"]]) },
      { name: "data", label: "Data", type: "date", required: true, value: hoje },
      { name: "quantidade", label: "Quantidade", type: "number", step: "0.000001", required: true },
      { name: "precoUnitario", label: "Preço unitário", type: "number", step: "0.0001", required: true },
      { name: "taxas", label: "Taxas", type: "number", step: "0.01", value: "0" }
    ], "Registrar", async function (d) {
      await api("POST", "/carteiras/" + state.carteiraSel.idCarteira + "/transacoes", d);
      flash((d.tipo === "C" ? "Compra" : "Venda") + " registrada.");
      aposMovimento();
    });

    $("carteira-detalhe-fechar").addEventListener("click", function () {
      fecharCarteira();
      mostrarCarteiras();
    });
  }

  // =====================================================================
  // Relatórios
  // =====================================================================

  async function carregarRelatorios() {
    var minimo = Math.max(1, parseInt($("filtro-sobreposicao").value, 10) || 3);
    var meses = Math.max(1, parseInt($("filtro-proventos-meses").value, 10) || 12);
    var r = await Promise.all([
      api("GET", "/relatorios/patrimonio"),
      api("GET", "/relatorios/gestoras"),
      api("GET", "/relatorios/sobreposicao?minimo=" + minimo),
      api("GET", "/relatorios/proventos?meses=" + meses)
    ]);

    tabela("tabela-patrimonio", [
      { label: "Investidor", key: "investidor" },
      { label: "Moeda", key: "moeda", mono: true },
      { label: "Carteiras", key: "carteiras", num: true },
      { label: "Patrimônio", num: true, html: function (p) { return num(p.patrimonio); } }
    ], r[0], { vazio: "Nenhuma posição em carteira." });

    tabela("tabela-resumo-gestoras", [
      { label: "Gestora", key: "gestora" },
      { label: "ETFs", key: "quantidadeEtfs", num: true },
      { label: "Taxa média", num: true, html: function (g) { return g.taxaMedia == null ? "—" : num(g.taxaMedia, 3) + " %"; } },
      { label: "Índices", key: "indices" }
    ], r[1]);

    tabela("tabela-sobreposicao", [
      { label: "ETF 1", key: "etf1", mono: true },
      { label: "ETF 2", key: "etf2", mono: true },
      { label: "Ativos em comum", key: "ativosEmComum", num: true },
      { label: "Sobreposição", num: true, html: function (s) { return num(s.sobreposicaoPercentual) + " %"; } }
    ], r[2], { vazio: "Nenhum par com esse mínimo de ativos em comum." });

    tabela("tabela-proventos-recebidos", [
      { label: "Investidor", key: "investidor" },
      { label: "Carteira", key: "carteira" },
      { label: "ETF", key: "ticker", mono: true },
      { label: "Data-com", html: function (p) { return data(p.dataCom); } },
      { label: "Cotas", num: true, html: function (p) { return qtd(p.quantidade); } },
      { label: "Valor/cota", num: true, html: function (p) { return num(p.valorPorCota, 4); } },
      { label: "Recebido", num: true, html: function (p) { return num(p.valorRecebido); } }
    ], r[3], { vazio: "Nenhum provento recebido no período." });
  }

  // =====================================================================
  // Abas e inicialização
  // =====================================================================

  function trocarAba(aba) {
    document.querySelectorAll(".db-tabs__btn").forEach(function (b) {
      b.classList.toggle("db-tabs__btn--active", b.getAttribute("data-tab") === aba);
    });
    document.querySelectorAll(".db-section").forEach(function (s) {
      s.hidden = s.getAttribute("data-section") !== aba;
    });
    if (aba === "relatorios") {
      executar(carregarRelatorios);
    }
    history.replaceState(null, "", "#" + aba);
  }

  async function init() {
    montarCatalogo();
    montarEtfs();
    montarAtivos();
    montarInvestidores();

    document.querySelectorAll(".db-tabs__btn").forEach(function (b) {
      b.addEventListener("click", function () { trocarAba(b.getAttribute("data-tab")); });
    });
    $("filtro-sobreposicao").addEventListener("change", function () { executar(carregarRelatorios); });
    $("filtro-proventos-meses").addEventListener("change", function () { executar(carregarRelatorios); });

    var inicial = (location.hash || "#catalogo").slice(1);
    trocarAba(document.querySelector('[data-tab="' + inicial + '"]') ? inicial : "catalogo");

    await executar(async function () {
      await carregarMercados();
      await Promise.all([carregarGestoras(), carregarIndices(), carregarSetores()]);
      await Promise.all([carregarEtfs(), carregarAtivos(), carregarInvestidores()]);
    });
  }

  document.addEventListener("DOMContentLoaded", init);
})();
