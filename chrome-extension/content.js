// content.js — Injected into every page
// Handles: bounding box drawing, screenshot request, result overlay display

let bboxMode = false;
let boxes = [];          // [{x,y,w,h}]
let drawing = false;
let startX = 0, startY = 0;
let canvas = null;

const FIELD_LABELS = {
  invoiceNumber: 'Số hóa đơn',
  invoiceDate:   'Ngày hóa đơn',
  vendorName:    'Nhà cung cấp',
  buyerName:     'Đơn vị mua',
  taxId:         'Mã số thuế',
  totalAmount:   'Tổng tiền',
  vat:           'Thuế GTGT',
  currency:      'Tiền tệ',
};

// ─── Message Router ────────────────────────────────────────────────
chrome.runtime.onMessage.addListener((msg, sender, sendResponse) => {
  switch (msg.action) {
    case 'toggleBboxMode':
      setBboxMode(msg.enabled);
      sendResponse({ ok: true, active: bboxMode });
      break;

    case 'clearBoxes':
      boxes = [];
      redraw();
      sendResponse({ ok: true });
      break;

    case 'getBoxes':
      sendResponse({ ok: true, boxes });
      break;

    case 'showOcrResult':
      showResultTooltip(msg.result, msg.position);
      sendResponse({ ok: true });
      break;

    case 'showLoading':
      showLoading(msg.show);
      sendResponse({ ok: true });
      break;

    case 'captureAndOcr':
      // background already captured the screenshot, now send to API
      sendResponse({ ok: true });
      break;
  }
  return true;
});

// ─── Bbox Mode ────────────────────────────────────────────────────
function setBboxMode(enabled) {
  bboxMode = enabled;
  if (enabled) {
    createCanvas();
    showToolbar();
  } else {
    removeCanvas();
    removeToolbar();
    removeTooltip();
  }
}

function createCanvas() {
  if (canvas) return;
  canvas = document.createElement('canvas');
  canvas.id = 'invoice-ocr-canvas';
  canvas.width  = window.innerWidth;
  canvas.height = window.innerHeight;
  document.body.appendChild(canvas);

  canvas.addEventListener('mousedown', onMouseDown);
  canvas.addEventListener('mousemove', onMouseMove);
  canvas.addEventListener('mouseup',   onMouseUp);

  window.addEventListener('resize', () => {
    if (canvas) {
      canvas.width  = window.innerWidth;
      canvas.height = window.innerHeight;
      redraw();
    }
  });
}

function removeCanvas() {
  if (canvas) { canvas.remove(); canvas = null; }
}

function onMouseDown(e) {
  drawing = true;
  startX  = e.clientX;
  startY  = e.clientY;
}

function onMouseMove(e) {
  if (!drawing || !canvas) return;
  redraw();
  const ctx = canvas.getContext('2d');
  const w = e.clientX - startX;
  const h = e.clientY - startY;
  drawRect(ctx, startX, startY, w, h, 'rgba(102,126,234,0.3)', '#667eea', 2);
}

function onMouseUp(e) {
  if (!drawing) return;
  drawing = false;
  const w = e.clientX - startX;
  const h = e.clientY - startY;

  if (Math.abs(w) > 15 && Math.abs(h) > 15) {
    const box = {
      x: Math.min(startX, e.clientX),
      y: Math.min(startY, e.clientY),
      w: Math.abs(w),
      h: Math.abs(h),
    };
    boxes.push(box);
    redraw();
    showBoxToolbar(box, boxes.length - 1);
  }
}

function redraw() {
  if (!canvas) return;
  const ctx = canvas.getContext('2d');
  ctx.clearRect(0, 0, canvas.width, canvas.height);
  boxes.forEach((b, i) => {
    drawRect(ctx, b.x, b.y, b.w, b.h, 'rgba(102,126,234,0.15)', '#667eea', 2);
    ctx.fillStyle = '#667eea';
    ctx.font = 'bold 13px -apple-system, sans-serif';
    ctx.fillText(`#${i + 1}`, b.x + 6, b.y + 18);
  });
}

function drawRect(ctx, x, y, w, h, fill, stroke, lineWidth) {
  ctx.fillStyle   = fill;
  ctx.strokeStyle = stroke;
  ctx.lineWidth   = lineWidth;
  ctx.beginPath();
  ctx.roundRect ? ctx.roundRect(x, y, w, h, 4) : ctx.rect(x, y, w, h);
  ctx.fill();
  ctx.stroke();
}

// ─── Floating Toolbar ────────────────────────────────────────────
function showToolbar() {
  removeToolbar();
  const toolbar = document.createElement('div');
  toolbar.id = 'invoice-ocr-toolbar';
  toolbar.className = 'invoice-ocr-toolbar';
  toolbar.innerHTML = `
    <button id="ocr-btn-ocrall">🔍 OCR tất cả vùng (${boxes.length})</button>
    <button id="ocr-btn-clear" class="secondary">🗑 Xóa tất cả</button>
    <button id="ocr-btn-exit"  class="secondary">✕ Thoát</button>
  `;
  document.body.appendChild(toolbar);

  toolbar.querySelector('#ocr-btn-ocrall').onclick = () => ocrAllBoxes();
  toolbar.querySelector('#ocr-btn-clear').onclick  = () => { boxes = []; redraw(); updateToolbarCount(); };
  toolbar.querySelector('#ocr-btn-exit').onclick   = () => {
    chrome.runtime.sendMessage({ action: 'bboxModeOff' });
    setBboxMode(false);
  };
}

function updateToolbarCount() {
  const btn = document.querySelector('#ocr-btn-ocrall');
  if (btn) btn.textContent = `🔍 OCR tất cả vùng (${boxes.length})`;
}

function showBoxToolbar(box, idx) {
  // small inline button near the box
  const old = document.getElementById('ocr-box-btn-' + idx);
  if (old) old.remove();

  const btn = document.createElement('button');
  btn.id = 'ocr-box-btn-' + idx;
  btn.className = 'invoice-ocr-toolbar';
  btn.style.cssText = `
    position:fixed; left:${box.x}px; top:${box.y + box.h + 4}px;
    z-index:2147483645; padding:6px 12px; font-size:12px;
  `;
  btn.textContent = `OCR vùng #${idx + 1}`;
  btn.onclick = () => ocrBox(box, idx);
  document.body.appendChild(btn);

  // Auto-remove after 8s
  setTimeout(() => btn.remove(), 8000);
  updateToolbarCount();
}

function removeToolbar() {
  document.getElementById('invoice-ocr-toolbar')?.remove();
  document.querySelectorAll('[id^="ocr-box-btn-"]').forEach(el => el.remove());
}

// ─── OCR Actions ──────────────────────────────────────────────────
async function ocrBox(box, idx) {
  showLoading(true);
  removeTooltip();

  try {
    // Request screenshot from background (only bg can call captureVisibleTab)
    const response = await chrome.runtime.sendMessage({
      action: 'captureRegion',
      box: { x: box.x, y: box.y, w: box.w, h: box.h },
    });

    if (response && response.ok && response.result) {
      showResultTooltip(response.result, { x: box.x + box.w + 12, y: box.y });
    } else {
      showError(response?.error || 'OCR thất bại');
    }
  } catch (err) {
    showError(err.message);
  } finally {
    showLoading(false);
  }
}

async function ocrAllBoxes() {
  if (boxes.length === 0) {
    showError('Chưa có vùng nào. Hãy vẽ bounding box trước.');
    return;
  }
  showLoading(true);
  removeTooltip();

  try {
    const response = await chrome.runtime.sendMessage({
      action: 'captureAllRegions',
      boxes: boxes,
    });

    if (response && response.ok && response.results) {
      // Show combined results
      const combined = {
        fullText: response.results.map(r => r.fullText || '').join('\n---\n'),
        extractedFields: Object.assign({}, ...response.results.map(r => r.extractedFields || {})),
        confidence: response.results.reduce((s, r) => s + (r.confidence || 0), 0) / response.results.length,
        provider: 'google_vision',
        status: 'completed',
      };
      showResultTooltip(combined, { x: 20, y: 80 });
    } else {
      showError(response?.error || 'OCR thất bại');
    }
  } catch (err) {
    showError(err.message);
  } finally {
    showLoading(false);
  }
}

// ─── Result Tooltip ───────────────────────────────────────────────
function showResultTooltip(result, pos) {
  removeTooltip();

  const fields  = result.extractedFields || {};
  const hasFields = Object.keys(fields).length > 0;
  const confidence = Math.round((result.confidence || 0) * 100);
  const confColor = confidence >= 90 ? '#27ae60' : confidence >= 70 ? '#f39c12' : '#e74c3c';

  const fieldRows = hasFields
    ? Object.entries(fields).map(([k, v]) =>
        `<div class="ocr-field-row">
           <span class="ocr-field-label">${FIELD_LABELS[k] || k}</span>
           <span class="ocr-field-value">${v}</span>
         </div>`
      ).join('')
    : `<div style="color:#94a3b8;font-size:12px">Không trích xuất được trường cụ thể</div>`;

  const tooltip = document.createElement('div');
  tooltip.id = 'invoice-ocr-tooltip';
  tooltip.className = 'invoice-ocr-tooltip';
  tooltip.innerHTML = `
    <div class="ocr-tooltip-header">
      <span class="ocr-tooltip-title">✨ Kết quả OCR</span>
      <button class="ocr-tooltip-close" id="ocr-close-btn">✕</button>
    </div>
    ${fieldRows}
    ${result.fullText ? `<div class="ocr-raw-text">${escHtml(result.fullText.substring(0, 500))}${result.fullText.length > 500 ? '...' : ''}</div>` : ''}
    <div class="ocr-confidence">
      <span>Confidence:</span>
      <div class="ocr-confidence-bar">
        <div class="ocr-confidence-fill" style="width:${confidence}%;background:${confColor}"></div>
      </div>
      <span style="color:${confColor};font-weight:600">${confidence}%</span>
    </div>
    <div style="margin-top:10px;display:flex;gap:6px">
      <button id="ocr-copy-btn" style="flex:1;padding:6px;background:rgba(102,126,234,0.2);border:1px solid #667eea;color:#a5b4fc;border-radius:6px;cursor:pointer;font-size:11px">📋 Copy text</button>
      <button id="ocr-view-btn" style="flex:1;padding:6px;background:rgba(102,126,234,0.2);border:1px solid #667eea;color:#a5b4fc;border-radius:6px;cursor:pointer;font-size:11px">🔗 Xem trong app</button>
    </div>
  `;

  // Position tooltip — keep within viewport
  const vw = window.innerWidth, vh = window.innerHeight;
  let left = (pos?.x || 100), top = (pos?.y || 100);
  if (left + 380 > vw) left = vw - 390;
  if (top + 400 > vh)  top  = vh - 420;
  tooltip.style.left = Math.max(10, left) + 'px';
  tooltip.style.top  = Math.max(10, top)  + 'px';

  document.body.appendChild(tooltip);

  tooltip.querySelector('#ocr-close-btn').onclick  = removeTooltip;
  tooltip.querySelector('#ocr-copy-btn').onclick   = () => {
    const text = result.fullText || JSON.stringify(fields, null, 2);
    navigator.clipboard.writeText(text).then(() => {
      const btn = tooltip.querySelector('#ocr-copy-btn');
      btn.textContent = '✅ Đã copy!';
      setTimeout(() => { btn.textContent = '📋 Copy text'; }, 2000);
    });
  };
  tooltip.querySelector('#ocr-view-btn').onclick = () => {
    if (result.id) {
      chrome.tabs.create({ url: `http://localhost:5173/ocr/result/${result.id}` });
    } else {
      chrome.runtime.sendMessage({ action: 'openApp' });
    }
  };

  // Save to history
  chrome.runtime.sendMessage({ action: 'saveHistory', result });
}

function removeTooltip() {
  document.getElementById('invoice-ocr-tooltip')?.remove();
}

// ─── Loading Overlay ──────────────────────────────────────────────
function showLoading(show) {
  document.getElementById('invoice-ocr-loading')?.remove();
  if (!show) return;

  const el = document.createElement('div');
  el.id = 'invoice-ocr-loading';
  el.className = 'invoice-ocr-loading';
  el.innerHTML = `
    <div class="spinner"></div>
    <div style="font-size:14px;font-weight:600;margin-bottom:4px">Đang xử lý OCR...</div>
    <div style="font-size:12px;color:#94a3b8">Google Vision AI</div>
  `;
  document.body.appendChild(el);
}

// ─── Helpers ──────────────────────────────────────────────────────
function showError(msg) {
  removeTooltip();
  const el = document.createElement('div');
  el.className = 'invoice-ocr-tooltip';
  el.style.cssText = 'top:20px;right:20px;border:1px solid #ef4444;';
  el.innerHTML = `<div style="color:#ef4444;font-weight:600">❌ Lỗi</div><div style="margin-top:6px;font-size:12px">${escHtml(msg)}</div>`;
  el.id = 'invoice-ocr-tooltip';
  document.body.appendChild(el);
  setTimeout(removeTooltip, 5000);
}

function escHtml(str) {
  return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

console.log('[Invoice OCR] Content script v2.0 loaded');