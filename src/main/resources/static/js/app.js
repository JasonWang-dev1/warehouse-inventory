(() => {
  'use strict';

  const ROUTES = {
    dashboard: { label: '仪表盘', title: '库存运营概览', desc: '实时库存、待办单据与补货预警' },
    products: { label: '商品档案', title: '商品档案', desc: '维护商品编码、规格与安全库存基准' },
    inbound: { label: '入库管理', title: '入库管理', desc: '采购入库登记、审核与撤销冲回' },
    outbound: { label: '出库管理', title: '出库管理', desc: '领用出库登记、库存校验与审核' },
    stocktakes: { label: '库存盘点', title: '库存盘点', desc: '录入实盘数量，审核后校准账面库存' },
    movements: { label: '库存流水', title: '库存流水', desc: '按商品、业务类型与日期追踪每一次库存变动' },
    alerts: { label: '预警补货', title: '库存预警与补货', desc: '关注低于安全库存的商品与建议补货量' },
    reports: { label: '进销存报表', title: '月度进销存报表', desc: '按期初、本期入库、本期出库与期末汇总库存' }
  };
  const BUSINESS_TYPES = [
    ['INITIAL', '期初建账'], ['INBOUND', '采购入库'], ['OUTBOUND', '销售出库'],
    ['INBOUND_REVERSAL', '入库撤销'], ['OUTBOUND_REVERSAL', '出库撤销'],
    ['STOCKTAKE_GAIN', '盘盈调整'], ['STOCKTAKE_LOSS', '盘亏调整']
  ];
  const STATUS_LABELS = {
    DRAFT: '待审核', APPROVED: '已审核', CANCELLED: '已撤销', OPEN: '待补货', RESOLVED: '已恢复'
  };
  const KIND_LABELS = { inbound: '入库单', outbound: '出库单', stocktake: '盘点单' };
  const TOKEN_KEY = 'warehouse_inventory_token_v1';

  const ICONS = {
    dashboard: '<rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/>',
    package: '<path d="m7.5 4.3 9 5.2"/><path d="M21 8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16Z"/><path d="m3.3 7 8.7 5 8.7-5"/><path d="M12 22V12"/>',
    inbound: '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
    outbound: '<path d="M12 15V3"/><path d="m7 8 5-5 5 5"/><path d="M5 21h14"/>',
    stocktake: '<rect x="5" y="4" width="14" height="17" rx="2"/><path d="M9 4V2h6v2"/><path d="m9 13 2 2 4-5"/>',
    movements: '<path d="M8 6h13"/><path d="M8 12h13"/><path d="M8 18h13"/><path d="M3 6h.01"/><path d="M3 12h.01"/><path d="M3 18h.01"/>',
    alert: '<path d="m21.7 18-8-14a2 2 0 0 0-3.4 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.7-3Z"/><path d="M12 9v4"/><path d="M12 17h.01"/>',
    report: '<path d="M3 3v18h18"/><path d="M7 16v-5"/><path d="M12 16V7"/><path d="M17 16v-8"/>',
    plus: '<path d="M12 5v14"/><path d="M5 12h14"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>',
    refresh: '<path d="M20 7v5h-5"/><path d="M4 17v-5h5"/><path d="M6.1 9A7 7 0 0 1 18.4 7L20 9"/><path d="M17.9 15A7 7 0 0 1 5.6 17L4 15"/>',
    check: '<path d="m5 12 4 4L19 6"/>',
    x: '<path d="M18 6 6 18"/><path d="m6 6 12 12"/>',
    trash: '<path d="M3 6h18"/><path d="M8 6V4h8v2"/><path d="m19 6-1 14H6L5 6"/><path d="M10 11v5"/><path d="M14 11v5"/>',
    edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z"/>',
    eye: '<path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/>',
    scan: '<path d="M3 7V5a2 2 0 0 1 2-2h2"/><path d="M17 3h2a2 2 0 0 1 2 2v2"/><path d="M21 17v2a2 2 0 0 1-2 2h-2"/><path d="M7 21H5a2 2 0 0 1-2-2v-2"/><path d="M7 12h10"/>',
    download: '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
    left: '<path d="m15 18-6-6 6-6"/>',
    right: '<path d="m9 18 6-6-6-6"/>',
    menu: '<path d="M4 6h16"/><path d="M4 12h16"/><path d="M4 18h16"/>',
    calendar: '<rect x="3" y="4" width="18" height="17" rx="2"/><path d="M16 2v4"/><path d="M8 2v4"/><path d="M3 10h18"/>',
    rotate: '<path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/>',
    box: '<path d="m21 8-9-5-9 5 9 5 9-5Z"/><path d="m3 8 9 5 9-5"/><path d="M3 8v8l9 5 9-5V8"/><path d="M12 13v8"/>',
    value: '<circle cx="12" cy="12" r="9"/><path d="M16 8.5c-.7-.8-1.8-1.5-3.5-1.5-2 0-3.5 1-3.5 2.5 0 3.5 7 1.5 7 5 0 1.5-1.5 2.5-3.5 2.5-1.8 0-3.1-.8-4-1.8"/><path d="M12 5v14"/>',
    layers: '<path d="m12 2 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5"/><path d="m3 17 9 5 9-5"/>',
    file: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8Z"/><path d="M14 2v6h6"/><path d="M8 13h8"/><path d="M8 17h6"/>',
    warehouse: '<path d="M3 21V8l9-5 9 5v13"/><path d="M7 21V11h10v10"/><path d="M10 21v-5h4v5"/>',
    logout: '<path d="M10 17l5-5-5-5"/><path d="M15 12H3"/><path d="M21 19V5"/>',
    user: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
    lock: '<rect x="4" y="11" width="16" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>'
  };

  const state = {
    route: parseRoute(),
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: null,
    authMode: 'login',
    authChecking: Boolean(localStorage.getItem(TOKEN_KEY)),
    loading: true,
    error: '',
    sidebarOpen: false,
    alertCount: 0,
    dashboard: null,
    products: [],
    activeProducts: [],
    allProducts: [],
    productFilter: { keyword: '', active: 'true' },
    inbound: { items: [], status: '', keyword: '' },
    outbound: { items: [], status: '', keyword: '' },
    stocktakes: { items: [], status: '', keyword: '' },
    movements: { data: null, productId: '', businessType: '', from: '', to: '', page: 1, size: 12 },
    alerts: [],
    report: { month: currentMonth(), data: null },
    confirmCallback: null
  };

  const currentOperator = () =>
    state.user?.displayName || state.user?.username || '仓库管理员';

  // 登录状态同时保存在内存和 localStorage，刷新页面后由 /api/auth/me 校验令牌有效性。
  function saveAuth(auth) {
    state.token = auth.token;
    state.user = auth.user;
    localStorage.setItem(TOKEN_KEY, auth.token);
  }

  function clearAuth() {
    state.token = '';
    state.user = null;
    state.loading = false;
    state.authChecking = false;
    localStorage.removeItem(TOKEN_KEY);
  }

  function parseRoute() {
    const raw = (window.location.hash || '#/dashboard').replace(/^#\/?/, '').split('?')[0];
    return ROUTES[raw] ? raw : 'dashboard';
  }

  function currentMonth() {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
  }

  function todayISO() {
    const now = new Date();
    return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
  }

  const icon = (name, cls = '') =>
    `<svg class="icon ${cls}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICONS[name] || ICONS.box}</svg>`;
  const esc = (value) => String(value ?? '').replace(/[&<>"']/g, (ch) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[ch]);
  const num = (value, digits = 3) => {
    const n = Number(value ?? 0);
    if (!Number.isFinite(n)) return '0';
    return n.toLocaleString('zh-CN', { minimumFractionDigits: 0, maximumFractionDigits: digits });
  };
  const money = (value) => `¥${Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
  const quantityValue = (value) => {
    const n = Number(value ?? 0);
    if (!Number.isFinite(n)) return '0';
    return String(Number(n.toFixed(3)));
  };
  const formatDate = (value, withTime = true) => {
    if (!value) return '—';
    if (/^\d{4}-\d{2}-\d{2}$/.test(String(value))) return String(value);
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return esc(value);
    const pad = (n) => String(n).padStart(2, '0');
    const base = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
    return withTime ? `${base} ${pad(date.getHours())}:${pad(date.getMinutes())}` : base;
  };
  const signedNum = (value) => {
    const n = Number(value || 0);
    return n > 0 ? `+${num(n)}` : num(n);
  };
  const statusBadge = (status) =>
    `<span class="badge badge-${String(status || '').toLowerCase()}">${esc(STATUS_LABELS[status] || status || '未知')}</span>`;
  const directionBadge = (direction) =>
    `<span class="badge badge-${direction === 'IN' ? 'in' : 'out'}">${direction === 'IN' ? '入库' : '出库'}</span>`;
  const pageQuery = (params) => {
    const search = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
      if (value !== '' && value !== null && value !== undefined) search.set(key, value);
    });
    return search.toString();
  };
  const productLabel = (product) => {
    if (!product) return '';
    return `${esc(product.code)} · ${esc(product.name)}（库存 ${num(product.currentStock)} ${esc(product.unit)}）`;
  };
  const productOptions = (selectedId = '') => `
    <option value="">请选择商品</option>
    ${state.activeProducts.map((product) => `
      <option value="${product.id}" ${String(product.id) === String(selectedId) ? 'selected' : ''}>
        ${esc(product.code)} · ${esc(product.name)}（库存 ${num(product.currentStock)} ${esc(product.unit)}）
      </option>
    `).join('')}
  `;

  async function api(path, options = {}) {
    const { method = 'GET', body, auth = true } = options;
    const headers = {};
    // 除登录/注册外，所有请求自动携带会话令牌。
    if (auth && state.token) headers.Authorization = `Bearer ${state.token}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    let response;
    try {
      response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (err) {
      throw new Error('无法连接服务器，请确认应用已启动');
    }
    let payload = null;
    try { payload = await response.json(); } catch (err) { /* non-json response */ }
    if (!response.ok || !payload || payload.success === false) {
      const failure = new Error(payload?.message || `请求失败（${response.status}）`);
      failure.status = response.status;
      // 会话过期时立即清理本地登录态并切回登录页，避免后续页面继续发起无效请求。
      if (response.status === 401 && auth) {
        clearAuth();
        renderApp();
      }
      throw failure;
    }
    return payload;
  }

  function showToast(message, type = 'info') {
    const root = document.getElementById('toast-root');
    if (!root) return;
    const node = document.createElement('div');
    node.className = `toast ${type}`;
    const mark = type === 'success' ? '✓' : type === 'error' ? '!' : 'i';
    node.innerHTML = `<span class="toast-mark">${mark}</span><span>${esc(message)}</span>`;
    root.appendChild(node);
    window.setTimeout(() => {
      node.classList.add('leaving');
      window.setTimeout(() => node.remove(), 220);
    }, 3300);
  }

  function openModal(html, size = '') {
    const root = document.getElementById('modal-root');
    root.innerHTML = `<div class="modal-backdrop" data-action="modal-backdrop"><div class="modal ${size}" role="dialog" aria-modal="true">${html}</div></div>`;
    document.body.style.overflow = 'hidden';
  }

  function closeModal() {
    const root = document.getElementById('modal-root');
    if (root) root.innerHTML = '';
    document.body.style.overflow = '';
    state.confirmCallback = null;
  }

  function openConfirm({ title, message, confirmText = '确认', danger = false, onConfirm }) {
    state.confirmCallback = onConfirm;
    openModal(`
      <div class="modal-head">
        <div><h3>${esc(title)}</h3></div>
        <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
      </div>
      <div class="modal-body"><p style="margin:0;color:var(--ink-soft);line-height:1.75">${esc(message)}</p></div>
      <div class="modal-foot">
        <button class="btn" type="button" data-action="modal-close">取消</button>
        <button class="btn ${danger ? 'btn-danger-solid' : 'btn-primary'}" type="button" data-action="confirm-modal">
          ${icon(danger ? 'alert' : 'check')}${esc(confirmText)}
        </button>
      </div>
    `);
  }

  function renderAuthChecking() {
    return `
      <div class="boot-screen">
        <div class="boot-mark" aria-hidden="true">${icon('warehouse')}</div>
        <strong>仓序</strong>
        <span>正在验证登录状态…</span>
      </div>
    `;
  }

  function renderAuthPage() {
    const registering = state.authMode === 'register';
    return `
      <div class="auth-screen">
        <section class="auth-card">
          <div class="auth-head">
            <div class="auth-brand">
              <div class="brand-mark">${icon('warehouse')}</div>
              <div><strong>仓序</strong><span>WAREHOUSE OPS</span></div>
            </div>
            <h1>${registering ? '创建仓库账号' : '登录仓库工作台'}</h1>
            <p>${registering ? '注册成功后自动进入库存工作台' : '输入账号密码继续处理库存业务'}</p>
          </div>
          <div class="auth-tabs" role="tablist">
            <button class="auth-tab ${!registering ? 'active' : ''}" type="button" data-action="auth-mode" data-mode="login" role="tab" aria-selected="${!registering}">登录</button>
            <button class="auth-tab ${registering ? 'active' : ''}" type="button" data-action="auth-mode" data-mode="register" role="tab" aria-selected="${registering}">注册</button>
          </div>
          <div class="auth-body">
            <form class="auth-fields" id="auth-form" data-mode="${registering ? 'register' : 'login'}">
              ${registering ? `
                <div class="field">
                  <label for="auth-display-name">显示名称</label>
                  <input class="input" id="auth-display-name" name="displayName" maxlength="60" autocomplete="name" placeholder="例如：仓库主管（选填）">
                </div>
              ` : ''}
              <div class="field">
                <label for="auth-username">用户名</label>
                <input class="input" id="auth-username" name="username" minlength="3" maxlength="30" pattern="[A-Za-z0-9_]{3,30}" autocomplete="username" required placeholder="3-30 位字母、数字或下划线">
              </div>
              <div class="field">
                <label for="auth-password">密码</label>
                <input class="input" id="auth-password" name="password" type="password" minlength="6" maxlength="64" autocomplete="${registering ? 'new-password' : 'current-password'}" required placeholder="至少 6 位">
              </div>
              ${registering ? `
                <div class="field">
                  <label for="auth-confirm-password">确认密码</label>
                  <input class="input" id="auth-confirm-password" name="confirmPassword" type="password" minlength="6" maxlength="64" autocomplete="new-password" required placeholder="再次输入密码">
                </div>
              ` : ''}
              <button class="btn btn-primary auth-submit" type="submit">${icon('check')}${registering ? '注册并登录' : '登录'}</button>
            </form>
            ${!registering ? `
              <div class="auth-demo">
                <span>演示账号</span><code>admin</code><span>/</span><code>admin123</code>
                <button class="btn btn-sm" type="button" data-action="fill-demo">填入</button>
              </div>
            ` : ''}
            <p class="auth-foot">登录会话有效期 7 天，退出后令牌立即失效</p>
          </div>
        </section>
      </div>
    `;
  }

  function renderApp() {
    const app = document.getElementById('app');
    if (!app) return;
    if (!state.user) {
      app.innerHTML = state.authChecking ? renderAuthChecking() : renderAuthPage();
      return;
    }
    const meta = ROUTES[state.route];
    const dateText = new Intl.DateTimeFormat('zh-CN', {
      year: 'numeric', month: 'long', day: 'numeric', weekday: 'short'
    }).format(new Date());
    const operatorName = currentOperator();
    const avatarText = Array.from(String(operatorName).trim())[0] || '仓';
    app.innerHTML = `
      <div class="app-shell">
        ${renderSidebar()}
        <div class="sidebar-overlay ${state.sidebarOpen ? 'show' : ''}" data-action="close-sidebar"></div>
        <div class="main-wrap">
          <header class="topbar">
            <div class="topbar-left">
              <button class="btn btn-icon btn-ghost mobile-menu" type="button" data-action="toggle-sidebar" title="打开导航">${icon('menu')}</button>
              <span class="topbar-title">${esc(meta.title)}</span>
              <span class="topbar-date">${esc(dateText)}</span>
            </div>
            <div class="topbar-right">
              <button class="btn btn-icon btn-ghost" type="button" data-action="refresh-page" title="刷新当前页面">${icon('refresh')}</button>
              <button class="operator-chip" type="button" data-action="logout" title="退出登录">
                <span class="operator-avatar">${esc(avatarText)}</span>
                <span>${esc(operatorName)}</span>
                ${icon('logout')}
              </button>
            </div>
          </header>
          <main class="page">
            <div class="view" id="page-content">
              ${state.loading ? renderLoading() : renderPage()}
            </div>
          </main>
        </div>
      </div>
    `;
  }

  function renderSidebar() {
    const nav = (route, iconName, count = null) => `
      <a class="nav-item ${state.route === route ? 'active' : ''}" href="#/${route}">
        ${icon(iconName, 'nav-icon')}
        <span>${ROUTES[route].label}</span>
        ${count !== null && count > 0 ? `<span class="nav-count">${count}</span>` : ''}
      </a>
    `;
    return `
      <aside class="sidebar ${state.sidebarOpen ? 'open' : ''}">
        <div class="brand">
          <div class="brand-mark">${icon('warehouse')}</div>
          <div class="brand-copy">
            <strong>仓序</strong>
            <span>WAREHOUSE OPS</span>
          </div>
        </div>
        <div class="nav-section-label">运营中心</div>
        <nav class="nav-list">
          ${nav('dashboard', 'dashboard')}
          ${nav('products', 'package')}
        </nav>
        <div class="nav-section-label">库存作业</div>
        <nav class="nav-list">
          ${nav('inbound', 'inbound')}
          ${nav('outbound', 'outbound')}
          ${nav('stocktakes', 'stocktake')}
        </nav>
        <div class="nav-section-label">查询分析</div>
        <nav class="nav-list">
          ${nav('movements', 'movements')}
          ${nav('alerts', 'alert', state.alertCount)}
          ${nav('reports', 'report')}
        </nav>
        <div class="sidebar-foot">
          <div class="system-status"><span class="status-dot"></span><span>库存服务运行正常</span></div>
          <small>事务控制 · 行锁校验 · 自动预警</small>
        </div>
      </aside>
    `;
  }

  function renderLoading() {
    return `<div class="panel"><div class="loading-state"><span class="spinner"></span><span>正在读取数据…</span></div></div>`;
  }

  function renderError() {
    return `
      <div class="page-head">
        <div><h1 class="page-title">${esc(ROUTES[state.route].title)}</h1><p class="page-desc">${esc(ROUTES[state.route].desc)}</p></div>
      </div>
      <div class="panel"><div class="empty-state">
        ${icon('alert')}
        <strong>数据加载失败</strong>
        <span>${esc(state.error)}</span>
        <div style="margin-top:14px"><button class="btn btn-primary" type="button" data-action="refresh-page">${icon('refresh')}重新加载</button></div>
      </div></div>
    `;
  }

  function renderPage() {
    if (state.error) return renderError();
    switch (state.route) {
      case 'products': return renderProductsPage();
      case 'inbound': return renderOrdersPage('inbound');
      case 'outbound': return renderOrdersPage('outbound');
      case 'stocktakes': return renderStocktakesPage();
      case 'movements': return renderMovementsPage();
      case 'alerts': return renderAlertsPage();
      case 'reports': return renderReportsPage();
      default: return renderDashboardPage();
    }
  }

  function pageHead(title, desc, actions = '') {
    return `
      <div class="page-head">
        <div><h1 class="page-title">${esc(title)}</h1><p class="page-desc">${esc(desc)}</p></div>
        ${actions ? `<div class="page-actions">${actions}</div>` : ''}
      </div>
    `;
  }

  function statCard(iconName, label, value, note, tone = '', unit = '') {
    return `
      <div class="stat-card ${tone}">
        <div class="stat-label">${icon(iconName)}<span>${esc(label)}</span></div>
        <div class="stat-value">${value}${unit ? `<small>${esc(unit)}</small>` : ''}</div>
        <div class="stat-note">${esc(note)}</div>
      </div>
    `;
  }

  function renderDashboardPage() {
    const data = state.dashboard;
    if (!data) return '';
    const maxQty = Math.max(1, ...data.trend.flatMap((item) => [Number(item.inboundQuantity), Number(item.outboundQuantity)]));
    const trendCols = data.trend.map((item) => {
      const inbound = Number(item.inboundQuantity);
      const outbound = Number(item.outboundQuantity);
      const inboundHeight = inbound > 0 ? Math.max(4, inbound / maxQty * 100) : 2;
      const outboundHeight = outbound > 0 ? Math.max(4, outbound / maxQty * 100) : 2;
      return `
        <div class="trend-col">
          <div class="trend-bars">
            <div class="trend-bar" style="height:${inboundHeight}%" data-value="入库 ${num(inbound)}"></div>
            <div class="trend-bar out" style="height:${outboundHeight}%" data-value="出库 ${num(outbound)}"></div>
          </div>
          <div class="trend-label">${esc(String(item.month).slice(5))}月</div>
        </div>
      `;
    }).join('');

    const recentRows = data.recentMovements.length ? data.recentMovements.map((item) => `
      <tr>
        <td>${esc(formatDate(item.occurredAt))}</td>
        <td><div class="cell-main">${esc(item.productName)}</div><div class="cell-sub code-text">${esc(item.productCode)}</div></td>
        <td><span class="badge badge-fixed ${item.direction === 'IN' ? 'badge-in' : 'badge-out'}">${item.direction === 'IN' ? '+' : '-'}${num(item.quantity)} ${esc(item.unit)}</span></td>
        <td><div class="cell-main">${esc(item.businessTypeLabel)}</div><div class="cell-sub">${esc(item.referenceNo || '—')}</div></td>
        <td class="num">${num(item.afterStock)}</td>
      </tr>
    `).join('') : `<tr><td colspan="5">${emptyState('暂无库存流水', '审核入库或出库单后将在此显示')}</td></tr>`;

    const alertItems = data.openAlerts.length ? data.openAlerts.map((item) => `
      <div class="alert-item">
        <div class="alert-product">
          <strong>${esc(item.productName)}</strong>
          <span>${esc(item.productCode)} · 当前 ${num(item.currentStock)} / 安全 ${num(item.safetyStock)} ${esc(item.unit)}</span>
        </div>
        <div class="alert-numbers">
          <strong>缺 ${num(item.shortageQuantity)}</strong>
          <span>建议补 ${num(item.suggestedQuantity)} ${esc(item.unit)}</span>
        </div>
        <div style="grid-column:1/-1;text-align:right">
          <button class="btn btn-sm" type="button" data-action="quick-inbound"
                  data-product-id="${item.productId}" data-qty="${esc(item.suggestedQuantity)}">${icon('inbound')}登记补货入库</button>
        </div>
      </div>
    `).join('') : emptyState('库存状态良好', '当前没有低于安全库存的商品');

    return `
      ${pageHead(ROUTES.dashboard.title, ROUTES.dashboard.desc, `
        <button class="btn" type="button" data-action="open-outbound-modal">${icon('outbound')}出库登记</button>
        <button class="btn btn-primary" type="button" data-action="open-inbound-modal">${icon('inbound')}入库登记</button>
      `)}
      <div class="stat-grid">
        ${statCard('layers', '在库商品', num(data.activeProducts), '已启用商品档案', 'info', '种')}
        ${statCard('box', '库存总量', num(data.totalStockQuantity), '按各商品计量单位汇总')}
        ${statCard('value', '库存金额', money(data.totalStockValue), '按当前移动平均成本估值', 'info')}
        ${statCard('alert', '低库存预警', num(data.lowStockProducts), '低于安全库存的商品', data.lowStockProducts > 0 ? 'danger' : '')}
      </div>
      <div class="dashboard-grid">
        <div class="dashboard-stack">
          <section class="panel">
            <div class="panel-head">
              <h2 class="panel-title">近 6 个月出入库趋势</h2>
              <div class="chart-legend">
                <span class="legend-item"><span class="legend-dot"></span>入库</span>
                <span class="legend-item"><span class="legend-dot out"></span>出库</span>
              </div>
            </div>
            <div class="trend-chart">${trendCols}</div>
          </section>
          <section class="panel">
            <div class="panel-head">
              <h2 class="panel-title">最近库存流水</h2>
              <a class="panel-link" href="#/movements">查看全部 ${icon('right')}</a>
            </div>
            <div class="table-wrap">
              <table class="data-table compact">
                <thead><tr><th>发生时间</th><th>商品</th><th>变动数量</th><th>业务类型</th><th class="num">结存</th></tr></thead>
                <tbody>${recentRows}</tbody>
              </table>
            </div>
          </section>
        </div>
        <div class="dashboard-stack">
          <section class="panel">
            <div class="panel-head">
              <h2 class="panel-title">低库存预警</h2>
              <a class="panel-link" href="#/alerts">全部预警 ${icon('right')}</a>
            </div>
            <div class="alert-list">${alertItems}</div>
          </section>
          <section class="panel">
            <div class="panel-head">
              <h2 class="panel-title">待审核单据</h2>
              <span class="panel-meta">${data.draftInboundOrders + data.draftOutboundOrders + data.draftStocktakeOrders} 张待处理</span>
            </div>
            <div class="pending-list">
              <a class="pending-row" href="#/inbound">
                <span class="pending-icon">${icon('inbound')}</span>
                <span class="pending-copy"><strong>入库单</strong><span>等待审核入账</span></span>
                <span class="pending-count">${data.draftInboundOrders}</span>
              </a>
              <a class="pending-row" href="#/outbound">
                <span class="pending-icon">${icon('outbound')}</span>
                <span class="pending-copy"><strong>出库单</strong><span>等待校验并扣减库存</span></span>
                <span class="pending-count">${data.draftOutboundOrders}</span>
              </a>
              <a class="pending-row" href="#/stocktakes">
                <span class="pending-icon">${icon('stocktake')}</span>
                <span class="pending-copy"><strong>盘点单</strong><span>等待审核调整账面库存</span></span>
                <span class="pending-count">${data.draftStocktakeOrders}</span>
              </a>
            </div>
          </section>
        </div>
      </div>
    `;
  }

  function emptyState(title, desc) {
    return `<div class="empty-state">${icon('box')}<strong>${esc(title)}</strong><span>${esc(desc || '')}</span></div>`;
  }

  function renderProductsPage() {
    const f = state.productFilter;
    const rows = state.products.length ? state.products.map((product) => {
      const current = Number(product.currentStock);
      const safety = Number(product.safetyStock);
      const ratio = safety > 0 ? Math.min(100, current / safety * 100) : (current > 0 ? 100 : 0);
      const fillClass = !product.active ? '' : product.lowStock ? (current === 0 ? 'danger' : 'low') : '';
      const actions = product.active
        ? `
          <button class="btn btn-sm btn-icon btn-ghost" type="button" data-action="quick-inbound"
                  data-product-id="${product.id}" data-qty="" title="登记入库">${icon('inbound')}</button>
          <button class="btn btn-sm btn-icon btn-ghost" type="button" data-action="open-product-modal"
                  data-id="${product.id}" title="编辑商品">${icon('edit')}</button>
          <button class="btn btn-sm btn-icon btn-ghost" type="button" data-action="delete-product"
                  data-id="${product.id}" title="${current > 0 ? '库存不为 0，不能删除' : '删除商品档案'}"
                  ${current > 0 ? 'disabled' : ''}>${icon('trash')}</button>
        `
        : `<button class="btn btn-sm" type="button" data-action="restore-product" data-id="${product.id}">${icon('rotate')}恢复</button>`;
      return `
        <tr>
          <td><span class="code-text">${esc(product.code)}</span></td>
          <td>
            <div class="cell-main">${esc(product.name)}</div>
            <div class="cell-sub">${esc(product.specification)}</div>
          </td>
          <td>${esc(product.unit)}</td>
          <td>
            <div class="stock-cell">
              <div class="stock-figure"><span>${num(current)} ${esc(product.unit)}</span><small>安全 ${num(safety)}</small></div>
              <div class="stock-track"><div class="stock-fill ${fillClass}" style="width:${ratio}%"></div></div>
            </div>
          </td>
          <td>${product.active ? (product.lowStock ? `<span class="badge badge-open">低于安全库存</span>` : `<span class="badge badge-approved">库存正常</span>`) : `<span class="badge badge-cancelled">已归档</span>`}</td>
          <td class="num">${money(product.unitCost).replace('¥', '¥ ')}</td>
          <td class="num">${money(product.stockValue)}</td>
          <td class="actions"><div class="actions-row">${actions}</div></td>
        </tr>
      `;
    }).join('') : `<tr><td colspan="8">${emptyState('没有符合条件的商品', '调整筛选条件或新增商品档案')}</td></tr>`;

    return `
      ${pageHead(ROUTES.products.title, ROUTES.products.desc, `
        <button class="btn btn-primary" type="button" data-action="open-product-modal">${icon('plus')}新增商品</button>
      `)}
      <form class="filter-panel" id="product-filter-form">
        <div class="filter-row">
          <div class="filter-field wide">
            <label for="product-keyword">关键字</label>
            <div class="input-wrap">${icon('search')}<input class="input" id="product-keyword" name="keyword" value="${esc(f.keyword)}" placeholder="编码 / 名称 / 规格"></div>
          </div>
          <div class="filter-field narrow">
            <label for="product-active">档案状态</label>
            <select class="select" id="product-active" name="active">
              <option value="true" ${f.active === 'true' ? 'selected' : ''}>启用中</option>
              <option value="false" ${f.active === 'false' ? 'selected' : ''}>已归档</option>
              <option value="" ${f.active === '' ? 'selected' : ''}>全部</option>
            </select>
          </div>
          <div class="filter-actions">
            <button class="btn btn-primary" type="submit">${icon('search')}查询</button>
            <button class="btn" type="button" data-action="reset-filter" data-view="products">${icon('rotate')}重置</button>
          </div>
        </div>
      </form>
      <section class="panel">
        <div class="panel-head"><h2 class="panel-title">商品列表</h2><span class="panel-meta">共 ${state.products.length} 条</span></div>
        <div class="table-wrap">
          <table class="data-table" style="min-width:980px">
            <thead><tr><th>商品编码</th><th>商品名称 / 规格</th><th>单位</th><th>当前库存 / 安全库存</th><th>库存状态</th><th class="num">单位成本</th><th class="num">库存金额</th><th class="actions">操作</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </section>
    `;
  }

  function renderOrdersPage(kind) {
    const isInbound = kind === 'inbound';
    const page = isInbound ? state.inbound : state.outbound;
    const title = isInbound ? '入库管理' : '出库管理';
    const counterpart = isInbound ? '供应商' : '领用方';
    const rows = page.items.length ? page.items.map((view) => {
      const order = view.order;
      const eligibleCancel = order.status === 'DRAFT' || order.status === 'APPROVED';
      return `
        <tr>
          <td><span class="order-no">${esc(order.orderNo)}</span></td>
          <td><div class="cell-main">${esc(isInbound ? order.supplier : order.recipient)}</div><div class="cell-sub">${esc(order.remark || '无备注')}</div></td>
          <td>${view.items.length} 项</td>
          <td class="num">${num(view.totalQuantity)}</td>
          <td class="num">${money(view.totalAmount)}</td>
          <td>${statusBadge(order.status)}</td>
          <td><div class="cell-main">${esc(order.createdBy)}</div><div class="cell-sub">${esc(formatDate(order.createdAt))}</div></td>
          <td class="actions">
            <div class="actions-row">
              <button class="btn btn-sm btn-icon btn-ghost" type="button" data-action="view-order" data-kind="${kind}" data-id="${order.id}" title="查看单据">${icon('eye')}</button>
              ${order.status === 'DRAFT' ? `<button class="btn btn-sm btn-primary" type="button" data-action="approve-order" data-kind="${kind}" data-id="${order.id}">${icon('check')}审核</button>` : ''}
              ${eligibleCancel ? `<button class="btn btn-sm btn-icon btn-danger" type="button" data-action="cancel-order" data-kind="${kind}" data-id="${order.id}" title="撤销单据">${icon('x')}</button>` : ''}
            </div>
          </td>
        </tr>
      `;
    }).join('') : `<tr><td colspan="8">${emptyState(`暂无${KIND_LABELS[kind]}`, `点击右上角按钮登记新的${KIND_LABELS[kind]}`)}</td></tr>`;

    return `
      ${pageHead(title, ROUTES[kind].desc, `
        <button class="btn btn-primary" type="button" data-action="open-${kind}-modal">${icon(isInbound ? 'inbound' : 'outbound')}登记${KIND_LABELS[kind]}</button>
      `)}
      <form class="filter-panel" id="${kind}-filter-form">
        <div class="filter-row">
          <div class="filter-field wide">
            <label for="${kind}-keyword">单号 / ${counterpart}</label>
            <div class="input-wrap">${icon('search')}<input class="input" id="${kind}-keyword" name="keyword" value="${esc(page.keyword)}" placeholder="输入单号或${counterpart}"></div>
          </div>
          <div class="filter-field narrow">
            <label for="${kind}-status">单据状态</label>
            <select class="select" id="${kind}-status" name="status">
              <option value="">全部状态</option>
              <option value="DRAFT" ${page.status === 'DRAFT' ? 'selected' : ''}>待审核</option>
              <option value="APPROVED" ${page.status === 'APPROVED' ? 'selected' : ''}>已审核</option>
              <option value="CANCELLED" ${page.status === 'CANCELLED' ? 'selected' : ''}>已撤销</option>
            </select>
          </div>
          <div class="filter-actions">
            <button class="btn btn-primary" type="submit">${icon('search')}查询</button>
            <button class="btn" type="button" data-action="reset-filter" data-view="${kind}">${icon('rotate')}重置</button>
          </div>
        </div>
      </form>
      <section class="panel">
        <div class="panel-head"><h2 class="panel-title">${esc(KIND_LABELS[kind])}列表</h2><span class="panel-meta">共 ${page.items.length} 张</span></div>
        <div class="table-wrap">
          <table class="data-table" style="min-width:960px">
            <thead><tr><th>单据编号</th><th>${counterpart} / 备注</th><th>明细</th><th class="num">总数量</th><th class="num">金额</th><th>状态</th><th>制单人 / 时间</th><th class="actions">操作</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </section>
    `;
  }

  function renderStocktakesPage() {
    const page = state.stocktakes;
    const rows = page.items.length ? page.items.map((view) => {
      const order = view.order;
      return `
        <tr>
          <td><span class="order-no">${esc(order.orderNo)}</span></td>
          <td>${esc(formatDate(order.countDate, false))}</td>
          <td>${view.items.length} 项</td>
          <td>
            ${view.gainCount ? `<span class="badge badge-approved">盘盈 ${view.gainCount}</span>` : ''}
            ${view.lossCount ? `<span class="badge badge-open">盘亏 ${view.lossCount}</span>` : ''}
            ${!view.gainCount && !view.lossCount ? `<span class="badge badge-cancelled">无差异</span>` : ''}
          </td>
          <td>${statusBadge(order.status)}</td>
          <td><div class="cell-main">${esc(order.createdBy)}</div><div class="cell-sub">${esc(formatDate(order.createdAt))}</div></td>
          <td class="actions">
            <div class="actions-row">
              <button class="btn btn-sm btn-icon btn-ghost" type="button" data-action="view-stocktake" data-id="${order.id}" title="查看盘点差异">${icon('eye')}</button>
              ${order.status === 'DRAFT' ? `<button class="btn btn-sm btn-primary" type="button" data-action="approve-stocktake" data-id="${order.id}">${icon('check')}审核</button>` : ''}
              ${order.status === 'DRAFT' ? `<button class="btn btn-sm btn-icon btn-danger" type="button" data-action="cancel-stocktake" data-id="${order.id}" title="撤销盘点单">${icon('x')}</button>` : ''}
            </div>
          </td>
        </tr>
      `;
    }).join('') : `<tr><td colspan="7">${emptyState('暂无盘点单', '点击右上角按钮创建库存盘点')}</td></tr>`;

    return `
      ${pageHead(ROUTES.stocktakes.title, ROUTES.stocktakes.desc, `
        <button class="btn btn-primary" type="button" data-action="open-stocktake-modal">${icon('plus')}新建盘点单</button>
      `)}
      <form class="filter-panel" id="stocktake-filter-form">
        <div class="filter-row">
          <div class="filter-field wide">
            <label for="stocktake-keyword">盘点单号</label>
            <div class="input-wrap">${icon('search')}<input class="input" id="stocktake-keyword" name="keyword" value="${esc(page.keyword)}" placeholder="输入盘点单号"></div>
          </div>
          <div class="filter-field narrow">
            <label for="stocktake-status">单据状态</label>
            <select class="select" id="stocktake-status" name="status">
              <option value="">全部状态</option>
              <option value="DRAFT" ${page.status === 'DRAFT' ? 'selected' : ''}>待审核</option>
              <option value="APPROVED" ${page.status === 'APPROVED' ? 'selected' : ''}>已审核</option>
              <option value="CANCELLED" ${page.status === 'CANCELLED' ? 'selected' : ''}>已撤销</option>
            </select>
          </div>
          <div class="filter-actions">
            <button class="btn btn-primary" type="submit">${icon('search')}查询</button>
            <button class="btn" type="button" data-action="reset-filter" data-view="stocktakes">${icon('rotate')}重置</button>
          </div>
        </div>
      </form>
      <section class="panel">
        <div class="panel-head"><h2 class="panel-title">盘点单列表</h2><span class="panel-meta">共 ${page.items.length} 张</span></div>
        <div class="table-wrap">
          <table class="data-table" style="min-width:880px">
            <thead><tr><th>盘点单号</th><th>盘点日期</th><th>盘点商品</th><th>差异概况</th><th>状态</th><th>盘点人 / 时间</th><th class="actions">操作</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </section>
    `;
  }

  function renderMovementsPage() {
    const filter = state.movements;
    const data = filter.data || { items: [], total: 0, page: 1, size: 12, totalPages: 0 };
    const rows = data.items.length ? data.items.map((item) => `
      <tr>
        <td>${esc(formatDate(item.occurredAt))}</td>
        <td><div class="cell-main">${esc(item.productName)}</div><div class="cell-sub code-text">${esc(item.productCode)}</div></td>
        <td><span class="badge badge-fixed ${item.direction === 'IN' ? 'badge-in' : 'badge-out'}">${esc(item.businessTypeLabel)}</span></td>
        <td class="num ${item.direction === 'IN' ? '' : ''}" style="color:${item.direction === 'IN' ? 'var(--success)' : 'var(--danger)'};font-weight:800">${item.direction === 'IN' ? '+' : '-'}${num(item.quantity)}</td>
        <td class="num">${num(item.beforeStock)} → ${num(item.afterStock)}</td>
        <td class="num">${money(item.unitCost).replace('¥', '¥ ')}</td>
        <td class="num">${money(item.amount)}</td>
        <td><span class="order-no">${esc(item.referenceNo || '—')}</span></td>
        <td>${esc(item.remark || '—')}</td>
      </tr>
    `).join('') : `<tr><td colspan="9">${emptyState('没有符合条件的流水', '调整商品、业务类型或日期范围后重试')}</td></tr>`;

    return `
      ${pageHead(ROUTES.movements.title, ROUTES.movements.desc)}
      <form class="filter-panel" id="movement-filter-form">
        <div class="filter-row">
          <div class="filter-field wide">
            <label for="movement-product">商品</label>
            <select class="select" id="movement-product" name="productId">
              <option value="">全部商品</option>
              ${state.allProducts.map((product) => `<option value="${product.id}" ${String(filter.productId) === String(product.id) ? 'selected' : ''}>${esc(product.code)} · ${esc(product.name)}${product.active ? '' : '（已归档）'}</option>`).join('')}
            </select>
          </div>
          <div class="filter-field narrow">
            <label for="movement-type">业务类型</label>
            <select class="select" id="movement-type" name="businessType">
              <option value="">全部类型</option>
              ${BUSINESS_TYPES.map(([value, label]) => `<option value="${value}" ${filter.businessType === value ? 'selected' : ''}>${label}</option>`).join('')}
            </select>
          </div>
          <div class="filter-field narrow">
            <label for="movement-from">开始日期</label>
            <input class="input" id="movement-from" name="from" type="date" value="${esc(filter.from)}">
          </div>
          <div class="filter-field narrow">
            <label for="movement-to">结束日期</label>
            <input class="input" id="movement-to" name="to" type="date" value="${esc(filter.to)}">
          </div>
          <div class="filter-actions">
            <button class="btn btn-primary" type="submit">${icon('search')}查询</button>
            <button class="btn" type="button" data-action="reset-filter" data-view="movements">${icon('rotate')}重置</button>
          </div>
        </div>
      </form>
      <section class="panel">
        <div class="panel-head"><h2 class="panel-title">库存流水明细</h2><span class="panel-meta">共 ${data.total} 条记录</span></div>
        <div class="table-wrap">
          <table class="data-table" style="min-width:1120px">
            <thead><tr><th>发生时间</th><th>商品</th><th>业务类型</th><th class="num">数量</th><th class="num">变动前 → 变动后</th><th class="num">单位成本</th><th class="num">金额</th><th>关联单号</th><th>备注</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
        <div class="pagination">
          <span>共 ${data.total} 条，第 ${data.total ? data.page : 0} / ${data.totalPages} 页</span>
          <div class="pagination-controls">
            <button class="btn btn-sm" type="button" data-action="movement-page" data-page="${data.page - 1}" ${data.page <= 1 ? 'disabled' : ''}>${icon('left')}上一页</button>
            <span class="pagination-page">${data.page} / ${Math.max(1, data.totalPages)}</span>
            <button class="btn btn-sm" type="button" data-action="movement-page" data-page="${data.page + 1}" ${data.page >= data.totalPages ? 'disabled' : ''}>下一页${icon('right')}</button>
          </div>
        </div>
      </section>
    `;
  }

  function renderAlertsPage() {
    const openAlerts = state.alerts.filter((item) => item.status === 'OPEN');
    const totalShortage = openAlerts.reduce((sum, item) => sum + Number(item.shortageQuantity), 0);
    const totalSuggested = openAlerts.reduce((sum, item) => sum + Number(item.suggestedQuantity), 0);
    const rows = state.alerts.length ? state.alerts.map((item) => `
      <tr>
        <td>${statusBadge(item.status)}</td>
        <td><div class="cell-main">${esc(item.productName)}</div><div class="cell-sub"><span class="code-text">${esc(item.productCode)}</span> · ${esc(item.specification)}</div></td>
        <td class="num">${num(item.currentStock)} ${esc(item.unit)}</td>
        <td class="num">${num(item.safetyStock)} ${esc(item.unit)}</td>
        <td class="num" style="color:${item.status === 'OPEN' ? 'var(--danger)' : 'var(--muted)'};font-weight:800">${item.status === 'OPEN' ? num(item.shortageQuantity) : '—'}</td>
        <td class="num" style="font-weight:800;color:var(--ink)">${item.status === 'OPEN' ? `${num(item.suggestedQuantity)} ${esc(item.unit)}` : '—'}</td>
        <td>${esc(formatDate(item.updatedAt))}</td>
        <td class="actions">
          ${item.status === 'OPEN'
            ? `<button class="btn btn-sm btn-primary" type="button" data-action="quick-inbound" data-product-id="${item.productId}" data-qty="${esc(item.suggestedQuantity)}">${icon('inbound')}补货入库</button>`
            : `<span class="cell-sub">${esc(formatDate(item.resolvedAt))}</span>`}
        </td>
      </tr>
    `).join('') : `<tr><td colspan="8">${emptyState('暂无预警记录', '执行库存扫描或新增低于安全库存的商品')}</td></tr>`;

    return `
      ${pageHead(ROUTES.alerts.title, ROUTES.alerts.desc, `
        <button class="btn btn-primary" type="button" data-action="scan-alerts">${icon('scan')}立即扫描</button>
      `)}
      <div class="summary-grid three">
        <div class="summary-item"><span>待补货商品</span><strong>${openAlerts.length} 种</strong></div>
        <div class="summary-item"><span>安全库存缺口合计</span><strong class="negative">${num(totalShortage)}</strong></div>
        <div class="summary-item"><span>建议补货数量合计</span><strong>${num(totalSuggested)}</strong></div>
      </div>
      <section class="panel">
        <div class="panel-head"><h2 class="panel-title">预警与补货建议</h2><span class="panel-meta">建议补货量 = 两倍安全库存 - 当前库存</span></div>
        <div class="table-wrap">
          <table class="data-table" style="min-width:980px">
            <thead><tr><th>状态</th><th>商品</th><th class="num">当前库存</th><th class="num">安全库存</th><th class="num">库存缺口</th><th class="num">建议补货</th><th>更新时间</th><th class="actions">操作</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </section>
    `;
  }

  function renderReportsPage() {
    const month = state.report.month;
    const data = state.report.data;
    const rows = data && data.rows.length ? data.rows.map((row) => `
      <tr>
        <td><span class="code-text">${esc(row.productCode)}</span></td>
        <td><div class="cell-main">${esc(row.productName)}</div><div class="cell-sub">${esc(row.specification)}</div></td>
        <td>${esc(row.unit)}</td>
        <td class="num">${money(row.unitCost).replace('¥', '¥ ')}</td>
        <td class="num">${num(row.openingQuantity)}</td>
        <td class="num" style="color:var(--success);font-weight:700">+${num(row.inboundQuantity)}</td>
        <td class="num" style="color:var(--danger);font-weight:700">-${num(row.outboundQuantity)}</td>
        <td class="num" style="color:var(--ink);font-weight:800">${num(row.closingQuantity)}</td>
        <td class="num" style="color:var(--ink);font-weight:800">${money(row.closingAmount)}</td>
      </tr>
    `).join('') : `<tr><td colspan="9">${emptyState('该月份暂无报表数据', '选择其他月份或先完成入库业务')}</td></tr>`;

    return `
      ${pageHead(ROUTES.reports.title, ROUTES.reports.desc, `
        <button class="btn" type="button" data-action="export-report" ${data ? '' : 'disabled'}>${icon('download')}导出 CSV</button>
      `)}
      <form class="filter-panel" id="report-filter-form">
        <div class="filter-row">
          <div class="filter-field narrow">
            <label for="report-month">报表月份</label>
            <input class="input" id="report-month" name="month" type="month" value="${esc(month)}" required>
          </div>
          <div class="filter-actions"><button class="btn btn-primary" type="submit">${icon('search')}生成报表</button></div>
        </div>
      </form>
      <div class="summary-grid">
        <div class="summary-item"><span>期初库存数量</span><strong>${num(data?.totalOpeningQuantity)}</strong></div>
        <div class="summary-item"><span>本期入库数量</span><strong class="positive">+${num(data?.totalInboundQuantity)}</strong></div>
        <div class="summary-item"><span>本期出库数量</span><strong class="negative">-${num(data?.totalOutboundQuantity)}</strong></div>
        <div class="summary-item"><span>期末库存数量</span><strong>${num(data?.totalClosingQuantity)}</strong></div>
        <div class="summary-item"><span>期末库存金额</span><strong>${money(data?.totalClosingAmount)}</strong></div>
      </div>
      <section class="panel">
        <div class="panel-head">
          <h2 class="panel-title">${esc(month)} 进销存明细</h2>
          <span class="panel-meta">${data ? `${esc(data.startDate)} 至 ${esc(data.endDate)} · 共 ${data.rows.length} 种商品` : ''}</span>
        </div>
        <div class="table-wrap">
          <table class="data-table" style="min-width:1040px">
            <thead><tr><th>商品编码</th><th>商品名称 / 规格</th><th>单位</th><th class="num">单位成本</th><th class="num">期初库存</th><th class="num">本期入库</th><th class="num">本期出库</th><th class="num">期末库存</th><th class="num">库存金额</th></tr></thead>
            <tbody>${rows}</tbody>
            ${data && data.rows.length ? `
              <tfoot><tr style="background:var(--surface-soft);font-weight:800">
                <td colspan="4" style="color:var(--ink)">合计</td>
                <td class="num">${num(data.totalOpeningQuantity)}</td>
                <td class="num" style="color:var(--success)">+${num(data.totalInboundQuantity)}</td>
                <td class="num" style="color:var(--danger)">-${num(data.totalOutboundQuantity)}</td>
                <td class="num" style="color:var(--ink)">${num(data.totalClosingQuantity)}</td>
                <td class="num" style="color:var(--ink)">${money(data.totalClosingAmount)}</td>
              </tr></tfoot>
            ` : ''}
          </table>
        </div>
      </section>
    `;
  }

  async function reloadView(showLoading = true) {
    // 未登录时不加载任何业务接口，统一由 renderApp() 显示登录注册页。
    if (!state.user) {
      state.loading = false;
      renderApp();
      return;
    }
    if (showLoading) {
      state.loading = true;
      state.error = '';
      renderApp();
    }
    try {
      await loadRoute();
      state.error = '';
    } catch (err) {
      state.error = err.message || '数据加载失败';
      if (!showLoading) showToast(state.error, 'error');
    } finally {
      state.loading = false;
      renderApp();
    }
  }

  async function ensureActiveProducts(force = false) {
    if (force || !state.activeProducts.length) {
      state.activeProducts = (await api('/api/products?active=true')).data;
    }
  }

  async function loadRoute() {
    // 每个页面只在这里集中拉取所需数据，渲染函数保持无副作用。
    switch (state.route) {
      case 'dashboard': {
        const result = await api('/api/dashboard');
        state.dashboard = result.data;
        state.alertCount = result.data.lowStockProducts;
        break;
      }
      case 'products': {
        const query = pageQuery(state.productFilter);
        state.products = (await api(`/api/products${query ? `?${query}` : ''}`)).data;
        break;
      }
      case 'inbound': {
        const query = pageQuery(state.inbound);
        const [orders] = await Promise.all([
          api(`/api/inbound-orders${query ? `?${query}` : ''}`),
          ensureActiveProducts(true)
        ]);
        state.inbound.items = orders.data;
        break;
      }
      case 'outbound': {
        const query = pageQuery(state.outbound);
        const [orders] = await Promise.all([
          api(`/api/outbound-orders${query ? `?${query}` : ''}`),
          ensureActiveProducts(true)
        ]);
        state.outbound.items = orders.data;
        break;
      }
      case 'stocktakes': {
        const query = pageQuery(state.stocktakes);
        const [orders] = await Promise.all([
          api(`/api/stocktakes${query ? `?${query}` : ''}`),
          ensureActiveProducts(true)
        ]);
        state.stocktakes.items = orders.data;
        break;
      }
      case 'movements': {
        const query = pageQuery({
          productId: state.movements.productId,
          businessType: state.movements.businessType,
          from: state.movements.from,
          to: state.movements.to,
          page: state.movements.page,
          size: state.movements.size
        });
        const [movements, products] = await Promise.all([
          api(`/api/movements?${query}`),
          api('/api/products')
        ]);
        state.movements.data = movements.data;
        state.allProducts = products.data;
        break;
      }
      case 'alerts': {
        state.alerts = (await api('/api/alerts')).data;
        state.alertCount = state.alerts.filter((item) => item.status === 'OPEN').length;
        break;
      }
      case 'reports': {
        const result = await api(`/api/reports/monthly?month=${encodeURIComponent(state.report.month)}`);
        state.report.data = result.data;
        break;
      }
    }
  }

  function bindEvents() {
    // 页面会整体重绘，因此事件统一委托在 document 上，避免重复绑定和失效引用。
    document.addEventListener('click', async (event) => {
      const target = event.target.closest('[data-action]');
      if (!target) return;
      const action = target.dataset.action;
      if (action === 'modal-backdrop') {
        if (target === event.target) closeModal();
        return;
      }
      if (target.tagName === 'BUTTON') target.disabled = true;
      try {
        switch (action) {
          case 'auth-mode':
            state.authMode = target.dataset.mode === 'register' ? 'register' : 'login';
            renderApp();
            break;
          case 'fill-demo': {
            const username = document.getElementById('auth-username');
            const password = document.getElementById('auth-password');
            if (username) username.value = 'admin';
            if (password) {
              password.value = 'admin123';
              password.focus();
            }
            break;
          }
          case 'logout':
            try {
              await api('/api/auth/logout', { method: 'POST' });
            } catch (err) {
              if (err.status !== 401) showToast(err.message || '退出登录请求失败', 'error');
            }
            clearAuth();
            closeModal();
            showToast('已退出登录', 'success');
            renderApp();
            break;
          case 'toggle-sidebar':
            state.sidebarOpen = !state.sidebarOpen;
            renderApp();
            break;
          case 'close-sidebar':
            if (state.sidebarOpen) {
              state.sidebarOpen = false;
              renderApp();
            }
            break;
          case 'refresh-page':
            await reloadView(true);
            break;
          case 'modal-close':
            closeModal();
            break;
          case 'confirm-modal': {
            const callback = state.confirmCallback;
            if (callback) await callback();
            break;
          }
          case 'open-product-modal':
            openProductModal(target.dataset.id ? Number(target.dataset.id) : null);
            break;
          case 'open-inbound-modal':
            await openOrderModal('inbound');
            break;
          case 'open-outbound-modal':
            await openOrderModal('outbound');
            break;
          case 'quick-inbound':
            await openOrderModal('inbound', {
              productId: Number(target.dataset.productId),
              quantity: target.dataset.qty || '',
              unitCost: ''
            });
            break;
          case 'open-stocktake-modal':
            await openStocktakeModal();
            break;
          case 'add-order-line':
            appendOrderLine(target.dataset.kind);
            break;
          case 'add-stocktake-line':
            appendStocktakeLine();
            break;
          case 'remove-line':
            removeLine(target);
            break;
          case 'view-order': {
            const list = target.dataset.kind === 'inbound' ? state.inbound.items : state.outbound.items;
            const view = list.find((item) => String(item.order.id) === target.dataset.id);
            if (view) openOrderDetail(target.dataset.kind, view);
            break;
          }
          case 'approve-order': {
            const kind = target.dataset.kind;
            const list = kind === 'inbound' ? state.inbound.items : state.outbound.items;
            const view = list.find((item) => String(item.order.id) === target.dataset.id);
            if (view) openApproveConfirm(kind, view);
            break;
          }
          case 'cancel-order': {
            const kind = target.dataset.kind;
            const list = kind === 'inbound' ? state.inbound.items : state.outbound.items;
            const view = list.find((item) => String(item.order.id) === target.dataset.id);
            if (view) openCancelModal(kind, view.order);
            break;
          }
          case 'view-stocktake': {
            const view = state.stocktakes.items.find((item) => String(item.order.id) === target.dataset.id);
            if (view) openStocktakeDetail(view);
            break;
          }
          case 'approve-stocktake': {
            const view = state.stocktakes.items.find((item) => String(item.order.id) === target.dataset.id);
            if (view) openApproveConfirm('stocktake', view);
            break;
          }
          case 'cancel-stocktake': {
            const view = state.stocktakes.items.find((item) => String(item.order.id) === target.dataset.id);
            if (view) openCancelModal('stocktake', view.order);
            break;
          }
          case 'delete-product': {
            const product = state.products.find((item) => String(item.id) === target.dataset.id);
            if (product) {
              openConfirm({
                title: '删除商品档案',
                message: `确认归档商品【${product.code} · ${product.name}】？归档后仍保留历史流水与单据记录。`,
                confirmText: '确认删除',
                danger: true,
                onConfirm: async () => {
                  await api(`/api/products/${product.id}`, { method: 'DELETE' });
                  closeModal();
                  showToast('商品档案已归档', 'success');
                  await reloadView(false);
                }
              });
            }
            break;
          }
          case 'restore-product':
            await api(`/api/products/${target.dataset.id}/restore`, { method: 'POST' });
            showToast('商品档案已恢复', 'success');
            await reloadView(false);
            break;
          case 'scan-alerts': {
            const result = await api('/api/alerts/scan', { method: 'POST' });
            showToast(`扫描完成，当前有 ${result.data} 个低库存商品`, 'success');
            await reloadView(false);
            break;
          }
          case 'movement-page':
            state.movements.page = Math.max(1, Number(target.dataset.page) || 1);
            await reloadView(false);
            break;
          case 'reset-filter':
            resetFilter(target.dataset.view);
            await reloadView(false);
            break;
          case 'export-report':
            exportReportCsv();
            break;
        }
      } catch (err) {
        showToast(err.message || '操作失败', 'error');
      } finally {
        if (target.tagName === 'BUTTON' && document.body.contains(target)) target.disabled = false;
      }
    });

    document.addEventListener('submit', async (event) => {
      const form = event.target;
      if (!(form instanceof HTMLFormElement)) return;
      event.preventDefault();
      await withSubmitBusy(form, async () => {
        if (form.id === 'auth-form') {
          await submitAuthForm(form);
        } else if (form.id === 'product-filter-form') {
          const fd = new FormData(form);
          state.productFilter = {
            keyword: String(fd.get('keyword') || '').trim(),
            active: String(fd.get('active') ?? '')
          };
          await reloadView(false);
        } else if (form.id === 'inbound-filter-form' || form.id === 'outbound-filter-form' || form.id === 'stocktake-filter-form') {
          const key = form.id === 'stocktake-filter-form' ? 'stocktakes' : form.id.replace('-filter-form', '');
          const fd = new FormData(form);
          state[key].keyword = String(fd.get('keyword') || '').trim();
          state[key].status = String(fd.get('status') || '');
          await reloadView(false);
        } else if (form.id === 'movement-filter-form') {
          const fd = new FormData(form);
          state.movements.productId = String(fd.get('productId') || '');
          state.movements.businessType = String(fd.get('businessType') || '');
          state.movements.from = String(fd.get('from') || '');
          state.movements.to = String(fd.get('to') || '');
          state.movements.page = 1;
          await reloadView(false);
        } else if (form.id === 'report-filter-form') {
          state.report.month = String(new FormData(form).get('month') || currentMonth());
          await reloadView(false);
        } else if (form.id === 'product-form') {
          await submitProductForm(form);
        } else if (form.id === 'order-form') {
          await submitOrderForm(form);
        } else if (form.id === 'stocktake-form') {
          await submitStocktakeForm(form);
        } else if (form.id === 'cancel-form') {
          await submitCancelForm(form);
        }
      });
    });

    document.addEventListener('change', (event) => {
      const target = event.target;
      if (target.matches('[data-role="order-product"]')) {
        const row = target.closest('.line-row');
        const product = state.activeProducts.find((item) => String(item.id) === target.value);
        const priceInput = row?.querySelector('[data-role="order-price"]');
        if (priceInput) priceInput.value = product ? quantityValue(product.unitCost) : '';
      }
      if (target.matches('[data-role="stocktake-product"]')) {
        updateStocktakeRow(target.closest('.line-row'), true);
      }
    });

    document.addEventListener('input', (event) => {
      if (event.target.matches('[data-role="stocktake-actual"]')) {
        updateStocktakeRow(event.target.closest('.line-row'), false);
      }
    });
  }

  async function withSubmitBusy(form, action) {
    const button = form.querySelector('[type="submit"]');
    const original = button ? button.innerHTML : '';
    if (button) {
      button.disabled = true;
      button.textContent = '处理中…';
    }
    try {
      await action();
    } catch (err) {
      showToast(err.message || '操作失败', 'error');
    } finally {
      if (button && document.body.contains(button)) {
        button.disabled = false;
        button.innerHTML = original;
      }
    }
  }

  async function submitAuthForm(form) {
    const mode = form.dataset.mode === 'register' ? 'register' : 'login';
    const fd = new FormData(form);
    const username = String(fd.get('username') || '').trim();
    const password = String(fd.get('password') || '');
    let body;
    if (mode === 'register') {
      const confirmPassword = String(fd.get('confirmPassword') || '');
      if (password !== confirmPassword) {
        throw new Error('两次输入的密码不一致');
      }
      body = {
        username,
        password,
        confirmPassword,
        displayName: String(fd.get('displayName') || '').trim()
      };
    } else {
      body = { username, password };
    }
    const result = await api(`/api/auth/${mode}`, { method: 'POST', body, auth: false });
    // 注册/登录接口都会返回可直接使用的会话，保存后立即加载当前业务页面。
    saveAuth(result.data);
    state.authMode = 'login';
    state.error = '';
    state.authChecking = false;
    closeModal();
    showToast(mode === 'register' ? '注册成功，已自动登录' : '登录成功', 'success');
    await reloadView(true);
  }

  function resetFilter(view) {
    if (view === 'products') state.productFilter = { keyword: '', active: 'true' };
    if (view === 'inbound') state.inbound = { items: state.inbound.items, status: '', keyword: '' };
    if (view === 'outbound') state.outbound = { items: state.outbound.items, status: '', keyword: '' };
    if (view === 'stocktakes') state.stocktakes = { items: state.stocktakes.items, status: '', keyword: '' };
    if (view === 'movements') {
      state.movements = { ...state.movements, productId: '', businessType: '', from: '', to: '', page: 1 };
    }
  }

  function openProductModal(productId = null) {
    const product = productId ? state.products.find((item) => item.id === productId) : null;
    const editing = Boolean(product);
    openModal(`
      <form id="product-form" data-mode="${editing ? 'edit' : 'create'}" data-id="${editing ? product.id : ''}">
        <div class="modal-head">
          <div><h3>${editing ? '编辑商品档案' : '新增商品档案'}</h3><p>${editing ? '库存数量与单位成本由库存业务自动维护' : '期初库存将写入一条期初建账流水'}</p></div>
          <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
        </div>
        <div class="modal-body">
          <div class="form-grid">
            <div class="field">
              <label for="pf-code">商品编码</label>
              <input class="input" id="pf-code" name="code" maxlength="50" required value="${esc(product?.code || '')}" placeholder="例如 MAT-008">
            </div>
            <div class="field">
              <label for="pf-unit">计量单位</label>
              <input class="input" id="pf-unit" name="unit" maxlength="20" required value="${esc(product?.unit || '')}" placeholder="件 / 箱 / 千克">
            </div>
            <div class="field full">
              <label for="pf-name">商品名称</label>
              <input class="input" id="pf-name" name="name" maxlength="100" required value="${esc(product?.name || '')}" placeholder="输入商品名称">
            </div>
            <div class="field full">
              <label for="pf-specification">规格型号</label>
              <input class="input" id="pf-specification" name="specification" maxlength="150" required value="${esc(product?.specification || '')}" placeholder="输入规格、材质或包装信息">
            </div>
            <div class="field">
              <label for="pf-safety">安全库存</label>
              <input class="input" id="pf-safety" name="safetyStock" type="number" min="0" step="0.001" required value="${esc(product ? quantityValue(product.safetyStock) : '')}">
            </div>
            ${editing ? `
              <div class="field">
                <label>当前库存 / 单位成本</label>
                <input class="input" disabled value="${num(product.currentStock)} ${esc(product.unit)} / ${money(product.unitCost)}">
              </div>
            ` : `
              <div class="field">
                <label for="pf-initial">期初库存</label>
                <input class="input" id="pf-initial" name="initialStock" type="number" min="0" step="0.001" required value="0">
              </div>
              <div class="field">
                <label for="pf-cost">单位成本</label>
                <input class="input" id="pf-cost" name="unitCost" type="number" min="0" step="0.0001" required value="0">
              </div>
            `}
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn" type="button" data-action="modal-close">取消</button>
          <button class="btn btn-primary" type="submit">${icon('check')}${editing ? '保存修改' : '创建商品'}</button>
        </div>
      </form>
    `);
  }

  async function submitProductForm(form) {
    const fd = new FormData(form);
    const editing = form.dataset.mode === 'edit';
    const base = {
      code: String(fd.get('code') || '').trim(),
      name: String(fd.get('name') || '').trim(),
      specification: String(fd.get('specification') || '').trim(),
      unit: String(fd.get('unit') || '').trim(),
      safetyStock: Number(fd.get('safetyStock'))
    };
    if (editing) {
      await api(`/api/products/${form.dataset.id}`, { method: 'PUT', body: base });
      showToast('商品档案已更新', 'success');
    } else {
      await api('/api/products', {
        method: 'POST',
        body: { ...base, initialStock: Number(fd.get('initialStock')), unitCost: Number(fd.get('unitCost')) }
      });
      showToast('商品档案创建成功', 'success');
    }
    closeModal();
    await reloadView(false);
  }

  async function openOrderModal(kind, prefill = null) {
    await ensureActiveProducts(true);
    if (!state.activeProducts.length) {
      showToast('当前没有可用的商品档案', 'error');
      return;
    }
    const isInbound = kind === 'inbound';
    let initial = null;
    if (prefill?.productId) {
      const product = state.activeProducts.find((item) => item.id === prefill.productId);
      if (product) {
        initial = {
          productId: product.id,
          quantity: prefill.quantity || (isInbound ? Math.max(1, Number(product.safetyStock) * 2 - Number(product.currentStock)) : 1),
          unitCost: prefill.unitCost || product.unitCost
        };
      }
    }
    openModal(`
      <form id="order-form" data-kind="${kind}">
        <div class="modal-head">
          <div><h3>登记${KIND_LABELS[kind]}</h3><p>${isInbound ? '审核后增加库存并写入采购入库流水' : '提交时预校验库存，审核时再次加行锁扣减库存'}</p></div>
          <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
        </div>
        <div class="modal-body">
          <div class="form-grid">
            <div class="field">
              <label for="of-party">${isInbound ? '供应商' : '领用方'}</label>
              <input class="input" id="of-party" name="party" maxlength="100" required placeholder="${isInbound ? '输入供应商名称' : '输入领用部门或客户'}">
            </div>
            <div class="field">
              <label for="of-creator">制单人</label>
              <input class="input" id="of-creator" name="createdBy" maxlength="50" required value="${esc(currentOperator())}">
            </div>
            <div class="field full">
              <label for="of-remark">单据备注</label>
              <input class="input" id="of-remark" name="remark" maxlength="500" placeholder="选填">
            </div>
          </div>
          <div style="display:flex;align-items:center;justify-content:space-between;gap:10px;margin:16px 0 8px">
            <div class="section-label" style="margin:0">商品明细</div>
            <button class="btn btn-sm" type="button" data-action="add-order-line" data-kind="${kind}">${icon('plus')}添加商品</button>
          </div>
          <div class="line-list" id="order-lines" data-kind="${kind}"></div>
        </div>
        <div class="modal-foot">
          <button class="btn" type="button" data-action="modal-close">取消</button>
          <button class="btn btn-primary" type="submit">${icon('check')}保存${KIND_LABELS[kind]}</button>
        </div>
      </form>
    `, 'lg');
    appendOrderLine(kind, initial);
  }

  function appendOrderLine(kind, prefill = {}) {
    prefill = prefill || {};
    const list = document.getElementById('order-lines');
    if (!list) return;
    const isInbound = kind === 'inbound';
    const selectedProduct = prefill.productId
      ? state.activeProducts.find((item) => item.id === Number(prefill.productId))
      : null;
    const price = prefill.unitCost !== undefined && prefill.unitCost !== ''
      ? prefill.unitCost
      : selectedProduct?.unitCost;
    const html = `
      <div class="line-row" data-kind="${kind}">
        <div class="field product-field">
          <label>商品</label>
          <select class="select" data-role="order-product" required>${productOptions(prefill.productId || '')}</select>
        </div>
        <div class="field">
          <label>${isInbound ? '入库数量' : '出库数量'}</label>
          <input class="input" data-role="order-qty" type="number" min="0.001" step="0.001" required value="${esc(prefill.quantity ?? '')}" placeholder="0">
        </div>
        <div class="field">
          <label>${isInbound ? '入库单价' : '销售单价'}</label>
          <input class="input" data-role="order-price" type="number" min="0" step="0.0001" required value="${esc(price !== undefined && price !== null ? quantityValue(price) : '')}" placeholder="0.00">
        </div>
        <button class="btn btn-icon btn-ghost" type="button" data-action="remove-line" title="移除明细" style="align-self:end">${icon('trash')}</button>
      </div>
    `;
    list.insertAdjacentHTML('beforeend', html);
  }

  function collectOrderItems(kind) {
    const rows = [...document.querySelectorAll('#order-lines .line-row')];
    if (!rows.length) throw new Error('至少需要一条商品明细');
    const items = [];
    for (const row of rows) {
      const productId = Number(row.querySelector('[data-role="order-product"]').value);
      const quantity = Number(row.querySelector('[data-role="order-qty"]').value);
      const price = Number(row.querySelector('[data-role="order-price"]').value);
      if (!productId) throw new Error('请选择商品明细中的商品');
      if (!Number.isFinite(quantity) || quantity <= 0) throw new Error('商品数量必须大于 0');
      if (!Number.isFinite(price) || price < 0) throw new Error('商品单价不能小于 0');
      items.push(kind === 'inbound'
        ? { productId, quantity, unitCost: price }
        : { productId, quantity, unitPrice: price });
    }
    return items;
  }

  async function submitOrderForm(form) {
    const kind = form.dataset.kind;
    const fd = new FormData(form);
    // 明细行由动态表单生成，提交前统一转换为后端 DTO 结构。
    const items = collectOrderItems(kind);
    const isInbound = kind === 'inbound';
    await api(`/api/${kind}-orders`, {
      method: 'POST',
      body: {
        [isInbound ? 'supplier' : 'recipient']: String(fd.get('party') || '').trim(),
        remark: String(fd.get('remark') || '').trim(),
        createdBy: String(fd.get('createdBy') || '').trim(),
        items
      }
    });
    closeModal();
    showToast(`${KIND_LABELS[kind]}登记成功`, 'success');
    await reloadView(false);
  }

  function openOrderDetail(kind, view) {
    const order = view.order;
    const isInbound = kind === 'inbound';
    const isStocktake = kind === 'stocktake';
    const content = view.items.map((item) => `
      <tr>
        <td><div class="cell-main">${esc(item.productName)}</div><div class="cell-sub code-text">${esc(item.productCode)} · ${esc(item.specification)}</div></td>
        <td>${esc(item.unit)}</td>
        <td class="num">${num(item.quantity)}</td>
        <td class="num">${money(isInbound ? item.unitCost : item.unitPrice).replace('¥', '¥ ')}</td>
        <td class="num">${money(item.amount)}</td>
        <td>${esc(item.remark || '—')}</td>
      </tr>
    `).join('');
    let footer = `<button class="btn" type="button" data-action="modal-close">关闭</button>`;
    if (order.status === 'DRAFT') {
      footer = `
        <button class="btn btn-danger" type="button" data-action="cancel-order" data-kind="${kind}" data-id="${order.id}">${icon('x')}撤销</button>
        <button class="btn btn-primary" type="button" data-action="approve-order" data-kind="${kind}" data-id="${order.id}">${icon('check')}审核通过</button>
      `;
    } else if (order.status === 'APPROVED') {
      footer = `
        <button class="btn" type="button" data-action="modal-close">关闭</button>
        <button class="btn btn-danger" type="button" data-action="cancel-order" data-kind="${kind}" data-id="${order.id}">${icon('rotate')}撤销并冲回库存</button>
      `;
    }
    openModal(`
      <div class="modal-head">
        <div><h3>${esc(KIND_LABELS[kind])} ${esc(order.orderNo)}</h3><p>${esc(isInbound ? order.supplier : order.recipient)} · ${statusBadge(order.status)}</p></div>
        <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
      </div>
      <div class="modal-body">
        <div class="modal-info-grid">
          <div class="info-item"><span>制单人</span><strong>${esc(order.createdBy)}</strong></div>
          <div class="info-item"><span>创建时间</span><strong>${esc(formatDate(order.createdAt))}</strong></div>
          <div class="info-item"><span>审核人</span><strong>${esc(order.auditedBy || '—')}</strong></div>
          <div class="info-item"><span>审核时间</span><strong>${esc(formatDate(order.auditedAt))}</strong></div>
          <div class="info-item"><span>总数量</span><strong>${num(view.totalQuantity)}</strong></div>
          <div class="info-item"><span>总金额</span><strong>${money(view.totalAmount)}</strong></div>
          <div class="info-item" style="grid-column:span 2"><span>备注</span><strong>${esc(order.remark || '—')}${order.cancelReason ? `；撤销原因：${esc(order.cancelReason)}` : ''}</strong></div>
        </div>
        <div class="table-wrap">
          <table class="data-table compact">
            <thead><tr><th>商品</th><th>单位</th><th class="num">数量</th><th class="num">${isInbound ? '入库单价' : '销售单价'}</th><th class="num">金额</th><th>备注</th></tr></thead>
            <tbody>${content}</tbody>
          </table>
        </div>
      </div>
      <div class="modal-foot">${footer}</div>
    `, 'lg');
  }

  function openApproveConfirm(kind, view) {
    // 审核是不可逆的库存入账动作，先展示后果说明，再由用户二次确认。
    const message = kind === 'stocktake'
      ? `审核盘点单 ${view.order.orderNo} 后，系统将按实盘数量校准库存并写入盘盈/盘亏流水，是否继续？`
      : kind === 'inbound'
        ? `审核入库单 ${view.order.orderNo} 后，将立即增加库存并写入采购入库流水，是否继续？`
        : `审核出库单 ${view.order.orderNo} 后，将对商品加行锁校验库存并扣减库存，库存不足时整单回滚，是否继续？`;
    openConfirm({
      title: `审核${KIND_LABELS[kind]}`,
      message,
      confirmText: '确认审核',
      onConfirm: async () => {
        await api(`${apiBase(kind)}/${view.order.id}/approve`, {
          method: 'POST', body: { operator: currentOperator() }
        });
        closeModal();
        showToast(`${KIND_LABELS[kind]}审核成功`, 'success');
        await reloadView(false);
      }
    });
  }

  function openCancelModal(kind, order) {
    const approved = order.status === 'APPROVED';
    openModal(`
      <form id="cancel-form" data-kind="${kind}" data-id="${order.id}">
        <div class="modal-head">
          <div><h3>撤销${KIND_LABELS[kind]}</h3><p>${esc(order.orderNo)}</p></div>
          <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
        </div>
        <div class="modal-body">
          ${approved ? `<div class="modal-note danger" style="margin-bottom:14px">该单据已审核，撤销后将在同一事务内反向调整库存并写入冲回流水。${kind === 'inbound' ? '若入库商品已被后续业务消耗导致库存不足，撤销会被拒绝。' : ''}</div>` : ''}
          <div class="field">
            <label for="cancel-reason">撤销原因</label>
            <textarea class="textarea" id="cancel-reason" name="reason" maxlength="500" placeholder="填写撤销原因" ${approved ? 'required' : ''}></textarea>
          </div>
        </div>
        <div class="modal-foot">
          <button class="btn" type="button" data-action="modal-close">取消</button>
          <button class="btn btn-danger-solid" type="submit">${icon('x')}确认撤销</button>
        </div>
      </form>
    `);
  }

  async function submitCancelForm(form) {
    const kind = form.dataset.kind;
    const reason = String(new FormData(form).get('reason') || '').trim();
    // 已审核单据的反向库存调整由后端在单个事务中完成，前端只提交撤销原因和当前操作人。
    await api(`${apiBase(kind)}/${form.dataset.id}/cancel`, {
      method: 'POST', body: { operator: currentOperator(), reason }
    });
    closeModal();
    showToast(`${KIND_LABELS[kind]}已撤销`, 'success');
    await reloadView(false);
  }

  function apiBase(kind) {
    return kind === 'stocktake' ? '/api/stocktakes' : `/api/${kind}-orders`;
  }

  async function openStocktakeModal() {
    await ensureActiveProducts(true);
    if (!state.activeProducts.length) {
      showToast('当前没有可盘点的商品档案', 'error');
      return;
    }
    openModal(`
      <form id="stocktake-form">
        <div class="modal-head">
          <div><h3>新建盘点单</h3><p>系统自动读取账面库存并计算实盘差异</p></div>
          <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
        </div>
        <div class="modal-body">
          <div class="form-grid three">
            <div class="field">
              <label for="sf-date">盘点日期</label>
              <input class="input" id="sf-date" name="countDate" type="date" required value="${todayISO()}">
            </div>
            <div class="field">
              <label for="sf-creator">盘点人</label>
              <input class="input" id="sf-creator" name="createdBy" maxlength="50" required value="${esc(currentOperator())}">
            </div>
            <div class="field">
              <label for="sf-remark">备注</label>
              <input class="input" id="sf-remark" name="remark" maxlength="500" placeholder="选填">
            </div>
          </div>
          <div style="display:flex;align-items:center;justify-content:space-between;gap:10px;margin:16px 0 8px">
            <div class="section-label" style="margin:0">盘点明细</div>
            <button class="btn btn-sm" type="button" data-action="add-stocktake-line">${icon('plus')}添加商品</button>
          </div>
          <div class="line-list stocktake" id="stocktake-lines" data-kind="stocktake"></div>
        </div>
        <div class="modal-foot">
          <button class="btn" type="button" data-action="modal-close">取消</button>
          <button class="btn btn-primary" type="submit">${icon('check')}生成盘点单</button>
        </div>
      </form>
    `, 'xl');
    appendStocktakeLine();
  }

  function appendStocktakeLine() {
    const list = document.getElementById('stocktake-lines');
    if (!list) return;
    list.insertAdjacentHTML('beforeend', `
      <div class="line-row stocktake" data-book="0">
        <div class="field product-field">
          <label>商品</label>
          <select class="select" data-role="stocktake-product" required>${productOptions()}</select>
        </div>
        <div class="field">
          <label>账面库存</label>
          <div class="line-book" data-role="book">—</div>
        </div>
        <div class="field">
          <label>实盘数量</label>
          <input class="input" data-role="stocktake-actual" type="number" min="0" step="0.001" required placeholder="0">
        </div>
        <div class="field">
          <label>盈亏差异</label>
          <div class="diff-preview zero" data-role="diff">—</div>
        </div>
        <button class="btn btn-icon btn-ghost" type="button" data-action="remove-line" title="移除明细" style="align-self:end">${icon('trash')}</button>
      </div>
    `);
  }

  function updateStocktakeRow(row, resetActual) {
    if (!row) return;
    // 账面库存取当前加载的商品快照；审核时后端还会在行锁内重新读取最新库存。
    const productId = row.querySelector('[data-role="stocktake-product"]')?.value;
    const product = state.activeProducts.find((item) => String(item.id) === productId);
    const bookEl = row.querySelector('[data-role="book"]');
    const actualEl = row.querySelector('[data-role="stocktake-actual"]');
    const diffEl = row.querySelector('[data-role="diff"]');
    if (!product) {
      row.dataset.book = '0';
      bookEl.textContent = '—';
      if (resetActual) actualEl.value = '';
      diffEl.textContent = '—';
      diffEl.className = 'diff-preview zero';
      return;
    }
    const book = Number(product.currentStock);
    row.dataset.book = String(book);
    bookEl.textContent = `${num(book)} ${product.unit}`;
    if (resetActual || actualEl.value === '') actualEl.value = quantityValue(book);
    const actual = actualEl.value === '' ? NaN : Number(actualEl.value);
    if (!Number.isFinite(actual)) {
      diffEl.textContent = '—';
      diffEl.className = 'diff-preview zero';
      return;
    }
    const diff = Number((actual - book).toFixed(3));
    // 正数显示盘盈样式，负数显示盘亏样式，便于录入时即时发现异常数量。
    diffEl.textContent = `${diff > 0 ? '+' : ''}${num(diff)}`;
    diffEl.className = `diff-preview ${diff > 0 ? 'gain' : diff < 0 ? 'loss' : 'zero'}`;
  }

  function collectStocktakeItems() {
    const rows = [...document.querySelectorAll('#stocktake-lines .line-row')];
    if (!rows.length) throw new Error('至少需要一条盘点明细');
    const items = [];
    for (const row of rows) {
      const productId = Number(row.querySelector('[data-role="stocktake-product"]').value);
      const actualQuantity = Number(row.querySelector('[data-role="stocktake-actual"]').value);
      if (!productId) throw new Error('请选择盘点商品');
      if (!Number.isFinite(actualQuantity) || actualQuantity < 0) throw new Error('实盘数量不能小于 0');
      items.push({ productId, actualQuantity });
    }
    return items;
  }

  async function submitStocktakeForm(form) {
    const fd = new FormData(form);
    // 创建盘点单即提交实盘数量，后端据此生成账面快照和初始盈亏差异。
    await api('/api/stocktakes', {
      method: 'POST',
      body: {
        countDate: String(fd.get('countDate') || ''),
        createdBy: String(fd.get('createdBy') || '').trim(),
        remark: String(fd.get('remark') || '').trim(),
        items: collectStocktakeItems()
      }
    });
    closeModal();
    showToast('盘点单已生成，差异计算完成', 'success');
    await reloadView(false);
  }

  function openStocktakeDetail(view) {
    const order = view.order;
    const rows = view.items.map((item) => {
      const diff = Number(item.differenceQuantity);
      return `
        <tr>
          <td><div class="cell-main">${esc(item.productName)}</div><div class="cell-sub code-text">${esc(item.productCode)} · ${esc(item.specification)}</div></td>
          <td>${esc(item.unit)}</td>
          <td class="num">${num(item.bookQuantity)}</td>
          <td class="num">${num(item.actualQuantity)}</td>
          <td class="num" style="font-weight:800;color:${diff > 0 ? 'var(--success)' : diff < 0 ? 'var(--danger)' : 'var(--muted)'}">${signedNum(diff)}</td>
        </tr>
      `;
    }).join('');
    const footer = order.status === 'DRAFT'
      ? `<button class="btn btn-danger" type="button" data-action="cancel-stocktake" data-id="${order.id}">${icon('x')}撤销</button>
         <button class="btn btn-primary" type="button" data-action="approve-stocktake" data-id="${order.id}">${icon('check')}审核并调整库存</button>`
      : `<button class="btn" type="button" data-action="modal-close">关闭</button>`;
    openModal(`
      <div class="modal-head">
        <div><h3>盘点单 ${esc(order.orderNo)}</h3><p>盘点日期 ${esc(order.countDate)} · ${statusBadge(order.status)}</p></div>
        <button class="btn btn-icon btn-ghost" type="button" data-action="modal-close" title="关闭">${icon('x')}</button>
      </div>
      <div class="modal-body">
        <div class="modal-info-grid">
          <div class="info-item"><span>盘点人</span><strong>${esc(order.createdBy)}</strong></div>
          <div class="info-item"><span>创建时间</span><strong>${esc(formatDate(order.createdAt))}</strong></div>
          <div class="info-item"><span>审核人</span><strong>${esc(order.auditedBy || '—')}</strong></div>
          <div class="info-item"><span>审核时间</span><strong>${esc(formatDate(order.auditedAt))}</strong></div>
          <div class="info-item"><span>盘盈商品</span><strong>${view.gainCount} 项</strong></div>
          <div class="info-item"><span>盘亏商品</span><strong>${view.lossCount} 项</strong></div>
          <div class="info-item" style="grid-column:span 2"><span>备注</span><strong>${esc(order.remark || '—')}${order.cancelReason ? `；撤销原因：${esc(order.cancelReason)}` : ''}</strong></div>
        </div>
        <div class="table-wrap">
          <table class="data-table compact">
            <thead><tr><th>商品</th><th>单位</th><th class="num">账面数量</th><th class="num">实盘数量</th><th class="num">盈亏差异</th></tr></thead>
            <tbody>${rows}</tbody>
          </table>
        </div>
      </div>
      <div class="modal-foot">${footer}</div>
    `, 'lg');
  }

  function removeLine(button) {
    const row = button.closest('.line-row');
    const list = row?.parentElement;
    if (!row || !list) return;
    const kind = list.dataset.kind;
    row.remove();
    if (!list.querySelector('.line-row')) {
      if (kind === 'stocktake') appendStocktakeLine();
      else appendOrderLine(kind);
    }
  }

  function exportReportCsv() {
    const data = state.report.data;
    if (!data) return;
    // CSV 单元格统一加双引号并转义内部引号，避免商品名称中的逗号破坏列结构。
    const csvCell = (value) => `"${String(value ?? '').replace(/"/g, '""')}"`;
    const lines = [
      ['商品编码', '商品名称', '规格', '单位', '单位成本', '期初库存', '本期入库', '本期出库', '期末库存', '库存金额'],
      ...data.rows.map((row) => [
        row.productCode, row.productName, row.specification, row.unit, row.unitCost,
        row.openingQuantity, row.inboundQuantity, row.outboundQuantity,
        row.closingQuantity, row.closingAmount
      ])
    ];
    // 开头添加 UTF-8 BOM，确保 Excel 直接打开中文 CSV 时不会乱码。
    const csv = '\uFEFF' + lines.map((line) => line.map(csvCell).join(',')).join('\r\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `进销存报表-${data.month}.csv`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(url);
    showToast('报表已导出', 'success');
  }

  async function init() {
    if (!window.location.hash) {
      window.history.replaceState(null, '', '#/dashboard');
    }
    window.addEventListener('hashchange', async () => {
      const nextRoute = parseRoute();
      state.route = nextRoute;
      state.sidebarOpen = false;
      state.error = '';
      if (!state.user) {
        renderApp();
        return;
      }
      window.scrollTo({ top: 0, behavior: 'instant' });
      await reloadView(true);
    });
    bindEvents();
    // 有本地令牌时先向后端确认会话是否仍有效，再决定进入工作台或登录页。
    if (state.token) {
      state.authChecking = true;
      renderApp();
      try {
        const result = await api('/api/auth/me');
        state.user = result.data;
        state.authChecking = false;
        await reloadView(true);
      } catch (err) {
        state.authChecking = false;
        if (err.status === 401) {
          clearAuth();
        } else {
          state.loading = false;
          showToast(err.message || '登录状态验证失败', 'error');
        }
        renderApp();
      }
    } else {
      state.authChecking = false;
      state.loading = false;
      renderApp();
    }
  }

  init();
})();
