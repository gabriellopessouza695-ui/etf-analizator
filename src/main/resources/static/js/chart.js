let priceChart = null;

function formatChartLabel(timestamp) {
  const date = new Date(timestamp * 1000);
  return date.toLocaleDateString("pt-BR", { day: "2-digit", month: "short" });
}

function renderPriceChart(canvas, history, currency) {
  if (priceChart) {
    priceChart.destroy();
    priceChart = null;
  }

  const labels = history.points.map(function (p) {
    return formatChartLabel(p.timestamp);
  });
  const closeData = history.points.map(function (p) {
    return p.close;
  });
  const openData = history.points.map(function (p) {
    return p.open;
  });

  const datasets = [{
    label: "Fechamento (" + currency + ")",
    data: closeData,
    borderColor: "#7c3aed",
    backgroundColor: "rgba(124, 58, 237, 0.14)",
    fill: true,
    tension: 0.3,
    pointRadius: history.range === "5d" ? 3 : 0,
    pointHoverRadius: 4,
    borderWidth: 2
  }];

  if (history.range === "5d" && openData.some(function (v) { return v != null; })) {
    datasets.push({
      label: "Abertura (" + currency + ")",
      data: openData,
      borderColor: "#1e1b4b",
      backgroundColor: "transparent",
      fill: false,
      tension: 0.3,
      pointRadius: 3,
      pointHoverRadius: 4,
      borderWidth: 2,
      borderDash: [4, 4]
    });
  }

  const ctx = canvas.getContext("2d");
  priceChart = new Chart(ctx, {
    type: "line",
    data: {
      labels: labels,
      datasets: datasets
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      interaction: { mode: "index", intersect: false },
      plugins: {
        legend: { display: history.range === "5d" },
        tooltip: {
          callbacks: {
            label: function (ctx) {
              return formatMoney(ctx.parsed.y, currency);
            }
          }
        }
      },
      scales: {
        x: {
          ticks: {
            maxTicksLimit: 6,
            color: "#8b91ad",
            font: { size: 10, family: "JetBrains Mono, monospace" }
          },
          grid: { display: false },
          border: { color: "#cfd4e6" }
        },
        y: {
          position: "right",
          ticks: {
            color: "#8b91ad",
            font: { size: 10, family: "JetBrains Mono, monospace" },
            callback: function (value) {
              return formatMoney(value, currency);
            }
          },
          grid: { color: "rgba(20, 23, 46, 0.06)" },
          border: { display: false }
        }
      }
    }
  });
}

function destroyPriceChart() {
  if (priceChart) {
    priceChart.destroy();
    priceChart = null;
  }
}

function formatMoney(value, currency) {
  if (value == null) {
    return "—";
  }
  try {
    return new Intl.NumberFormat("pt-BR", {
      style: "currency",
      currency: currency || "USD",
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    }).format(value);
  } catch (_e) {
    return String(value);
  }
}

function formatVolume(value) {
  if (value == null) {
    return "—";
  }
  return new Intl.NumberFormat("pt-BR").format(value);
}
