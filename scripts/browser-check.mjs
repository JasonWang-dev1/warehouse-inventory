import { mkdir, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';

const args = process.argv.slice(2);
const urlArg = args.find((arg) => arg.startsWith('--url='));
const BASE_URL = urlArg ? urlArg.slice('--url='.length) : (process.env.APP_URL || 'http://localhost:8090');
const DEBUG_URL = process.env.CHROME_DEBUG_URL || 'http://127.0.0.1:9222';
const RUN_E2E = args.includes('--e2e') || process.env.E2E === '1';
const sleep = (ms) => new Promise((resolvePromise) => setTimeout(resolvePromise, ms));

const targetResponse = await fetch(`${DEBUG_URL}/json/new?about:blank`, { method: 'PUT' });
const target = await targetResponse.json();
const socket = new WebSocket(target.webSocketDebuggerUrl);
const pending = new Map();
const runtimeErrors = [];
let commandId = 0;

await new Promise((resolvePromise, reject) => {
  socket.addEventListener('open', resolvePromise, { once: true });
  socket.addEventListener('error', reject, { once: true });
});

socket.addEventListener('message', (event) => {
  const message = JSON.parse(event.data);
  if (message.id) {
    const entry = pending.get(message.id);
    if (!entry) return;
    pending.delete(message.id);
    if (message.error) entry.reject(new Error(message.error.message));
    else entry.resolve(message.result);
    return;
  }
  if (message.method === 'Runtime.exceptionThrown') {
    runtimeErrors.push(message.params.exceptionDetails?.exception?.description
      || message.params.exceptionDetails?.text || 'Runtime exception');
  }
  if (message.method === 'Runtime.consoleAPICalled' && message.params.type === 'error') {
    runtimeErrors.push(message.params.args.map((arg) => arg.value || arg.description).join(' '));
  }
});

function send(method, params = {}) {
  const id = ++commandId;
  return new Promise((resolvePromise, reject) => {
    pending.set(id, { resolve: resolvePromise, reject });
    socket.send(JSON.stringify({ id, method, params }));
  });
}

async function evaluate(expression) {
  const result = await send('Runtime.evaluate', {
    expression,
    returnByValue: true,
    awaitPromise: true
  });
  if (result.exceptionDetails) {
    throw new Error(result.exceptionDetails.text || 'Evaluation failed');
  }
  return result.result.value;
}

async function waitFor(expression, timeout = 7000) {
  const started = Date.now();
  while (Date.now() - started < timeout) {
    if (await evaluate(expression)) return;
    await sleep(100);
  }
  throw new Error(`Timed out waiting for: ${expression}`);
}

async function navigate(path) {
  await send('Page.navigate', { url: `${BASE_URL}${path}` });
  await waitFor("document.readyState === 'complete' && !!document.querySelector('.page-title') && !document.querySelector('.loading-state')");
  await sleep(250);
}

async function pageSnapshot(route) {
  return evaluate(`(() => ({
    route: ${JSON.stringify(route)},
    title: document.querySelector('.page-title')?.textContent?.trim() || '',
    viewportWidth: window.innerWidth,
    clientWidth: document.documentElement.clientWidth,
    visualWidth: window.visualViewport?.width || 0,
    screenWidth: window.screen?.width || 0,
    narrowMedia: window.matchMedia('(max-width: 440px)').matches,
    statColumns: getComputedStyle(document.querySelector('.stat-grid') || document.body).gridTemplateColumns,
    documentWidth: document.documentElement.scrollWidth,
    overflow: document.documentElement.scrollWidth > window.innerWidth + 1,
    panels: document.querySelectorAll('.panel').length
  }))()`);
}

async function screenshot(fileName) {
  const result = await send('Page.captureScreenshot', {
    format: 'png',
    fromSurface: true,
    captureBeyondViewport: false
  });
  await mkdir(resolve('docs/screenshots'), { recursive: true });
  await writeFile(resolve('docs/screenshots', fileName), Buffer.from(result.data, 'base64'));
}

async function clickSelector(selector) {
  const clicked = await evaluate(`(() => {
    const element = document.querySelector(${JSON.stringify(selector)});
    if (!element || element.disabled) return false;
    element.click();
    return true;
  })()`);
  if (!clicked) throw new Error(`Unable to click: ${selector}`);
}

async function setField(selector, value, eventName = 'input') {
  const changed = await evaluate(`(() => {
    const element = document.querySelector(${JSON.stringify(selector)});
    if (!element) return false;
    element.value = ${JSON.stringify(String(value))};
    element.dispatchEvent(new Event(${JSON.stringify(eventName)}, { bubbles: true }));
    return true;
  })()`);
  if (!changed) throw new Error(`Unable to set field: ${selector}`);
}

async function selectByText(selector, text) {
  const selected = await evaluate(`(() => {
    const select = document.querySelector(${JSON.stringify(selector)});
    if (!select) return false;
    const option = [...select.options].find((item) => item.textContent.includes(${JSON.stringify(text)}));
    if (!option) return false;
    select.value = option.value;
    select.dispatchEvent(new Event('change', { bubbles: true }));
    return true;
  })()`);
  if (!selected) throw new Error(`Unable to select "${text}" in ${selector}`);
}

async function resetBrowserSession() {
  await send('Page.navigate', { url: `${BASE_URL}/?auth-check=1#/dashboard` });
  await waitFor("document.readyState === 'complete'");
  await evaluate("localStorage.removeItem('warehouse_inventory_token_v1')");
  await send('Page.reload', { ignoreCache: true });
  await waitFor("document.readyState === 'complete' && (!!document.querySelector('#auth-form') || !!document.querySelector('.app-shell'))");
  await sleep(200);
}

async function authenticateFromUi(registerNew) {
  if (await evaluate("!!document.querySelector('.app-shell')")) return registerNew ? 'register' : 'login';
  if (registerNew) {
    await clickSelector('[data-action="auth-mode"][data-mode="register"]');
    await waitFor("!!document.querySelector('#auth-form[data-mode=\"register\"]')");
    await setField('#auth-display-name', '端到端用户');
    await setField('#auth-username', 'e2e_user');
    await setField('#auth-password', 'e2e_pass123');
    await setField('#auth-confirm-password', 'e2e_pass123');
    await evaluate("document.querySelector('#auth-form').requestSubmit()");
    await waitFor("!!document.querySelector('.app-shell') && !document.querySelector('.loading-state')");
    return 'register';
  }
  await clickSelector('[data-action="fill-demo"]');
  await evaluate("document.querySelector('#auth-form').requestSubmit()");
  await waitFor("!!document.querySelector('.app-shell') && !document.querySelector('.loading-state')");
  return 'login';
}

await send('Page.enable');
await send('Runtime.enable');
await send('Emulation.setDeviceMetricsOverride', {
  width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false
});

await resetBrowserSession();
const authUi = {
  loginTitle: await evaluate("document.querySelector('.auth-head h1')?.textContent?.trim() || ''"),
  submitLabel: await evaluate("document.querySelector('#auth-form [type=\"submit\"]')?.textContent?.trim() || ''")
};
await screenshot('login.png');
await clickSelector('[data-action="auth-mode"][data-mode="register"]');
await waitFor("!!document.querySelector('#auth-form[data-mode=\"register\"]')");
authUi.registerTitle = await evaluate("document.querySelector('.auth-head h1')?.textContent?.trim() || ''");
authUi.registerSubmitLabel = await evaluate("document.querySelector('#auth-form [type=\"submit\"]')?.textContent?.trim() || ''");
await screenshot('register.png');
await clickSelector('[data-action="auth-mode"][data-mode="login"]');
await waitFor("!!document.querySelector('#auth-form[data-mode=\"login\"]')");
const authenticatedVia = await authenticateFromUi(RUN_E2E);

const routes = ['dashboard', 'products', 'inbound', 'outbound', 'stocktakes', 'movements', 'alerts', 'reports'];
const desktop = [];
for (const route of routes) {
  await navigate(`/#/${route}`);
  desktop.push(await pageSnapshot(route));
}

await navigate('/#/products');
await evaluate("document.querySelector('[data-action=\"open-product-modal\"]')?.click()");
await waitFor("!!document.querySelector('#product-form')");
const productModalTitle = await evaluate("document.querySelector('#product-form h3')?.textContent?.trim()");
await evaluate("document.querySelector('#product-form [data-action=\"modal-close\"]')?.click()");

await navigate('/#/inbound');
await evaluate("document.querySelector('[data-action=\"open-inbound-modal\"]')?.click()");
await waitFor("!!document.querySelector('#order-form #order-lines .line-row')");
const inboundModalTitle = await evaluate("document.querySelector('#order-form h3')?.textContent?.trim()");
const inboundOptionCount = await evaluate("document.querySelectorAll('#order-form [data-role=\"order-product\"] option').length");
const inboundLineCount = await evaluate("document.querySelectorAll('#order-form #order-lines .line-row').length");
await evaluate("document.querySelector('#order-form [data-action=\"modal-close\"]')?.click()");

await send('Emulation.setDeviceMetricsOverride', {
  width: 390, height: 844, screenWidth: 390, screenHeight: 844, deviceScaleFactor: 1, mobile: true
});
await send('Page.navigate', { url: `${BASE_URL}/?mobile=1#/dashboard` });
await waitFor("document.readyState === 'complete' && !!document.querySelector('.page-title') && !document.querySelector('.loading-state')");
await sleep(300);
const mobileDashboard = await pageSnapshot('mobile-dashboard');
await screenshot('mobile-dashboard.png');
const mobileRoutes = [];
for (const route of routes.slice(1)) {
  await send('Page.navigate', { url: `${BASE_URL}/?mobile-${route}=1#/${route}` });
  await waitFor("document.readyState === 'complete' && !!document.querySelector('.page-title') && !document.querySelector('.loading-state')");
  await sleep(150);
  mobileRoutes.push(await pageSnapshot(`mobile-${route}`));
}
await send('Page.navigate', { url: `${BASE_URL}/?mobile-nav=1#/dashboard` });
await waitFor("document.readyState === 'complete' && !!document.querySelector('[data-action=\"toggle-sidebar\"]') && !document.querySelector('.loading-state')");
await evaluate("document.querySelector('[data-action=\"toggle-sidebar\"]')?.click()");
await waitFor("!!document.querySelector('.sidebar.open')");
const mobileNavigation = await evaluate(`(() => {
  const sidebar = document.querySelector('.sidebar.open');
  const rect = sidebar?.getBoundingClientRect();
  return { open: !!sidebar, left: rect?.left ?? -1, right: rect?.right ?? -1, width: rect?.width ?? 0 };
})()`);
await screenshot('mobile-navigation.png');
await evaluate("document.querySelector('.sidebar-overlay')?.click()");
await waitFor("!document.querySelector('.sidebar.open')");

let logoutUi = null;
if (!RUN_E2E) {
  await send('Emulation.setDeviceMetricsOverride', {
    width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false
  });
  await navigate('/#/dashboard');
  await clickSelector('[data-action="logout"]');
  await waitFor("!!document.querySelector('#auth-form')");
  logoutUi = await evaluate(`(() => ({
    returnedToLogin: !!document.querySelector('#auth-form[data-mode="login"]'),
    tokenRemoved: !localStorage.getItem('warehouse_inventory_token_v1')
  }))()`);
}

let e2e = null;
if (RUN_E2E) {
  await send('Emulation.setDeviceMetricsOverride', {
    width: 1440, height: 1000, deviceScaleFactor: 1, mobile: false
  });

  await navigate('/?e2e=1#/products');
  await clickSelector('.page-actions [data-action="open-product-modal"]');
  await waitFor("!!document.querySelector('#product-form')");
  await setField('#pf-code', 'E2E-001');
  await setField('#pf-unit', '箱');
  await setField('#pf-name', '端到端测试件');
  await setField('#pf-specification', 'E2E-SPEC / 标准箱');
  await setField('#pf-safety', '5');
  await setField('#pf-initial', '10');
  await setField('#pf-cost', '20');
  await evaluate("document.querySelector('#product-form').requestSubmit()");
  await waitFor("!document.querySelector('#product-form') && [...document.querySelectorAll('tbody tr')].some((row) => row.textContent.includes('E2E-001'))");
  const createdProduct = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); return (await (await fetch('/api/products?keyword=E2E-001', { headers: { Authorization: 'Bearer ' + token } })).json()).data[0]; })()");

  await navigate('/?e2e=2#/inbound');
  await clickSelector('.page-actions [data-action="open-inbound-modal"]');
  await waitFor("!!document.querySelector('#order-form #order-lines .line-row')");
  await selectByText('#order-form [data-role="order-product"]', 'E2E-001');
  await setField('#of-party', 'E2E供应商');
  await setField('#order-form [data-role="order-qty"]', '5');
  await setField('#order-form [data-role="order-price"]', '25');
  await evaluate("document.querySelector('#order-form').requestSubmit()");
  await waitFor("!document.querySelector('#order-form') && [...document.querySelectorAll('tbody tr')].some((row) => row.textContent.includes('E2E供应商'))");
  await evaluate(`(() => {
    const row = [...document.querySelectorAll('tbody tr')].find((item) => item.textContent.includes('E2E供应商'));
    row?.querySelector('[data-action="approve-order"]')?.click();
    return !!row;
  })()`);
  await waitFor("!!document.querySelector('[data-action=\"confirm-modal\"]')");
  await clickSelector('[data-action="confirm-modal"]');
  await waitFor("!document.querySelector('.modal') && [...document.querySelectorAll('tbody tr')].some((row) => row.textContent.includes('E2E供应商') && row.textContent.includes('已审核'))");
  const afterInbound = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); return (await (await fetch('/api/products?keyword=E2E-001', { headers: { Authorization: 'Bearer ' + token } })).json()).data[0]; })()");

  await navigate('/?e2e=3#/outbound');
  await clickSelector('.page-actions [data-action="open-outbound-modal"]');
  await waitFor("!!document.querySelector('#order-form #order-lines .line-row')");
  await selectByText('#order-form [data-role="order-product"]', 'E2E-001');
  await setField('#of-party', 'E2E车间');
  await setField('#order-form [data-role="order-qty"]', '20');
  await setField('#order-form [data-role="order-price"]', '30');
  await evaluate("document.querySelector('#order-form').requestSubmit()");
  await waitFor("[...document.querySelectorAll('.toast.error')].some((item) => item.textContent.includes('库存不足'))");
  const insufficientBlocked = await evaluate("!!document.querySelector('#order-form')");
  await setField('#order-form [data-role="order-qty"]', '5');
  await evaluate("document.querySelector('#order-form').requestSubmit()");
  await waitFor("!document.querySelector('#order-form') && [...document.querySelectorAll('tbody tr')].some((row) => row.textContent.includes('E2E车间'))");
  await evaluate(`(() => {
    const row = [...document.querySelectorAll('tbody tr')].find((item) => item.textContent.includes('E2E车间'));
    row?.querySelector('[data-action="approve-order"]')?.click();
    return !!row;
  })()`);
  await waitFor("!!document.querySelector('[data-action=\"confirm-modal\"]')");
  await clickSelector('[data-action="confirm-modal"]');
  await waitFor("!document.querySelector('.modal') && [...document.querySelectorAll('tbody tr')].some((row) => row.textContent.includes('E2E车间') && row.textContent.includes('已审核'))");
  const afterOutbound = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); return (await (await fetch('/api/products?keyword=E2E-001', { headers: { Authorization: 'Bearer ' + token } })).json()).data[0]; })()");

  await navigate('/?e2e=4#/stocktakes');
  await clickSelector('.page-actions [data-action="open-stocktake-modal"]');
  await waitFor("!!document.querySelector('#stocktake-form .line-row')");
  await selectByText('#stocktake-form [data-role="stocktake-product"]', 'E2E-001');
  await setField('#stocktake-form [data-role="stocktake-actual"]', '9');
  const stocktakeDiff = await evaluate("document.querySelector('#stocktake-form [data-role=\"diff\"]')?.textContent?.trim()");
  await evaluate("document.querySelector('#stocktake-form').requestSubmit()");
  await waitFor("!document.querySelector('#stocktake-form') && !!document.querySelector('[data-action=\"view-stocktake\"]')");
  const stocktakeId = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); const data = (await (await fetch('/api/stocktakes?status=DRAFT', { headers: { Authorization: 'Bearer ' + token } })).json()).data; return data.find((view) => view.items.some((item) => item.productCode === 'E2E-001'))?.order.id || 0; })()");
  await clickSelector(`[data-action="view-stocktake"][data-id="${stocktakeId}"]`);
  await waitFor("!!document.querySelector('.modal [data-action=\"approve-stocktake\"]')");
  await clickSelector('.modal [data-action="approve-stocktake"]');
  await waitFor("!!document.querySelector('[data-action=\"confirm-modal\"]')");
  await clickSelector('[data-action="confirm-modal"]');
  await waitFor("!document.querySelector('.modal')");
  const afterStocktake = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); return (await (await fetch('/api/products?keyword=E2E-001', { headers: { Authorization: 'Bearer ' + token } })).json()).data[0]; })()");

  await navigate('/?e2e=5#/products');
  await evaluate(`(() => {
    const row = [...document.querySelectorAll('tbody tr')].find((item) => item.textContent.includes('E2E-001'));
    row?.querySelector('[data-action="open-product-modal"]')?.click();
    return !!row;
  })()`);
  await waitFor("!!document.querySelector('#product-form[data-mode=\"edit\"]')");
  await setField('#pf-safety', '12');
  await evaluate("document.querySelector('#product-form').requestSubmit()");
  await waitFor("!document.querySelector('#product-form')");

  await navigate('/?e2e=6#/alerts');
  const alertState = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); const data = (await (await fetch('/api/alerts?openOnly=true', { headers: { Authorization: 'Bearer ' + token } })).json()).data; return data.find((item) => item.productCode === 'E2E-001') || null; })()");
  const alertRowVisible = await evaluate("[...document.querySelectorAll('tbody tr')].some((row) => row.textContent.includes('E2E-001'))");

  await navigate('/?e2e=7#/reports');
  const reportRow = await evaluate("(async () => { const token = localStorage.getItem('warehouse_inventory_token_v1'); const month = new Date().toISOString().slice(0, 7); const data = (await (await fetch('/api/reports/monthly?month=' + month, { headers: { Authorization: 'Bearer ' + token } })).json()).data; return data.rows.find((row) => row.productCode === 'E2E-001') || null; })()");

  e2e = {
    createdProduct,
    afterInbound,
    insufficientBlocked,
    afterOutbound,
    stocktakeDiff,
    afterStocktake,
    alertState,
    alertRowVisible,
    reportRow
  };
}

const report = {
  authUi,
  authenticatedVia,
  desktop,
  mobileDashboard,
  mobileRoutes,
  mobileNavigation,
  logoutUi,
  modals: { productModalTitle, inboundModalTitle, inboundOptionCount, inboundLineCount },
  e2e,
  runtimeErrors
};

console.log(JSON.stringify(report, null, 2));
socket.close();
