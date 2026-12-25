const $ = (id) => document.getElementById(id);
const colors = {
  Food: "#82d4af",
  Home: "#7c85ea",
  Transport: "#ffbd67",
  Shopping: "#f78d82",
  Health: "#52b6d2",
  Leisure: "#cf98ed",
  Salary: "#92cb49",
  Other: "#abb9c5",
};
const today = new Date();
const date = new Date(today - today.getTimezoneOffset() * 60000)
  .toISOString()
  .slice(0, 10);
const money = (cents) =>
  (cents / 100).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }) + " zł";
const cents = (amount) => Math.round(amount * 100);
const editor = $("editor"),
  fields = editor.elements;
let registering = false,
  editing,
  ledger;
$("month").value = date.slice(0, 7);
for (const category of Object.keys(colors)) {
  fields.category.add(new Option(category));
  $("filter").add(new Option(category));
}

async function api(path, method = "GET", data) {
  const response = await fetch("/api/" + path, {
    method,
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  if (response.status === 401 && path === "me") return null;
  if (response.status === 401 && path !== "login") {
    location.reload();
    return;
  }
  if (!response.ok)
    throw Error(
      {
        401: "Incorrect username or password.",
        409: "Username already taken.",
        400: "Check the entered values.",
        404: "Transaction no longer available. Refresh the page.",
      }[response.status] || "Request failed. Please try again.",
    );
  const text = await response.text();
  if (text) return JSON.parse(text);
}
window.addEventListener("unhandledrejection", (event) =>
  alert(event.reason.message),
);

$("switch").onclick = () => {
  registering = !registering;
  $("heading").textContent = $("submitAuth").textContent = registering
    ? "Create account"
    : "Sign in";
  $("switch").textContent = registering
    ? "Back to sign in"
    : "Create an account";
  $("auth").elements.password.autocomplete = registering
    ? "new-password"
    : "current-password";
};
$("auth").onsubmit = async (event) => {
  event.preventDefault();
  const user = await api(
    registering ? "register" : "login",
    "POST",
    Object.fromEntries(new FormData(event.target)),
  );
  event.target.reset();
  show(user);
};
$("logout").onclick = async () => {
  await api("session", "DELETE");
  location.reload();
};

function show(user) {
  $("welcome").hidden = !!user;
  $("dashboard").hidden = $("logout").hidden = !user;
  if (user) {
    $("who").textContent = user.username;
    refresh();
  }
}
async function refresh() {
  const month = $("month").value;
  if (!month) return;
  const result = await api("transactions?month=" + month);
  if (month !== $("month").value) return;
  ledger = result;
  let income = 0,
    expenses = 0;
  const groups = {};
  for (const item of ledger.entries) {
    const value = cents(item.amount);
    if (item.income) income += value;
    else {
      expenses += value;
      groups[item.category] = (groups[item.category] || 0) + value;
    }
  }
  $("total").textContent = money(income - expenses);
  $("earned").textContent = money(income);
  $("spent").textContent = money(expenses);
  const limit = cents(ledger.budget);
  $("budgetText").textContent = limit
    ? money(expenses) + " / " + money(limit)
    : "No limit set";
  $("bar").value = limit ? expenses / limit : 0;
  $("remaining").textContent = !limit
    ? "Set a monthly spending target."
    : money(Math.abs(limit - expenses)) +
      (limit >= expenses ? " left to spend" : " over budget");
  drawChart(groups, expenses);
  renderRows();
}
function drawChart(groups, total) {
  $("legend").replaceChildren();
  let start = 0,
    segments = [];
  for (const [category, value] of Object.entries(groups).sort(
    (a, b) => b[1] - a[1],
  )) {
    const end = start + (100 * value) / total;
    segments.push(colors[category] + " " + start + "% " + end + "%");
    const line = document.createElement("div");
    line.innerHTML = "<i></i><span></span><b></b>";
    line.firstChild.style.background = colors[category];
    line.children[1].textContent =
      category + " · " + Math.round(end - start) + "%";
    line.lastChild.textContent = money(value);
    $("legend").append(line);
    start = end;
  }
  $("ring").style.background = total
    ? "conic-gradient(" + segments.join(",") + ")"
    : "#eef1ee";
  $("percent").textContent = total
    ? Object.keys(groups).length + " types"
    : "No expenses";
}
function renderRows() {
  const rows = $("rows");
  rows.replaceChildren();
  for (const item of ledger.entries) {
    if ($("filter").value && $("filter").value !== item.category) continue;
    const row = document.createElement("button");
    row.className = "item";
    row.innerHTML =
      '<span class="badge"></span><span><b></b><em></em></span><b></b><span>›</span>';
    row.firstChild.style.background = colors[item.category] + "44";
    row.firstChild.textContent = item.income ? "↙" : "↗";
    row.querySelector("b").textContent = item.title;
    row.querySelector("em").textContent = item.category + " · " + item.booked;
    row.children[2].textContent =
      (item.income ? "+" : "−") + money(cents(item.amount));
    row.onclick = () => openEditor(item);
    rows.append(row);
  }
  if (!rows.childElementCount)
    rows.textContent = "No transactions for this selection.";
}
function openEditor(item = {}, budget = false) {
  editing = item.id;
  editor.reset();
  $("formTitle").textContent = budget
    ? "Monthly budget"
    : editing
      ? "Edit transaction"
      : "New transaction";
  $("details").hidden = $("details").disabled = budget;
  $("remove").hidden = !editing;
  fields.amount.min = budget ? 0 : 0.01;
  fields.amount.value = budget ? ledger.budget : (item.amount ?? "");
  fields.title.value = item.title || "";
  fields.category.value = item.category || "Food";
  fields.type.value = item.income ? "Income" : "Expense";
  fields.booked.value =
    item.booked ||
    ($("month").value === date.slice(0, 7) ? date : $("month").value + "-01");
  $("modal").showModal();
}
$("month").onchange = refresh;
$("filter").onchange = renderRows;
$("add").onclick = () => openEditor();
$("limit").onclick = () => openEditor({}, true);
$("close").onclick = () => $("modal").close();
$("remove").onclick = async () => {
  if (!confirm("Delete this transaction?")) return;
  await api("transactions/" + editing, "DELETE");
  $("modal").close();
  refresh();
};
editor.onsubmit = async (event) => {
  event.preventDefault();
  const data = Object.fromEntries(new FormData(editor));
  if ($("details").disabled)
    await api("budget?month=" + $("month").value, "PUT", data);
  else {
    data.income = data.type === "Income";
    delete data.type;
    await api(
      editing ? "transactions/" + editing : "transactions",
      editing ? "PUT" : "POST",
      data,
    );
    $("month").value = data.booked.slice(0, 7);
    $("filter").value = "";
  }
  $("modal").close();
  refresh();
};
api("me").then(show);
