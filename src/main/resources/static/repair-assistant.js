(() => {
  const input = $('photos');
  const submit = $('analyzeBtn');
  const status = $('aiStatus');
  const result = $('aiResult');
  const MAX_IMAGE_SIZE = 5 * 1024 * 1024;
  let images = [];
  let pending = null;

  function invalidate() {
    pending?.abort();
    pending = null;
    submit.disabled = false;
    submit.textContent = '✦ 开始分析';
    status.textContent = '';
    result.replaceChildren();
    result.hidden = true;
  }

  function renderPhotos() {
    $('photoList').replaceChildren(...images.map((image, index) => {
      const preview = document.createElement('div');
      preview.className = 'preview';
      const thumbnail = document.createElement('img');
      thumbnail.src = image.url;
      thumbnail.alt = '故障照片 ' + (index + 1);
      const remove = document.createElement('button');
      remove.type = 'button';
      remove.className = 'ghost small';
      remove.textContent = '移除';
      remove.setAttribute('aria-label', '移除照片 ' + (index + 1));
      remove.onclick = () => {
        URL.revokeObjectURL(image.url);
        images = images.filter(item => item !== image);
        renderPhotos();
        invalidate();
        input.focus();
      };
      preview.append(thumbnail, remove);
      return preview;
    }));
  }

  input.addEventListener('change', () => {
    const files = Array.from(input.files);
    input.value = '';
    if (!files.length) return;
    invalidate();
    if (images.length + files.length > 3) {
      status.textContent = '最多添加 3 张照片，请先移除已有照片。';
      return;
    }
    if (files.some(file => !/\.(jpe?g|png)$/i.test(file.name) || file.size === 0 || file.size > MAX_IMAGE_SIZE)) {
      status.textContent = '请选择不超过 5 MB 的 JPG 或 PNG 图片。';
      return;
    }
    images.push(...files.map(file => ({file, url: URL.createObjectURL(file)})));
    renderPhotos();
  });

  $('description').addEventListener('input', invalidate);
  $('category').addEventListener('change', invalidate);
  document.addEventListener('repair:reset', () => {
    images.forEach(image => URL.revokeObjectURL(image.url));
    images = [];
    input.value = '';
    renderPhotos();
    invalidate();
  });

  function showAdvice(advice) {
    const severity = {ROUTINE: '初步判断', URGENT: '请尽快联系宿管或值班维修', STOP: '暂缓自检 · 优先处理安全风险'};
    const checks = advice.checks.length
      ? '<h4>你可以安全自检</h4><ul>' + advice.checks.map(item => '<li>' + esc(item) + '</li>').join('') + '</ul>'
      : '';
    const source = advice.source === 'safety' ? '安全提示' : 'AI 分析 · 以现场检查为准';
    result.innerHTML = `<section class="advice priority-${esc(advice.priority)}">
      <small>${source}</small>
      <h4>${esc(severity[advice.priority])}</h4>
      <p>${esc(advice.assessment)}</p>
      ${checks}
      <h4>建议维修人员现场检查</h4><p>${esc(advice.technician)}</p>
    </section>`;
    result.hidden = false;
  }

  submit.onclick = async () => {
    const description = $('description').value.trim();
    if (!description) {
      status.textContent = '请先填写故障描述。';
      $('description').focus();
      return;
    }
    const form = new FormData();
    form.append('category', $('category').value);
    form.append('description', description);
    images.forEach(image => form.append('photos', image.file));
    invalidate();

    const request = new AbortController();
    pending = request;
    submit.disabled = true;
    submit.textContent = '分析中…';
    status.textContent = '正在分析故障，通常需要几秒。如果着急，可以直接提交报修。';
    try {
      const advice = await api('/api/repair-assistant', {method: 'POST', body: form, signal: request.signal});
      if (pending !== request) return;
      status.textContent = '分析已完成。';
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
