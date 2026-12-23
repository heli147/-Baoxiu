const CATEGORY_LABEL = {ELECTRICAL:'电路', PLUMBING:'水管', AC:'空调', OTHER:'其他'};
const STATUS_LABEL = {OPEN:'待接单', ASSIGNED:'已接单', IN_PROGRESS:'维修中', DONE:'已完成'};
const ROLE_LABEL = {STUDENT:'学生', WORKER:'维修员', ADMIN:'管理员'};
const WORKSPACES = {
  STUDENT: {title:'宿舍有事？', summary:'提交故障，查看每一步维修进度。', action:'＋ 新建报修', views:[
    ['mineView', '我的报修', '▤'], ['createView', '新建报修', '＋'], ['boardView', '维修员评分榜', '★']
  ]},
  WORKER: {title:'维修工作台', summary:'处理已接任务，更新维修进展。', action:'查看待接工单', views:[
    ['tasksView', '我的任务', '▤'], ['availView', '待接工单', '↗'], ['boardView', '维修评分', '★']
  ]},
  ADMIN: {title:'管理工作台', summary:'查看工单流转和账号状态。', action:'查看工单', views:[
    ['overviewView', '平台概览', '▦'], ['ordersView', '工单管理', '▤'], ['usersView', '账号管理', '◉'], ['boardView', '维修员评分榜', '★']
  ]}
};
const CATEGORY_ICON = {
  PLUMBING:'M12 2Q4 12 4 15a8 8 0 0 0 16 0Q20 12 12 2Z M8 15q0 3 3 4',
  ELECTRICAL:'M14 2 4 14h7l-1 8 10-13h-7Z',
  AC:'M12 2v20M3 7l18 10M3 17 21 7M9 4l3 3 3-3M9 20l3-3 3 3',
  OTHER:'M3 4h18v16H3zM8 12h8'
};
const ACTION_LABEL = {CREATE:'提交报修', CLAIM:'维修员接单', START:'开始维修', FINISH:'维修完成'};
const state = {
  token: null,
  user: null,
  mine: [],
  tasks: []
};
try {
  const saved = JSON.parse(localStorage.getItem('auth') || 'null');
  if (saved && saved.token) { state.token = saved.token; state.user = saved.user; }
} catch (e) { /* ignore */ }

const $ = (id) => document.getElementById(id);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));

function toast(msg, type='ok'){
  if (!msg) return;
  const el = document.createElement('div');
  el.className = 'toast ' + type;
  el.textContent = msg;
  const feedback = $('modal').open ? $('modalFeedback') : $('toast');
  if ($('modal').open) feedback.replaceChildren(el);
  else feedback.appendChild(el);
  setTimeout(() => el.remove(), type === 'err' ? 5000 : 2600);
}

async function api(path, options = {}){
  const token = state.token;
  const headers = {...(typeof options.body === 'string' ? {'Content-Type':'application/json'} : {}), ...(options.headers||{})};
  if (token) headers['Authorization'] = 'Bearer ' + token;
  const res = await fetch(path, {...options, headers});
  let body = null;
  try { body = await res.json(); } catch (e) { /* 无 JSON 体 */ }
  if (token !== state.token) throw {status: 0, message: ''};
  if (res.status === 401 && !path.startsWith('/api/auth/')) {
    doLogoutLocal();
    toast('登录已失效，请重新登录', 'err');
    throw {status: 401, message: '登录已失效'};
  }
  if (!res.ok) {
    const msg = (body?.fields && Object.values(body.fields).join('；')) || body?.message || ('HTTP ' + res.status);
    throw {status: res.status, message: msg};
  }
  return body;
}

function badge(status){
  return `<span class="badge st-${esc(status)}">${esc(STATUS_LABEL[status] || status)}</span>`;
}
function fmtTime(s){ return s ? esc(String(s).replace('T',' ').slice(0,19)) : '-'; }

/* ---------- 登录 / 注册 / 切换账号 ---------- */
function showAuth(){
  $('authView').classList.remove('hidden');
  $('appView').classList.add('hidden');
  $('userBox').classList.add('hidden');
}
function doLogoutLocal(){
  state.token = null; state.user = null;
  localStorage.removeItem('auth');
  closeModal();
  state.mine = []; state.tasks = [];
  for (const id of ['mineBody','tasksBody','availBody','adminStats','adminOrdersBody','adminUsersBody','boardBody','workerMetrics']) {
    $(id).replaceChildren();
  }
  $('statAvg').textContent = '—';
  $('statCount').textContent = '—';
  $('fStatus').value = '';
  document.querySelectorAll('.filter button:first-child').forEach(button => button.click());
  $('createForm').reset();
  $('loginForm').reset();
  $('registerForm').reset();
  document.dispatchEvent(new Event('repair:reset'));
  showAuth();
}

function showWorkspaceView(id, moveFocus = true) {
  document.querySelectorAll('.workspace-content [data-view]').forEach(panel => { panel.hidden = panel.id !== id; });
  $('workspaceNav').querySelectorAll('button').forEach(button => {
    if (button.dataset.view === id) button.setAttribute('aria-current', 'page');
    else button.removeAttribute('aria-current');
  });
  if (moveFocus) $(id).querySelector('h2').focus();
}

async function enterApp(){
  $('authView').classList.add('hidden');
  $('appView').classList.remove('hidden');
  $('userBox').classList.remove('hidden');
  const role = state.user.role;
  $('userName').textContent = state.user.displayName || state.user.username;
  $('userName').title = state.user.username;
  $('userBadge').textContent = ROLE_LABEL[role] || role;
  $('userBadge').className = 'badge role-' + role;
  $('studentPanel').classList.toggle('hidden', role !== 'STUDENT');
  $('workerPanel').classList.toggle('hidden', role !== 'WORKER');
  $('adminPanel').classList.toggle('hidden', role !== 'ADMIN');
  $('workerRating').classList.toggle('hidden', role !== 'WORKER');
  const workspace = WORKSPACES[role];
  $('heroRole').textContent = ROLE_LABEL[role] + '端';
  $('heroTitle').textContent = workspace.title;
  $('heroSummary').textContent = workspace.summary;
  $('heroAction').textContent = workspace.action;
  $('heroAction').onclick = () => showWorkspaceView(workspace.views[1][0]);
  $('workspaceNav').innerHTML = workspace.views.map(([id, name, icon]) =>
    `<button type="button" data-view="${id}"><span class="nav-marker" aria-hidden="true">${icon}</span>${name}</button>`).join('');
  $('workspaceNav').querySelectorAll('button').forEach(button => {
    button.onclick = () => showWorkspaceView(button.dataset.view);
  });
  showWorkspaceView(workspace.views[0][0], false);
  refresh(loadBoard);
  if (role === 'STUDENT') { loadMine().catch(e => toast(e.message,'err')); }
  else if (role === 'WORKER') { loadStats().catch(()=>{}); loadAvail().catch(e => toast(e.message,'err')); loadTasks().catch(e => toast(e.message,'err')); }
  else if (role === 'ADMIN') { loadAdmin().catch(e => toast(e.message,'err')); }
}
function refresh(load) { return load().catch(e => toast(e.message, 'err')); }
function saveAuth(res){
  state.token = res.token;
  state.user = {userId: res.userId, username: res.username, role: res.role, displayName: res.displayName};
  localStorage.setItem('auth', JSON.stringify({token: state.token, user: state.user}));
}
function showAuthForm(register) {
  $('tabLogin').classList.toggle('active', !register);
  $('tabRegister').classList.toggle('active', register);
  $('tabLogin').setAttribute('aria-pressed', !register);
  $('tabRegister').setAttribute('aria-pressed', register);
  $('loginForm').classList.toggle('hidden', register);
  $('registerForm').classList.toggle('hidden', !register);
  $('authTitle').textContent = register ? '注册账号' : '登录账号';
}
$('tabLogin').onclick = () => showAuthForm(false);
$('tabRegister').onclick = () => showAuthForm(true);
$('loginForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  try{
    const res = await api('/api/auth/login', {method:'POST', body: JSON.stringify({
      username: $('liUser').value.trim(), password: $('liPass').value })});
    saveAuth(res); toast('登录成功，欢迎 ' + (res.displayName || res.username)); enterApp();
  }catch(e){ toast(e.message, 'err'); }
});
$('registerForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  try{
    const res = await api('/api/auth/register', {method:'POST', body: JSON.stringify({
      username: $('rgUser').value.trim(), password: $('rgPass').value,
      role: $('rgRole').value, displayName: $('rgName').value.trim() || null })});
    saveAuth(res); toast('注册成功并已登录'); enterApp();
  }catch(e){ toast(e.message, 'err'); }
});
$('logoutBtn').addEventListener('click', async () => {
  try { await api('/api/auth/logout', {method:'POST'}); } catch (e) { /* ignore */ }
  doLogoutLocal();
  toast('已退出，可登录其他账号', 'info');
});

/* ---------- 弹窗 ---------- */
function openModal(html){
  $('modalBox').innerHTML = `<button class="ghost small close" onclick="closeModal()">关闭</button>` +
    html + '<div id="modalFeedback" role="status"></div>';
  $('modalBox').querySelector('h3').id = 'dialogTitle';
  if (!$('modal').open) $('modal').showModal();
}
function closeModal(){ $('modal').close(); }
$('modal').addEventListener('click', e => { if (e.target.id === 'modal') closeModal(); });

/* ---------- 历史时间线 ---------- */
function historyMarkup(events){
  return events.map(e => `
    <div class="tl-item">
      <div class="head">${esc(ACTION_LABEL[e.action] || e.action)} <span class="muted">→ ${esc(STATUS_LABEL[e.status] || e.status)}</span></div>
      <div class="meta">操作人 ${esc(e.actorId)} · ${fmtTime(e.createdAt)}${e.note ? ' · ' + esc(e.note) : ''}</div>
    </div>`).join('');
}

/* ---------- 详情 ---------- */
async function showDetail(id){
  try {
    const [o, events] = await Promise.all([api(`/api/orders/${id}`), api(`/api/orders/${id}/history`)]);
    openModal(`<h3>工单 #${esc(o.id)} 详情</h3>
    <div class="kv">
      <span class="k">类别</span><span>${esc(CATEGORY_LABEL[o.category] || o.category)}</span>
      <span class="k">宿舍号</span><span>${esc(o.room)}</span>
      <span class="k">描述</span><span>${esc(o.description)}</span>
      <span class="k">状态</span><span>${badge(o.status)}</span>
      <span class="k">报修学生</span><span>${esc(o.studentId)}</span>
      <span class="k">负责人</span><span>${o.workerId == null ? '暂无' : esc(o.workerId)}</span>
      <span class="k">提交时间</span><span>${fmtTime(o.createdAt)}</span>
      <span class="k">更新时间</span><span>${fmtTime(o.updatedAt)}</span>
    </div>
    <h4>维修进度</h4><div class="timeline">${historyMarkup(events) || '<div class="empty">暂无事件</div>'}</div>`);
  } catch(e) { toast(e.message, 'err'); }
}

/* ---------- 评价 ---------- */
async function showReviewForm(id){
  openModal(`<h3>评价工单 #${esc(id)}</h3>
    <div class="fields">
      <label for="rvRating">评分</label>
      <select id="rvRating">
        <option value="5">5 星 · 非常满意</option><option value="4">4 星 · 满意</option>
        <option value="3">3 星 · 一般</option><option value="2">2 星 · 不满意</option><option value="1">1 星 · 很差</option>
      </select>
      <label for="rvComment">备注</label>
      <textarea id="rvComment" maxlength="500" placeholder="选填，最多 500 字"></textarea>
      <button class="primary" type="button" onclick="submitReview(${id})">提交评价</button>
    </div>`);
}
async function submitReview(id){
  try{
    await api(`/api/orders/${id}/review`, {method:'POST', body: JSON.stringify({
      rating: Number($('rvRating').value), comment: $('rvComment').value || null })});
    closeModal(); toast('评价成功'); refresh(loadMine); refresh(loadBoard);
  }catch(e){ toast(e.message, 'err'); }
}
async function showReview(id){
  try{
    const r = await api(`/api/orders/${id}/review`);
    openModal(`<h3>工单 #${esc(id)} 的评价</h3>
      <div class="kv">
        <span class="k">评分</span><span class="stars">${'★'.repeat(r.rating)}${'☆'.repeat(5 - r.rating)} <span class="muted">${esc(r.rating)}/5</span></span>
        <span class="k">备注</span><span>${r.comment ? esc(r.comment) : '<span class="muted">无</span>'}</span>
        <span class="k">评价人</span><span>${esc(r.studentId)}</span>
        <span class="k">时间</span><span>${fmtTime(r.createdAt)}</span>
      </div>`);
  }catch(e){ toast(e.message, 'err'); }
}

/* ---------- 评分榜 ---------- */
async function loadBoard(){
  const list = await api('/api/workers');
  $('boardBody').innerHTML = list.length ? list.map((w, i) => {
    const full = Math.round(w.averageRating);
    return `<tr>
      <td>${i + 1}</td><td>${esc(w.workerId)}</td>
      <td><span class="stars">${'★'.repeat(full)}${'☆'.repeat(5 - full)}</span>
        <span class="muted">${w.reviewCount ? w.averageRating.toFixed(1) : '-'}</span></td>
      <td>${esc(w.reviewCount)}</td></tr>`;
  }).join('') : '<tr><td colspan="4" class="empty">暂无维修员账号</td></tr>';
}

/* ---------- 学生 ---------- */
function orderCard(order, actions) {
  const category = order.category;
  const icon = CATEGORY_ICON[category] || CATEGORY_ICON.OTHER;
  const worker = order.workerId == null ? '' : ` · 维修员 #${esc(order.workerId)}`;
  return `<article class="card order-card">
    <div class="order-top">
      <span class="category-icon ${esc(category)}" aria-hidden="true"><svg viewBox="0 0 24 24"><path d="${icon}"/></svg></span>
      <div><h3>${esc(order.description)}</h3>
        <div class="muted order-meta">${esc(CATEGORY_LABEL[category] || category)} · ${esc(order.room)} · #${esc(order.id)}${worker}</div>
      </div>
      ${badge(order.status)}
    </div>
    <div class="order-footer actions">${actions}</div>
  </article>`;
}
function activeFilter(id) { return $(id).querySelector('[aria-pressed="true"]').dataset.filter; }
function bindFilter(id, render) {
  $(id).querySelectorAll('button').forEach(button => {
    button.onclick = () => {
      $(id).querySelectorAll('button').forEach(item => {
        item.classList.toggle('active', item === button);
        item.setAttribute('aria-pressed', item === button);
      });
      render();
    };
  });
}

function renderMine() {
  const filter = activeFilter('mineFilter');
  const orders = state.mine.filter(o => filter === 'all' || (filter === 'done') === (o.status === 'DONE'));
  $('mineBody').innerHTML = orders.map(o => {
    const id = Number(o.id);
    const review = o.status === 'DONE'
      ? `<button class="primary small" onclick="showReviewForm(${id})">评价</button>
         <button class="ghost small" onclick="showReview(${id})">查看评价</button>`
      : '';
    return orderCard(o, `<button class="ghost small" onclick="showDetail(${id})">查看进度</button>${review}`);
  }).join('') || `<div class="card empty">${filter === 'all' ? '还没有报修单' : '当前没有符合条件的报修单'}</div>`;
}
async function loadMine(){
  state.mine = await api('/api/orders/mine');
  renderMine();
}
bindFilter('mineFilter', renderMine);

$('createForm').addEventListener('submit', async (e) => {
  e.preventDefault();
  const button = $('createForm').querySelector('[type="submit"]');
  if (button.disabled) return;
  button.disabled = true;
  try{
    const order = await api('/api/orders', {method:'POST', body: JSON.stringify({
      category: $('category').value, room: $('room').value.trim(), description: $('description').value.trim()})});
    toast(`提报成功，工单 #${order.id}（${STATUS_LABEL[order.status]}）`);
    $('createForm').reset();
    document.dispatchEvent(new Event('repair:reset'));
    $('mineFilter').querySelector('button').click();
    showWorkspaceView('mineView');
    refresh(loadMine);
  }catch(e){ toast(e.message, 'err'); }
  finally { button.disabled = false; }
});
$('refreshMine').addEventListener('click', () => loadMine().catch(e => toast(e.message,'err')));

/* ---------- 维修员 ---------- */
async function loadAvail(){
  const orders = await api('/api/orders/available');
  $('availBody').innerHTML = orders.map(o => orderCard(o,
    `<button class="primary small" onclick="claim(${Number(o.id)}, this)">接单</button>
     <span class="muted">提交于 ${fmtTime(o.createdAt)}</span>`)).join('') ||
    '<div class="card empty">当前没有待接工单</div>';
}
function renderTasks() {
  const filter = activeFilter('taskFilter');
  const selected = state.tasks.filter(o => filter === 'all' || o.status === filter);
  $('workerMetrics').innerHTML = [['待开工','ASSIGNED'],['维修中','IN_PROGRESS'],['已完成','DONE']]
    .map(([label,status]) => statTile(label, state.tasks.filter(o => o.status === status).length)).join('');
  $('tasksBody').innerHTML = selected.map(o => {
    const id = Number(o.id);
    const progressAction = {ASSIGNED: ['start','开工'], IN_PROGRESS: ['finish','完工']}[o.status];
    const action = progressAction
      ? `<button class="primary small" onclick="progress(${id}, '${progressAction[0]}')">${progressAction[1]}</button>`
      : '';
    return orderCard(o, action + `<button class="ghost small" onclick="showDetail(${id})">查看进度</button>`);
  }).join('') || '<div class="card empty">当前没有符合条件的任务</div>';
}
async function loadTasks(){
  state.tasks = await api('/api/orders/tasks');
  renderTasks();
}
bindFilter('taskFilter', renderTasks);
async function loadStats(){
  const s = await api(`/api/workers/${state.user.userId}/rating`);
  $('statAvg').textContent = s.reviewCount ? s.averageRating.toFixed(1) : '-';
  $('statCount').textContent = s.reviewCount;
}
async function claim(id, button){
  if (!confirm(`确认抢工单 #${id}？`)) return;
  button.disabled = true;
  try{
    const o = await api(`/api/orders/${id}/claim`, {method:'POST'});
    toast(`抢单成功：工单 #${o.id} 已归你负责`);
    refresh(loadAvail); refresh(loadTasks); refresh(loadStats);
  }catch(e){
    toast(e.status === 409 ? '手慢了，这单已被其他人抢走' : e.message, 'err');
    if (e.status !== 0 && e.status !== 401) refresh(loadAvail);
  }
  finally { button.disabled = false; }
}
function progress(id, action){
  const isStart = action === 'start';
  openModal(`<h3>${isStart ? '开工' : '完工'} · 工单 #${esc(id)}</h3>
    <div class="fields">
      <label for="pgNote">处理说明</label>
      <textarea id="pgNote" maxlength="200" placeholder="${isStart ? '例如：已到场检查，定位漏点' : '例如：更换接头，试水正常'}"></textarea>
      <button class="primary" type="button" onclick="submitProgress(${id}, '${action}', this)">${isStart ? '确认开工' : '确认完工'}</button>
    </div>`);
}
async function submitProgress(id, action, button){
  const note = ($('pgNote').value || '').trim();
  if (!note) { toast('请填写处理说明', 'err'); return; }
  button.disabled = true;
  try{
    const o = await api(`/api/orders/${id}/${action}`, {method:'POST', body: JSON.stringify({note})});
    closeModal();
    toast(`${action === 'start' ? '已开工' : '已完工'}：工单 #${o.id}（${STATUS_LABEL[o.status]}）`);
    refresh(loadTasks); refresh(loadStats);
  }catch(e){ toast(e.message, 'err'); }
  finally { button.disabled = false; }
}
$('refreshAvail').addEventListener('click', () => loadAvail().catch(e => toast(e.message,'err')));
$('refreshTasks').addEventListener('click', () => loadTasks().catch(e => toast(e.message,'err')));
$('refreshBoard').addEventListener('click', () => loadBoard().catch(e => toast(e.message,'err')));

/* ---------- 管理员 ---------- */
async function loadAdmin(){
  await Promise.all([loadAdminOverview(), loadAdminOrders(), loadAdminUsers()]);
}
function statTile(label, value) {
  return `<div class="card stat-box"><div>${esc(label)}</div><div class="v">${esc(value)}</div></div>`;
}
async function loadAdminOverview(){
  const o = await api('/api/admin/overview');
  const items = [
    ['工单总数', o.totalOrders], ['待接单', o.open], ['已接单', o.assigned],
    ['维修中', o.inProgress], ['已完成', o.done],
    ['平均评分', o.totalReviews ? o.averageRating.toFixed(1) : '-'],
    ['账号总数', o.totalUsers], ['学生', o.students], ['维修员', o.workers], ['评价数', o.totalReviews]
  ];
  $('adminStats').innerHTML = items.map(([label, value]) => statTile(label, value)).join('');
}
async function loadAdminOrders(){
  const st = $('fStatus').value;
  const list = await api('/api/admin/orders' + (st ? '?status=' + encodeURIComponent(st) : ''));
  if (st !== $('fStatus').value) return;
  $('adminOrdersBody').innerHTML = list.length ? list.map(o => `
    <tr>
      <td>#${esc(o.id)}</td><td>${esc(o.studentId)}</td><td>${esc(CATEGORY_LABEL[o.category] || o.category)}</td>
      <td>${esc(o.room)}</td><td class="order-description">${esc(o.description)}</td>
      <td>${badge(o.status)}</td><td>${o.workerId == null ? '-' : esc(o.workerId)}</td>
      <td>${fmtTime(o.createdAt)}</td>
    </tr>`).join('') : '<tr><td colspan="8" class="empty">没有符合条件的工单</td></tr>';
}
async function loadAdminUsers(){
  const list = await api('/api/admin/users');
  $('adminUsersBody').innerHTML = list.map(u => `
    <tr>
      <td>${esc(u.id)}</td><td>${esc(u.username)}</td><td>${esc(u.displayName)}</td>
      <td><span class="badge role-${esc(u.role)}">${esc(ROLE_LABEL[u.role] || u.role)}</span></td>
      <td>${u.enabled ? '<span class="badge st-DONE">正常</span>' : '<span class="badge st-disabled">已禁用</span>'}</td>
      <td>${fmtTime(u.createdAt)}</td>
      <td>${u.role === 'ADMIN' && u.id === state.user.userId ? '<span class="muted">当前账号</span>' :
           `<button class="${u.enabled ? 'ghost' : ''} small" onclick="toggleUser(${Number(u.id)}, ${u.enabled})">${u.enabled ? '禁用' : '启用'}</button>`}</td>
    </tr>`).join('');
}
async function toggleUser(id, currentlyEnabled){
  if (!confirm(currentlyEnabled ? `确认禁用账号 #${id}？禁用后该账号无法登录` : `确认启用账号 #${id}？`)) return;
  try{
    await api(`/api/admin/users/${id}/status`, {method:'POST', body: JSON.stringify({enabled: !currentlyEnabled})});
    toast(currentlyEnabled ? '已禁用该账号' : '已启用该账号');
    refresh(loadAdminUsers);
  }catch(e){ toast(e.message, 'err'); }
}
$('refreshAdmin').addEventListener('click', () => loadAdmin().catch(e => toast(e.message,'err')));
$('refreshUsers').addEventListener('click', () => loadAdminUsers().catch(e => toast(e.message,'err')));
$('fStatus').onchange = () => refresh(loadAdminOrders);

/* ---------- 启动 ---------- */
(async () => {
  if (state.token && state.user) {
    try {
      const actor = await api('/api/auth/me');
      state.user = {...state.user, userId: actor.id, role: actor.role, displayName: actor.name};
    } catch (e) { showAuth(); toast(e.message, 'err'); return; }
    enterApp();
  } else {
    showAuth();
  }
})();
