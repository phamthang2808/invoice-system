// popup.js — v2.0
let bboxActive = false;
let bboxCount  = 0;
let currentTab = null;

// ─── Init ──────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', async () => {
  await loadSettings();
  await restoreState();
  setupTabs();
  setupButtons();
  checkApiHealth();
  loadHistory();

  // Get current tab
  const tabs = await chrome.tabs.query({ active: true, currentWindow: true });
  currentTab = tabs[0] || null;
});

// ─── Tab Navigation ───────────────────────────────────────────────
function setupTabs() {
  document.querySelectorAll('.tab-btn').forEach(btn => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.panel').forEach(p => p.classList.remove('active'));
      btn.classList.add('active');
      const panel = document.getElementById('panel-' + btn.dataset.tab);
      if (panel) panel.classList.add('active');

      if (btn.dataset.tab === 'history') loadHistory();
    });
  });
}

// ─── Settings ─────────────────────────────────────────────────────
async function loadSettings() {
  const { authToken, apiUrl } = await chrome.storage.sync.get(['authToken', 'apiUrl']);
  if (authToken) document.getElementById('input-token').value = authToken;
  if (apiUrl)    document.getElementById('input-api-url').value = apiUrl;
}

async function restoreState() {
  const { bboxActive: active, bboxCount: count } = await chrome.storage.local.get(['bboxActive', 'bboxCount']);
  if (active) setBboxUI(true);
  if (count)  updateCounter(count);
}

// ─── Buttons ──────────────────────────────────────────────────────
function setupButtons() {
  // OCR Tab
  document.getElementById('btn-toggle-bbox').onclick = toggleBboxMode;
  document.getElementById('btn-ocr-all').onclick     = runOcrAll;
  document.getElementById('btn-clear-all').onclick   = clearAllBoxes;
  document.getElementById('btn-open-app').onclick    = () =>
    chrome.tabs.create({ url: 'http://localhost:5173' });

  // History Tab
  document.getElementById('btn-clear-history').onclick = clearHistory;

  // Settings Tab
  document.getElementById('btn-save-settings').onclick  = saveSettings;
  document.getElementById('btn-get-token').onclick       = getTokenFromApp;
}

// ─── Bbox Mode ────────────────────────────────────────────────────
async function toggleBboxMode() {
  if (!currentTab) return;

  bboxActive = !bboxActive;
  setBboxUI(bboxActive);

  try {
    await chrome.tabs.sendMessage(currentTab.id, {
      action:  'toggleBboxMode',
      enabled: bboxActive,
    });
    await chrome.storage.local.set({ bboxActive });
  } catch (err) {
    // Content script might not be loaded on this page
    showStatus('Không thể inject vào trang này. Hãy thử tải lại trang.', 'error');
    bboxActive = false;
    setBboxUI(false);
  }

  // Poll bbox count when active
  if (bboxActive) startPollingCount();
}

function setBboxUI(active) {
  const btn  = document.getElementById('btn-toggle-bbox');
  const dot  = document.getElementById('bbox-dot');
  const text = document.getElementById('bbox-status-text');
  const ocrBtn   = document.getElementById('btn-ocr-all');
  const clearBtn = document.getElementById('btn-clear-all');

  if (active) {
    btn.innerHTML  = '⏸ Dừng chế độ vẽ';
    btn.style.background = 'linear-gradient(135deg, #f39c12, #e67e22)';
    dot.classList.add('active');
    text.textContent = 'Bbox mode: Đang hoạt động';
    ocrBtn.disabled   = false;
    clearBtn.disabled = false;
  } else {
    btn.innerHTML  = '✏️ Bật chế độ vẽ vùng';
    btn.style.background = '';
    dot.classList.remove('active');
    text.textContent = 'Bbox mode: Tắt';
  }
}

let pollTimer = null;
function startPollingCount() {
  clearInterval(pollTimer);
  pollTimer = setInterval(async () => {
    if (!bboxActive || !currentTab) { clearInterval(pollTimer); return; }
    try {
      const resp = await chrome.tabs.sendMessage(currentTab.id, { action: 'getBoxes' });
      if (resp && resp.boxes) updateCounter(resp.boxes.length);
    } catch (_) {}
  }, 800);
}

function updateCounter(n) {
  bboxCount = n;
  document.getElementById('bbox-count').textContent = n;
  chrome.storage.local.set({ bboxCount: n });
}

// ─── OCR Actions ──────────────────────────────────────────────────
async function runOcrAll() {
  if (!currentTab) return;
  showStatus('Đang xử lý OCR...', 'info');

  try {
    const resp = await chrome.tabs.sendMessage(currentTab.id, { action: 'getBoxes' });
    if (!resp?.boxes?.length) {
      showStatus('Chưa có vùng nào. Hãy vẽ bounding box trước.', 'error');
      return;
    }

    const ocrResp = await chrome.runtime.sendMessage({
      action: 'captureAllRegions',
      boxes:  resp.boxes,
      tabId:  currentTab.id,
    });

    if (ocrResp?.ok && ocrResp.results) {
      const total = ocrResp.results.length;
      const fields = Object.keys(
        Object.assign({}, ...ocrResp.results.map(r => r.extractedFields || {}))
      ).length;
      showStatus(`✅ OCR thành công ${total} vùng, trích xuất ${fields} trường`, 'success');
      loadHistory();
    } else {
      showStatus(ocrResp?.error || 'OCR thất bại', 'error');
    }
  } catch (err) {
    showStatus('Lỗi: ' + err.message, 'error');
  }
}

async function clearAllBoxes() {
  if (!currentTab) return;
  await chrome.tabs.sendMessage(currentTab.id, { action: 'clearBoxes' });
  updateCounter(0);
  showStatus('Đã xóa tất cả vùng', 'info');
}

// ─── History ──────────────────────────────────────────────────────
async function loadHistory() {
  const { ocrHistory = [] } = await chrome.storage.local.get('ocrHistory');
  const container = document.getElementById('history-list');

  if (!ocrHistory.length) {
    container.innerHTML = `
      <div class="history-empty">
        <div class="history-empty-icon">📭</div>
        <div>Chưa có kết quả OCR nào</div>
        <div style="font-size:11px;margin-top:4px;color:#64748b">Vẽ vùng bbox và chạy OCR để bắt đầu</div>
      </div>`;
    return;
  }

  container.innerHTML = ocrHistory.map((item, i) => {
    const conf = Math.round((item.confidence || 0) * 100);
    const confColor = conf >= 90 ? '#27ae60' : conf >= 70 ? '#f39c12' : '#e74c3c';
    const fieldChips = Object.entries(item.fields || {}).slice(0, 4)
      .map(([k, v]) => `<span class="history-field-chip">${k}: ${String(v).substring(0,20)}</span>`)
      .join('');
    const time = new Date(item.timestamp).toLocaleString('vi-VN');

    return `
      <div class="history-item" data-id="${item.id || ''}" onclick="openHistoryItem('${item.id || ''}')">
        <div class="history-item-header">
          <span class="history-time">${time}</span>
          <span class="history-confidence" style="color:${confColor};background:${confColor}22">${conf}%</span>
        </div>
        <div class="history-fields">${fieldChips || '<span style="color:#64748b;font-size:11px">Không có trường cụ thể</span>'}</div>
        ${item.text ? `<div class="history-text">${escHtml(item.text)}</div>` : ''}
      </div>`;
  }).join('');
}

function openHistoryItem(id) {
  if (id) chrome.tabs.create({ url: `http://localhost:5173/ocr/result/${id}` });
}

async function clearHistory() {
  await chrome.storage.local.set({ ocrHistory: [] });
  loadHistory();
  showStatus('Đã xóa lịch sử', 'info');
}

// ─── Settings ─────────────────────────────────────────────────────
async function saveSettings() {
  const token  = document.getElementById('input-token').value.trim();
  const apiUrl = document.getElementById('input-api-url').value.trim();
  await chrome.storage.sync.set({ authToken: token, apiUrl });
  showStatus('✅ Đã lưu cài đặt', 'success');
  checkApiHealth();
}

async function getTokenFromApp() {
  // Try to read token from the Invoice System tab
  const tabs = await chrome.tabs.query({ url: 'http://localhost:5173/*' });
  if (!tabs.length) {
    showStatus('Hãy mở Invoice System (localhost:5173) trước', 'error');
    return;
  }

  try {
    const results = await chrome.scripting.executeScript({
      target: { tabId: tabs[0].id },
      func: () => localStorage.getItem('accessToken'),
    });
    const token = results[0]?.result;
    if (token) {
      document.getElementById('input-token').value = token;
      await chrome.storage.sync.set({ authToken: token });
      showStatus('✅ Lấy token thành công!', 'success');
    } else {
      showStatus('Không tìm thấy token. Hãy đăng nhập vào Invoice System.', 'error');
    }
  } catch (err) {
    showStatus('Lỗi: ' + err.message, 'error');
  }
}

// ─── API Health Check ─────────────────────────────────────────────
async function checkApiHealth() {
  const { apiUrl, authToken } = await chrome.storage.sync.get(['apiUrl', 'authToken']);
  const url = (apiUrl || 'http://localhost:8080/api') + '/ocr/health';
  const el  = document.getElementById('api-status-text');

  try {
    const headers = {};
    if (authToken) headers['Authorization'] = `Bearer ${authToken}`;
    
    const resp = await fetch(url, { headers, signal: AbortSignal.timeout(3000) });
    if (resp.ok) {
      el.textContent = '✅ Online';
      el.style.color = 'var(--success)';
    } else {
      el.textContent = `⚠️ ${resp.status}`;
      el.style.color = 'var(--warn)';
    }
  } catch (_) {
    el.textContent = '❌ Offline';
    el.style.color = 'var(--error)';
  }
}

// ─── Status Banner ────────────────────────────────────────────────
let statusTimer = null;
function showStatus(msg, type = 'info') {
  const el = document.getElementById('status-banner');
  el.className = type;
  el.textContent = msg;
  el.style.display = 'block';
  clearTimeout(statusTimer);
  statusTimer = setTimeout(() => { el.style.display = 'none'; }, 4000);
}

// ─── Helpers ──────────────────────────────────────────────────────
function escHtml(str) {
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}