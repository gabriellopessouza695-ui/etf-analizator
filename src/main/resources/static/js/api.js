const API_BASE = "/v1/etfs";

async function fetchJson(url) {
  const response = await fetch(url);
  if (!response.ok) {
    let message = "HTTP " + response.status;
    try {
      const body = await response.json();
      if (body.message) {
        message = body.message;
      }
    } catch (_e) {
      /* corpo não-JSON */
    }
    throw new Error(message);
  }
  return response.json();
}

function listEtfs(market) {
  return fetchJson(API_BASE + "?market=" + encodeURIComponent(market));
}

function getEtf(market, ticker) {
  return fetchJson(
    API_BASE + "/" + encodeURIComponent(market) + "/" + encodeURIComponent(ticker)
  );
}

function getEtfHistory(market, ticker, range, interval) {
  range = range || "1mo";
  interval = interval || "1d";
  const params = new URLSearchParams({ range: range, interval: interval });
  return fetchJson(
    API_BASE + "/" + encodeURIComponent(market) + "/" + encodeURIComponent(ticker)
      + "/history?" + params
  );
}

function getEtfNews(market, ticker, limit) {
  limit = limit || 4;
  const params = new URLSearchParams({ limit: String(limit) });
  return fetchJson(
    API_BASE + "/" + encodeURIComponent(market) + "/" + encodeURIComponent(ticker)
      + "/news?" + params
  );
}

function getEtfComposition(market, ticker) {
  return fetchJson(
    API_BASE + "/" + encodeURIComponent(market) + "/" + encodeURIComponent(ticker)
      + "/composition"
  );
}

function getEtfSentiment(market, ticker) {
  return fetchJson(
    API_BASE + "/" + encodeURIComponent(market) + "/" + encodeURIComponent(ticker)
      + "/sentiment"
  );
}

function getDiversification(market, basket) {
  const params = new URLSearchParams();
  (basket || []).forEach(function (ticker) {
    params.append("basket", ticker);
  });
  return fetchJson(
    API_BASE + "/" + encodeURIComponent(market) + "/diversification?" + params
  );
}
