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

  const PRIORITY_META = {
    ROUTINE: {
      badge: '可先简单排查',
      latest: '已生成分析 · 可先简单排查',
      hint: '部分小问题可能通过安全自查解决；未解决请直接提交报修。'
    },
    URGENT: {
      badge: '建议尽快报修',
      latest: '已生成分析 · 建议尽快报修',
      hint: '请勿自行拆修，尽快提交报修并联系值班维修。'
    },
    STOP: {
      badge: '请勿自行处理',
      latest: '已生成分析 · 请先确保安全',
      hint: '先远离故障设备，按安全提醒处理并立即联系宿管或值班维修。'
    }
  };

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
  const metaOf = priority => PRIORITY_META[priority] || { badge: '初步判断', latest: '已生成分析', hint: '结果仅供参考，请以现场检查和维修人员判断为准。' };

  function updatePhotoInfo() {
    const all = files.length;
    const supported = files.filter(isAiImage).length;
    if (!all) {
      photoInfo.textContent = '未选择照片 · 仅根据文字分析';
    } else if (!supported) {
      photoInfo.textContent = `已选 ${all} 张照片 · AI 仅支持 JPG / PNG，本次按文字分析`;
    } else if (supported > 3) {
      photoInfo.textContent = `左侧共 ${all} 张 · AI 读取前 3 张 JPG / PNG`;
    } else {
      photoInfo.textContent = `将使用左侧 ${supported} 张照片一起分析`;
    }
  }

  function resetAnalyzeButton() {
    analyzeBtn.disabled = false;
    analyzeBtn.textContent = currentAdvice ? '↻ 重新分析' : '✦ AI 分析故障';
  }

  function openModal() {
    aiModal.classList.remove('hidden');
    document.body.style.overflow = 'hidden';
  }

  function closeModal() {
    if (pending) {
      pending.abort();
      pending = null;
      resetAnalyzeButton();
    }
    aiModal.classList.add('hidden');
    document.body.style.overflow = '';
  }

  function clearAdvice() {
    currentAdvice = null;
    currentPhotoCount = 0;
    openResultBtn.classList.add('hidden');
    latestTitle.textContent = '已生成分析';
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

  function listHtml(items, fallback) {
    const list = Array.isArray(items) && items.length ? items : fallback;
    return list.map(item => `<li>${esc(item)}</li>`).join('');
  }

  function checksHtml(checks, priority) {
    if (Array.isArray(checks) && checks.length) {
      return '<ol class="ai-check-list">' + checks.map(item =>
        `<li><b>${esc(item.title)}</b><span>${esc(item.detail)}</span></li>`).join('') + '</ol>';
    }
    return `<p class="ai-empty">${priority === 'ROUTINE'
      ? '暂时没有适合自行操作的排查项，请直接提交报修并等待维修员处理。'
      : '当前情况不建议自行排查，请直接提交报修并等待维修员处理。'}</p>`;
  }

  function showAdvice(advice) {
    const meta = metaOf(advice.priority);
    const source = advice.source === 'safety' ? '安全提示' : 'AI 初步分析';
    aiModalSub.textContent = `${source} · 结果仅供参考${currentPhotoCount ? ` · 结合 ${currentPhotoCount} 张现场照片` : ' · 仅根据文字描述'}`;
    const risks = Array.isArray(advice.risks) && advice.risks.length
      ? advice.risks
      : ['处理前先远离故障设备，不要湿手触碰电器或自行拆修。'];
    const stopBanner = advice.priority === 'STOP'
      ? '<div class="ai-stop-banner"><svg class="ic"><use href="#i-shield"/></svg><div><b>请先确保安全，不要自行处理</b><span>请远离故障设备，必要时先撤离并联系宿管或值班维修。</span></div></div>'
      : '';
    aiModalBody.innerHTML = `${stopBanner}
      <section class="ai-verdict priority-${esc(advice.priority)}">
        <span class="advice-badge">${meta.badge}</span>
        <p>${meta.hint}</p>
      </section>
      <div class="ai-advice-cols">
        <div class="ai-advice-col">
          <section class="ai-panel"><h4><span class="ai-step-no">1</span>故障分析</h4><p>${esc(advice.summary)}</p></section>
          <section class="ai-panel"><h4><span class="ai-step-no">2</span>可能原因</h4><ul>${listHtml(advice.causes, ['具体原因需要现场进一步确认'])}</ul></section>
        </div>
        <div class="ai-advice-col">
          <section class="ai-panel"><h4><span class="ai-step-no">3</span>先做这几步简单排查</h4>${checksHtml(advice.checks, advice.priority)}</section>
          <section class="ai-panel risk-panel"><h4><span class="ai-step-no">4</span>安全提醒 · 规避风险</h4><ul>${listHtml(risks)}</ul></section>
        </div>
      </div>
      <details class="ai-panel ai-tech-panel">
        <summary>
          <span class="ai-tech-title"><span class="ai-step-no">5</span>给维修员的提示</span>
          <span class="ai-tech-toggle"></span>
        </summary>
        <p>${esc(advice.technician)}</p>
      </details>`;
  }

  function renderLoading(photoCount) {
    aiModalSub.textContent = photoCount
      ? `正在结合故障描述与 ${photoCount} 张现场照片分析…`
      : '正在根据文字描述分析…';
    aiModalBody.innerHTML = `<div class="ai-modal-loading">
      <div class="ai-loading-title"><span class="ai-spinner"></span>AI 正在分析故障</div>
      <p class="ai-loading-hint">通常需要几秒，请稍候；也可以关闭弹窗继续填写报修。</p>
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
    latestTitle.textContent = metaOf(advice.priority).latest;
    openResultBtn.classList.remove('hidden');
  }

  async function analyze() {
    const description = desc.value.trim();
    if (!description) {
      closeModal();
      status.textContent = '请先在左侧填写故障描述。';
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

    currentAdvice = null;
    currentPhotoCount = photos.length;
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
      pending = null;
      currentAdvice = advice;
      currentPhotoCount = photos.length;
      showAdvice(advice);
      showLatest(advice);
      resetAnalyzeButton();
    } catch (error) {
      if (pending !== request) return;
      pending = null;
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
    showAdvice(currentAdvice);
    openModal();
  };
})();