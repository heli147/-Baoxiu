(() => {
  const byId = id => document.getElementById(id);
  const analyzeBtn = byId('analyzeBtn');
  const status = byId('aiStatus');
  const desc = byId('fDesc');
  const catPick = byId('catPick');
  const photoInfo = byId('aiPhotoInfo');
  const openResultBtn = byId('openAiResultBtn');
  const latestTitle = byId('aiLatestTitle');
  const aiModal = byId('aiModal');
  const aiModalBody = byId('aiModalBody');
  const aiModalSub = byId('aiModalSub');
  const aiModalClose = byId('aiModalClose');
  const aiModalCloseBtn = byId('aiModalCloseBtn');
  const aiModalReanalyze = byId('aiModalReanalyze');
  if (!analyzeBtn || !status || !desc || !catPick || !photoInfo || !openResultBtn || !aiModal || !aiModalBody) return;

  const applyBtn = byId('aiApply');
  const priorities = {
    ROUTINE: { value: 'NORMAL', label: '普通', title: '建议按普通工单报修' },
    URGENT: { value: 'URGENT', label: '紧急', title: '请尽快报修并联系值班维修' },
    STOP: { value: 'CRITICAL', label: '特急', title: '可能存在安全风险，请立即联系宿管或值班维修' }
  };
  const categoryHints = {
    PLUMBING: '可补充具体漏水位置、持续时间和影响范围',
    ELECTRICAL: '可补充插座或灯具的位置、出现异常的时间',
    AC: '可补充滴水位置、异常声音或面板提示',
    OTHER: '可补充物品名称、具体位置和故障现象'
  };
  let trigger;
  let photoUrls = [];

  let files = [];
  let pending = null;
  let currentAdvice = null;
  let currentPhotoCount = 0;

  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  const isAiImage = file => {
    const nameOk = /\.(jpe?g|png)$/i.test(file.name || '');
    const typeOk = ['image/jpeg', 'image/png'].includes(file.type);
    return (nameOk || typeOk) && file.size > 0 && file.size <= 5 * 1024 * 1024;
  };

  const aiImages = () => files.filter(isAiImage).slice(0, 3);
  function clearPreview() {
    photoUrls.forEach(url => URL.revokeObjectURL(url));
    photoUrls = [];
  }

  function updatePhotoInfo() {
    const all = files.length;
    const supported = files.filter(isAiImage).length;
    if (!all) {
      photoInfo.textContent = '仅文字 · 可附 3 张 JPG / PNG';
    } else if (!supported) {
      photoInfo.textContent = `已选 ${all} 张照片 · AI 仅支持 JPG / PNG，本次按文字分析`;
    } else if (supported > 3) {
      photoInfo.textContent = `已选 ${all} 张 · AI 读取前 3 张 JPG / PNG`;
    } else {
      photoInfo.textContent = `文字 + ${supported} 张照片 · 最多 3 张`;
    }
  }

  function resetAnalyzeButton() {
    aiModalReanalyze.disabled = false;
    analyzeBtn.disabled = false;
    analyzeBtn.textContent = currentAdvice ? '重新分析' : '分析并生成草稿';
  }

  function openModal() {
    if (aiModal.classList.contains('hidden')) trigger = document.activeElement;
    aiModal.classList.remove('hidden');
    byId('appView').inert = true;
    aiModalBody.scrollTop = 0;
    aiModalClose.focus();
    document.body.style.overflow = 'hidden';
  }

  function closeModal() {
    if (pending) {
      pending.abort();
      pending = null;
      resetAnalyzeButton();
    }
    aiModal.classList.add('hidden');
    byId('appView').inert = false;
    trigger?.focus({ preventScroll: true });
    document.body.style.overflow = '';
  }

  function clearAdvice() {
    currentAdvice = null;
    currentPhotoCount = 0;
    openResultBtn.classList.add('hidden');
    clearPreview();
    applyBtn.classList.add('hidden');
    latestTitle.textContent = '';
    aiModalBody.replaceChildren();
    aiModalSub.textContent = '结果仅供参考，请以现场检查和维修人员判断为准';
  }

  function invalidate() {
    pending?.abort();
    pending = null;
    clearAdvice();
    resetAnalyzeButton();
    status.textContent = '';
    if (!aiModal.classList.contains('hidden')) closeModal();
  }

  document.addEventListener('create-files-changed', event => {
    files = Array.isArray(event.detail?.files) ? event.detail.files : [];
    updatePhotoInfo();
    invalidate();
  });
  desc.addEventListener('input', invalidate);
  catPick.addEventListener('change', invalidate);
  document.addEventListener('repair:reset', () => {
    files = [];
    updatePhotoInfo();
    invalidate();
  });
  updatePhotoInfo();

  function bullets(items) {
    return '<ul>' + items.map(text => `<li>${esc(text)}</li>`).join('') + '</ul>';
  }

  function draftText(advice) {
    const original = desc.value.trim();
    const request = advice.priority === 'STOP' ? '疑似存在安全隐患，请尽快安排专业人员到场确认。'
      : advice.priority === 'URGENT' ? '请尽快安排上门检查。' : '请安排上门检查。';
    const note = files.length ? '已附现场照片。' : '';
    const extra = note + request;
    if (original.endsWith(extra) || original.length + extra.length + 1 > desc.maxLength) return original;
    return original + '\n' + extra;
  }

  function syncFormContext() {
    byId('aiRoom').textContent = byId('fRoom').value.trim() || '宿舍号待填写';
    const option = byId('aiRaisePriority');
    if (!option) return;
    const inputs = [...document.querySelectorAll('#priPick input')];
    const current = inputs.findIndex(input => input.checked);
    const suggested = inputs.findIndex(input => input.value === option.value);
    option.closest('label').hidden = suggested <= current;
    option.disabled = suggested <= current;
    byId('aiChosenPriority').textContent = inputs[current].nextElementSibling.querySelector('b').textContent;
  }

  function showAdvice(advice) {
    const meta = priorities[advice.priority];
    const stop = advice.priority === 'STOP';
    const safety = advice.source === 'safety';
    const category = advice.category || catPick.querySelector('input:checked').value;
    const source = safety ? '文字触发安全提醒 · 未分析照片'
      : currentPhotoCount ? `AI 初判 · 描述和 ${currentPhotoCount} 张照片` : 'AI 初判 · 仅根据描述';
    aiModalSub.textContent = source + ' · 以现场检查为准';
    const photos = safety ? [] : aiImages();
    photoUrls = photos.map(file => URL.createObjectURL(file));
    const checks = advice.priority === 'ROUTINE' && advice.checks?.length
      ? `<section class="ai-checks"><h4>可以先确认</h4><ol>${advice.checks.map(item =>
          `<li><b>${esc(item.title)}</b> ${esc(item.detail)}</li>`).join('')}</ol></section>` : '';
    aiModalBody.innerHTML = `
      <section class="ai-verdict priority-${advice.priority}">
        <h4>${icon(stop ? 'shield' : 'info')}${meta.title}</h4>
        ${stop ? '' : `<p>${esc(advice.summary)}</p>`}
        ${advice.risks?.length ? bullets(advice.risks) : ''}
      </section>
      <section class="ai-ticket">
        <div class="ai-ticket-head">
          <h4>${icon('edit')}报修草稿</h4>
          <span class="badge pri-${meta.value}">建议${meta.label}</span>
        </div>
        <div class="ai-context">
          <span class="category-art" data-category="${esc(category)}"></span>
          <div><b>${esc(advice.skillName || CATEGORY[category].label)}报修</b>
            <small><span id="aiRoom"></span> · 当前<span id="aiChosenPriority"></span></small>
          </div>
          <div class="ai-photos">${photoUrls.map((url,i) =>
            `<img src="${url}" alt="现场照片 ${i+1}">`).join('')}</div>
        </div>
        ${advice.category ? `<label class="ai-priority"><input type="checkbox" id="aiUseSkill" checked>
          采用建议类别 · ${esc(CATEGORY[advice.category].label)}${advice.skillName ? ' / ' + esc(advice.skillName) : ''}
        </label>` : ''}
        ${advice.matchingWorkers != null ? `<small class="muted">${advice.matchingWorkers
          ? '当前符合技能的启用维修员 ' + advice.matchingWorkers + ' 名'
          : '暂无符合该技能的启用维修员，可由管理员协调'}</small>`
          : advice.category === 'OTHER' ? '<small class="muted">请手动选择技能，或交由管理员确认</small>' : ''}
        <label for="aiDraft">故障描述 <small id="aiCounter"></small></label>
        <textarea id="aiDraft" rows="3" maxlength="${desc.maxLength}" required></textarea>
        <small>${categoryHints[category]}。请核对后填入。</small>
        <label class="ai-priority"><input type="checkbox" id="aiRaisePriority" value="${meta.value}" checked>同时将紧急程度调至「${meta.label}」</label>
      </section>
      ${checks}
      <details class="ai-notes">
        <summary>${stop ? '维修员到场后需确认的事项' : '可能原因与维修建议'}</summary>
        ${!stop && advice.causes?.length ? bullets(advice.causes) : ''}
        <p>${esc(advice.technician)}</p>
      </details>`;
    const draft = byId('aiDraft');
    draft.value = draftText(advice);
    function updateDraft() {
      byId('aiCounter').textContent = `${draft.value.length} / ${desc.maxLength}`;
      applyBtn.disabled = !draft.value.trim() || draft.value.length > desc.maxLength;
    }
    draft.oninput = updateDraft;
    updateDraft();
    syncFormContext();
    applyBtn.classList.remove('hidden');
    aiModalBody.scrollTop = 0;
  }

  applyBtn.onclick = async () => {
    const draft = byId('aiDraft');
    if (!currentAdvice || !draft?.value.trim() || draft.value.length > desc.maxLength) return;
    syncFormContext();
    const option = byId('aiRaisePriority');
    if (option.checked && !option.disabled) {
      const radio = document.querySelector(`#priPick input[value="${option.value}"]`);
      radio.checked = true;
      radio.dispatchEvent(new Event('change', { bubbles: true }));
    }
    if (byId('aiUseSkill')?.checked && currentAdvice.category) {
      const advice = currentAdvice;
      if (advice.category === 'OTHER' && advice.skillId && !Array.from(byId('fOtherSkill').options).some(option => Number(option.value) === advice.skillId)) {
        await loadStudentSkills();
        if (currentAdvice !== advice) return;
      }
      const radio = Array.from(catPick.querySelectorAll('input')).find(input => input.value === advice.category);
      if (radio) radio.checked = true;
      if (advice.category === 'OTHER' && advice.skillId) byId('fOtherSkill').value = String(advice.skillId);
      syncOtherSkillField();
    }
    desc.value = draft.value.trim();
    updateDescriptionCount();
    closeModal();
    latestTitle.textContent = '查看上次分析 · 建议' + priorities[currentAdvice.priority].label;
    status.textContent = '已填入草稿，请核对后手动提交。';
    const room = byId('fRoom');
    (room.value.trim() ? desc : room).focus();
  };

  function renderLoading(photoCount) {
    aiModalSub.textContent = photoCount
      ? `正在结合故障描述与 ${photoCount} 张现场照片分析…`
      : '正在根据文字描述分析…';
    aiModalBody.innerHTML = `<div class="ai-modal-loading">
      <div class="ai-loading-title"><span class="ai-spinner"></span>AI 正在分析故障</div>
      <p class="ai-loading-hint">返回表单将停止本次分析。</p>
      <div class="modal-loading">
        <div class="skeleton" style="height:22px;width:42%"></div>
        <div class="skeleton" style="height:58px"></div>
        <div class="skeleton" style="height:42px;width:88%"></div>
        <div class="skeleton" style="height:42px;width:74%"></div>
      </div>
    </div>`;
  }

  function renderError(message) {
    aiModalSub.textContent = '分析未完成';
    aiModalBody.innerHTML = `<div class="ai-error-box">
      <b>分析失败</b>
      <p>${esc(message || 'AI 暂时无法返回分析，请稍后再试。')}</p>
      <small>你可以点击「重新分析」重试，或直接关闭弹窗提交报修。</small>
    </div>`;
  }

  function showLatest(advice) {
    latestTitle.textContent = '建议' + priorities[advice.priority].label + '报修';
    openResultBtn.dataset.level = advice.priority;
    openResultBtn.classList.remove('hidden');
  }

  async function analyze() {
    const description = desc.value.trim();
    if (!description) {
      closeModal();
      status.textContent = '请先填写故障描述。';
      desc.focus();
      return;
    }
    if (pending) return;
    const checkedCat = catPick.querySelector('input:checked');
    const category = checkedCat ? checkedCat.value : 'PLUMBING';
    const photos = aiImages();
    const form = new FormData();
    form.append('category', category);
    form.append('description', description);
    photos.forEach(file => form.append('photos', file));

    clearAdvice();
    aiModalReanalyze.disabled = true;
    openResultBtn.classList.add('hidden');
    status.textContent = '';
    renderLoading(photos.length);
    openModal();

    const request = new AbortController();
    pending = request;
    analyzeBtn.disabled = true;
    analyzeBtn.textContent = '分析中…';
    try {
      const advice = await window.api('/api/repair-assistant', { method: 'POST', body: form, signal: request.signal });
      if (pending !== request) return;
      if (!Object.hasOwn(priorities, advice.priority)) {
        throw new Error('无法识别分析结果，请重试。');
      }
      currentAdvice = advice;
      currentPhotoCount = photos.length;
      showAdvice(advice);
      showLatest(advice);
      pending = null;
      resetAnalyzeButton();
    } catch (error) {
      if (pending !== request) return;
      pending = null;
      clearAdvice();
      resetAnalyzeButton();
      renderError(error.message);
    }
  }

  analyzeBtn.onclick = analyze;
  aiModalReanalyze.onclick = analyze;
  aiModalClose.onclick = closeModal;
  aiModalCloseBtn.onclick = closeModal;
  aiModal.addEventListener('click', event => {
    if (event.target === aiModal) closeModal();
  });
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape' && !aiModal.classList.contains('hidden')) closeModal();
  });
  openResultBtn.onclick = () => {
    if (!currentAdvice) return;
    syncFormContext();
    openModal();
  };
})();
