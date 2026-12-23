(() => {
  const byId = id => document.getElementById(id);
  const submit = byId('analyzeBtn');
  const status = byId('aiStatus');
  const result = byId('aiResult');
  const desc = byId('fDesc');
  const catPick = byId('catPick');
  const photoInfo = byId('aiPhotoInfo');
  if (!submit || !status || !result || !desc || !catPick || !photoInfo) return;

  let files = [];
  let pending = null;

  const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  const isAiImage = file => {
    const nameOk = /\.(jpe?g|png)$/i.test(file.name || '');
    const typeOk = ['image/jpeg', 'image/png'].includes(file.type);
    return (nameOk || typeOk) && file.size > 0 && file.size <= 5 * 1024 * 1024;
  };

  function aiImages() {
    return files.filter(isAiImage).slice(0, 3);
  }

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

  function invalidate() {
    pending?.abort();
    pending = null;
    submit.disabled = false;
    submit.textContent = '✦ AI 分析故障';
    status.textContent = '';
    result.replaceChildren();
    result.classList.add('hidden');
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
    const meta = {
      ROUTINE: { badge: '可先简单排查', hint: '部分小问题可能通过安全自查解决；未解决请直接提交报修。' },
      URGENT: { badge: '建议尽快报修', hint: '请勿自行拆修，尽快提交报修并联系值班维修。' },
      STOP: { badge: '请勿自行处理', hint: '先远离故障设备，按下方安全提醒处理并立即联系宿管或值班维修。' }
    }[advice.priority] || { badge: '初步判断', hint: '结果仅供参考，请以现场检查和维修人员判断为准。' };
    const source = advice.source === 'safety' ? '安全提示' : 'AI 分析 · 仅供参考';
    const risks = Array.isArray(advice.risks) && advice.risks.length
      ? advice.risks
      : ['处理前先远离故障设备，不要湿手触碰电器或自行拆修。'];
    result.innerHTML = `<section class="advice priority-${esc(advice.priority)}">
      <header class="advice-head">
        <span class="advice-kicker">${source}</span>
        <span class="advice-badge">${meta.badge}</span>
      </header>
      <p class="advice-hint">${meta.hint}</p>
      <div class="advice-block"><h4>1. 故障分析</h4><p>${esc(advice.summary)}</p></div>
      <div class="advice-block"><h4>2. 可能原因</h4><ul>${listHtml(advice.causes, ['具体原因需要现场进一步确认'])}</ul></div>
      <div class="advice-block"><h4>3. 先做这几步简单排查</h4>${checksHtml(advice.checks, advice.priority)}</div>
      <div class="advice-block risk-box"><h4>4. 安全提醒 · 规避风险</h4><ul>${listHtml(risks)}</ul></div>
      <div class="advice-block"><h4>5. 给维修员的提示</h4><p>${esc(advice.technician)}</p></div>
    </section>`;
    result.classList.remove('hidden');
  }

  submit.onclick = async () => {
    const description = desc.value.trim();
    if (!description) {
      status.textContent = '请先在左侧填写故障描述。';
      desc.focus();
      return;
    }
    const checkedCat = catPick.querySelector('input:checked');
    const category = checkedCat ? checkedCat.value : 'PLUMBING';
    const photos = aiImages();
    const form = new FormData();
    form.append('category', category);
    form.append('description', description);
    photos.forEach(file => form.append('photos', file));
    invalidate();

    const request = new AbortController();
    pending = request;
    submit.disabled = true;
    submit.textContent = '分析中…';
    status.textContent = photos.length
      ? `正在结合文字和 ${photos.length} 张现场照片分析，通常需要几秒。`
      : '正在根据文字分析，通常需要几秒。';
    try {
      const advice = await window.api('/api/repair-assistant', { method: 'POST', body: form, signal: request.signal });
      if (pending !== request) return;
      status.textContent = '分析已完成，结果仅供参考；未解决请直接提交报修。';
      showAdvice(advice);
    } catch (error) {
      if (pending === request) status.textContent = error.message || '分析失败，请稍后再试。';
    } finally {
      if (pending === request) {
        pending = null;
        submit.disabled = false;
        submit.textContent = '✦ 重新分析';
      }
    }
  };
})();