(function () {
  var state = {
    market: "BR",
    etfs: [],
    searchedTickers: {},
    selectedTicker: null,
    selectedEtf: null,
    activeTab: "overview",
    chartRange: "5d",
    sortKey: "dailyChangePercent",
    sortDir: "desc",
    newsCache: {},
    newsRequestId: 0,
    enrichCache: { composition: {}, sentiment: {} },
    enrichRunId: 0,
    compCache: {},
    compRequestId: 0,
    basket: [],
    suggestorOpen: false,
    suggestorRequestId: 0
  };

  var MIX_COLORS = ["#241f52", "#7c3aed", "#a78bfa", "#f0b429", "#cfd4e6"];

  var MARKET_LABEL = { BR: "Renda Variável — Brasil", US: "Renda Variável — Estados Unidos" };
  var MARKET_VENUE = { BR: "B3", US: "NYSE / NASDAQ" };
  var MARKET_TZ = { BR: "America/Sao_Paulo", US: "America/New_York" };

  var els = {};

  document.addEventListener("DOMContentLoaded", init);

  function init() {
    els.gridBody = document.getElementById("grid-body");
    els.gridEmpty = document.getElementById("grid-empty");
    els.cardsTitle = document.getElementById("cards-title");
    els.cardsStatus = document.getElementById("cards-status");
    els.cardsError = document.getElementById("cards-error");
    els.tapeTrack = document.getElementById("tape-track");
    els.sessionDot = document.getElementById("session-dot");
    els.sessionLabel = document.getElementById("session-label");
    els.sessionClock = document.getElementById("session-clock");
    els.searchForm = document.getElementById("search-form");
    els.searchInput = document.getElementById("search-input");
    els.searchError = document.getElementById("search-error");
    els.searchBtn = els.searchForm.querySelector(".finder__btn");
    els.etfOverlay = document.getElementById("etf-overlay");
    els.detailClose = document.getElementById("detail-close");
    els.detailMarket = document.getElementById("detail-market");
    els.detailTicker = document.getElementById("detail-ticker");
    els.detailName = document.getElementById("detail-name");
    els.detailPrice = document.getElementById("detail-price");
    els.detailChange = document.getElementById("detail-change");
    els.detailSession = document.getElementById("detail-session");
    els.statOpen = document.getElementById("stat-open");
    els.statPreviousClose = document.getElementById("stat-previous-close");
    els.statExpectedClose = document.getElementById("stat-expected-close");
    els.statDailyChange = document.getElementById("stat-daily-change");
    els.statDayHigh = document.getElementById("stat-day-high");
    els.statDayLow = document.getElementById("stat-day-low");
    els.statCurrency = document.getElementById("stat-currency");
    els.statVolume = document.getElementById("stat-volume");
    els.chartRangeGroup = document.getElementById("chart-range-group");
    els.chartCanvas = document.getElementById("price-chart");
    els.chartError = document.getElementById("chart-error");
    els.detailTabs = document.querySelectorAll(".switcher__btn");
    els.detailTabOverview = document.getElementById("detail-tab-overview");
    els.detailTabComposition = document.getElementById("detail-tab-composition");
    els.detailTabNews = document.getElementById("detail-tab-news");
    els.newsList = document.getElementById("news-list");
    els.newsLoading = document.getElementById("news-loading");
    els.newsEmpty = document.getElementById("news-empty");
    els.newsError = document.getElementById("news-error");
    els.compBody = document.getElementById("comp-body");
    els.compIndex = document.getElementById("comp-index");
    els.compAsof = document.getElementById("comp-asof");
    els.compLoading = document.getElementById("comp-loading");
    els.compEmpty = document.getElementById("comp-empty");
    els.compError = document.getElementById("comp-error");
    els.compNote = document.getElementById("comp-note");
    els.suggestor = document.getElementById("suggestor");
    els.suggestorToggle = document.getElementById("suggestor-toggle");
    els.suggestorBody = document.getElementById("suggestor-body");
    els.suggestorBadge = document.getElementById("suggestor-badge");
    els.basketSelect = document.getElementById("basket-select");
    els.basketAdd = document.getElementById("basket-add");
    els.basketChips = document.getElementById("basket-chips");
    els.basketWarning = document.getElementById("basket-warning");
    els.suggestorLoading = document.getElementById("suggestor-loading");
    els.suggestorList = document.getElementById("suggestor-list");
    els.suggestorEmpty = document.getElementById("suggestor-empty");
    els.suggestorError = document.getElementById("suggestor-error");

    els.etfOverlay.hidden = true;
    document.body.classList.remove("is-locked");

    document.querySelectorAll(".segmented__btn").forEach(function (btn) {
      btn.addEventListener("click", function () {
        switchMarket(btn.dataset.market);
      });
    });

    document.querySelectorAll(".grid__th--sortable").forEach(function (th) {
      th.addEventListener("click", function () {
        applySort(th.dataset.sort);
      });
    });

    els.searchForm.addEventListener("submit", function (e) {
      e.preventDefault();
      searchByTicker(els.searchInput.value);
    });

    els.searchInput.addEventListener("input", filterRows);

    // Deep dive: botão "+" na coluna de composição abre o modal direto na aba
    els.gridBody.addEventListener("click", function (e) {
      var diveBtn = e.target.closest("[data-dive]");
      if (diveBtn) {
        e.stopPropagation();
        selectEtf(diveBtn.dataset.dive, "composition");
      }
    });

    els.suggestorToggle.addEventListener("click", function () {
      state.suggestorOpen = !state.suggestorOpen;
      els.suggestorBody.hidden = !state.suggestorOpen;
      els.suggestor.classList.toggle("suggestor--open", state.suggestorOpen);
      els.suggestorToggle.setAttribute("aria-expanded", state.suggestorOpen ? "true" : "false");
    });

    els.basketAdd.addEventListener("click", function () {
      addToBasket(els.basketSelect.value);
    });

    els.basketSelect.addEventListener("keydown", function (e) {
      if (e.key === "Enter") {
        e.preventDefault();
        addToBasket(els.basketSelect.value);
      }
    });

    els.basketChips.addEventListener("click", function (e) {
      var removeBtn = e.target.closest("[data-remove]");
      if (removeBtn) {
        removeFromBasket(removeBtn.dataset.remove);
      }
    });

    els.chartRangeGroup.addEventListener("click", function (e) {
      var btn = e.target.closest(".ranges__btn");
      if (!btn) {
        return;
      }
      state.chartRange = btn.dataset.range;
      els.chartRangeGroup.querySelectorAll(".ranges__btn").forEach(function (b) {
        b.classList.toggle("ranges__btn--active", b === btn);
      });
      if (state.selectedTicker) {
        loadChart(state.market, state.selectedTicker, state.chartRange);
      }
    });

    els.detailTabs.forEach(function (btn) {
      btn.addEventListener("click", function () {
        switchDetailTab(btn.dataset.tab);
      });
    });

    els.detailClose.addEventListener("click", function (e) {
      e.preventDefault();
      e.stopPropagation();
      closeDetail();
    });

    els.etfOverlay.querySelector("[data-close]").addEventListener("click", function (e) {
      e.preventDefault();
      closeDetail();
    });

    document.addEventListener("keydown", function (e) {
      if (e.key === "Escape" && !els.etfOverlay.hidden) {
        closeDetail();
      }
      if (e.key === "/" && document.activeElement !== els.searchInput) {
        e.preventDefault();
        els.searchInput.focus();
      }
    });

    startClock();
    loadMarket("BR");
  }

  /* ---------- Cabeçalho: relógio do pregão ---------- */

  function startClock() {
    tickClock();
    setInterval(tickClock, 1000);
  }

  function tickClock() {
    var tz = MARKET_TZ[state.market];
    els.sessionLabel.textContent = MARKET_VENUE[state.market];
    els.sessionClock.textContent = new Date().toLocaleTimeString("pt-BR", {
      timeZone: tz,
      hour12: false
    });

    var isOpen = state.etfs.some(function (etf) {
      return etf.sessionStatus === "OPEN";
    });
    els.sessionDot.classList.toggle("session__dot--open", isOpen);
  }

  /* ---------- Mercado ---------- */

  function switchMarket(market) {
    if (state.market === market) {
      return;
    }
    state.market = market;
    state.selectedTicker = null;
    state.selectedEtf = null;
    state.searchedTickers = {};
    state.newsCache = {};
    state.enrichCache = { composition: {}, sentiment: {} };
    state.enrichRunId += 1;
    state.compCache = {};

    document.querySelectorAll(".segmented__btn").forEach(function (btn) {
      btn.classList.toggle("segmented__btn--active", btn.dataset.market === market);
    });

    els.searchInput.value = "";
    els.searchError.hidden = true;
    closeDetail();
    loadMarket(market);
  }

  function loadMarket(market) {
    state.market = market;
    state.searchedTickers = {};
    els.cardsTitle.textContent = MARKET_LABEL[market];
    els.cardsStatus.textContent = "Carregando…";
    els.cardsError.hidden = true;
    els.searchError.hidden = true;
    els.gridBody.innerHTML = "";
    els.tapeTrack.innerHTML = "";

    listEtfs(market)
      .then(function (etfs) {
        state.etfs = etfs;
        renderTape(etfs);
        renderGrid();
        enrichRows(etfs);
        restoreBasket();
      })
      .catch(function (err) {
        els.cardsStatus.textContent = "Falha na carga";
        els.cardsError.hidden = false;
        els.cardsError.textContent = err.message;
      });
  }

  /* ---------- Busca ---------- */

  function normalizeTickerInput(raw) {
    if (!raw) {
      return "";
    }
    return raw.trim().toUpperCase().replace(/\.SA$/i, "");
  }

  function searchByTicker(rawTicker) {
    var ticker = normalizeTickerInput(rawTicker);
    els.searchError.hidden = true;

    if (!ticker) {
      els.searchError.hidden = false;
      els.searchError.textContent = "Informe um ticker para consultar.";
      return;
    }

    els.searchBtn.disabled = true;
    els.cardsStatus.textContent = "Consultando " + ticker + "…";

    getEtf(state.market, ticker)
      .then(function (etf) {
        addSearchedEtf(etf);
        els.searchInput.value = ticker;
        filterRows();
        selectEtf(etf.ticker);
      })
      .catch(function (err) {
        els.searchError.hidden = false;
        els.searchError.textContent = "Ticker não encontrado ou indisponível: " + err.message;
        updateStatus();
      })
      .finally(function () {
        els.searchBtn.disabled = false;
      });
  }

  function addSearchedEtf(etf) {
    var existing = state.etfs.findIndex(function (e) {
      return e.ticker === etf.ticker;
    });

    if (existing === -1) {
      state.etfs.unshift(etf);
    } else {
      state.etfs[existing] = etf;
    }

    state.searchedTickers[etf.ticker] = true;
    renderGrid();
  }

  /* ---------- Fita de cotações ---------- */

  function renderTape(etfs) {
    if (!etfs.length) {
      els.tapeTrack.innerHTML = "";
      return;
    }

    var markup = etfs.map(function (etf) {
      var pct = etf.dailyChangePercent;
      var dir = pct > 0 ? "up" : (pct < 0 ? "down" : "flat");
      var arrow = pct > 0 ? "▲" : (pct < 0 ? "▼" : "•");
      var pctText = pct != null ? Math.abs(Number(pct)).toFixed(2) + "%" : "—";
      return "<span class=\"tape__item\">"
        + "<span class=\"tape__sym\">" + escapeHtml(etf.ticker) + "</span>"
        + "<span class=\"tape__px\">" + formatNumber(etf.lastPrice) + "</span>"
        + "<span class=\"tape__chg tape__chg--" + dir + "\">" + arrow + " " + pctText + "</span>"
        + "</span>";
    }).join("");

    // Duplicado para que a rolagem de -50% seja contínua.
    els.tapeTrack.innerHTML = markup + markup;
  }

  /* ---------- Tabela ---------- */

  function applySort(key) {
    if (!key) {
      return;
    }
    if (state.sortKey === key) {
      state.sortDir = state.sortDir === "asc" ? "desc" : "asc";
    } else {
      state.sortKey = key;
      state.sortDir = key === "ticker" ? "asc" : "desc";
    }
    renderGrid();
  }

  function sortedEtfs() {
    var key = state.sortKey;
    var factor = state.sortDir === "asc" ? 1 : -1;

    return state.etfs.slice().sort(function (a, b) {
      var va = a[key];
      var vb = b[key];

      if (key === "ticker") {
        return String(va || "").localeCompare(String(vb || "")) * factor;
      }
      if (va == null && vb == null) return 0;
      if (va == null) return 1;
      if (vb == null) return -1;
      return (Number(va) - Number(vb)) * factor;
    });
  }

  function renderGrid() {
    document.querySelectorAll(".grid__th--sortable").forEach(function (th) {
      th.classList.remove("grid__th--asc", "grid__th--desc");
      if (th.dataset.sort === state.sortKey) {
        th.classList.add(state.sortDir === "asc" ? "grid__th--asc" : "grid__th--desc");
      }
    });

    els.gridBody.innerHTML = "";

    sortedEtfs().forEach(function (etf) {
      var row = document.createElement("tr");
      row.className = "row";
      row.dataset.ticker = etf.ticker;
      if (etf.ticker === state.selectedTicker) {
        row.classList.add("row--active");
      }

      var flag = state.searchedTickers[etf.ticker]
        ? "<span class=\"cell-sym__flag\">CONSULTA</span>"
        : "";

      row.innerHTML =
        "<td><span class=\"cell-sym\">"
          + "<span class=\"cell-sym__code\">" + escapeHtml(etf.ticker) + "</span>" + flag
        + "</span></td>" +
        "<td class=\"cell-desc\" title=\"" + escapeHtml(etf.name || "") + "\">"
          + escapeHtml(etf.name || "—") + "</td>" +
        "<td class=\"num num--strong\">" + formatMoney(etf.lastPrice, etf.currency) + "</td>" +
        "<td class=\"num\">" + deltaChip(etf.dailyChangePercent) + "</td>" +
        "<td class=\"num num--muted\">" + formatNumber(etf.openPrice) + "</td>" +
        "<td>" + dayBand(etf) + "</td>" +
        "<td class=\"num num--muted\">" + formatVolumeCompact(etf.volume) + "</td>" +
        "<td class=\"mix-cell\">" + mixSkeleton(etf.ticker) + "</td>" +
        "<td class=\"gauge-cell\">" + gaugeSkeleton(etf.ticker) + "</td>" +
        "<td class=\"row__go\">›</td>";

      fillEnrichedCells(row, etf.ticker);

      row.addEventListener("click", function () {
        selectEtf(etf.ticker);
      });

      els.gridBody.appendChild(row);
    });

    filterRows();
  }

  function deltaChip(percent) {
    if (percent == null) {
      return "<span class=\"delta delta--flat\">—</span>";
    }
    var value = Number(percent);
    var dir = value > 0 ? "up" : (value < 0 ? "down" : "flat");
    var sign = value > 0 ? "+" : (value < 0 ? "−" : "");
    return "<span class=\"delta delta--" + dir + "\">"
      + sign + Math.abs(value).toFixed(2) + "%</span>";
  }

  function dayBand(etf) {
    var low = etf.dayLow;
    var high = etf.dayHigh;
    var last = etf.lastPrice;

    if (low == null || high == null || last == null || Number(high) <= Number(low)) {
      return "<span class=\"band--empty\">—</span>";
    }

    var ratio = (Number(last) - Number(low)) / (Number(high) - Number(low));
    var pct = Math.max(0, Math.min(1, ratio)) * 100;

    return "<div class=\"band\">"
      + "<div class=\"band__track\">"
        + "<div class=\"band__fill\" style=\"width:" + pct.toFixed(1) + "%\"></div>"
        + "<div class=\"band__pin\" style=\"left:" + pct.toFixed(1) + "%\"></div>"
      + "</div>"
      + "<div class=\"band__legend\"><span>" + formatNumber(low)
        + "</span><span>" + formatNumber(high) + "</span></div>"
      + "</div>";
  }

  /* ---------- Enriquecimento: composição + sentimento ---------- */

  function mixSkeleton(ticker) {
    return "<span class=\"mix mix--loading\" data-mix=\"" + escapeHtml(ticker) + "\">"
      + "<span class=\"mix__bar\"></span>"
      + "</span>";
  }

  function gaugeSkeleton(ticker) {
    return "<span class=\"gauge gauge--loading\" data-gauge=\"" + escapeHtml(ticker) + "\">"
      + gaugeSvg(0, "neutral")
      + "<span class=\"gauge__label\">—</span>"
      + "</span>";
  }

  function gaugeSvg(score, label) {
    var arcLength = 69.1;
    var clamped = Math.max(-100, Math.min(100, score));
    var filled = ((clamped + 100) / 200) * arcLength;
    var color = label === "bullish" ? "#0f7b4a" : (label === "bearish" ? "#c62828" : "#8b91ad");
    var angle = (clamped / 100) * 90;

    return "<svg width=\"60\" height=\"34\" viewBox=\"0 0 60 34\" aria-hidden=\"true\">"
      + "<path class=\"gauge__arc-bg\" d=\"M8 26 A22 22 0 0 1 52 26\"/>"
      + "<path class=\"gauge__arc\" d=\"M8 26 A22 22 0 0 1 52 26\""
      + " stroke=\"" + color + "\""
      + " stroke-dasharray=\"" + arcLength + "\""
      + " stroke-dashoffset=\"" + (arcLength - filled).toFixed(1) + "\"/>"
      + "<line class=\"gauge__needle\" x1=\"30\" y1=\"26\" x2=\"30\" y2=\"11\""
      + " style=\"transform: rotate(" + angle + "deg)\"/>"
      + "</svg>";
  }

  function fillEnrichedCells(row, ticker) {
    var mixCell = row.querySelector("[data-mix]");
    var gaugeCell = row.querySelector("[data-gauge]");

    var comp = state.enrichCache.composition[ticker];
    if (comp !== undefined && mixCell) {
      mixCell.outerHTML = mixHtml(comp, ticker);
    }
    var sentiment = state.enrichCache.sentiment[ticker];
    if (sentiment !== undefined && gaugeCell) {
      gaugeCell.outerHTML = gaugeHtml(sentiment);
    }
  }

  function enrichRows(etfs) {
    var runId = ++state.enrichRunId;
    etfs.forEach(function (etf) {
      var ticker = etf.ticker;
      var market = state.market;
      var key = market + ":" + ticker;

      if (!(key in state.enrichCache.composition)) {
        getEtfComposition(market, ticker)
          .then(function (comp) {
            if (runId !== state.enrichRunId) return;
            state.enrichCache.composition[key] = comp;
            patchCell("mix", ticker, mixHtml(comp, ticker));
          })
          .catch(function () {
            if (runId !== state.enrichRunId) return;
            state.enrichCache.composition[key] = null;
            patchCell("mix", ticker, mixHtml(null, ticker));
          });
      } else {
        patchCell("mix", ticker, mixHtml(state.enrichCache.composition[key], ticker));
      }

      if (!(key in state.enrichCache.sentiment)) {
        getEtfSentiment(market, ticker)
          .then(function (sent) {
            if (runId !== state.enrichRunId) return;
            state.enrichCache.sentiment[key] = sent;
            patchCell("gauge", ticker, gaugeHtml(sent));
          })
          .catch(function () {
            if (runId !== state.enrichRunId) return;
            state.enrichCache.sentiment[key] = null;
            patchCell("gauge", ticker, gaugeHtml(null));
          });
      } else {
        patchCell("gauge", ticker, gaugeHtml(state.enrichCache.sentiment[key]));
      }
    });
  }

  function patchCell(kind, ticker, html) {
    var node = document.querySelector("[data-" + kind + "=\"" + ticker + "\"]");
    if (node) {
      node.outerHTML = html;
    }
  }

  function mixHtml(comp, ticker) {
    if (!comp || !comp.holdings || comp.holdings.length === 0) {
      return "<span class=\"mix mix--empty\" data-mix=\"" + escapeHtml(ticker) + "\">"
        + "s/ carteira"
        + "<button type=\"button\" class=\"mix__plus\" data-dive=\"" + escapeHtml(ticker)
        + "\" title=\"Deep dive da composição\">+</button>"
        + "</span>";
    }

    var top = comp.holdings.slice(0, 5);
    var total = top.reduce(function (sum, h) { return sum + Number(h.weight || 0); }, 0);

    var segs = top.map(function (h, i) {
      var pct = total > 0 ? (Number(h.weight) / total) * 100 : 0;
      return "<span class=\"mix__seg\" style=\"width:" + pct.toFixed(1) + "%\""
        + " title=\"" + escapeHtml(h.symbol) + " — "
        + Number(h.weight).toFixed(1).replace(".", ",") + "%\"></span>";
    }).join("");

    var leader = top[0];
    var label = escapeHtml(leader.symbol) + " "
      + Number(leader.weight).toFixed(1).replace(".", ",") + "%";

    return "<span class=\"mix\" data-mix=\"" + escapeHtml(ticker) + "\">"
      + "<span class=\"mix__bar\">" + segs + "</span>"
      + "<span class=\"mix__top\">" + label + "</span>"
      + "<button type=\"button\" class=\"mix__plus\" data-dive=\"" + escapeHtml(ticker)
      + "\" title=\"Deep dive da composição\">+</button>"
      + "</span>";
  }

  function gaugeHtml(sent) {
    if (!sent) {
      return "<span class=\"gauge gauge--loading\">"
        + gaugeSvg(0, "neutral")
        + "<span class=\"gauge__label\">indisp.</span>"
        + "</span>";
    }
    var label = String(sent.label || "NEUTRAL").toLowerCase();
    var title = sent.analyzed > 0
      ? (sent.analyzed + " manchetes · " + sent.bullishHits + " pos. / " + sent.bearishHits + " neg.")
      : "sem manchetes recentes";
    return "<span class=\"gauge\" title=\"" + escapeHtml(title) + "\">"
      + gaugeSvg(sent.score, label)
      + "<span class=\"gauge__label gauge__label--" + label + "\">"
      + (label === "bullish" ? "Bullish" : (label === "bearish" ? "Bearish" : "Neutro"))
      + "</span>"
      + "</span>";
  }

  function filterRows() {
    var query = normalizeTickerInput(els.searchInput.value);
    var visible = 0;

    document.querySelectorAll(".row").forEach(function (row) {
      var ticker = row.dataset.ticker || "";
      var matches = !query || ticker.indexOf(query) !== -1;
      row.hidden = !matches;
      if (matches) {
        visible++;
      }
    });

    els.gridEmpty.hidden = visible > 0 || state.etfs.length === 0;
    updateStatus(visible);
  }

  function updateStatus(visible) {
    if (state.etfs.length === 0) {
      els.cardsStatus.textContent = "Sem ativos";
      return;
    }
    var searched = Object.keys(state.searchedTickers).length;
    var text = (visible == null ? state.etfs.length : visible) + " de "
      + state.etfs.length + " ativos";
    if (searched > 0) {
      text += " · " + searched + " via consulta";
    }
    els.cardsStatus.textContent = text;
  }

  /* ---------- Seleção e detalhe ---------- */

  function selectEtf(ticker, initialTab) {
    state.selectedTicker = ticker;
    state.pendingTab = initialTab || "overview";
    els.cardsError.hidden = true;
    els.searchError.hidden = true;

    document.querySelectorAll(".row").forEach(function (row) {
      row.classList.toggle("row--active", row.dataset.ticker === ticker);
    });

    var cached = state.etfs.find(function (e) { return e.ticker === ticker; });
    if (cached) {
      showDetail(cached);
      loadChart(state.market, ticker, state.chartRange);
      return;
    }

    getEtf(state.market, ticker)
      .then(function (etf) {
        addSearchedEtf(etf);
        showDetail(etf);
        loadChart(state.market, ticker, state.chartRange);
      })
      .catch(function (err) {
        closeDetail();
        els.searchError.hidden = false;
        els.searchError.textContent = err.message;
      });
  }

  function showDetail(etf) {
    state.selectedEtf = etf;
    els.etfOverlay.hidden = false;
    document.body.classList.add("is-locked");
    els.chartError.hidden = true;
    switchDetailTab(state.pendingTab || "overview");
    resetNewsPanel();
    resetCompositionPanel();

    els.detailMarket.textContent = MARKET_VENUE[etf.market] || etf.market;
    els.detailTicker.textContent = etf.ticker;
    els.detailName.textContent = etf.name || "—";
    els.detailPrice.textContent = formatMoney(etf.lastPrice, etf.currency);
    els.detailChange.innerHTML = fullDelta(etf.dailyChange, etf.dailyChangePercent, etf.currency);
    els.detailSession.textContent = formatSessionStatus(
      etf.sessionStatus, etf.expectedClosePrice, etf.lastPrice);

    els.statOpen.textContent = formatMoney(etf.openPrice, etf.currency);
    els.statPreviousClose.textContent = formatMoney(etf.previousClose, etf.currency);
    els.statExpectedClose.textContent = formatMoney(etf.expectedClosePrice, etf.currency);
    els.statDailyChange.innerHTML = fullDelta(etf.dailyChange, etf.dailyChangePercent, etf.currency);
    els.statDayHigh.textContent = formatMoney(etf.dayHigh, etf.currency);
    els.statDayLow.textContent = formatMoney(etf.dayLow, etf.currency);
    els.statCurrency.textContent = etf.currency || "—";
    els.statVolume.textContent = formatVolume(etf.volume);
  }

  function fullDelta(change, percent, currency) {
    if (change == null && percent == null) {
      return "<span class=\"delta delta--flat\">—</span>";
    }
    var ref = change != null ? Number(change) : Number(percent);
    var dir = ref > 0 ? "up" : (ref < 0 ? "down" : "flat");
    var sign = ref > 0 ? "+" : (ref < 0 ? "−" : "");
    var parts = [];
    if (change != null) {
      parts.push(sign + formatMoney(Math.abs(Number(change)), currency));
    }
    if (percent != null) {
      parts.push(sign + Math.abs(Number(percent)).toFixed(2) + "%");
    }
    return "<span class=\"delta delta--" + dir + "\">" + parts.join("  ") + "</span>";
  }

  function formatSessionStatus(status, expectedClose, lastPrice) {
    if (status === "OPEN") {
      return "Pregão aberto · projeção de fechamento com base no movimento intraday";
    }
    if (status === "PRE_MARKET") {
      return "Pré-mercado · projeção indisponível";
    }
    if (status === "POST_MARKET") {
      return "After-market · último preço de referência";
    }
    if (expectedClose != null && lastPrice != null && expectedClose === lastPrice) {
      return "Pregão encerrado · fechamento confirmado";
    }
    return "Pregão encerrado";
  }

  function closeDetail() {
    state.selectedTicker = null;
    state.selectedEtf = null;
    destroyPriceChart();
    els.etfOverlay.hidden = true;
    document.body.classList.remove("is-locked");
    document.querySelectorAll(".row").forEach(function (row) {
      row.classList.remove("row--active");
    });
  }

  function switchDetailTab(tab) {
    if (!tab) {
      return;
    }

    state.activeTab = tab;
    els.detailTabs.forEach(function (btn) {
      var isActive = btn.dataset.tab === tab;
      btn.classList.toggle("switcher__btn--active", isActive);
      btn.setAttribute("aria-selected", isActive ? "true" : "false");
    });

    els.detailTabOverview.hidden = tab !== "overview";
    els.detailTabComposition.hidden = tab !== "composition";
    els.detailTabNews.hidden = tab !== "news";

    if (tab === "news" && state.selectedTicker) {
      loadNews(state.market, state.selectedTicker);
    }
    if (tab === "composition" && state.selectedTicker) {
      loadCompositionPanel(state.market, state.selectedTicker);
    }
  }

  /* ---------- Notícias ---------- */

  function resetNewsPanel() {
    state.newsRequestId += 1;
    els.newsList.innerHTML = "";
    els.newsLoading.hidden = true;
    els.newsEmpty.hidden = true;
    els.newsError.hidden = true;
  }

  /* ---------- Sugestor de portfólio ---------- */

  function basketStorageKey() {
    return "digs.basket." + state.market;
  }

  function restoreBasket() {
    try {
      var saved = JSON.parse(localStorage.getItem(basketStorageKey()) || "[]");
      var catalog = state.etfs.map(function (e) { return e.ticker; });
      state.basket = saved.filter(function (t) { return catalog.indexOf(t) !== -1; });
    } catch (_e) {
      state.basket = [];
    }
    renderBasket();
    if (state.basket.length > 0) {
      loadSuggestions();
    } else {
      renderSuggestions(null);
    }
  }

  function addToBasket(ticker) {
    if (!ticker || state.basket.indexOf(ticker) !== -1) {
      return;
    }
    state.basket.push(ticker);
    persistBasket();
    renderBasket();
    loadSuggestions();
  }

  function removeFromBasket(ticker) {
    state.basket = state.basket.filter(function (t) { return t !== ticker; });
    persistBasket();
    renderBasket();
    if (state.basket.length > 0) {
      loadSuggestions();
    } else {
      renderSuggestions(null);
    }
  }

  function persistBasket() {
    try {
      localStorage.setItem(basketStorageKey(), JSON.stringify(state.basket));
    } catch (_e) { /* armazenamento indisponível */ }
  }

  function renderBasket() {
    // Seletor: catálogo menos o que já está na cesta
    var options = state.etfs
      .filter(function (etf) { return state.basket.indexOf(etf.ticker) === -1; })
      .map(function (etf) {
        return "<option value=\"" + escapeHtml(etf.ticker) + "\">"
          + escapeHtml(etf.ticker) + " — " + escapeHtml(shortName(etf.name)) + "</option>";
      });
    els.basketSelect.innerHTML = options.length
      ? options.join("")
      : "<option value=\"\">Catálogo completo na cesta</option>";
    els.basketAdd.disabled = options.length === 0;

    els.basketChips.innerHTML = state.basket.map(function (ticker) {
      return "<span class=\"chip\">" + escapeHtml(ticker)
        + "<button type=\"button\" class=\"chip__remove\" data-remove=\""
        + escapeHtml(ticker) + "\" aria-label=\"Remover " + escapeHtml(ticker) + "\">×</button>"
        + "</span>";
    }).join("");

    els.suggestorBadge.hidden = state.basket.length === 0;
    els.suggestorBadge.textContent = state.basket.length;
  }

  function shortName(name) {
    if (!name) {
      return "";
    }
    return name.length > 26 ? name.slice(0, 24) + "…" : name;
  }

  function loadSuggestions() {
    var requestId = ++state.suggestorRequestId;
    els.suggestorList.innerHTML = "";
    els.suggestorEmpty.hidden = true;
    els.suggestorError.hidden = true;
    els.suggestorLoading.hidden = false;
    els.basketWarning.hidden = true;

    getDiversification(state.market, state.basket)
      .then(function (advice) {
        if (requestId !== state.suggestorRequestId) {
          return;
        }
        renderSuggestions(advice);
      })
      .catch(function (err) {
        if (requestId !== state.suggestorRequestId) {
          return;
        }
        els.suggestorLoading.hidden = true;
        els.suggestorError.hidden = false;
        els.suggestorError.textContent = "Sugestões indisponíveis: " + err.message;
      });
  }

  function renderSuggestions(advice) {
    els.suggestorLoading.hidden = true;
    els.suggestorError.hidden = true;
    els.suggestorList.innerHTML = "";
    els.basketWarning.hidden = true;

    if (!advice || !advice.basket || advice.basket.length === 0) {
      els.suggestorEmpty.hidden = false;
      return;
    }
    els.suggestorEmpty.hidden = true;

    var pair = advice.mostCorrelatedPair;
    if (pair && pair.correlation != null && pair.correlation >= 0.6) {
      els.basketWarning.hidden = false;
      els.basketWarning.textContent =
        "Concentração: " + pair.first + " × " + pair.second
        + " têm correlação " + formatCorr(pair.correlation)
        + " — oscilam quase juntos. Trocar um deles aumenta a resiliência.";
    }

    if (!advice.suggestions || advice.suggestions.length === 0) {
      els.suggestorEmpty.hidden = false;
      els.suggestorEmpty.textContent = "Sem candidatos fora da cesta para comparar.";
      return;
    }

    advice.suggestions.forEach(function (s) {
      var etf = state.etfs.find(function (e) { return e.ticker === s.ticker; });
      var item = document.createElement("li");
      item.className = "suggest";
      item.innerHTML =
        "<span class=\"suggest__ticker\">" + escapeHtml(s.ticker) + "</span>"
        + corrChip(s.avgCorrelation)
        + "<span class=\"suggest__name\">" + escapeHtml(etf ? etf.name || "" : "") + "</span>"
        + "<span class=\"suggest__why\">" + escapeHtml(s.rationale || "") + "</span>";
      item.addEventListener("click", function () {
        selectEtf(s.ticker);
      });
      item.style.cursor = "pointer";
      els.suggestorList.appendChild(item);
    });
  }

  function corrChip(corr) {
    if (corr == null) {
      return "<span class=\"suggest__corr suggest__corr--na\">s/ dados</span>";
    }
    var level = corr < 0.3 ? "low" : (corr < 0.6 ? "mid" : "high");
    return "<span class=\"suggest__corr suggest__corr--" + level
      + "\" title=\"Correlação média com a cesta (Pearson, 3 meses)\">"
      + "corr " + formatCorr(corr) + "</span>";
  }

  function formatCorr(corr) {
    return (corr > 0 ? "+" : "") + Number(corr).toFixed(2).replace(".", ",");
  }

  /* ---------- Deep dive: composição completa ---------- */

  function resetCompositionPanel() {
    state.compRequestId += 1;
    els.compBody.innerHTML = "";
    els.compIndex.textContent = "";
    els.compAsof.textContent = "";
    els.compLoading.hidden = true;
    els.compEmpty.hidden = true;
    els.compError.hidden = true;
    els.compNote.hidden = true;
  }

  function loadCompositionPanel(market, ticker) {
    var cacheKey = market + ":" + ticker;
    var cached = state.compCache[cacheKey];
    if (cached) {
      renderComposition(cached);
      return;
    }

    var requestId = ++state.compRequestId;
    resetCompositionPanel();
    state.compRequestId = requestId;
    els.compLoading.hidden = false;

    getEtfComposition(market, ticker)
      .then(function (comp) {
        if (requestId !== state.compRequestId) {
          return;
        }
        state.compCache[cacheKey] = comp;
        renderComposition(comp);
      })
      .catch(function (err) {
        if (requestId !== state.compRequestId) {
          return;
        }
        els.compLoading.hidden = true;
        els.compError.hidden = false;
        els.compError.textContent = "Composição indisponível: " + err.message;
      });
  }

  function renderComposition(comp) {
    els.compLoading.hidden = true;
    els.compError.hidden = true;
    els.compBody.innerHTML = "";

    els.compIndex.textContent = comp.indexTracked
      ? "Índice de referência: " + comp.indexTracked
      : "Índice não informado";
    els.compAsof.textContent = comp.asOf ? "Posição: " + comp.asOf : "";

    if (comp.note) {
      els.compNote.hidden = false;
      els.compNote.textContent = comp.note;
    }

    if (!comp.holdings || comp.holdings.length === 0) {
      els.compEmpty.hidden = false;
      els.compEmpty.textContent =
        "Ativo fora do catálogo curado — a composição completa ainda não foi mapeada.";
      return;
    }

    els.compEmpty.hidden = true;
    var maxWeight = Number(comp.holdings[0].weight || 1);

    comp.holdings.forEach(function (h) {
      var weight = Number(h.weight || 0);
      var row = document.createElement("tr");
      row.innerHTML =
        "<td class=\"comp-table__rank\">" + h.rank + "</td>" +
        "<td><span class=\"comp-table__symbol\">" + escapeHtml(h.symbol) + "</span>"
          + "<span class=\"comp-table__name\">" + escapeHtml(h.name || "") + "</span></td>" +
        "<td class=\"comp-table__sector\">" + escapeHtml(h.sector || "—") + "</td>" +
        "<td class=\"comp-table__num\">" + weight.toFixed(1).replace(".", ",") + "%</td>" +
        "<td><div class=\"comp-bar\"><div class=\"comp-bar__fill\""
          + " style=\"width:" + Math.max(2, (weight / maxWeight) * 100).toFixed(1) + "%\"></div></div></td>";
      els.compBody.appendChild(row);
    });
  }

  function loadNews(market, ticker) {
    var cacheKey = market + ":" + ticker;
    var cached = state.newsCache[cacheKey];
    if (cached) {
      renderNews(cached);
      return;
    }

    var requestId = ++state.newsRequestId;
    els.newsList.innerHTML = "";
    els.newsEmpty.hidden = true;
    els.newsError.hidden = true;
    els.newsLoading.hidden = false;

    getEtfNews(market, ticker, 4)
      .then(function (news) {
        if (requestId !== state.newsRequestId) {
          return;
        }
        state.newsCache[cacheKey] = news;
        renderNews(news);
      })
      .catch(function (err) {
        if (requestId !== state.newsRequestId) {
          return;
        }
        els.newsLoading.hidden = true;
        els.newsError.hidden = false;
        els.newsError.textContent = "Publicações indisponíveis: " + err.message;
      });
  }

  function renderNews(news) {
    els.newsLoading.hidden = true;
    els.newsError.hidden = true;
    els.newsList.innerHTML = "";

    if (!news.items || news.items.length === 0) {
      els.newsEmpty.hidden = false;
      return;
    }

    els.newsEmpty.hidden = true;
    news.items.forEach(function (item) {
      var article = document.createElement("a");
      article.className = "feed__item";
      article.href = item.url;
      article.target = "_blank";
      article.rel = "noopener noreferrer";

      var meta = (item.publisher || "Fonte desconhecida")
        + (item.publishedAt ? " · " + formatRelativeDate(item.publishedAt) : "");

      article.innerHTML =
        "<p class=\"feed__title\">" + escapeHtml(item.title) + "</p>" +
        "<p class=\"feed__meta\">" + escapeHtml(meta) + "</p>";

      els.newsList.appendChild(article);
    });
  }

  function formatRelativeDate(isoDate) {
    var date = new Date(isoDate);
    if (Number.isNaN(date.getTime())) {
      return "";
    }
    var diffHours = Math.floor((Date.now() - date.getTime()) / 3600000);
    if (diffHours < 1) {
      return "agora";
    }
    if (diffHours < 24) {
      return "há " + diffHours + "h";
    }
    var diffDays = Math.floor(diffHours / 24);
    if (diffDays === 1) {
      return "há 1 dia";
    }
    if (diffDays < 7) {
      return "há " + diffDays + " dias";
    }
    return date.toLocaleDateString("pt-BR");
  }

  /* ---------- Gráfico ---------- */

  function loadChart(market, ticker, range) {
    els.chartError.hidden = true;
    getEtfHistory(market, ticker, range, "1d")
      .then(function (history) {
        renderPriceChart(els.chartCanvas, history, history.currency);
      })
      .catch(function (err) {
        destroyPriceChart();
        els.chartError.hidden = false;
        els.chartError.textContent = "Gráfico indisponível: " + err.message;
      });
  }

  /* ---------- Formatação ---------- */

  function formatNumber(value) {
    if (value == null) {
      return "—";
    }
    return new Intl.NumberFormat("pt-BR", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    }).format(value);
  }

  function formatVolumeCompact(value) {
    if (value == null) {
      return "—";
    }
    var n = Number(value);
    if (n >= 1e9) return (n / 1e9).toFixed(2).replace(".", ",") + "B";
    if (n >= 1e6) return (n / 1e6).toFixed(2).replace(".", ",") + "M";
    if (n >= 1e3) return (n / 1e3).toFixed(1).replace(".", ",") + "K";
    return new Intl.NumberFormat("pt-BR").format(n);
  }

  function escapeHtml(text) {
    var div = document.createElement("div");
    div.textContent = text;
    return div.innerHTML;
  }
})();
