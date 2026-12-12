// Painel web da API de ordens de serviço. JavaScript puro, sem frameworks.

const ROTULOS = {
  ABERTA: "Aberta",
  EM_ANALISE: "Em análise",
  AGUARDANDO_APROVACAO: "Aguardando aprovação",
  AGUARDANDO_PECA: "Aguardando peça",
  EM_REPARO: "Em reparo",
  PRONTA: "Pronta",
  ENTREGUE: "Entregue",
  CANCELADA: "Cancelada",
};

const reais = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const dataHora = new Intl.DateTimeFormat("pt-BR", { dateStyle: "short", timeStyle: "short" });
const $ = (sel) => document.querySelector(sel);

// Escapa texto vindo da API antes de colocar no HTML.
function esc(valor) {
  return String(valor ?? "").replace(/[&<>"']/g, (c) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[c]);
}

async function api(metodo, caminho, corpo) {
  const resp = await fetch(caminho, {
    method: metodo,
    headers: corpo ? { "Content-Type": "application/json" } : {},
    body: corpo ? JSON.stringify(corpo) : undefined,
  });
  const dados = await resp.json();
  if (!resp.ok) throw new Error(dados.erro || `Erro ${resp.status}`);
  return dados;
}

let timerAviso;
function avisar(msg, erro = false) {
  const el = $("#aviso");
  el.textContent = msg;
  el.className = "visivel" + (erro ? " erro" : "");
  clearTimeout(timerAviso);
  timerAviso = setTimeout(() => (el.className = ""), 3000);
}

async function carregarResumo() {
  const r = await api("GET", "/api/resumo");
  const ativos = Object.entries(r.porStatus)
    .filter(([s]) => s !== "ENTREGUE" && s !== "CANCELADA")
    .reduce((t, [, n]) => t + n, 0);
  const cartoes = [
    ["Total de OS", r.total],
    ["Em andamento", ativos],
    ["Prontas p/ retirada", r.porStatus.PRONTA],
    ["Valor em andamento", reais.format(r.valorEmAndamento)],
    ["Valor entregue", reais.format(r.valorEntregue)],
  ];
  $("#resumo").innerHTML = cartoes
    .map(([rotulo, valor]) => `<div class="cartao"><span>${esc(rotulo)}</span><strong>${esc(valor)}</strong></div>`)
    .join("");
}

async function carregarLista() {
  const params = new URLSearchParams();
  const busca = $("#busca").value.trim();
  const status = $("#filtro-status").value;
  if (busca) params.set("q", busca);
  if (status) params.set("status", status);
  const ordens = await api("GET", "/api/ordens?" + params);
  $("#lista").innerHTML = ordens
    .map((o) => `
      <tr data-id="${o.id}">
        <td>${o.id}</td>
        <td>${esc(o.cliente)}</td>
        <td>${esc(o.aparelho)}</td>
        <td><span class="etiqueta ${esc(o.status)}">${esc(ROTULOS[o.status])}</span></td>
        <td>${o.orcamento == null ? "—" : reais.format(o.orcamento)}</td>
      </tr>`)
    .join("");
  $("#vazio").hidden = ordens.length > 0;
}

async function atualizar() {
  try {
    await Promise.all([carregarResumo(), carregarLista()]);
  } catch (e) {
    avisar(e.message, true);
  }
}

async function abrirDetalhe(id) {
  const o = await api("GET", `/api/ordens/${id}`);
  const podeOrcar = ["ABERTA", "EM_ANALISE", "AGUARDANDO_APROVACAO"].includes(o.status);
  const dlg = $("#detalhe");
  dlg.innerHTML = `
    <h2>OS nº ${o.id} · <span class="etiqueta ${esc(o.status)}">${esc(ROTULOS[o.status])}</span></h2>
    <dl>
      <dt>Cliente</dt><dd>${esc(o.cliente)}${o.telefone ? " · " + esc(o.telefone) : ""}</dd>
      <dt>Aparelho</dt><dd>${esc(o.aparelho)} (${esc(o.tipo.toLowerCase())})</dd>
      <dt>Defeito relatado</dt><dd>${esc(o.defeitoRelatado)}</dd>
      <dt>Diagnóstico</dt><dd>${esc(o.diagnostico) || "—"}</dd>
      <dt>Orçamento</dt><dd>${o.orcamento == null ? "—" : reais.format(o.orcamento)}</dd>
    </dl>
    ${podeOrcar ? `
      <form class="linha" id="form-orcamento">
        <label>Valor (R$) <input name="valor" type="number" min="0" step="0.01" required value="${o.orcamento ?? ""}"></label>
        <label>Diagnóstico <input name="diagnostico" value="${esc(o.diagnostico)}"></label>
        <button type="submit" class="secundario">Salvar</button>
      </form>` : ""}
    <div class="acoes">
      ${o.proximosStatus.map((s) =>
        `<button data-status="${s}" class="${s === "CANCELADA" ? "perigo" : ""}">${esc(ROTULOS[s])}</button>`).join("")}
      <button class="secundario" data-fechar>Fechar</button>
    </div>
    <h2>Histórico</h2>
    <ol class="historico">
      ${o.historico.map((h) => `
        <li><time>${dataHora.format(new Date(h.quando))}</time> · ${esc(h.descricao)}
        ${h.observacao ? " — " + esc(h.observacao) : ""}</li>`).join("")}
    </ol>`;

  dlg.querySelector("[data-fechar]").onclick = () => dlg.close();
  dlg.querySelectorAll("[data-status]").forEach((b) => {
    b.onclick = async () => {
      const obs = b.dataset.status === "CANCELADA" ? prompt("Motivo do cancelamento:") : null;
      if (b.dataset.status === "CANCELADA" && obs === null) return;
      try {
        await api("PATCH", `/api/ordens/${o.id}/status`, { status: b.dataset.status, observacao: obs });
        avisar("Status atualizado");
        await atualizar();
        abrirDetalhe(o.id);
      } catch (e) {
        avisar(e.message, true);
      }
    };
  });
  const formOrc = dlg.querySelector("#form-orcamento");
  if (formOrc) {
    formOrc.onsubmit = async (ev) => {
      ev.preventDefault();
      const f = new FormData(formOrc);
      try {
        await api("PUT", `/api/ordens/${o.id}/orcamento`, {
          valor: Number(f.get("valor")),
          diagnostico: f.get("diagnostico"),
        });
        avisar("Orçamento salvo");
        await atualizar();
        abrirDetalhe(o.id);
      } catch (e) {
        avisar(e.message, true);
      }
    };
  }
  if (!dlg.open) dlg.showModal();
}

// --- eventos ---------------------------------------------------------------

for (const [valor, rotulo] of Object.entries(ROTULOS)) {
  $("#filtro-status").insertAdjacentHTML("beforeend", `<option value="${valor}">${esc(rotulo)}</option>`);
}

$("#form-nova").addEventListener("submit", async (ev) => {
  ev.preventDefault();
  const form = ev.target;
  try {
    const os = await api("POST", "/api/ordens", Object.fromEntries(new FormData(form)));
    form.reset();
    avisar(`OS nº ${os.id} aberta`);
    await atualizar();
  } catch (e) {
    avisar(e.message, true);
  }
});

let timerBusca;
$("#busca").addEventListener("input", () => {
  clearTimeout(timerBusca);
  timerBusca = setTimeout(carregarLista, 250);
});
$("#filtro-status").addEventListener("change", carregarLista);
$("#lista").addEventListener("click", (ev) => {
  const linha = ev.target.closest("tr[data-id]");
  if (linha) abrirDetalhe(linha.dataset.id).catch((e) => avisar(e.message, true));
});

atualizar();
