function orderSkillLabel(order) {
  return order.category === 'OTHER' ? order.skillName || (order.skillRequest ? order.skillRequest + '（待确认）' : '待确认维修技能') : CATEGORY[order.category]?.label || '维修';
}

function canSetOrderSkill(order) {
  return order.category === 'OTHER' && (order.status === 'OPEN' || order.dispatchState === 'OFFERED'
    || (!order.skillId && ['ASSIGNED', 'IN_PROGRESS'].includes(order.status)));
}

function skillOptions(catalog) {
  return catalog.map(skill => `<option value="${skill.id}">${esc(skill.name)}</option>`).join('');
}

function syncOtherSkillField() {
  const isOther = document.querySelector('#catPick input:checked')?.value === 'OTHER';
  $('otherSkillField').classList.toggle('hidden', !isOther);
  $('skillRequestField').classList.toggle('hidden', !isOther || Boolean($('fOtherSkill').value));
}

async function loadStudentSkills() {
  const select = $('fOtherSkill');
  syncOtherSkillField();
  try {
    const catalog = await api('/api/repair-skills');
    const selected = select.value;
    select.innerHTML = '<option value="">不确定 · 请管理员确认</option>' + skillOptions(catalog);
    if (catalog.some(skill => String(skill.id) === selected)) select.value = selected;
    syncOtherSkillField();
  } catch (e) {
    toast('技能列表暂不可用，可提交后请管理员确认', 'err');
  }
}

function splitSkillLabels(text) {
  return String(text || '').split(/[、，,；;\r\n]+/).map(label => label.trim()).filter(Boolean);
}

function mountSkillEditor(id, categoryId, initial = '') {
  const root = $(id);
  const categories = $(categoryId);
  root.innerHTML = `<div class="skill-editor form-stack hidden">
    <label class="field"><span>其他维修技能（至少一项）</span>
      <div class="skill-input"><input maxlength="310" placeholder="例如开锁、换纱窗"><button type="button" class="btn btn-soft">添加</button></div>
    </label>
    <div class="skill-tags" aria-label="已选技能"></div>
    <div class="skill-suggestions" aria-label="技能目录"></div>
  </div>`;
  const panel = root.firstElementChild;
  const input = panel.querySelector('input');
  const tags = panel.querySelector('.skill-tags');
  const suggestions = panel.querySelector('.skill-suggestions');
  const selected = panel.querySelector('button');
  let labels = splitSkillLabels(initial);
  let changed = false;
  let catalog = [];

  function sync() {
    panel.classList.toggle('hidden', !categories.querySelector('input[value="OTHER"]').checked);
    tags.innerHTML = labels.map((label, index) =>
      `<button type="button" class="chip active" data-remove="${index}" aria-label="移除 ${esc(label)}">${esc(label)} ×</button>`).join('');
    suggestions.innerHTML = catalog.filter(skill => !labels.includes(skill.name)).slice(0, 8).map(skill =>
      `<button type="button" class="chip" data-choice="${skill.id}">+ ${esc(skill.name)}</button>`).join('');
  }
  function add(text = input.value) {
    const next = [...new Set([...labels, ...splitSkillLabels(text)])];
    if (next.length > 10 || next.some(label => label.length > 30)) {
      throw new Error('最多添加 10 项技能，每项不超过 30 字');
    }
    labels = next;
    changed = true;
    if (text === input.value) input.value = '';
    sync();
  }
  function tryAdd(text) {
    try { add(text); } catch (e) { toast(e.message, 'err'); }
  }
  selected.onclick = () => tryAdd();
  input.addEventListener('input', () => { changed = true; });
  input.addEventListener('keydown', event => {
    if (event.key === 'Enter' && !event.isComposing) {
      event.preventDefault();
      tryAdd();
    }
  });
  tags.onclick = event => {
    const button = event.target.closest('[data-remove]');
    if (!button) return;
    labels.splice(Number(button.dataset.remove), 1);
    changed = true;
    sync();
  };
  suggestions.onclick = event => {
    const button = event.target.closest('[data-choice]');
    if (button) tryAdd(catalog.find(skill => skill.id === Number(button.dataset.choice)).name);
  };
  categories.onchange = () => { changed = true; sync(); };
  const loadOptions = () => api('/api/repair-skills').then(list => { catalog = list; sync(); }).catch(() => {});
  categories.querySelector('input[value="OTHER"]').addEventListener('change', () => {
    if (!catalog.length) loadOptions();
  });
  root.readSkills = () => {
    if (input.value.trim()) add();
    if (!labels.length) throw new Error('请至少添加一项其他维修技能');
    return labels.join('、');
  };
  sync();
  if (!panel.classList.contains('hidden')) loadOptions();
  return { root: panel, edited: () => changed, set(other) {
    labels = other;
    sync();
    if (!panel.classList.contains('hidden') && !catalog.length) loadOptions();
  } };
}

function readSkillEditor(id, categories) {
  return categories.includes('OTHER') ? $(id).readSkills() : null;
}

let adminSkillData = { skills: [], workers: [] };

async function loadAdminSkills() {
  adminSkillData = await api('/api/admin/repair-skills');
  const names = new Map(adminSkillData.workers.map(worker => [worker.id, worker.displayName]));
  $('repairSkillRows').innerHTML = adminSkillData.skills.map(skill => `<tr>
    <td><b>${esc(skill.name)}</b></td>
    <td>${skill.aliases.length ? esc(skill.aliases.join('、')) : '—'}</td>
    <td>${skill.workerIds.length ? esc(skill.workerIds.map(id => names.get(id)).filter(Boolean).join('、')) : '<span class="muted">待登记</span>'}</td>
    <td><button type="button" class="btn btn-sm btn-ghost" onclick="editRepairSkill(${skill.id})">编辑</button>
        <button type="button" class="btn btn-sm btn-soft" onclick="showSkillMembers(${skill.id})">维护人员</button></td>
  </tr>`).join('');
}

function editRepairSkill(id) {
  const entry = adminSkillData.skills.find(skill => skill.id === id);
  openModal(`${modalHeader(entry ? '编辑维修技能' : '新增维修技能', '别名会与技能名称匹配到同一组维修员')}
    <form id="skillForm" class="form-stack">
      <label class="field"><span>技能名称</span><input id="skillName" required maxlength="30" value="${esc(entry?.name || '')}"></label>
      <label class="field"><span>别名（可选）</span><textarea id="skillAliases" rows="3" maxlength="310" placeholder="用顿号、逗号或换行分隔">${esc(entry?.aliases.join('、') || '')}</textarea></label>
      <div class="modal-foot"><button type="submit" class="btn btn-primary">保存技能</button></div>
    </form>`);
  $('skillForm').onsubmit = async event => {
    event.preventDefault();
    const button = event.submitter;
    button.disabled = true;
    try {
      const payload = { name: $('skillName').value.trim(), aliases: splitSkillLabels($('skillAliases').value) };
      await api('/api/admin/repair-skills' + (entry ? '/' + entry.id : ''), {
        method: entry ? 'PUT' : 'POST', body: JSON.stringify(payload)
      });
      closeModal();
      toast('维修技能已保存');
      await loadAdminSkills();
    } catch (e) { toast(e.message, 'err'); }
    finally { button.disabled = false; }
  };
}

function showSkillMembers(id) {
  const entry = adminSkillData.skills.find(skill => skill.id === id);
  if (!entry) return;
  openModal(`${modalHeader('维护维修员', esc(entry.name) + ' · 勾选后即保存')}
    <div class="skill-members">
      ${adminSkillData.workers.map(worker => `<label>
        <input type="checkbox" value="${worker.id}" ${entry.workerIds.includes(worker.id) ? 'checked' : ''}>
        <span>${esc(worker.displayName)} <small class="muted">@${esc(worker.username)}${worker.enabled ? '' : ' · 已停用'}</small></span>
      </label>`).join('') || '<p class="muted">暂无维修员账号</p>'}
    </div>`);
  document.querySelector('.skill-members').onchange = async event => {
    const input = event.target;
    input.disabled = true;
    try {
      await api(`/api/admin/repair-skills/${id}/workers/${Number(input.value)}`, {
        method: 'PUT', body: JSON.stringify({ member: input.checked })
      });
      toast('维修员技能已更新');
    } catch (e) {
      input.checked = !input.checked;
      toast(e.message, 'err');
    } finally {
      input.disabled = false;
      loadAdminSkills().catch(e => toast(e.message, 'err'));
    }
  };
}

async function editOrderSkill(id) {
  try {
    const [order, catalog] = await Promise.all([api(`/api/orders/${id}`), api('/api/repair-skills')]);
    openModal(`${modalHeader('确认工单 #' + id + ' 的维修技能', esc(order.description))}
      <form id="orderSkillForm" class="form-stack">
        <label class="field"><span>所需维修技能</span><select id="orderSkill" required>
          <option value="">请选择</option>${skillOptions(catalog)}
        </select></label>
        <div class="modal-foot"><button type="submit" class="btn btn-primary">确认技能</button></div>
      </form>`);
    $('orderSkill').value = order.skillId || '';
    $('orderSkillForm').onsubmit = async event => {
      event.preventDefault();
      try {
        await api(`/api/admin/orders/${id}/skill`, {
          method: 'PUT', body: JSON.stringify({ skillId: Number($('orderSkill').value) })
        });
        toast('所需维修技能已确认');
        reloadCurrentPage();
        await showReassign(id);
      } catch (e) { toast(e.message, 'err'); }
    };
  } catch (e) { toast(e.message, 'err'); }
}

$('catPick').addEventListener('change', syncOtherSkillField);
$('fOtherSkill').addEventListener('change', syncOtherSkillField);
const registrationSkillEditor = mountSkillEditor('rgOtherSkills', 'rgSkills');
$('registerForm').addEventListener('reset', () => queueMicrotask(() => registrationSkillEditor.set([])));
