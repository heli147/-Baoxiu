/* ============================================================
   DormCare · 宿舍报修系统 — 前端逻辑（原生 JS 单页应用）
   ============================================================ */

/* ---------- 常量配置 ---------- */
const CATEGORY = {
  PLUMBING:   { label: '水管', icon: 'droplet', color: '#446b43', bg: '#eaf2dd' },
  ELECTRICAL: { label: '电路', icon: 'zap',     color: '#915615', bg: '#fcf3d5' },
  AC:         { label: '空调', icon: 'wind',    color: '#36627a', bg: '#e0eef3' },
  OTHER:      { label: '其他', icon: 'box',     color: '#86534c', bg: '#faeae4' }
};
const PRIORITY = {
  NORMAL:   { label: '普通', icon: 'clock' },
  URGENT:   { label: '紧急', icon: 'arrow-up' },
  CRITICAL: { label: '特急', icon: 'flame' }
};
const STATUS = {
  OPEN:        { label: '待接单', icon: 'inbox' },
  ASSIGNED:    { label: '已接单', icon: 'user' },
  IN_PROGRESS: { label: '维修中', icon: 'wrench' },
  DONE:        { label: '已完成', icon: 'check' },
  CANCELLED:   { label: '已取消', icon: 'x' }
};
const ROLE_LABEL = { STUDENT: '学生', WORKER: '维修员', ADMIN: '管理员' };
const ACTION_META = {
  DISPATCH: { label: '自动派单', icon: 'bell', tone: 'rose' },
  MANUAL_OFFER: { label: '人工派单', icon: 'bell', tone: 'amber' },
  MANUAL_PICK: { label: '管理员指派', icon: 'user', tone: 'amber' },
  RETRY: { label: '等待自动重试', icon: 'refresh', tone: 'amber' },
  AUTO_RETRY: { label: '立即重试', icon: 'refresh', tone: 'blue' },
  AUTO_PAUSE: { label: '暂停自动调度', icon: 'clock', tone: 'amber' },
  AUTO_RESUME: { label: '恢复自动调度', icon: 'refresh', tone: 'green' },
  CRIT_NEW: { label: '特急提醒', icon: 'bell', tone: 'rose' },
  CRIT_WARN: { label: '特急响应告警', icon: 'bell', tone: 'rose' },
  CRIT_ESC: { label: '特急升级告警', icon: 'bell', tone: 'rose' },
  ARRIVAL_LATE: { label: '到场超时告警', icon: 'clock', tone: 'rose' },
  OFFER_ACCEPT: { label: '确认派单', icon: 'check', tone: 'green' },
  OFFER_REJECT: { label: '拒绝派单', icon: 'x', tone: 'amber' },
  OFFER_LATE: { label: '确认超时', icon: 'clock', tone: 'rose' },
  POOL_LATE: { label: '抢单超时', icon: 'clock', tone: 'rose' },
  POOL_REOPEN: { label: '回到待接池', icon: 'inbox', tone: 'blue' },
  SKILL: { label: '确认维修技能', icon: 'wrench', tone: 'blue' },
  MANUAL: { label: '转人工调度', icon: 'user', tone: 'amber' },
  PRIORITY: { label: '调整等级', icon: 'arrow-up', tone: 'blue' },
  CREATE:   { label: '提交报修', icon: 'plus',    tone: 'blue' },
  CLAIM:    { label: '维修员接单', icon: 'user',  tone: 'violet' },
  START:    { label: '开始维修', icon: 'wrench',  tone: 'amber' },
  FINISH:   { label: '维修完成', icon: 'check',   tone: 'green' },
  REVIEW:   { label: '学生评价', icon: 'star',    tone: 'amber' },
  REMIND:   { label: '学生催单', icon: 'bell',    tone: 'rose' },
  CANCEL:   { label: '取消报修', icon: 'x',       tone: 'gray' },
  REASSIGN: { label: '管理员改派', icon: 'refresh', tone: 'blue' },
  REOPEN:   { label: '申请返修', icon: 'undo',    tone: 'rose' }
};
const NOTIF_META = {
  NORMAL_TIMEOUT: { icon: 'clock', tone: 'ic-amber' },
  URGENT_FOCUS: { icon: 'bell', tone: 'ic-rose' },
  DISPATCH:   { icon: 'bell',    tone: 'ic-rose' },
  CLAIMED:    { icon: 'user',    tone: 'ic-blue' },
  STARTED:    { icon: 'wrench',  tone: 'ic-amber' },
  FINISHED:   { icon: 'check',   tone: 'ic-green' },
  REVIEWED:   { icon: 'star',    tone: 'ic-amber' },
  REMINDED:   { icon: 'bell',    tone: 'ic-rose' },
  REASSIGNED: { icon: 'refresh', tone: 'ic-violet' },
  COMMENT:    { icon: 'message', tone: 'ic-cyan' },
  REOPENED:   { icon: 'undo',    tone: 'ic-rose' }
};
const MENUS = {
  STUDENT: [
    { id: 'student-home',   label: '工作台',   icon: 'home' },
    { id: 'create',         label: '我要报修', icon: 'wrench' },
    { id: 'student-orders', label: '我的报修', icon: 'list' },
    { id: 'board',          label: '维修员榜', icon: 'award' }
  ],
  WORKER: [
    { id: 'worker-home',  label: '工作台',   icon: 'home' },
    { id: 'worker-pool',  label: '待接池',   icon: 'inbox' },
    { id: 'worker-tasks', label: '我的任务', icon: 'wrench' },
    { id: 'board',        label: '维修员榜', icon: 'award' }
  ],
  ADMIN: [
    { id: 'admin-dash',   label: '数据看板', icon: 'chart' },
    { id: 'admin-dispatch', label: '调度中心', icon: 'clock' },
    { id: 'admin-orders', label: '工单管理', icon: 'list' },
    { id: 'admin-users',  label: '账号管理', icon: 'users' },
    { id: 'admin-skills', label: '维修技能', icon: 'wrench' }
  ]
};
const PAGE_META = {
  'student-home':   ['工作台', '查看你的报修进展与快捷入口'],
  'create':         ['我要报修', '填写故障信息，系统按紧急程度安排维修'],
  'student-orders': ['我的报修', '跟踪每一张报修单的处理进度'],
  'board':          ['维修员榜', '按平均分从高到低排序 · 同分时评价数多者优先'],
  'worker-home':    ['工作台', '今天的任务与评分一目了然'],
  'worker-pool':    ['待接池', '仅展示与你的技能匹配的工单，紧急单优先'],
  'worker-tasks':   ['我的任务', '开工、完工与现场照片上传'],
  'admin-dash':     ['数据看板', '平台运行状况与工单趋势'],
  'admin-dispatch': ['调度中心', '跟踪自动派单、补充必要信息与人工接管'],
  'admin-orders':   ['工单管理', '全部工单筛选、改派与导出'],
  'admin-users':    ['账号管理', '管理学生与维修员账号'],
  'admin-skills':   ['维修技能', '维护其他维修技能、别名与维修人员']
};

const state = {
  token: null,
  user: null,
  page: null,
  mine: [],
  board: [],
  pool: [],
  tasks: [],
  adminOrders: [],
  dispatchOrders: [],
  dispatchFilter: '',
  dispatchPage: 1,
  dispatchGuidance: {},
  adminUsers: [],
  mineFilter: 'ALL',
  boardCat: '',
  poolCat: '',
  taskFilter: 'ALL',
  aoFilters: { status: '', category: '', priority: '', keyword: '', page: 1 },
  auFilters: { role: '', status: '', keyword: '' },
  createFiles: [],
  detail: null,
  reviewStar: 5,
  unread: 0
};
const AO_PAGE_SIZE = 8;

/* ---------- 基础工具 ---------- */
const $ = (id) => document.getElementById(id);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const icon = (name, cls = '') => `<svg class="ic ${cls}"><use href="#i-${name}"/></svg>`;

function toast(msg, type = 'ok') {
  const el = document.createElement('div');
  el.className = 'toast ' + type;
  el.innerHTML = icon(type === 'ok' ? 'check' : type === 'err' ? 'info' : 'info') + `<span>${esc(msg)}</span>`;
  $('toast').appendChild(el);
  setTimeout(() => { el.style.transition = '.25s'; el.style.opacity = '0'; el.style.transform = 'translateY(6px)'; setTimeout(() => el.remove(), 260); }, 2800);
}

function fmtTime(s) {
  if (!s) return '-';
  return String(s).replace('T', ' ').slice(0, 16);
}
function parseTime(s) {
  if (!s) return NaN;
  return new Date(String(s).replace(' ', 'T')).getTime();
}
function timeAgo(s) {
  const t = parseTime(s);
  if (isNaN(t)) return fmtTime(s);
  const diff = Date.now() - t;
  if (diff < 60000) return '刚刚';
  if (diff < 3600000) return Math.floor(diff / 60000) + ' 分钟前';
  if (diff < 86400000) return Math.floor(diff / 3600000) + ' 小时前';
  if (diff < 86400000 * 7) return Math.floor(diff / 86400000) + ' 天前';
  return fmtTime(s).slice(5, 16);
}
function waitText(s) {
  const t = parseTime(s);
  if (isNaN(t)) return '-';
  const mins = Math.max(0, Math.floor((Date.now() - t) / 60000));
  if (mins < 60) return mins + ' 分钟';
  if (mins < 1440) return Math.floor(mins / 60) + ' 小时 ' + (mins % 60) + ' 分钟';
  return Math.floor(mins / 1440) + ' 天';
}
function greeting() {
  const h = new Date().getHours();
  return h < 6 ? '夜深了' : h < 12 ? '上午好' : h < 14 ? '中午好' : h < 18 ? '下午好' : '晚上好';
}
function truncate(s, n) { s = String(s || ''); return s.length > n ? s.slice(0, n) + '…' : s; }

const AV_PALETTE = [['#dbeafe', '#1d4ed8'], ['#ede9fe', '#6d28d9'], ['#dcfce7', '#15803d'], ['#fef3c7', '#b45309'], ['#fce7f3', '#be185d'], ['#cffafe', '#0e7490'], ['#fee2e2', '#b91c1c']];
function avColor(name) {
  const n = String(name || '?');
  let h = 0;
  for (let i = 0; i < n.length; i++) h = (h * 31 + n.charCodeAt(i)) >>> 0;
  return AV_PALETTE[h % AV_PALETTE.length];
}
function avatar(name, size = 34) {
  const n = String(name || '?').trim() || '?';
  const [bg, fg] = avColor(n);
  const extra = size !== 34 ? `width:${size}px;height:${size}px;font-size:${Math.round(size * 0.4)}px;` : '';
  return `<span class="avatar" style="background:${bg};color:${fg};${extra}">${esc(n[0].toUpperCase())}</span>`;
}
function setAvatar(el, name, size = 34) {
  const n = String(name || '?').trim() || '?';
  const [bg, fg] = avColor(n);
  el.style.width = size + 'px'; el.style.height = size + 'px';
  el.style.fontSize = Math.round(size * 0.4) + 'px';
  el.style.background = bg; el.style.color = fg;
  el.textContent = n[0].toUpperCase();
}
function starsHtml(rating) {
  const r = Math.max(0, Math.min(5, Math.round(Number(rating) || 0)));
  return '★'.repeat(r) + '☆'.repeat(5 - r);
}

function statusBadge(s) {
  const m = STATUS[s] || { label: s, icon: 'clock' };
  return `<span class="badge st-${esc(s)}">${icon(m.icon)}${esc(m.label)}</span>`;
}
function priorityBadge(p, force = false) {
  p = p || 'NORMAL';
  if (!force && p === 'NORMAL') return '';
  const m = PRIORITY[p] || PRIORITY.NORMAL;
  return `<span class="badge pri-${esc(p)}">${icon(m.icon)}${esc(m.label)}</span>`;
}
function catChip(cat, order) {
  const c = CATEGORY[cat] || CATEGORY.OTHER;
  return `<span class="badge" style="background:${c.bg};color:${c.color}">${icon(c.icon)}${esc(order ? orderSkillLabel(order) : c.label)}</span>`;
}
function emptyHtml(ic, title, desc = '', btnText = '', btnOnclick = '') {
  return `<div class="empty"><span class="em-ic">${icon(ic)}</span><b>${esc(title)}</b>${desc ? `<span>${esc(desc)}</span>` : ''}${btnText ? `<button class="btn btn-primary btn-sm" type="button" onclick="${btnOnclick}">${esc(btnText)}</button>` : ''}</div>`;
}
function statCard(ic, tone, label, value, sub = '', onclick = '') {
  return `<div class="stat-card" ${onclick ? `onclick="${onclick}" style="cursor:pointer"` : ''}>
    <span class="stat-ic ${tone}">${icon(ic)}</span>
    <div class="stat-meta"><small>${esc(label)}</small><b>${esc(value)}</b>${sub ? `<div class="sub">${sub}</div>` : ''}</div>
  </div>`;
}

/* ---------- API ---------- */
async function api(path, options = {}) {
  const headers = {
    ...(options.body && !(options.body instanceof FormData) ? { 'Content-Type': 'application/json' } : {}),
    ...(options.headers || {})
  };
  if (state.token) headers['Authorization'] = 'Bearer ' + state.token;
  const res = await fetch(path, { ...options, headers });
  let body = null;
  try { body = await res.json(); } catch (e) { /* 无 JSON 响应体 */ }
  if (res.status === 401 && !path.startsWith('/api/auth/')) {
    doLogoutLocal();
    toast('登录已失效，请重新登录', 'err');
    const err = new Error('登录已失效'); err.status = 401; throw err;
  }
  if (!res.ok) {
    const msg = (body && (body.message || (body.fields && Object.values(body.fields).join('；')))) || ('请求失败（HTTP ' + res.status + '）');
    const err = new Error(msg); err.status = res.status; throw err;
  }
  return body;
}

/* ---------- 弹窗系统 ---------- */
function openModal(html, opts = {}) {
  const box = $('modalBox');
  box.className = 'modal-box' + (opts.lg ? ' lg' : '');
  box.innerHTML = html;
  $('modal').classList.remove('hidden');
  document.body.style.overflow = 'hidden';
}
let pendingConfirmation = null;
function closeModal() {
  const resolve = pendingConfirmation;
  pendingConfirmation = null;
  if (resolve) resolve(false);
  $('modal').classList.add('hidden');
  $('modalBox').innerHTML = '';
  document.body.style.overflow = '';
}
function modalHeader(title, sub = '') {
  return `<div class="modal-head"><div><h3>${title}</h3>${sub ? `<p class="modal-sub">${sub}</p>` : ''}</div>
    <button class="modal-close" type="button" onclick="closeModal()" aria-label="关闭">${icon('x')}</button></div>`;
}
function confirmDialog({ title, text, okText = '确认', danger = false }) {
  return new Promise(resolve => {
    openModal(`${modalHeader(esc(title))}
      <p style="margin:0;color:var(--muted);font-size:13.6px;line-height:1.75">${esc(text)}</p>
      <div class="modal-foot">
        <button class="btn btn-ghost" type="button" onclick="resolveConfirm(false)">取消</button>
        <button class="btn ${danger ? 'btn-danger-solid' : 'btn-primary'}" type="button" onclick="resolveConfirm(true)">${esc(okText)}</button>
      </div>`);
    pendingConfirmation = resolve;
    window.resolveConfirm = (v) => { pendingConfirmation = null; closeModal(); resolve(v); };
  });
}

/* ---------- 登录态 / 导航 ---------- */
function saveAuth(res) {
  state.token = res.token;
  state.user = {
    userId: res.userId, username: res.username, role: res.role,
    displayName: res.displayName, skills: res.skills || [], skillNote: res.skillNote || null
  };
  localStorage.setItem('auth', JSON.stringify({ token: state.token, user: state.user }));
}
function doLogoutLocal() {
  state.token = null; state.user = null;
  localStorage.removeItem('auth');
  showAuth();
}
function showAuth() {
  resetCreateForm();
  $('appView').classList.add('hidden');
  $('authView').classList.remove('hidden');
  $('accountMenu').open = false;
  $('modal').classList.add('hidden');
  closeNotif();
  document.body.style.overflow = '';
}
function renderNav() {
  if (!state.user) return;
  const items = MENUS[state.user.role] || [];
  $('siteNav').innerHTML = items.map(m =>
    `<button type="button" data-page="${m.id}" ${state.page === m.id ? 'aria-current="page"' : ''} onclick="navigate('${m.id}')">${icon(m.icon)}<span>${m.label}</span></button>`
  ).join('');
}
function renderUserChrome() {
  const u = state.user; if (!u) return;
  const display = u.displayName || u.username;
  const roleLbl = ROLE_LABEL[u.role] || u.role;
  setAvatar($('topAvatar'), display, 38);
  $('topUserName').textContent = display;
  $('topUserRole').textContent = '宿舍报修系统 · ' + (u.role === 'ADMIN' ? '管理后台' : roleLbl + '工作台');
  renderNav();
}
async function navigate(pageId) {
  state.page = pageId;
  $('appView').dataset.page = pageId;
  const meta = PAGE_META[pageId] || ['', ''];
  $('pageTitle').textContent = meta[0];
  $('pageSub').textContent = meta[1];
  document.querySelectorAll('.page').forEach(p => p.classList.add('hidden'));
  const el = $('page-' + pageId);
  if (el) el.classList.remove('hidden');
  $('siteNav').querySelectorAll('button').forEach(button => {
    if (button.dataset.page === pageId) button.setAttribute('aria-current', 'page');
    else button.removeAttribute('aria-current');
  });
  $('accountMenu').open = false;
  window.scrollTo(0, 0);
  try {
    const loader = LOADERS[pageId];
    if (loader) await loader();
  } catch (e) { toast(e.message, 'err'); }
}
async function reloadCurrentPage() {
  if (!state.page) return;
  try {
    const loader = LOADERS[state.page];
    if (loader) await loader();
  } catch (e) { toast(e.message, 'err'); }
}
function enterApp() {
  $('authView').classList.add('hidden');
  $('appView').classList.remove('hidden');
  $('appView').dataset.role = state.user.role;
  renderUserChrome();
  $('dutyToggle').hidden = state.user.role !== 'WORKER';
  refreshDuty().catch(e => toast(e.message, 'err'));
  const token = state.token;
  state.dispatchGuidance = {};
  api('/api/dispatch/guidance').then(data => {
    if (state.token === token) state.dispatchGuidance = data;
  }).catch(() => {});
  const items = MENUS[state.user.role] || [];
  if (items.length) navigate(items[0].id);
  refreshUnread();
}

/* ---------- 工单卡片 ---------- */
function studentActionsHtml(o) {
  const b = [];
  b.push(`<button class="btn btn-ghost btn-sm" type="button" onclick="showDetail(${o.id})">详情</button>`);
  if (o.status === 'OPEN') b.push(`<button class="btn btn-danger btn-sm" type="button" onclick="cancelOrder(${o.id})">取消</button>`);
  if (['ASSIGNED', 'IN_PROGRESS'].includes(o.status)) b.push(`<button class="btn btn-soft btn-sm" type="button" onclick="remindOrder(${o.id})">${icon('bell')}催单</button>`);
  if (o.status === 'DONE' && !o.reviewed) {
    b.push(`<button class="btn btn-primary btn-sm" type="button" onclick="showReviewForm(${o.id})">${icon('star')}去评价</button>`);
    b.push(`<button class="btn btn-ghost btn-sm" type="button" onclick="reopenOrder(${o.id})">申请返修</button>`);
  }
  if (o.status === 'DONE' && o.reviewed) b.push(`<button class="btn btn-ghost btn-sm" type="button" onclick="showReview(${o.id})">查看评价</button>`);
  return b.join('');
}
function workerActionsHtml(o) {
  const b = [];
  b.push(`<button class="btn btn-ghost btn-sm" type="button" onclick="showDetail(${o.id})">详情</button>`);
  if (o.dispatchState === 'OFFERED') {
    b.push(`<button class="btn btn-primary btn-sm" type="button" onclick="respondDispatch(${o.id},true)">确认接单</button>
      <button class="btn btn-ghost btn-sm" type="button" onclick="showDecline(${o.id})">无法处理</button>`);
    return b.join('');
  }
  if (o.status === 'ASSIGNED') b.push(`<button class="btn btn-primary btn-sm" type="button" onclick="progressModal(${o.id},'start')">${icon('wrench')}开工</button>`);
  if (o.status === 'IN_PROGRESS') b.push(`<button class="btn btn-primary btn-sm" type="button" onclick="progressModal(${o.id},'finish')">${icon('check')}完工</button>`);
  return b.join('');
}
function orderCardHtml(o, role) {
  const c = CATEGORY[o.category] || CATEGORY.OTHER;
  const acts = role === 'STUDENT' ? studentActionsHtml(o) : workerActionsHtml(o);
  const person = role === 'STUDENT'
    ? (o.status === 'CANCELLED' ? `<span>${icon('x')}报修已取消</span>`
      : ['MANUAL', 'PAUSED'].includes(o.dispatchState) ? `<span>${icon('clock')}管理员协调中</span>`
      : o.workerName ? `<span>${icon('wrench')}${esc(o.workerName)}</span>` : `<span>${icon('clock')}等待接单</span>`)
    : `<span>${icon('user')}${esc(o.studentName || ('学生 #' + o.studentId))}</span>`;
  return `<div class="order-card">
    <span class="oc-icon" style="background:${c.bg};color:${c.color}">${icon(c.icon)}</span>
    <div class="oc-main">
      <div class="oc-top"><span class="oc-id">#${o.id}</span>${dispatchBadge(o) + dispatchClock(o)}${priorityBadge(o.priority)}${o.reviewed ? `<span class="rate-inline">${starsHtml(o.rating)}</span>` : ''}</div>
      <p class="oc-desc" title="${esc(o.description)}">${esc(o.description)}</p>
      <div class="oc-meta"><span>${esc(orderSkillLabel(o))}</span><span>${icon('pin')}${esc(o.room)}</span>${person}<span>${icon('clock')}${timeAgo(o.createdAt)}</span></div>
    </div>
    <div class="oc-actions">${acts}</div>
  </div>`;
}
function segTabs(defs, current, fnName) {
  return defs.map(([val, label, count]) =>
    `<button type="button" class="${current === val ? 'active' : ''}" onclick="${fnName}('${val}')">${label}<span class="n">${count}</span></button>`
  ).join('');
}

/* ---------- 学生：工作台 ---------- */
function studentHomeOrderRow(o) {
  const category = Object.hasOwn(CATEGORY, o.category) ? o.category : 'OTHER';
  const [title, ...lines] = String(o.description || '').trim().split(/\r?\n+/);
  const summary = lines.join(' ').trim();
  const badge = o.status === 'DONE' && !o.reviewed
    ? `<span class="badge st-REVIEW">${icon('star')}待评价</span>`
    : dispatchBadge(o) + dispatchClock(o);
  return `<tr>
    <th scope="row">
      <div class="recent-repair">
        <span class="category-art" data-category="${category}" aria-hidden="true">${icon(CATEGORY[category].icon)}</span>
        <div class="recent-copy">
          <strong title="${esc(o.description)}">${esc(title || CATEGORY[category].label)}</strong>
          ${summary ? `<small>${esc(summary)}</small>` : ''}
        </div>
      </div>
    </th>
    <td class="recent-location"><span>${icon('pin')}${esc(o.room)}</span></td>
    <td class="recent-date"><time datetime="${esc(o.createdAt)}">${esc(fmtTime(o.createdAt))}</time></td>
    <td class="recent-status">${badge} ${priorityBadge(o.priority)}</td>
    <td class="recent-action"><button class="btn btn-sm btn-ghost" type="button" onclick="showDetail(${Number(o.id)})">查看详情 ${icon('chevron-right')}</button></td>
  </tr>`;
}

async function loadStudentHome(preloaded) {
  const page = $('page-student-home');
  if (!preloaded) page.innerHTML = `<div class="skeleton campus-hero" aria-label="正在加载工作台"></div>`;
  const mine = preloaded || await api('/api/orders/mine');
  state.mine = mine;
  const display = state.user.displayName || state.user.username;
  const processing = mine.filter(o => ['OPEN', 'ASSIGNED', 'IN_PROGRESS'].includes(o.status)).length;
  const done = mine.filter(o => o.status === 'DONE').length;
  const toReview = mine.filter(o => o.status === 'DONE' && !o.reviewed).length;
  const recent = mine.slice(0, 4);
  const quick = Object.entries(CATEGORY).map(([key, category]) =>
    `<button class="repair-shortcut" data-category="${key}" type="button" onclick="goCreate('${key}')">
      <span class="category-art" data-category="${key}" aria-hidden="true">${icon(category.icon)}</span>
      <span>${category.label}</span>
    </button>`).join('');
  const progress = processing ? `你有 <b>${processing}</b> 个报修正在处理中` : '目前没有进行中的报修';
  page.innerHTML = `
    <section class="campus-hero" aria-labelledby="student-greeting">
      <div class="campus-greeting">
        <h1 id="student-greeting">${greeting()}，<span>${esc(display)}</span></h1>
        <p>${icon('wrench')}<span>${progress}</span></p>
        <button class="btn btn-primary campus-create" type="button" onclick="goCreate('')">${icon('plus')}我要报修</button>
      </div>
    </section>
    <div class="campus-body">
      <div class="repair-shortcuts" role="group" aria-label="快捷报修">${quick}</div>
      <section class="campus-recent" aria-labelledby="student-recent">
        <div class="campus-section-head">
          <h2 id="student-recent">${icon('list')}<span>近期报修</span></h2>
          <button class="btn btn-sm btn-ghost see-orders" type="button" onclick="gotoStudentOrders('ALL')">查看全部 ${icon('arrow-right')}</button>
        </div>
        <div class="recent-orders">
          ${recent.length ? `
            <table aria-labelledby="student-recent">
              <thead><tr><th scope="col">报修内容</th><th scope="col">宿舍房间</th><th scope="col">提交时间</th><th scope="col">当前状态</th><th scope="col">操作</th></tr></thead>
              <tbody>${recent.map(studentHomeOrderRow).join('')}</tbody>
            </table>`
          : emptyHtml('list', '还没有报修记录', '提交第一张报修单，维修员会尽快响应', '立即报修', "goCreate('')")}
        </div>
      </section>
      <section class="campus-overview" aria-labelledby="student-overview">
        <h2 id="student-overview" class="card-title">报修概览</h2>
        <div class="stat-grid">
          ${statCard('list', 'ic-blue', '我的报修', mine.length, '全部提交记录', "gotoStudentOrders('ALL')")}
          ${statCard('wrench', 'ic-amber', '处理中', processing, '待接单 / 已接单 / 维修中', "gotoStudentOrders('IN_PROGRESS')")}
          ${statCard('check', 'ic-green', '已完成', done, '查看已完成记录', "gotoStudentOrders('DONE')")}
          ${statCard('star', 'ic-violet', '待评价', toReview, toReview ? '查看完工记录并评价' : '暂无待评价工单', "gotoStudentOrders('DONE')")}
        </div>
      </section>
      <details class="card fold-card tip-card">
        <summary class="fold-summary"><span class="card-title">${icon('sparkles')}报修小贴士</span>${icon('chevron-right', 'fold-chevron')}</summary>
        <ul class="tips">
          <li>填写宿舍楼栋与房间号，师傅上门更快</li>
          <li>上传现场照片，问题一次说清楚</li>
          <li>师傅开工或完工时，都会收到站内通知</li>
          <li>完工后可在详情里留言、评价或申请返修</li>
        </ul>
      </details>
    </div>`;
}
function gotoStudentOrders(filter) {
  state.mineFilter = filter || 'ALL';
  navigate('student-orders');
}

/* ---------- 学生：我要报修 ---------- */
async function goCreate(cat) {
  await navigate('create');
  if (cat) {
    const r = document.querySelector(`#catPick input[value="${cat}"]`);
    if (r && !r.checked) {
      r.checked = true;
      r.dispatchEvent(new Event('change', { bubbles: true }));
    }
  }
  const room = $('fRoom');
  if (room) room.focus();
}
function addCreateFiles(fileList) {
  const files = [...fileList];
  if (!files.length) return;
  for (const f of files) {
    if (!f.type.startsWith('image/')) { toast(`「${f.name}」不是图片文件`, 'err'); continue; }
    if (f.size > 5 * 1024 * 1024) { toast(`「${f.name}」超过 5MB 限制`, 'err'); continue; }
    if (state.createFiles.length >= 6) { toast('最多上传 6 张照片', 'err'); break; }
    state.createFiles.push({ file: f, url: URL.createObjectURL(f) });
  }
  renderPreview();
}
function renderPreview() {
  $('previewGrid').innerHTML = state.createFiles.map((it, i) =>
    `<div class="pv-item"><img src="${it.url}" alt="预览"><button type="button" onclick="removeCreateFile(${i})" aria-label="移除">${icon('x')}</button></div>`).join('');
  document.dispatchEvent(new CustomEvent('create-files-changed', { detail: { files: state.createFiles.map(it => it.file) } }));
}
function removeCreateFile(i) {
  const it = state.createFiles[i];
  if (it) { URL.revokeObjectURL(it.url); state.createFiles.splice(i, 1); }
  renderPreview();
}
function updateDescriptionCount() {
  const field = $('fDesc');
  $('fDescCount').textContent = `${field.value.length} / ${field.maxLength}`;
}
function resetCreateForm() {
  $('createForm').reset();
  state.createFiles.forEach(it => URL.revokeObjectURL(it.url));
  state.createFiles = [];
  renderPreview();
  updateDescriptionCount();
  const first = document.querySelector('#catPick input[value="PLUMBING"]'); if (first) first.checked = true;
  const normal = document.querySelector('#priPick input[value="NORMAL"]'); if (normal) normal.checked = true;
  syncOtherSkillField();
  document.dispatchEvent(new CustomEvent('repair:reset'));
}
async function submitCreateForm() {
  const catEl = document.querySelector('#catPick input:checked');
  const priEl = document.querySelector('#priPick input:checked');
  const room = $('fRoom').value.trim();
  const desc = $('fDesc').value.trim();
  if (!room) { toast('请填写宿舍号', 'err'); $('fRoom').focus(); return; }
  if (!desc) { toast('请填写故障描述', 'err'); $('fDesc').focus(); return; }
  const payload = {
    category: catEl ? catEl.value : 'PLUMBING',
    skillId: catEl?.value === 'OTHER' ? Number($('fOtherSkill').value) || null : null,
    skillRequest: catEl?.value === 'OTHER' && !$('fOtherSkill').value ? $('fSkillRequest').value.trim() || null : null,
    priority: priEl ? priEl.value : 'NORMAL',
    room,
    contactPhone: $('fPhone').value.trim() || null,
    expectTime: $('fExpect').value || null,
    description: desc
  };
  const btn = $('createSubmitBtn');
  if (btn) btn.disabled = true;
  try {
    const order = await api('/api/orders', { method: 'POST', body: JSON.stringify(payload) });
    let ok = 0, fail = 0;
    for (const it of state.createFiles) {
      const fd = new FormData(); fd.append('file', it.file);
      try { await api(`/api/orders/${order.id}/images`, { method: 'POST', body: fd }); ok++; } catch (e) { fail++; }
    }
    const escalation = order.priority !== payload.priority ? `，已按${PRIORITY[order.priority].label}处理` : '';
    toast(`报修成功：工单 #${order.id}${escalation}${ok ? `，已上传 ${ok} 张照片` : ''}${fail ? `，${fail} 张照片上传失败` : ''}`);
    resetCreateForm();
    navigate('student-orders');
  } catch (e) {
    toast(e.message, 'err');
  } finally {
    if (btn) btn.disabled = false;
  }
}

/* ---------- 学生：我的报修 ---------- */
function setMineFilter(f) { state.mineFilter = f; renderMineTabs(); renderMine(); }
function renderMineTabs() {
  const m = state.mine;
  const cnt = s => s === 'ALL' ? m.length : m.filter(o => o.status === s).length;
  const defs = [
    ['ALL', '全部', cnt('ALL')], ['OPEN', '待接单', cnt('OPEN')], ['ASSIGNED', '已接单', cnt('ASSIGNED')],
    ['IN_PROGRESS', '维修中', cnt('IN_PROGRESS')], ['DONE', '已完成', cnt('DONE')], ['CANCELLED', '已取消', cnt('CANCELLED')]
  ];
  $('mineTabs').innerHTML = segTabs(defs, state.mineFilter, 'setMineFilter');
}
function renderMine() {
  const kw = ($('mineSearch').value || '').trim().toLowerCase();
  const list = state.mine.filter(o => {
    if (state.mineFilter !== 'ALL' && o.status !== state.mineFilter) return false;
    if (kw && !(`#${o.id} ${o.room} ${o.description} ${o.workerName || ''}`.toLowerCase().includes(kw))) return false;
    return true;
  });
  $('mineList').innerHTML = list.length
    ? list.map(o => orderCardHtml(o, 'STUDENT')).join('')
    : emptyHtml('list', '没有找到报修记录', (kw || state.mineFilter !== 'ALL') ? '换个筛选条件试试' : '提交第一张报修单，维修员会尽快响应',
        (!kw && state.mineFilter === 'ALL') ? '立即报修' : '', "goCreate('')");
}
async function loadMyOrders() {
  $('mineList').innerHTML = `<div class="skeleton" style="height:86px"></div>`.repeat(3);
  state.mine = await api('/api/orders/mine');
  renderMineTabs();
  renderMine();
}
async function cancelOrder(id) {
  const ok = await confirmDialog({ title: '取消报修', text: `确认取消工单 #${id} 吗？取消后不可恢复，需要重新提交报修。`, okText: '确认取消', danger: true });
  if (!ok) return;
  try {
    await api(`/api/orders/${id}/cancel`, { method: 'POST' });
    toast(`工单 #${id} 已取消`);
  } catch (e) { toast(e.message, 'err'); }
  closeModal();
  reloadCurrentPage();
}
async function remindOrder(id) {
  try {
    await api(`/api/orders/${id}/remind`, { method: 'POST' });
    toast(`已提醒负责师傅：工单 #${id}`);
    reloadCurrentPage(); refreshUnread();
  } catch (e) { toast(e.message, 'err'); }
}
function reopenOrder(id) {
  openModal(`${modalHeader('申请返修 · 工单 #' + id, '返修后工单回到「维修中」，由原维修员继续处理')}
    <div class="form-stack">
      <label class="field"><span>返修原因（选填）</span>
        <textarea id="reopenNote" maxlength="200" placeholder="例如：水龙头还是有点渗水，麻烦再检查一下"></textarea></label>
      <div class="modal-foot">
        <button class="btn btn-ghost" type="button" onclick="closeModal()">取消</button>
        <button class="btn btn-primary" type="button" onclick="submitReopen(${id})">提交返修申请</button>
      </div>
    </div>`);
}
async function submitReopen(id) {
  const note = ($('reopenNote').value || '').trim();
  try {
    await api(`/api/orders/${id}/reopen`, { method: 'POST', body: JSON.stringify({ note }) });
    closeModal(); toast(`工单 #${id} 已申请返修`);
    reloadCurrentPage(); refreshUnread();
  } catch (e) { toast(e.message, 'err'); }
}

/* ---------- 评价 ---------- */
function setStar(n) {
  state.reviewStar = n;
  document.querySelectorAll('#starPick .star-btn').forEach(b => b.classList.toggle('on', Number(b.dataset.v) <= n));
  const lbl = $('starLabel');
  if (lbl) lbl.textContent = n + ' 分 · ' + ['很差', '不满意', '一般', '满意', '非常满意'][n - 1];
}
function showReviewForm(id) {
  state.reviewStar = 5;
  openModal(`${modalHeader('评价工单 #' + id, '你的评价会展示在维修员评分榜上')}
    <div class="form-stack">
      <div class="field"><span>服务评分</span>
        <div class="star-pick" id="starPick">
          ${[1, 2, 3, 4, 5].map(n => `<button type="button" class="star-btn on" data-v="${n}" onclick="setStar(${n})">★</button>`).join('')}
          <b id="starLabel">5 分 · 非常满意</b>
        </div>
      </div>
      <label class="field"><span>评语（选填）</span>
        <textarea id="rvComment" maxlength="500" placeholder="说说师傅的服务态度与维修质量…"></textarea></label>
      <div class="modal-foot">
        <button class="btn btn-ghost" type="button" onclick="closeModal()">取消</button>
        <button class="btn btn-primary" type="button" onclick="submitReview(${id})">${icon('star')}提交评价</button>
      </div>
    </div>`);
}
async function submitReview(id) {
  try {
    await api(`/api/orders/${id}/review`, { method: 'POST', body: JSON.stringify({ rating: state.reviewStar, comment: ($('rvComment').value || '').trim() || null }) });
    closeModal(); toast('评价成功，维修员榜已按最新评分排序');
    reloadCurrentPage(); refreshUnread();
  } catch (e) { toast(e.message, 'err'); }
}
async function showReview(id) {
  try {
    const r = await api(`/api/orders/${id}/review`);
    openModal(`${modalHeader('工单 #' + id + ' 的评价')}
      <div class="review-box">
        <div class="rb-top"><span class="stars">${starsHtml(r.rating)}</span><b>${r.rating}.0 分</b></div>
        <p>${r.comment ? esc(r.comment) : '<span class="muted">学生未填写文字评语</span>'}</p>
        <small>评价于 ${fmtTime(r.createdAt)}</small>
      </div>`);
  } catch (e) { toast(e.message, 'err'); }
}

/* ---------- 维修员榜 ---------- */
function boardRowHtml(w, i) {
  const mine = state.user.role === 'WORKER' && w.workerId === state.user.userId;
  const score = w.reviewCount ? Number(w.averageRating).toFixed(1) : '-';
  const full = Math.round(w.averageRating || 0);
  const skillTags = (w.skills || []).map(s => `<span class="tag">${CATEGORY[s] ? CATEGORY[s].label : s}</span>`).join('')
    + (w.skillNote ? `<span class="tag">${esc(w.skillNote)}</span>` : '');
  return `<div class="board-row ${mine ? 'me' : ''}">
    <span class="rank ${i < 3 ? 'r' + (i + 1) : ''}">${i + 1}</span>
    ${avatar(w.name, 36)}
    <div style="min-width:0;flex:1">
      <div class="board-name">${esc(w.name)} ${mine ? '<span class="tag">我</span>' : ''}</div>
      <div class="board-skills">${skillTags || '<span class="muted">未填写擅长</span>'}</div>
    </div>
    <div class="board-right">
      <span class="stars">${w.reviewCount ? '★'.repeat(full) + '☆'.repeat(5 - full) : '☆☆☆☆☆'}</span><span class="score">${score}</span>
      <small>${w.reviewCount} 条评价</small>
    </div>
  </div>`;
}
function renderBoardTabs() {
  const defs = [['', '全部类别'], ...Object.entries(CATEGORY).map(([k, c]) => [k, c.label])];
  $('boardTabs').innerHTML = defs.map(([k, l]) =>
    `<button class="chip ${state.boardCat === k ? 'active' : ''}" type="button" onclick="setBoardCat('${k}')">${l}</button>`).join('');
}
function setBoardCat(cat) { state.boardCat = cat; renderBoardTabs(); loadBoard(); }
async function loadBoard() {
  $('boardList').innerHTML = `<div class="skeleton" style="height:64px"></div>`.repeat(3);
  state.board = await api('/api/workers' + (state.boardCat ? '?category=' + encodeURIComponent(state.boardCat) : ''));
  $('boardList').innerHTML = state.board.length
    ? state.board.map((w, i) => boardRowHtml(w, i)).join('')
    : emptyHtml('award', '没有符合条件的维修员', '换个类别筛选看看吧');
}

/* ---------- 维修员：工作台 ---------- */
async function loadWorkerHome() {
  const page = $('page-worker-home');
  page.innerHTML = `<div class="skeleton" style="height:104px;border-radius:20px"></div><div class="stat-grid">${'<div class="skeleton" style="height:80px"></div>'.repeat(4)}</div>`;
  const [rating, pool, tasks, board] = await Promise.all([
    api('/api/workers/' + state.user.userId + '/rating'),
    api('/api/orders/available'),
    api('/api/orders/tasks'),
    api('/api/workers')
  ]);
  state.pool = pool; state.tasks = tasks; state.board = board;
  const active = tasks.filter(o => ['ASSIGNED', 'IN_PROGRESS'].includes(o.status) && o.dispatchState !== 'OFFERED');
  const done = tasks.filter(o => o.status === 'DONE');
  const offers = tasks.filter(o => o.dispatchState === 'OFFERED');
  const urgentCount = pool.filter(o => (o.priority || 'NORMAL') !== 'NORMAL').length;
  const displayName = state.user.displayName || state.user.username;
  const avg = rating.reviewCount ? Number(rating.averageRating).toFixed(1) : '-';
  const skills = rating.skills || [];
  const skillTagsHtml = (skills.length || rating.skillNote)
    ? skills.map(s => `<span class="tag">${CATEGORY[s] ? CATEGORY[s].label : s}</span>`).join('') + (rating.skillNote ? `<span class="tag">${esc(rating.skillNote)}</span>` : '')
    : '<span class="muted">还没有填写擅长类别</span>';
  const top = board.slice(0, 5);
  page.innerHTML = `
    <div class="hero-card">
      <div>
        <h2>${greeting()}，${esc(displayName)}</h2>
        <p>平均评分 <b>${avg}</b> 分（${rating.reviewCount} 条评价） · 待接池有 <b>${pool.length}</b> 个新工单${active.length ? ` · <b>${active.length}</b> 个任务进行中` : ''}</p>
      </div>
      <div class="hero-actions"><button class="btn btn-hero btn-lg" type="button" onclick="navigate('worker-pool')">${icon('inbox')}去抢单</button></div>
    </div>
    ${offers.length ? `<section class="card worker-offers"><h3 class="card-title">待确认派单 <span class="sub">${offers.length} 单</span></h3>
      <div class="order-list">${offers.map(o => orderCardHtml(o, 'WORKER')).join('')}</div></section>` : ''}
    <div class="stat-grid">
      ${statCard('star', 'ic-amber', '平均评分', avg, rating.reviewCount ? '共 ' + rating.reviewCount + ' 条学生评价' : '暂无评价')}
      ${statCard('message', 'ic-violet', '收到评价', rating.reviewCount, '来自已完成工单')}
      ${statCard('inbox', 'ic-blue', '待接池新单', pool.length, urgentCount ? '其中紧急 / 特急 ' + urgentCount + ' 单' : '暂时没有紧急工单', "navigate('worker-pool')")}
      ${statCard('check', 'ic-green', '已完成任务', done.length, '累计完工工单', "navigate('worker-tasks')")}
    </div>
    <div class="grid-2">
      <div class="card">
        <h3 class="card-title">进行中的任务<span class="sub">${active.length} 个</span>
          <span class="right"><button class="btn btn-ghost btn-sm" type="button" onclick="navigate('worker-tasks')">全部任务 ${icon('chevron-right')}</button></span></h3>
        ${active.length
          ? `<div class="order-list">${active.slice(0, 4).map(o => orderCardHtml(o, 'WORKER')).join('')}</div>`
          : emptyHtml('wrench', '暂无进行中的任务', '去待接池抢一单，开始今天的维修工作', '去待接池', "navigate('worker-pool')")}
      </div>
      <div class="stack">
        <div class="card">
          <h3 class="card-title">我的资料<span class="right"><button class="btn btn-ghost btn-sm" type="button" onclick="openProfile()">${icon('edit')}编辑</button></span></h3>
          <div style="display:flex;align-items:center;gap:12px;margin-bottom:13px">
            ${avatar(displayName, 46)}
            <div><b style="font-size:15px">${esc(displayName)}</b><div class="muted">@${esc(state.user.username)}</div></div>
          </div>
          <div class="muted" style="margin-bottom:6px">擅长类别</div>
          <div class="board-skills">${skillTagsHtml}</div>
        </div>
        <div class="card">
          <h3 class="card-title">维修员榜<span class="sub">前 5 名</span>
            <span class="right"><button class="btn btn-ghost btn-sm" type="button" onclick="navigate('board')">查看全部 ${icon('chevron-right')}</button></span></h3>
          <div class="board-list">${top.length ? top.map((w, i) => boardRowHtml(w, i)).join('') : '<div class="empty">暂无数据</div>'}</div>
        </div>
      </div>
    </div>`;
}

/* ---------- 维修员：待接池 ---------- */
function poolCardHtml(o) {
  const c = CATEGORY[o.category] || CATEGORY.OTHER;
  const pr = o.priority || 'NORMAL';
  return `<div class="pool-card ${pr === 'URGENT' ? 'urgent' : ''}${pr === 'CRITICAL' ? 'critical' : ''}">
    <div class="pc-head">
      <span class="oc-icon" style="background:${c.bg};color:${c.color}">${icon(c.icon)}</span>
      <div class="pc-title"><b>${esc(orderSkillLabel(o))}</b><span class="pc-id">#${o.id} · ${esc(o.studentName || '报修学生')}</span></div>
      ${priorityBadge(pr, true)}
    </div>
    <p class="pc-desc">${esc(o.description)}</p>
    <div class="pc-meta">
      <span>${icon('pin')}${esc(o.room)}</span>
      <span>${icon('clock')}${timeAgo(o.createdAt)}提交</span>
      ${o.expectTime ? `<span>${icon('calendar')}期望：${esc(o.expectTime)}</span>` : ''}
    </div>
    <div class="pc-foot">
      <span class="pc-wait">${dispatchClock(o) || ('已等待 ' + waitText(o.createdAt))}</span>
      <button class="btn btn-primary btn-sm" type="button" onclick="claimOrder(${o.id})">${icon('zap')}立即抢单</button>
    </div>
  </div>`;
}
function renderPoolTabs() {
  const defs = [['', '全部'], ...Object.entries(CATEGORY).map(([k, c]) => [k, c.label])];
  $('poolTabs').innerHTML = defs.map(([k, l]) => {
    const n = k ? state.pool.filter(o => o.category === k).length : state.pool.length;
    return `<button class="chip ${state.poolCat === k ? 'active' : ''}" type="button" onclick="setPoolCat('${k}')">${l} ${n}</button>`;
  }).join('');
}
function setPoolCat(cat) { state.poolCat = cat; renderPoolTabs(); renderPool(); }
async function loadPool() {
  $('poolList').innerHTML = `<div class="skeleton" style="height:180px"></div>`.repeat(2);
  state.pool = await api('/api/orders/available');
  renderPoolTabs();
  renderPool();
}
function renderPool() {
  const kw = ($('poolSearch').value || '').trim().toLowerCase();
  const list = state.pool.filter(o => {
    if (state.poolCat && o.category !== state.poolCat) return false;
    if (kw && !(`#${o.id} ${o.room} ${o.description} ${o.studentName || ''}`.toLowerCase().includes(kw))) return false;
    return true;
  });
  $('poolList').innerHTML = list.length
    ? list.map(poolCardHtml).join('')
    : `<div style="grid-column:1/-1">${state.user.skills?.length
      ? emptyHtml('inbox', '暂无符合条件的待接工单', '待接池只显示与你的技能匹配的工单', '刷新', 'loadPool()')
      : emptyHtml('wrench', '请先设置擅长类别', '保存维修技能后即可查看匹配的待接工单', '完善技能', 'openProfile()')}</div>`;
}
async function claimOrder(id) {
  const ok = await confirmDialog({ title: '确认抢单', text: `抢下工单 #${id} 后，你将成为该工单的负责人，请及时联系报修学生并上门处理。`, okText: '确认抢单' });
  if (!ok) return;
  try {
    await api(`/api/orders/${id}/claim`, { method: 'POST' });
    toast(`抢单成功，工单 #${id} 已归你负责`);
  } catch (e) {
    toast(e.message, 'err');
  }
  reloadCurrentPage(); refreshUnread();
}

/* ---------- 维修员：我的任务 ---------- */
function setTaskFilter(f) { state.taskFilter = f; renderTaskTabs(); renderTasks(); }
function renderTaskTabs() {
  const t = state.tasks;
  const cnt = s => s === 'ALL' ? t.length : t.filter(o => o.status === s).length;
  const defs = [['ALL', '全部', cnt('ALL')], ['ASSIGNED', '已接单', cnt('ASSIGNED')], ['IN_PROGRESS', '维修中', cnt('IN_PROGRESS')], ['DONE', '已完成', cnt('DONE')]];
  $('taskTabs').innerHTML = segTabs(defs, state.taskFilter, 'setTaskFilter');
}
function renderTasks() {
  const list = state.tasks.filter(o => state.taskFilter === 'ALL' || o.status === state.taskFilter);
  $('taskList').innerHTML = list.length
    ? list.map(o => orderCardHtml(o, 'WORKER')).join('')
    : emptyHtml('wrench', state.tasks.length ? '没有该状态的工单' : '还没有接单任务', state.tasks.length ? '换个筛选条件试试' : '去待接池看看有没有合适的工单', state.tasks.length ? '' : '去待接池', "navigate('worker-pool')");
}
async function loadWorkerTasks() {
  $('taskList').innerHTML = `<div class="skeleton" style="height:86px"></div>`.repeat(3);
  state.tasks = await api('/api/orders/tasks');
  renderTaskTabs();
  renderTasks();
}
function progressModal(id, action) {
  const isStart = action === 'start';
  openModal(`${modalHeader((isStart ? '开工确认' : '完工确认') + ' · 工单 #' + id, isStart ? '确认后学生将收到开工通知' : '确认后学生将收到完工通知并可评价')}
    <div class="form-stack">
      <label class="field"><span>处理说明 <em>*</em></span>
        <textarea id="pgNote" maxlength="200" placeholder="${isStart ? '例如：已到场检查，定位漏点' : '例如：更换接头，试水正常'}"></textarea></label>
      <div class="field"><span>现场照片（选填，最多 4 张）</span>
        <label class="photo-upload-line">
          <input type="file" id="pgImages" accept="image/*" multiple hidden>
          <span class="btn btn-ghost btn-sm">${icon('image')}选择照片</span>
          <small id="pgImgCount">未选择</small>
        </label>
      </div>
      <div class="modal-foot">
        <button class="btn btn-ghost" type="button" onclick="closeModal()">取消</button>
        <button class="btn btn-primary" type="button" id="pgSubmit" onclick="submitProgress(${id},'${action}')">${isStart ? '确认开工' : '确认完工'}</button>
      </div>
    </div>`);
  $('pgImages').addEventListener('change', () => {
    const n = $('pgImages').files.length;
    $('pgImgCount').textContent = n ? `已选 ${n} 张` : '未选择';
  });
}
async function submitProgress(id, action) {
  const note = ($('pgNote').value || '').trim();
  if (!note) { toast('请填写处理说明', 'err'); return; }
  const files = [...$('pgImages').files].slice(0, 4);
  const btn = $('pgSubmit');
  if (btn) btn.disabled = true;
  try {
    // 先传照片再变更状态：完工后接口不再接受上传
    let uploaded = 0;
    for (const f of files) {
      const fd = new FormData(); fd.append('file', f);
      await api(`/api/orders/${id}/images`, { method: 'POST', body: fd });
      uploaded++;
    }
    await api(`/api/orders/${id}/${action}`, { method: 'POST', body: JSON.stringify({ note }) });
    closeModal();
    toast(`${action === 'start' ? '已开工' : '已完工'}：工单 #${id}${uploaded ? `，已上传 ${uploaded} 张照片` : ''}`);
    reloadCurrentPage(); refreshUnread();
  } catch (e) {
    toast(e.message, 'err');
    if (btn) btn.disabled = false;
  }
}

/* ---------- 工单详情（含图片 / 留言 / 时间线） ---------- */
async function showDetail(id) {
  openModal(`<div class="modal-loading"><div class="skeleton" style="width:42%;height:22px"></div><div class="skeleton"></div><div class="skeleton" style="width:86%"></div><div class="skeleton" style="height:64px"></div><div class="skeleton" style="height:110px"></div></div>`, { lg: true });
  try {
    const o = await api(`/api/orders/${id}`);
    const [imgs, events, comments, review] = await Promise.all([
      api(`/api/orders/${id}/images`).catch(() => []),
      api(`/api/orders/${id}/history`).catch(() => []),
      api(`/api/orders/${id}/comments`).catch(() => []),
      o.reviewed ? api(`/api/orders/${id}/review`).catch(() => null) : Promise.resolve(null)
    ]);
    state.detail = { o, imgs, events, comments, review };
    renderDetail();
    tickDispatchClocks();
  } catch (e) {
    closeModal();
    toast(e.message, 'err');
  }
}
function dg(label, value) {
  return `<div class="dg"><span>${label}</span><b>${value}</b></div>`;
}
function actorLabel(action) {
  if (['CREATE', 'CANCEL', 'REMIND', 'REVIEW', 'REOPEN'].includes(action)) return '报修学生';
  if (['CLAIM', 'START', 'FINISH'].includes(action)) return '负责维修员';
  if (['OFFER_ACCEPT', 'OFFER_REJECT'].includes(action)) return '维修员';
  if (['REASSIGN', 'MANUAL_OFFER', 'MANUAL_PICK', 'PRIORITY', 'SKILL', 'AUTO_RETRY', 'AUTO_PAUSE', 'AUTO_RESUME'].includes(action)) return '管理员';
  return '系统';
}
function tlHtml(e) {
  const m = ACTION_META[e.action] || { label: e.action, icon: 'clock', tone: 'blue' };
  return `<div class="tl-item">
    <span class="tl-dot tone-${m.tone}">${icon(m.icon)}</span>
    <div class="tl-body"><b>${esc(m.label)}</b><small>${actorLabel(e.action)} · ${fmtTime(e.createdAt)}</small>${e.note ? `<div class="tl-note">${esc(e.note)}</div>` : ''}</div>
  </div>`;
}
function cmtHtml(c) {
  const mine = c.authorId === state.user.userId;
  const roleLabel = ROLE_LABEL[c.authorRole] || c.authorRole;
  return `<div class="cmt ${mine ? 'mine' : ''}">
    ${avatar(c.authorName, 28)}
    <div style="min-width:0">
      <div class="cmt-meta">${esc(c.authorName)} <span class="tag">${esc(roleLabel)}</span> ${timeAgo(c.createdAt)}</div>
      <div class="cmt-body">${esc(c.content)}</div>
    </div>
  </div>`;
}
function detailActionsHtml(o, review) {
  const b = [];
  const uid = state.user.userId;
  if (state.user.role === 'STUDENT' && o.studentId === uid) {
    if (o.status === 'OPEN') b.push(`<button class="btn btn-danger" type="button" onclick="cancelOrder(${o.id})">取消报修</button>`);
    if (['ASSIGNED', 'IN_PROGRESS'].includes(o.status)) b.push(`<button class="btn btn-soft" type="button" onclick="remindOrder(${o.id})">${icon('bell')}催单提醒</button>`);
    if (o.status === 'DONE' && !o.reviewed) {
      b.push(`<button class="btn btn-primary" type="button" onclick="showReviewForm(${o.id})">${icon('star')}去评价</button>`);
      b.push(`<button class="btn btn-ghost" type="button" onclick="reopenOrder(${o.id})">申请返修</button>`);
    }
  }
  if (state.user.role === 'WORKER' && o.workerId === uid) {
    if (o.dispatchState === 'OFFERED') {
    b.push(`<button class="btn btn-primary btn-sm" type="button" onclick="respondDispatch(${o.id},true)">确认接单</button>
      <button class="btn btn-ghost btn-sm" type="button" onclick="showDecline(${o.id})">无法处理</button>`);
    return b.join('');
  }
  if (o.status === 'ASSIGNED') b.push(`<button class="btn btn-primary" type="button" onclick="progressModal(${o.id},'start')">${icon('wrench')}开工</button>`);
    if (o.status === 'IN_PROGRESS') b.push(`<button class="btn btn-primary" type="button" onclick="progressModal(${o.id},'finish')">${icon('check')}完工</button>`);
  }
  if (state.user.role === 'ADMIN') {
    if (['OPEN', 'ASSIGNED', 'IN_PROGRESS'].includes(o.status)) {
      b.push(`<button class="btn btn-soft" type="button" onclick="showReassign(${o.id})">${icon('refresh')}${o.status === 'OPEN' ? '指派维修员' : '改派负责人'}</button>`);
    }
    if (canSetOrderSkill(o)) {
      b.push(`<button class="btn btn-soft" type="button" onclick="editOrderSkill(${o.id})">确认维修技能</button>`);
    }
  }
  return b.join('');
}
function renderDetail() {
  const { o, imgs, events, comments, review } = state.detail;
  const c = CATEGORY[o.category] || CATEGORY.OTHER;
  const uid = state.user.userId;
  const canUpload = (state.user.role === 'STUDENT' && o.studentId === uid && !['DONE', 'CANCELLED'].includes(o.status))
    || (state.user.role === 'WORKER' && o.workerId === uid && ['ASSIGNED', 'IN_PROGRESS'].includes(o.status));
  const actions = detailActionsHtml(o, review);
  const html = `
    ${modalHeader(`工单 #${o.id}`, `${esc(orderSkillLabel(o))} · 提交于 ${fmtTime(o.createdAt)}`)}
    <div class="detail-hero">
      <span class="oc-icon" style="background:${c.bg};color:${c.color}">${icon(c.icon)}</span>
      <div style="flex:1;min-width:0">
        <div class="oc-top">${dispatchBadge(o) + dispatchClock(o)}${priorityBadge(o.priority, true)}${o.reviewed ? `<span class="rate-inline">${starsHtml(o.rating)} 已评价</span>` : ''}</div>
        <p class="detail-desc">${esc(o.description)}</p>
      </div>
    </div>
    ${state.user.role === 'STUDENT' ? `<div id="studentDispatchDetail">${studentDispatchText(o)}</div>` : ''}
    <div class="detail-grid">
      ${dg('报修学生', esc(o.studentName || ('#' + o.studentId)))}
      ${dg('负责维修员', o.workerName ? esc(o.workerName) : '<span class="muted">暂未分配</span>')}
      ${dg('宿舍号', esc(o.room))}
      ${dg('联系电话', o.contactPhone ? esc(o.contactPhone) : '<span class="muted">未填写</span>')}
      ${dg('期望上门', o.expectTime ? esc(o.expectTime) : '尽快安排')}
      ${dg('更新时间', fmtTime(o.updatedAt))}
    </div>
    <div class="detail-sec">
      <h4 class="detail-sec-title">${icon('image')}现场照片<span class="cnt">${imgs.length} 张</span></h4>
      <div class="photo-grid">
        ${imgs.map(i => `<img src="/uploads/${esc(i.fileName)}" alt="现场照片" onclick="openLightbox('/uploads/${esc(i.fileName)}')">`).join('')}
        ${canUpload ? `<label class="photo-add"><input type="file" id="detailImages" accept="image/*" multiple hidden onchange="uploadDetailImages(${o.id}, this.files)">${icon('plus')}<span>上传照片</span></label>` : ''}
        ${!imgs.length && !canUpload ? '<span class="muted">暂无现场照片</span>' : ''}
      </div>
    </div>
    ${review ? `<div class="detail-sec">
      <h4 class="detail-sec-title">${icon('star')}服务评价</h4>
      <div class="review-box">
        <div class="rb-top"><span class="stars">${starsHtml(review.rating)}</span><b>${review.rating}.0 分</b></div>
        <p>${review.comment ? esc(review.comment) : '<span class="muted">学生未填写文字评语</span>'}</p>
        <small>评价于 ${fmtTime(review.createdAt)}</small>
      </div>
    </div>` : ''}
    <div class="detail-sec">
      <h4 class="detail-sec-title">${icon('message')}工单留言<span class="cnt">${comments.length} 条</span></h4>
      <div class="cmt-list" id="cmtList">
        ${comments.length ? comments.map(cmtHtml).join('') : '<div class="muted" style="font-size:12.5px">还没有留言，有问题可以在这里沟通</div>'}
      </div>
      <div class="cmt-input">
        <input id="cmtInput" maxlength="500" placeholder="输入留言，按 Enter 发送…" onkeydown="if(event.key==='Enter'){submitComment(${o.id})}">
        <button class="btn btn-primary" type="button" onclick="submitComment(${o.id})">${icon('send')}发送</button>
      </div>
    </div>
    <div class="detail-sec">
      <h4 class="detail-sec-title">${icon('clock')}处理进度<span class="cnt">${events.length} 条记录</span></h4>
      <div class="timeline">${events.length ? events.map(tlHtml).join('') : '<span class="muted">暂无记录</span>'}</div>
    </div>
    ${actions ? `<div class="detail-actions">${actions}</div>` : ''}`;
  $('modalBox').innerHTML = html;
  const cl = $('cmtList');
  if (cl) cl.scrollTop = cl.scrollHeight;
}
async function uploadDetailImages(id, fileList) {
  const files = [...fileList];
  if (!files.length) return;
  try {
    for (const f of files) {
      const fd = new FormData(); fd.append('file', f);
      await api(`/api/orders/${id}/images`, { method: 'POST', body: fd });
    }
    toast(`已上传 ${files.length} 张照片`);
    await showDetail(id);
    reloadCurrentPage();
  } catch (e) { toast(e.message, 'err'); }
}
async function submitComment(id) {
  const input = $('cmtInput');
  if (!input) return;
  const content = input.value.trim();
  if (!content) { toast('请输入留言内容', 'err'); return; }
  try {
    await api(`/api/orders/${id}/comments`, { method: 'POST', body: JSON.stringify({ content }) });
    input.value = '';
    await showDetail(id);
    refreshUnread();
  } catch (e) { toast(e.message, 'err'); }
}
function openLightbox(src) {
  $('lightboxImg').src = src;
  $('lightbox').classList.remove('hidden');
}
function closeLightbox() {
  $('lightbox').classList.add('hidden');
  $('lightboxImg').src = '';
}

/* ---------- 管理员：数据看板 ---------- */
async function loadAdminDash() {
  const page = $('page-admin-dash');
  page.innerHTML = `<div class="kpi-grid">${'<div class="skeleton" style="height:84px;border-radius:16px"></div>'.repeat(5)}</div><div class="chart-grid"><div class="skeleton" style="height:250px;border-radius:16px"></div><div class="skeleton" style="height:250px;border-radius:16px"></div></div>`;
  const [d, allOrders] = await Promise.all([api('/api/admin/dashboard'), api('/api/admin/orders')]);
  const o = d.overview;
  const pending = o.open + o.assigned + o.inProgress;
  const weekNew = d.daily.reduce((s, x) => s + x.count, 0);
  const doneRate = o.totalOrders ? Math.round(o.done * 100 / o.totalOrders) : 0;
  const cancelRate = o.totalOrders ? Math.round(o.cancelled * 100 / o.totalOrders) : 0;
  const reviewRate = o.done ? Math.min(100, Math.round(o.totalReviews * 100 / o.done)) : 0;

  const maxDay = Math.max(1, ...d.daily.map(x => x.count));
  const bars = d.daily.map((x, i) => {
    const h = x.count ? Math.max(6, Math.round(x.count / maxDay * 100)) : 2;
    return `<div class="bar-col ${i === d.daily.length - 1 ? 'today' : ''}" title="${esc(x.date)} 新增 ${x.count} 单">
      <div class="bar" style="height:${h}%;${x.count ? '' : 'opacity:.3'}"><span class="bar-val">${x.count}</span></div>
      <small>${esc(x.label)}</small></div>`;
  }).join('');

  const statusDefs = [
    ['待接单', '#3b82f6', o.open], ['已接单', '#8b5cf6', o.assigned], ['维修中', '#f59e0b', o.inProgress],
    ['已完成', '#22c55e', o.done], ['已取消', '#94a3b8', o.cancelled]
  ];
  const total = o.totalOrders || 0;
  const R = 48, C = 2 * Math.PI * R;
  let acc = 0, segs = '';
  for (const [, color, val] of statusDefs) {
    if (!val || !total) continue;
    const len = val / total * C;
    segs += `<circle cx="60" cy="60" r="${R}" fill="none" stroke="${color}" stroke-width="16" stroke-dasharray="${len.toFixed(2)} ${Math.max(0, C - len).toFixed(2)}" stroke-dashoffset="${(-acc).toFixed(2)}"/>`;
    acc += len;
  }
  const legend = statusDefs.map(([label, color, val]) =>
    `<div class="legend-item"><i style="background:${color}"></i>${label}<b>${val}</b></div>`).join('');

  const maxCat = Math.max(1, ...d.categories.map(c => c.count));
  const catBars = d.categories.map(c => {
    const info = CATEGORY[c.category] || CATEGORY.OTHER;
    const pct = total ? Math.round(c.count * 100 / total) : 0;
    const w = c.count ? Math.max(4, Math.round(c.count / maxCat * 100)) : 0;
    return `<div class="hb-row"><span class="hb-label">${info.label}</span>
      <div class="hb-track"><div class="hb-fill" style="width:${w}%;background:${info.color}"></div></div>
      <span class="hb-val">${c.count} 单 · ${pct}%</span></div>`;
  }).join('');

  const ranks = d.workerRanks.slice(0, 8);
  const rankRows = ranks.length ? ranks.map((w, i) => `<tr>
      <td><span class="rank ${i < 3 ? 'r' + (i + 1) : ''}">${i + 1}</span></td>
      <td><div class="table-user">${avatar(w.name, 30)}<div><b>${esc(w.name)}</b><small>用户 #${w.workerId}</small></div></div></td>
      <td><b>${w.doneCount}</b> 单</td>
      <td>${w.reviewCount ? `<span class="stars">${starsHtml(Math.round(w.averageRating))}</span> <b>${Number(w.averageRating).toFixed(1)}</b>` : '<span class="muted">暂无评价</span>'}</td>
      <td>${w.reviewCount}</td>
    </tr>`).join('') : `<tr><td colspan="5"><div class="empty">暂无维修员数据</div></td></tr>`;

  page.innerHTML = `
    <div class="kpi-grid">
      ${statCard('list', 'ic-blue', '工单总数', o.totalOrders, `近 7 天新增 ${weekNew} 单`)}
      ${statCard('clock', 'ic-amber', '待处理', pending, `待接 ${o.open} · 已接 ${o.assigned} · 维修中 ${o.inProgress}`)}
      ${statCard('check', 'ic-green', '已完成', o.done, `完成率 ${doneRate}%`)}
      ${statCard('star', 'ic-violet', '平均评分', o.totalReviews ? Number(o.averageRating).toFixed(1) : '-', `${o.totalReviews} 条评价`)}
      ${statCard('users', 'ic-cyan', '平台用户', o.totalUsers, `学生 ${o.students} · 维修员 ${o.workers}`)}
    </div>
    <div class="chart-grid">
      <div class="card">
        <h3 class="card-title">近 7 天新增工单<span class="sub">每天提交的报修数量</span></h3>
        <div class="bars">${bars}</div>
      </div>
      <div class="card">
        <h3 class="card-title">工单状态分布<span class="sub">共 ${total} 单</span></h3>
        <div class="donut-wrap">
          <div class="donut">
            <svg viewBox="0 0 120 120" width="148" height="148">
              <circle cx="60" cy="60" r="${R}" fill="none" stroke="#eef2f7" stroke-width="16"/>
              ${segs}
            </svg>
            <div class="donut-center"><b>${total}</b><small>工单总数</small></div>
          </div>
          <div class="legend">${legend}</div>
        </div>
      </div>
    </div>
    <div class="chart-grid-2">
      <div class="card">
        <h3 class="card-title">故障类别分布</h3>
        ${catBars}
      </div>
      <div class="card">
        <h3 class="card-title">运营指标</h3>
        <div class="mini-metrics">
          <div class="mini-metric"><small>平均处理时长</small><b>${d.avgHandleHours || 0}<em>小时</em></b></div>
          <div class="mini-metric"><small>工单完成率</small><b>${doneRate}<em>%</em></b></div>
          <div class="mini-metric"><small>工单取消率</small><b>${cancelRate}<em>%</em></b></div>
          <div class="mini-metric"><small>已完成工单评价率</small><b>${reviewRate}<em>%</em></b></div>
        </div>
      </div>
    </div>
    <div class="card table-card">
      <h3 class="card-title" style="padding:18px 22px 2px;margin:0">维修员排行<span class="sub">按平均评分排序</span></h3>
      <div class="table-wrap"><table>
        <thead><tr><th>排名</th><th>维修员</th><th>完成单数</th><th>平均评分</th><th>评价数</th></tr></thead>
        <tbody>${rankRows}</tbody>
      </table></div>
    </div>`;
  page.insertAdjacentHTML('afterbegin', urgentSummary(allOrders));
}

/* ---------- 管理员：工单管理 ---------- */
function filteredAdminOrders() {
  const f = state.aoFilters;
  const kw = (f.keyword || '').trim().toLowerCase();
  return state.adminOrders.filter(o => {
    if (f.status && o.status !== f.status) return false;
    if (f.category && o.category !== f.category) return false;
    if (f.priority && (o.priority || 'NORMAL') !== f.priority) return false;
    if (kw) {
      const hay = (`#${o.id} ${o.room} ${o.description} ${o.studentName || ''} ${o.workerName || ''}`).toLowerCase();
      if (!hay.includes(kw)) return false;
    }
    return true;
  });
}
async function loadAdminOrders() {
  $('adminOrdersBody').innerHTML = `<tr><td colspan="10"><div class="skeleton" style="height:32px"></div></td></tr>`;
  state.adminOrders = await api('/api/admin/orders');
  $('orderDispatchSummary').innerHTML = urgentSummary(state.adminOrders);
  renderAdminOrders();
}
function renderAdminOrders() {
  const list = filteredAdminOrders();
  const pages = Math.max(1, Math.ceil(list.length / AO_PAGE_SIZE));
  if (state.aoFilters.page > pages) state.aoFilters.page = pages;
  const page = Math.max(1, state.aoFilters.page);
  const rows = list.slice((page - 1) * AO_PAGE_SIZE, page * AO_PAGE_SIZE);
  $('adminOrdersBody').innerHTML = rows.length ? rows.map(o => {
    const canReassign = ['OPEN', 'ASSIGNED', 'IN_PROGRESS'].includes(o.status);
    return `<tr>
      <td><span class="cell-main">#${o.id}</span></td>
      <td><div class="table-user">${avatar(o.studentName || '?', 30)}<div><b>${esc(o.studentName || '-')}</b></div></div></td>
      <td>${catChip(o.category, o)}</td>
      <td>${esc(o.room)}</td>
      <td><div class="cell-desc" title="${esc(o.description)}">${esc(o.description)}</div></td>
      <td>${priorityBadge(o.priority, true)}</td>
      <td>${dispatchBadge(o) + dispatchClock(o)}</td>
      <td>${o.workerName ? esc(o.workerName) : '<span class="muted">—</span>'}</td>
      <td><span class="cell-sub">${fmtTime(o.createdAt)}</span></td>
      <td><div class="actions">
        <button class="btn btn-ghost btn-sm" type="button" onclick="showDetail(${o.id})">详情</button>
        ${o.status === 'OPEN' || o.dispatchState === 'OFFERED' ? `<button class="btn btn-ghost btn-sm" type="button" onclick="priorityEditor(${o.id})">调级</button>` : ''}
        ${canReassign ? `<button class="btn btn-soft btn-sm" type="button" onclick="showReassign(${o.id})">${o.status === 'OPEN' ? '指派' : '改派'}</button>` : ''}
      </div></td>
    </tr>`;
  }).join('') : `<tr><td colspan="10">${emptyHtml('list', '没有符合条件的工单', '试试调整筛选条件或关键字')}</td></tr>`;
  $('aoPager').innerHTML = `<span>共 ${list.length} 条 · 第 ${page} / ${pages} 页</span>
    <div class="pages">
      <button type="button" ${page <= 1 ? 'disabled' : ''} onclick="setAdminOrderPage(${page - 1})">上一页</button>
      <button type="button" ${page >= pages ? 'disabled' : ''} onclick="setAdminOrderPage(${page + 1})">下一页</button>
    </div>`;
}
function setAdminOrderPage(p) { state.aoFilters.page = p; renderAdminOrders(); }
function resetAdminOrderFilters() {
  state.aoFilters = { status: '', category: '', priority: '', keyword: '', page: 1 };
  $('aoSearch').value = ''; $('aoStatus').value = ''; $('aoCategory').value = ''; $('aoPriority').value = '';
  renderAdminOrders();
}
function exportOrdersCsv() {
  const rows = filteredAdminOrders();
  if (!rows.length) { toast('当前筛选条件下没有可导出的工单', 'err'); return; }
  const head = ['单号', '报修学生', '类别', '宿舍', '联系电话', '期望上门时间', '故障描述', '紧急程度', '状态', '负责人', '提交时间', '更新时间'];
  const lines = [head, ...rows.map(o => [
    o.id, o.studentName || '', orderSkillLabel(o), o.room,
    o.contactPhone || '', o.expectTime || '', o.description,
    (PRIORITY[o.priority || 'NORMAL'] || PRIORITY.NORMAL).label, (STATUS[o.status] || { label: o.status }).label,
    o.workerName || '', fmtTime(o.createdAt), fmtTime(o.updatedAt)
  ])];
  const csv = '\ufeff' + lines.map(r => r.map(v => `"${String(v ?? '').replace(/"/g, '""')}"`).join(',')).join('\r\n');
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' });
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = `工单列表_${new Date().toISOString().slice(0, 10)}.csv`;
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  toast(`已导出 ${rows.length} 条工单`);
}
async function showReassign(id) {
  try {
    const [order, workers] = await Promise.all([
      api(`/api/orders/${id}`), api(`/api/admin/dispatch/workers?orderId=${id}`)
    ]);
    workers.sort((a, b) => (b.onDuty - a.onDuty) || (b.dispatchScore - a.dispatchScore) || (a.id - b.id));
    const label = order.status === 'OPEN' ? '指派' : '改派';
    const canChangeSkill = canSetOrderSkill(order);
    openModal(`${modalHeader(label + '工单 #' + id, '所需技能 · ' + esc(orderSkillLabel(order)))}
      <div class="form-stack">
        ${workers.length ? `<label class="field"><span>符合技能要求的维修员（${workers.length} 人）</span>
          <select id="raWorker">
            ${workers.map(w => `<option value="${w.id}">${esc(w.displayName)}（${w.onDuty ? '值班' : '未值班'} · ${w.activeLoad} 项任务 · 综合 ${w.dispatchScore.toFixed(1)} 分 · ${w.averageRating ? w.averageRating.toFixed(1) + ' 分' : '暂无评分'} · ${esc([...w.skills.filter(key => key !== 'OTHER').map(key => CATEGORY[key]?.label), ...w.otherSkills].join('、'))}）</option>`).join('')}
          </select>
        </label>` : `<p class="muted">${order.category === 'OTHER' && !order.skillId ? '请先确认所需维修技能。' : '暂无启用且技能匹配的维修员，请联系具备对应技能的人员。'}</p>`}
        <div class="modal-foot">
          <button class="btn btn-ghost" type="button" onclick="closeModal()">取消</button>
          ${canChangeSkill ? `<button class="btn btn-soft" type="button" onclick="editOrderSkill(${id})">确认维修技能</button>` : ''}
          <button class="btn btn-primary" type="button" onclick="submitReassign(${id})" ${workers.length ? '' : 'disabled'}>确认${label}</button>
        </div>
      </div>`);
  } catch (e) { toast(e.message, 'err'); }
}
async function submitReassign(id) {
  try {
    await api(`/api/admin/orders/${id}/reassign`, { method: 'POST', body: JSON.stringify({ workerId: Number($('raWorker').value) }) });
    closeModal(); toast(`工单 #${id} 已改派`);
    reloadCurrentPage(); refreshUnread();
  } catch (e) { toast(e.message, 'err'); }
}

/* ---------- 管理员：账号管理 ---------- */
function filteredAdminUsers() {
  const f = state.auFilters;
  const kw = (f.keyword || '').trim().toLowerCase();
  return state.adminUsers.filter(u => {
    if (f.role && u.role !== f.role) return false;
    if (f.status === 'enabled' && !u.enabled) return false;
    if (f.status === 'disabled' && u.enabled) return false;
    if (kw && !(`${u.username} ${u.displayName}`.toLowerCase().includes(kw))) return false;
    return true;
  });
}
async function loadAdminUsers() {
  $('adminUsersBody').innerHTML = `<tr><td colspan="7"><div class="skeleton" style="height:32px"></div></td></tr>`;
  state.adminUsers = await api('/api/admin/users');
  renderAdminUsers();
}
function renderAdminUsers() {
  const all = state.adminUsers;
  const disabled = all.filter(u => !u.enabled).length;
  $('userStats').innerHTML = [
    statCard('users', 'ic-blue', '账号总数', all.length, '全部注册账号'),
    statCard('user', 'ic-cyan', '学生', all.filter(u => u.role === 'STUDENT').length, '可提交报修与评价'),
    statCard('wrench', 'ic-amber', '维修员', all.filter(u => u.role === 'WORKER').length, '可抢单与上门维修'),
    statCard('shield', 'ic-rose', '已禁用', disabled, disabled ? '禁用账号无法登录' : '所有账号状态正常')
  ].join('');
  const list = filteredAdminUsers();
  $('adminUsersBody').innerHTML = list.length ? list.map(u => `
    <tr>
      <td><span class="cell-sub">${u.id}</span></td>
      <td><div class="table-user">${avatar(u.displayName || u.username, 30)}<div><b>${esc(u.displayName)}</b><small>@${esc(u.username)}</small></div></div></td>
      <td><span class="badge role-${esc(u.role)}">${esc(ROLE_LABEL[u.role] || u.role)}</span></td>
      <td>${u.role === 'WORKER' && ((u.skills && u.skills.length) || u.skillNote)
        ? (u.skills || []).map(s => `<span class="tag">${CATEGORY[s] ? CATEGORY[s].label : s}</span>`).join(' ') + (u.skillNote ? ` <span class="tag">${esc(u.skillNote)}</span>` : '')
        : '<span class="muted">—</span>'}</td>
      <td>${u.enabled ? '<span class="badge st-DONE">正常</span>' : '<span class="badge st-CANCELLED">已禁用</span>'}</td>
      <td><span class="cell-sub">${fmtTime(u.createdAt)}</span></td>
      <td>${u.role === 'ADMIN' && u.id === state.user.userId
        ? '<span class="muted">当前账号</span>'
        : `<button class="btn ${u.enabled ? 'btn-ghost' : 'btn-primary'} btn-sm" type="button" onclick="toggleUser(${u.id}, ${!!u.enabled})">${u.enabled ? '禁用' : '启用'}</button>`}</td>
    </tr>`).join('') : `<tr><td colspan="7">${emptyHtml('users', '没有符合条件的账号', '换个筛选条件或关键字试试')}</td></tr>`;
}
async function toggleUser(id, enabled) {
  const ok = await confirmDialog({
    title: enabled ? '禁用账号' : '启用账号',
    text: enabled ? `禁用后该账号将无法登录，已登录的会话也会立即失效。确认禁用账号 #${id}？` : `确认启用账号 #${id}？启用后该账号可以重新登录。`,
    okText: enabled ? '确认禁用' : '确认启用',
    danger: enabled
  });
  if (!ok) return;
  try {
    await api(`/api/admin/users/${id}/status`, { method: 'POST', body: JSON.stringify({ enabled: !enabled }) });
    toast(enabled ? '已禁用该账号' : '已启用该账号');
  } catch (e) { toast(e.message, 'err'); }
  loadAdminUsers();
}

/* ---------- 消息通知 ---------- */
function renderBell() {
  const el = $('bellCount');
  el.textContent = state.unread > 99 ? '99+' : state.unread;
  el.classList.toggle('hidden', !state.unread);
}
async function refreshUnread() {
  if (!state.token) return;
  try {
    const r = await api('/api/notifications/unread-count');
    state.unread = r.count || 0;
    renderBell();
  } catch (e) { /* 登录失效由 api() 统一处理 */ }
}
async function openNotif() {
  $('notifDrawer').classList.remove('hidden');
  $('drawerMask').classList.remove('hidden');
  $('notifList').innerHTML = `<div class="empty">加载中…</div>`;
  try {
    const list = await api('/api/notifications');
    renderNotices(list);
  } catch (e) { toast(e.message, 'err'); }
}
function renderNotices(list) {
    const unread = list.filter(n => !n.readFlag).length;
    $('notifSub').textContent = list.length ? (unread ? `${unread} 条未读 · 共 ${list.length} 条` : `共 ${list.length} 条，全部已读`) : '暂无通知';
    $('notifList').innerHTML = list.length ? list.map(n => {
      const m = NOTIF_META[n.type] || { icon: 'bell', tone: 'ic-blue' };
      return `<button data-notice-type="${esc(n.type)}" class="ntf-item ${n.readFlag ? '' : 'unread'}" type="button" onclick="openNotifItem(${n.id}, ${n.orderId || 0})">
        <span class="ntf-ic ${m.tone}">${icon(m.icon)}</span>
        <span style="flex:1;min-width:0">
          <span class="ntf-content">${esc(n.content)}</span>
          <span class="ntf-meta">${fmtTime(n.createdAt)}${n.orderId ? ' · 工单 #' + n.orderId : ''}</span>
        </span>
        ${n.readFlag ? '' : '<span class="ntf-dot"></span>'}
      </button>`;
    }).join('') : emptyHtml('bell', '暂无通知', '有新的工单动态会第一时间提醒你');
}
async function openNotifItem(id, orderId) {
  let notice;
  try { notice = await api(`/api/notifications/${id}/read`, { method: 'POST' }); } catch (e) { /* ignore */ }
  refreshUnread();
  if (orderId) {
    closeNotif();
    if (notice?.type === 'DISPATCH' && state.user.role === 'WORKER') {
      const tasks = await api('/api/orders/tasks').catch(() => []);
      if (!tasks.some(order => order.id === orderId)) {
        navigate('worker-pool');
        return;
      }
    }
    showDetail(orderId);
  } else {
    openNotif();
  }
}
async function readAllNotify() {
  try {
    await api('/api/notifications/read-all', { method: 'POST' });
    toast('已全部标记为已读');
    openNotif();
    refreshUnread();
  } catch (e) { toast(e.message, 'err'); }
}
function closeNotif() {
  $('notifDrawer').classList.add('hidden');
  $('drawerMask').classList.add('hidden');
}

/* ---------- 个人中心 ---------- */
function openProfile() {
  const u = state.user;
  if (!u) return;
  $('accountMenu').open = false;
  const isWorker = u.role === 'WORKER';
  const skills = u.skills || [];
  openModal(`${modalHeader('个人中心', '@' + esc(u.username) + ' · ' + (ROLE_LABEL[u.role] || u.role))}
    <div class="profile-top">
      ${avatar(u.displayName || u.username, 54)}
      <div><b>${esc(u.displayName || u.username)}</b><small>${ROLE_LABEL[u.role] || u.role} · @${esc(u.username)}</small></div>
    </div>
    <div class="form-stack">
      <label class="field"><span>显示名</span><input id="pfName" maxlength="50" value="${esc(u.displayName || '')}"></label>
      ${isWorker ? `
      <div class="field"><span>擅长类别（可多选）</span>
        <div class="chip-checks" id="pfSkills">
          ${Object.entries(CATEGORY).map(([k, c]) =>
            `<label class="chip-check"><input type="checkbox" value="${k}" ${skills.includes(k) ? 'checked' : ''}><span>${c.label}</span></label>`).join('')}
        </div>
      </div>
      <div id="pfOtherSkills"></div>` : ''}
      <button class="btn btn-primary" type="button" onclick="saveProfile()">保存资料</button>
    </div>
    <div class="profile-divider"><span>修改密码</span></div>
    <div class="form-stack">
      <label class="field"><span>原密码</span><div class="input-wrap"><svg class="ic"><use href="#i-lock"/></svg><input id="pwOld" type="password" autocomplete="current-password" placeholder="输入原密码"></div></label>
      <div class="field-row">
        <label class="field"><span>新密码</span><div class="input-wrap"><svg class="ic"><use href="#i-lock"/></svg><input id="pwNew" type="password" autocomplete="new-password" placeholder="至少 6 位"></div></label>
        <label class="field"><span>确认新密码</span><div class="input-wrap"><svg class="ic"><use href="#i-lock"/></svg><input id="pwNew2" type="password" autocomplete="new-password" placeholder="再输入一次"></div></label>
      </div>
      <button class="btn btn-ghost" type="button" onclick="changePassword()">修改密码</button>
      <small class="muted">修改密码后需要重新登录。</small>
    </div>`);
  if (isWorker) {
    // 个人中心打开时读取当前标签，包含管理员刚维护的技能。
    const editor = mountSkillEditor('pfOtherSkills', 'pfSkills', u.skillNote);
    api('/api/workers/me/skills').then(data => {
      if (!$('pfOtherSkills')?.contains(editor.root) || editor.edited()) return;
      document.querySelectorAll('#pfSkills input').forEach(input => { input.checked = data.skills.includes(input.value); });
      editor.set(data.otherSkills);
    }).catch(() => {});
  }
}
async function saveProfile() {
  const displayName = ($('pfName').value || '').trim();
  if (!displayName) { toast('请填写显示名', 'err'); return; }
  const isWorker = state.user.role === 'WORKER';
  const payload = { displayName };
  if (isWorker) {
    payload.skills = [...document.querySelectorAll('#pfSkills input:checked')].map(i => i.value);
    try { payload.skillNote = readSkillEditor('pfOtherSkills', payload.skills); }
    catch (e) { toast(e.message, 'err'); return; }
  }
  try {
    const res = await api('/api/auth/profile', { method: 'PUT', body: JSON.stringify(payload) });
    state.user.displayName = res.displayName;
    state.user.skills = res.skills || [];
    state.user.skillNote = res.skillNote || null;
    localStorage.setItem('auth', JSON.stringify({ token: state.token, user: state.user }));
    renderUserChrome();
    closeModal();
    toast('资料已保存');
    reloadCurrentPage();
  } catch (e) { toast(e.message, 'err'); }
}
async function changePassword() {
  const oldPassword = $('pwOld').value || '';
  const newPassword = $('pwNew').value || '';
  const confirmPwd = $('pwNew2').value || '';
  if (!oldPassword) { toast('请输入原密码', 'err'); return; }
  if (newPassword.length < 6) { toast('新密码至少 6 位', 'err'); return; }
  if (newPassword !== confirmPwd) { toast('两次输入的新密码不一致', 'err'); return; }
  try {
    await api('/api/auth/password', { method: 'POST', body: JSON.stringify({ oldPassword, newPassword }) });
    closeModal();
    toast('密码已修改，请使用新密码重新登录', 'info');
    doLogoutLocal();
    switchAuthTab('login');
    $('liPass').value = '';
  } catch (e) { toast(e.message, 'err'); }
}

/* ---------- 登录 / 注册 ---------- */
function togglePwd(inputId, btn) {
  const el = $(inputId);
  const show = el.type === 'password';
  el.type = show ? 'text' : 'password';
  btn.innerHTML = `<svg class="ic"><use href="#i-${show ? 'eye-off' : 'eye'}"/></svg>`;
}
function switchAuthTab(tab) {
  document.querySelectorAll('#authTabs button').forEach(b => b.classList.toggle('active', b.dataset.tab === tab));
  $('loginForm').classList.toggle('hidden', tab !== 'login');
  $('registerForm').classList.toggle('hidden', tab !== 'register');
}

/* ---------- 页面加载器 ---------- */
const LOADERS = {
  'student-home': loadStudentHome,
  'create': () => loadStudentSkills(),
  'student-orders': loadMyOrders,
  'board': async () => { renderBoardTabs(); await loadBoard(); },
  'worker-home': loadWorkerHome,
  'worker-pool': loadPool,
  'worker-tasks': loadWorkerTasks,
  'admin-dash': loadAdminDash,
  'admin-dispatch': loadDispatchCenter,
  'admin-orders': loadAdminOrders,
  'admin-users': loadAdminUsers,
  'admin-skills': () => loadAdminSkills()
};

/* ---------- 事件绑定 ---------- */
function bindEvents() {
  // 登录 / 注册 tabs
  $('authTabs').addEventListener('click', e => {
    const btn = e.target.closest('button[data-tab]');
    if (btn) switchAuthTab(btn.dataset.tab);
  });
  document.querySelectorAll('input[name="rgRole"]').forEach(r => {
    r.addEventListener('change', () => $('rgWorkerBox').classList.toggle('hidden', r.value !== 'WORKER' || !r.checked));
  });
  $('demoAccounts').addEventListener('click', e => {
    const row = e.target.closest('button[data-demo-fill]')?.closest('.demo-row');
    if (!row) return;
    switchAuthTab('login');
    $('liUser').value = row.querySelector('.demo-user').textContent;
    $('liPass').value = row.querySelector('.demo-pass').textContent;
    $('liUser').focus();
  });
  $('loginForm').addEventListener('submit', async e => {
    e.preventDefault();
    try {
      const res = await api('/api/auth/login', { method: 'POST', body: JSON.stringify({ username: $('liUser').value.trim(), password: $('liPass').value }) });
      saveAuth(res);
      toast('登录成功，欢迎 ' + (res.displayName || res.username));
      enterApp();
    } catch (err) { toast(err.message, 'err'); }
  });
  $('registerForm').addEventListener('submit', async e => {
    e.preventDefault();
    const roleEl = document.querySelector('input[name="rgRole"]:checked');
    const role = roleEl ? roleEl.value : 'STUDENT';
    const skills = role === 'WORKER' ? [...document.querySelectorAll('#rgSkills input:checked')].map(i => i.value) : [];
    try {
      const skillNote = role === 'WORKER' ? readSkillEditor('rgOtherSkills', skills) : null;
      const res = await api('/api/auth/register', { method: 'POST', body: JSON.stringify({
        username: $('rgUser').value.trim(), password: $('rgPass').value, role,
        displayName: ($('rgName').value || '').trim() || null, skills, skillNote
      }) });
      saveAuth(res);
      toast('注册成功，已自动登录');
      enterApp();
    } catch (err) { toast(err.message, 'err'); }
  });
  $('logoutBtn').addEventListener('click', async () => {
    try { await api('/api/auth/logout', { method: 'POST' }); } catch (e) { /* ignore */ }
    doLogoutLocal();
    toast('已退出登录，可切换其他账号', 'info');
  });

  // 报修表单
  $('createForm').addEventListener('submit', e => { e.preventDefault(); submitCreateForm(); });
  $('fDesc').addEventListener('input', updateDescriptionCount);
  $('fImages').addEventListener('change', e => { addCreateFiles(e.target.files); e.target.value = ''; });
  const dz = $('dropzone');
  dz.addEventListener('click', () => $('fImages').click());
  dz.addEventListener('dragover', e => { e.preventDefault(); dz.classList.add('drag'); });
  dz.addEventListener('dragleave', () => dz.classList.remove('drag'));
  dz.addEventListener('drop', e => { e.preventDefault(); dz.classList.remove('drag'); addCreateFiles(e.dataTransfer.files); });

  // 管理员工单筛选
  $('aoSearch').addEventListener('input', () => { state.aoFilters.keyword = $('aoSearch').value; state.aoFilters.page = 1; renderAdminOrders(); });
  $('aoStatus').addEventListener('change', () => { state.aoFilters.status = $('aoStatus').value; state.aoFilters.page = 1; renderAdminOrders(); });
  $('aoCategory').addEventListener('change', () => { state.aoFilters.category = $('aoCategory').value; state.aoFilters.page = 1; renderAdminOrders(); });
  $('aoPriority').addEventListener('change', () => { state.aoFilters.priority = $('aoPriority').value; state.aoFilters.page = 1; renderAdminOrders(); });

  // 管理员账号筛选
  $('auSearch').addEventListener('input', () => { state.auFilters.keyword = $('auSearch').value; renderAdminUsers(); });
  $('auRole').addEventListener('change', () => { state.auFilters.role = $('auRole').value; renderAdminUsers(); });
  $('auStatus').addEventListener('change', () => { state.auFilters.status = $('auStatus').value; renderAdminUsers(); });

  // 弹窗 / 抽屉 / 灯箱关闭
  $('modal').addEventListener('click', e => { if (e.target.id === 'modal') closeModal(); });
  $('lightbox').addEventListener('click', e => { if (e.target.id !== 'lightboxImg') closeLightbox(); });
  document.addEventListener('click', e => {
    const accountMenu = $('accountMenu');
    if (!accountMenu.contains(e.target)) accountMenu.open = false;
  });
  document.addEventListener('keydown', e => {
    if (e.key === 'Escape') {
      const accountMenu = $('accountMenu');
      if (accountMenu.open) accountMenu.querySelector('summary').focus();
      accountMenu.open = false;
      closeModal(); closeNotif(); closeLightbox();
    }
  });
  setInterval(() => refreshUnread(), 30000);
  setInterval(pollDispatch, 5000);
  setInterval(tickDispatchClocks, 1000);
}

function dispatchBadge(o) {
  if (o.dispatchState === 'OFFERED') return '<span class="badge pri-CRITICAL">待确认派单</span>';
  if (o.status === 'OPEN' && o.dispatchState === 'MANUAL') return '<span class="badge pri-URGENT">待确认维修技能</span>';
  if (o.status === 'OPEN' && o.dispatchState === 'PAUSED') return '<span class="badge pri-URGENT">人工协调中</span>';
  if (o.status === 'OPEN' && o.dispatchState === 'RETRY') return '<span class="badge pri-URGENT">自动匹配中</span>';
  if (o.status === 'OPEN' && o.priority === 'CRITICAL') return '<span class="badge pri-CRITICAL">正在派单</span>';
  return statusBadge(o.status);
}

function dispatchClock(o) {
  const offer = o.dispatchState === 'OFFERED';
  const retry = o.dispatchState === 'RETRY' && o.status === 'OPEN';
  const pool = o.status === 'OPEN' && o.priority !== 'CRITICAL' && !o.dispatchState;
  const due = offer ? o.offerDueAt : retry ? o.nextDispatchAt : pool ? o.responseDueAt : null;
  if (due) {
    const label = offer ? '确认剩余' : retry ? '下次匹配' : '抢单剩余';
    return `<span class="dispatch-clock" data-due="${esc(due)}" data-elapsed="${retry ? '正在匹配' : '已超时'}">${label} <b>…</b></span>`;
  }
  if (!o.respondedAt || !['ASSIGNED', 'IN_PROGRESS'].includes(o.status)) return '';
  const arrival = o.priority === 'CRITICAL' && o.status === 'ASSIGNED';
  if (!arrival && o.priority !== 'URGENT') return '';
  const target = new Date(o.respondedAt).getTime() + (arrival ? state.dispatchGuidance.criticalArrivalSeconds || 1800 : 14400) * 1000;
  if (!Number.isFinite(target)) return '';
  return '<span class="dispatch-clock" data-due="' + new Date(target).toISOString() + '">' +
    (arrival ? '到场目标' : '完工目标') + '剩余 <b>…</b></span>';
}

function tickDispatchClocks() {
  document.querySelectorAll('[data-due]').forEach(el => {
    const seconds = Math.max(0, Math.ceil((new Date(el.dataset.due).getTime() - Date.now()) / 1000));
    const hours = Math.floor(seconds / 3600);
    const minutes = Math.floor(seconds / 60) % 60;
    el.querySelector('b').textContent = seconds
      ? (hours ? hours + ' 小时 ' : '') + minutes + ' 分 ' + String(seconds % 60).padStart(2, '0') + ' 秒'
      : (el.dataset.elapsed || '已超时');
  });
}

async function refreshDuty() {
  if (state.user?.role !== 'WORKER') return;
  const result = await api('/api/workers/me/duty');
  const button = $('dutyToggle');
  const on = Boolean(result.onDuty);
  button.setAttribute('aria-checked', String(on));
  button.setAttribute('aria-label', on ? '值班中，点击下班' : '未值班，点击开始值班');
  $('dutyToggleState').textContent = on ? '值班中' : '未值班';
  $('dutyToggleHint').textContent = on ? '点击下班' : '点击开始值班';
}

async function toggleDuty() {
  const button = $('dutyToggle');
  button.disabled = true;
  try {
    const next = button.getAttribute('aria-checked') !== 'true';
    await api('/api/workers/me/duty', {
      method: 'PUT', body: JSON.stringify({onDuty: next})
    });
    await refreshDuty();
  } catch (e) { toast(e.message, 'err'); }
  finally { button.disabled = false; }
}

function openDispatchOffer(order) {
  openModal(`${modalHeader('收到派单 · 工单 #' + order.id)}
    <div class="oc-top" data-worker-offer="${order.id}" data-offer-due="${esc(order.offerDueAt)}">
      ${priorityBadge(order.priority)}${dispatchClock(order)}
    </div>
    <p class="dispatch-offer-description">${esc(order.description)}</p>
    <p class="muted">${esc(orderSkillLabel(order))} · ${esc(order.room)}</p>
    <div class="modal-foot">
      <button class="btn btn-ghost" type="button" onclick="showDetail(${order.id})">详情</button>
      <button class="btn btn-soft" type="button" onclick="showDecline(${order.id})">无法处理</button>
      <button class="btn btn-primary" type="button" onclick="respondDispatch(${order.id},true)">确认接单</button>
    </div>`);
  tickDispatchClocks();
}

function currentOffer(id) {
  const popup = $('modalBox').querySelector(`[data-worker-offer="${id}"]`);
  if (popup) return { offerDueAt: popup.dataset.offerDue };
  return state.detail?.o.id === id && $('modalBox').querySelector('.detail-hero')
    ? state.detail.o : state.tasks.find(order => order.id === id);
}

function showDecline(id) {
  const offerDueAt = currentOffer(id)?.offerDueAt || '';
  openModal(modalHeader('无法处理 · 工单 #' + id, '提交后会收回你收到的派单') +
    '<div class="form-stack"><label class="field"><span>原因</span><textarea id="declineReason" maxlength="160"></textarea></label>' +
    '<input type="hidden" id="declineOfferDue" value="' + esc(offerDueAt) + '">' +
    '<button class="btn btn-primary" type="button" onclick="respondDispatch(' + id + ',false)">提交原因</button></div>');
}

async function respondDispatch(id, accept) {
  const reason = accept ? null : $('declineReason').value.trim();
  if (!accept && !reason) { toast('请输入无法处理的原因', 'err'); return; }
  try {
    const offerDueAt = accept ? currentOffer(id)?.offerDueAt : $('declineOfferDue').value;
    await api('/api/orders/' + id + '/dispatch-response', {method: 'POST', body: JSON.stringify({accept, reason, offerDueAt: offerDueAt || null})});
    closeModal(); toast(accept ? '已确认接单' : '已提交，系统继续调度');
    reloadCurrentPage(); refreshUnread();
  } catch (e) { toast(e.message, 'err'); if (e.status === 409) { closeModal(); reloadCurrentPage(); } }
}

function priorityEditor(id) {
  const order = (state.page === 'admin-dispatch' ? state.dispatchOrders : state.adminOrders).find(item => item.id === id);
  if (!order) return;
  openModal(modalHeader('调整工单等级 #' + id, '等级变更后将重新计算抢单或派单时限') +
    '<div class="form-stack"><label class="field"><span>新等级</span><select id="dispatchPriority">' +
    Object.entries(PRIORITY).map(([key, value]) => '<option value="' + key + '"' +
      (key === order.priority ? ' selected' : '') + '>' + value.label + '</option>').join('') +
    '</select></label><label class="field"><span>调整原因</span><textarea id="priorityReason" maxlength="160"></textarea></label>' +
    '<button class="btn btn-primary" type="button" onclick="saveDispatchPriority(' + id + ')">保存等级</button></div>');
}

async function saveDispatchPriority(id) {
  const reason = $('priorityReason').value.trim();
  if (!reason) { toast('请输入调整原因', 'err'); return; }
  try {
    await api('/api/admin/orders/' + id + '/priority', {
      method: 'PUT', body: JSON.stringify({priority: $('dispatchPriority').value, reason})
    });
    closeModal(); toast('已调整工单等级'); reloadCurrentPage();
  } catch (e) { toast(e.message, 'err'); }
}

function urgentSummary(orders) {
  const current = orders.filter(o => !['DONE', 'CANCELLED'].includes(o.status));
  const critical = current.filter(o => o.priority === 'CRITICAL' && !o.respondedAt);
  const urgent = current.filter(o => o.priority === 'URGENT' && o.status !== 'OPEN' && o.dispatchState !== 'OFFERED');
  const overdue = current.filter(o => (o.responseDueAt && !o.respondedAt && new Date(o.responseDueAt) <= Date.now())
    || (o.offerDueAt && new Date(o.offerDueAt) <= Date.now()));
  const manual = current.filter(o => ['MANUAL', 'PAUSED'].includes(o.dispatchState));
  const measured = orders.filter(o => o.responseDueAt && (o.respondedAt ||
    (o.status !== 'CANCELLED' && new Date(o.responseDueAt) <= Date.now())));
  const onTime = measured.filter(o => o.respondedAt && new Date(o.respondedAt) <= new Date(o.responseDueAt));
  const rate = measured.length ? Math.round(onTime.length / measured.length * 100) + '%' : '暂无数据';
  const action = state.page === 'admin-dash'
    ? `<button type="button" class="btn btn-soft btn-sm" onclick="navigate('admin-dispatch')">进入调度中心</button>` : '';
  return '<section class="card dispatch-summary"><h3 class="card-title">工单调度 ' + action +
    '</h3><div class="dispatch-metrics"><span>特急待响应 <b>' + critical.length +
    '</b></span><span>紧急处理中 <b>' + urgent.length +
    '</b></span><span>待人工协助 <b>' + manual.length +
    '</b></span><span>已超时未响应 <b>' + overdue.length +
    '</b></span><span>按时响应率 <b>' + rate + '</b></span></div></section>';
}

function studentDispatchText(order) {
  if (['DONE', 'CANCELLED'].includes(order.status)) return '';
  const messages = {
    OFFERED: '系统已发出派单，正在等待维修员确认。',
    RETRY: '系统会继续匹配值班维修员，管理员已收到提醒。',
    MANUAL: '管理员正在确认所需维修技能。',
    PAUSED: '管理员正在协调维修人员。'
  };
  const message = messages[order.dispatchState] || (order.priority === 'CRITICAL' && order.status === 'OPEN'
    ? '系统正在寻找技能匹配的值班维修员。' : '');
  const phone = state.dispatchGuidance.emergencyPhone;
  const guidance = order.priority === 'CRITICAL'
    ? `<p>请避开故障区域。如现场有危险，请联系宿管或校内应急人员。${phone ? `<br>校内应急电话 <strong>${esc(phone)}</strong>` : ''}</p>` : '';
  return message || guidance ? `<div class="dispatch-guidance">${message ? `<p>${message}</p>` : ''}${guidance}</div>` : '';
}

const DISPATCH_RANK = { CRITICAL: 0, URGENT: 1, NORMAL: 2 };

async function loadDispatchCenter() {
  const token = state.token;
  const orders = await api('/api/admin/orders');
  if (state.page !== 'admin-dispatch' || state.token !== token) return;
  const active = orders.filter(o => o.status === 'OPEN' || o.dispatchState === 'OFFERED'
    || (o.priority === 'CRITICAL' && ['ASSIGNED', 'IN_PROGRESS'].includes(o.status)));
  active.sort((a, b) => DISPATCH_RANK[a.priority] - DISPATCH_RANK[b.priority] || a.id - b.id);
  if ($('dispatchCenterContent').childElementCount && JSON.stringify(active) === JSON.stringify(state.dispatchOrders)) return;
  state.dispatchOrders = active;
  renderDispatchCenter();
}

function setDispatchFilter(filter) {
  state.dispatchFilter = filter;
  setDispatchPage(1);
}

function setDispatchPage(page) {
  state.dispatchPage = page;
  renderDispatchCenter();
}

function renderDispatchCenter() {
  const all = state.dispatchOrders;
  const manual = o => ['MANUAL', 'PAUSED'].includes(o.dispatchState);
  const metrics = [
    ['待确认', all.filter(o => o.dispatchState === 'OFFERED').length],
    ['自动重试', all.filter(o => o.dispatchState === 'RETRY').length],
    ['需人工协助', all.filter(manual).length],
    ['特急待响应', all.filter(o => o.priority === 'CRITICAL' && !o.respondedAt).length]
  ];
  const filter = state.dispatchFilter;
  const rows = all.filter(o => !filter || (filter === 'INTERVENTION' ? manual(o)
    : (filter === 'CRITICAL' ? o.priority === filter : o.dispatchState === filter)));
  const pages = Math.max(1, Math.ceil(rows.length / AO_PAGE_SIZE));
  const page = state.dispatchPage = Math.min(state.dispatchPage, pages);
  const list = rows.slice((page - 1) * AO_PAGE_SIZE, page * AO_PAGE_SIZE);
  $('dispatchCenterContent').innerHTML = `
    <section class="card dispatch-summary">
      <div class="dispatch-metrics">${metrics.map(([label, count]) => `<span>${label}<b>${count}</b></span>`).join('')}</div>
    </section>
    <div class="dispatch-center-list">${list.length ? list.map(dispatchRow).join('') :
      emptyHtml('check', '暂无符合条件的工单', '新工单进入调度后会自动显示在这里')}</div>
    ${pages > 1 ? `<nav class="dispatch-pages" aria-label="调度列表分页">
      <button type="button" class="btn btn-soft btn-sm" onclick="setDispatchPage(${page - 1})" ${page <= 1 ? 'disabled' : ''}>上一页</button>
      <span>${page} / ${pages}</span>
      <button type="button" class="btn btn-soft btn-sm" onclick="setDispatchPage(${page + 1})" ${page >= pages ? 'disabled' : ''}>下一页</button>
    </nav>` : ''}`;
  tickDispatchClocks();
}

function dispatchRow(o) {
  const waiting = o.status === 'OPEN' || o.dispatchState === 'OFFERED';
  const button = (text, handler) => `<button class="btn btn-soft btn-sm" type="button" onclick="${handler}">${text}</button>`;
  const buttons = [button('详情与历史', `showDetail(${o.id})`)];
  buttons.push(canSetOrderSkill(o) && !o.skillId ? button('确认维修技能', `editOrderSkill(${o.id})`)
    : button(o.status === 'OPEN' ? '手动指派' : '手动改派', `showReassign(${o.id})`));
  if (waiting) {
    buttons.push(button('调整等级', `priorityEditor(${o.id})`));
    if (o.status === 'OPEN' && !o.dispatchPaused && o.dispatchState !== 'MANUAL') {
      buttons.push(button('立即重试', `updateDispatch(${o.id},'RETRY')`));
    }
    if (!o.dispatchPaused) buttons.push(button('暂停自动调度', `updateDispatch(${o.id},'PAUSE')`));
    else if (o.status === 'OPEN' && !(o.category === 'OTHER' && !o.skillId)) {
      buttons.push(button('恢复自动调度', `updateDispatch(${o.id},'RESUME')`));
    }
  }
  return `<article class="card dispatch-center-row" data-dispatch-order="${o.id}">
    <div class="oc-top"><b>#${o.id} · ${esc(orderSkillLabel(o))}</b>${priorityBadge(o.priority)}${dispatchBadge(o)}${dispatchClock(o)}</div>
    <p>${esc(o.description)}</p>
    <div class="muted">${esc(o.room)} · ${esc(o.studentName || '报修学生')}${o.workerName ? ` · 维修员 ${esc(o.workerName)}` : ''}</div>
    <div class="dispatch-center-actions">${buttons.join('')}</div>
  </article>`;
}

async function updateDispatch(id, command) {
  if (command === 'PAUSE' && !await confirmDialog({ title: '暂停自动调度',
    text: '暂停后会收回待确认派单，管理员仍可手动指派。', okText: '确认暂停' })) return;
  try {
    await api(`/api/admin/dispatch/orders/${id}/control`, { method: 'POST', body: JSON.stringify({ command }) });
    await loadDispatchCenter();
    toast({ PAUSE: '已暂停自动调度', RESUME: '已恢复自动调度', RETRY: '已重新检查可用维修员' }[command]);
  } catch (e) { toast(e.message, 'err'); }
}

const DISPATCH_TIMING_FIELDS = [
  ['normalPool', '普通抢单时限', 86400], ['urgentPool', '紧急抢单时限', 86400],
  ['normalConfirm', '普通确认时限', 3600], ['urgentConfirm', '紧急确认时限', 3600],
  ['criticalConfirm', '特急确认时限', 3600], ['normalRetry', '普通重试间隔', 3600],
  ['urgentRetry', '紧急重试间隔', 3600], ['criticalRetry', '特急重试间隔', 3600]
];

async function editDispatchTiming() {
  try {
    const settings = await api('/api/admin/dispatch/settings');
    const fields = DISPATCH_TIMING_FIELDS.map(([key, label, max]) =>
      `<label class="field"><span>${label}（秒）</span>
        <input type="number" name="${key}" min="1" max="${max}" value="${settings[key]}" required>
      </label>`).join('');
    openModal(`${modalHeader('调度设置', '设置在新一轮抢单、派单或重试时生效')}
      <form id="dispatchTimingForm" class="form-stack" onsubmit="saveDispatchTiming(event)">
        <div class="dispatch-timing-grid">${fields}</div>
        <div class="modal-foot"><button class="btn btn-primary" type="submit">保存设置</button></div>
      </form>`);
  } catch (e) { toast(e.message, 'err'); }
}

async function saveDispatchTiming(event) {
  event.preventDefault();
  const settings = Object.fromEntries([...new FormData(event.currentTarget)].map(([key, value]) => [key, Number(value)]));
  try {
    await api('/api/admin/dispatch/settings', { method: 'PUT', body: JSON.stringify(settings) });
    closeModal();
    toast('已保存调度设置');
  } catch (e) { toast(e.message, 'err'); }
}

let dispatchNotificationUser = '';
let latestDispatchNotice = 0;
let queuedOfferIds = new Set();
let pollingDispatch = false;

async function refreshStudentDispatch(token) {
  const page = state.page;
  const detail = $('studentDispatchDetail') ? state.detail : null;
  if (!detail && !['student-home', 'student-orders'].includes(page)) return;
  const mine = await api('/api/orders/mine');
  if (state.page !== page || state.token !== token) return;
  if (detail === state.detail && $('studentDispatchDetail')) {
    const latest = mine.find(order => order.id === detail.o.id);
    if (latest && JSON.stringify(latest) !== JSON.stringify(detail.o)
      && !$('cmtInput')?.value && !$('detailImages')?.files.length && document.activeElement !== $('cmtInput')) {
      await showDetail(latest.id);
    }
  }
  if (JSON.stringify(mine) === JSON.stringify(state.mine)) return;
  if (page === 'student-home') await loadStudentHome(mine);
  if (page === 'student-orders') {
    state.mine = mine;
    renderMineTabs();
    renderMine();
  }
  tickDispatchClocks();
}

async function pollDispatch() {
  if (!state.user || !state.token || pollingDispatch) return;
  pollingDispatch = true;
  const token = state.token;
  if (dispatchNotificationUser !== token) {
    dispatchNotificationUser = token;
    latestDispatchNotice = 0;
    queuedOfferIds = new Set();
  }
  try {
    if (state.page === 'admin-dispatch') await loadDispatchCenter();
    if (state.user?.role === 'STUDENT') await refreshStudentDispatch(token);
    if (state.token !== token) return;
    const notices = await api('/api/notifications');
    if (state.token !== token) return;
    const unread = notices.filter(n => ['DISPATCH', 'NORMAL_TIMEOUT', 'URGENT_FOCUS'].includes(n.type) && !n.readFlag && n.id > latestDispatchNotice)
      .sort((a, b) => b.id - a.id);
    if (unread.length) {
      latestDispatchNotice = unread[0].id;
      const focus = unread.find(n => n.type === 'URGENT_FOCUS');
      const timeout = unread.find(n => n.type === 'NORMAL_TIMEOUT');
      if (focus) toast(focus.content, 'focus');
      if (timeout) toast(timeout.content, 'info');
      if (!focus && !timeout) toast(unread[0].content, 'info');
      if (!$('notifDrawer').classList.contains('hidden')) renderNotices(notices);
      refreshUnread();
      if (state.user.role === 'WORKER') unread.forEach(n => queuedOfferIds.add(n.orderId));
    }
    if (!$('modal').classList.contains('hidden')) return;
    if (unread.length && ['worker-home', 'worker-tasks', 'worker-pool', 'admin-orders', 'admin-dash'].includes(state.page)) {
      await reloadCurrentPage();
    }
    if (state.user?.role === 'WORKER' && queuedOfferIds.size && $('modal').classList.contains('hidden')) {
      const tasks = await api('/api/orders/tasks');
      if (state.token !== token || !$('modal').classList.contains('hidden')) return;
      const offer = tasks.find(o => queuedOfferIds.has(o.id) && o.dispatchState === 'OFFERED');
      queuedOfferIds.clear();
      if (offer) openDispatchOffer(offer);
    }
  } catch (e) { /* 下次轮询重试 */ }
  finally { pollingDispatch = false; }
}

 /* ---------- 启动 ---------- */
document.addEventListener('DOMContentLoaded', async function init() {
  state.auFilters = { role: '', status: '', keyword: '' };
  bindEvents();
  let saved = null;
  try { saved = JSON.parse(localStorage.getItem('auth') || 'null'); } catch (e) { /* ignore */ }
  if (saved && saved.token && saved.user) {
    state.token = saved.token;
    state.user = saved.user;
    try {
      await api('/api/auth/me');
      if (state.user.role === 'WORKER') {
        const current = await api('/api/workers/me/skills').catch(() => null);
        if (current) {
          state.user.skills = current.skills;
          state.user.skillNote = current.otherSkills.join('、');
        }
      }
      enterApp();
      return;
    } catch (e) { /* 令牌失效 */ }
  }
  doLogoutLocal();
});
