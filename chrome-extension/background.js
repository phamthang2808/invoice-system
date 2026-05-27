// background.js — Service Worker v2.0
// Handles: screenshot capture, API calls to backend, history management

const API_BASE = 'http://localhost:8080/api';

// ─── Install ──────────────────────────────────────────────────────
chrome.runtime.onInstalled.addListener(() => {
  console.log('[Invoice OCR] Extension v2.0 installed');
  chrome.storage.sync.set({ apiUrl: API_BASE, bboxActive: false });

  // Context menu
  chrome.contextMenus.create({
    id: 'invoice-ocr',
    title: '🔍 OCR vùng này (Invoice OCR)',
    contexts: ['all'],
  });
});

// Context menu handler
chrome.contextMenus.onClicked.addListener((info, tab) => {
  if (info.menuItemId === 'invoice-ocr') {
    chrome.tabs.sendMessage(tab.id, { action: 'toggleBboxMode', enabled: true });
  }
});

// ─── Message Router ───────────────────────────────────────────────
chrome.runtime.onMessage.addListener((msg, sender, sendResponse) => {
  switch (msg.action) {

    case 'captureRegion':
      captureAndOcrRegion(msg.box, sender.tab)
        .then(result => sendResponse({ ok: true, result }))
        .catch(err  => sendResponse({ ok: false, error: err.message }));
      return true;

    case 'captureAllRegions':
      captureAndOcrAllRegions(msg.boxes, sender.tab)
        .then(results => sendResponse({ ok: true, results }))
        .catch(err    => sendResponse({ ok: false, error: err.message }));
      return true;

    case 'saveHistory':
      saveToHistory(msg.result);
      sendResponse({ ok: true });
      break;

    case 'getHistory':
      getHistory().then(h => sendResponse({ ok: true, history: h }));
      return true;

    case 'openApp':
      chrome.tabs.create({ url: 'http://localhost:5173' });
      sendResponse({ ok: true });
      break;

    case 'bboxModeOff':
      chrome.storage.local.set({ bboxActive: false });
      sendResponse({ ok: true });
      break;
  }
});

// ─── Screenshot + Crop + OCR ──────────────────────────────────────
async function captureAndOcrRegion(box, tab) {
  // 1. Capture visible tab as PNG (only possible from background/SW)
  const dataUrl = await chrome.tabs.captureVisibleTab(tab.windowId, {
    format: 'png',
    quality: 100,
  });

  // 2. Crop the bbox region using OffscreenCanvas
  const croppedBase64 = await cropImage(dataUrl, box, tab);

  // 3. Call backend OCR API
  const result = await callOcrApi(croppedBase64, tab.url, null);
  return result;
}

async function captureAndOcrAllRegions(boxes, tab) {
  // Capture once, then crop each box individually
  const dataUrl = await chrome.tabs.captureVisibleTab(tab.windowId, {
    format: 'png',
    quality: 100,
  });

  const results = [];
  for (const box of boxes) {
    const croppedBase64 = await cropImage(dataUrl, box, tab);
    const result = await callOcrApi(croppedBase64, tab.url, null);
    results.push(result);
  }
  return results;
}

async function cropImage(dataUrl, box, tab) {
  // Use OffscreenCanvas (available in Service Workers in Chrome 109+)
  try {
    const response = await fetch(dataUrl);
    const blob = await response.blob();
    const imageBitmap = await createImageBitmap(blob);

    // Account for device pixel ratio
    const dpr = tab.width ? (imageBitmap.width / tab.width) : 1;
    const cropX = Math.max(0, Math.round(box.x * dpr));
    const cropY = Math.max(0, Math.round(box.y * dpr));
    const cropW = Math.min(Math.round(box.w * dpr), imageBitmap.width  - cropX);
    const cropH = Math.min(Math.round(box.h * dpr), imageBitmap.height - cropY);

    const canvas = new OffscreenCanvas(cropW, cropH);
    const ctx    = canvas.getContext('2d');
    ctx.drawImage(imageBitmap, cropX, cropY, cropW, cropH, 0, 0, cropW, cropH);

    const croppedBlob = await canvas.convertToBlob({ type: 'image/png' });
    const arrayBuffer = await croppedBlob.arrayBuffer();
    const bytes       = new Uint8Array(arrayBuffer);
    let binary = '';
    bytes.forEach(b => binary += String.fromCharCode(b));
    return btoa(binary);

  } catch (err) {
    // Fallback: return full screenshot base64
    console.warn('[Invoice OCR] Crop failed, using full screenshot:', err);
    return dataUrl.split(',')[1];
  }
}

async function callOcrApi(base64Image, sourceUrl, documentId) {
  const settings  = await chrome.storage.sync.get(['apiUrl', 'authToken']);
  const apiUrl    = settings.apiUrl || API_BASE;
  const authToken = settings.authToken || '';

  const body = JSON.stringify({
    imageBase64: base64Image,
    sourceUrl:   sourceUrl,
    documentId:  documentId,
  });

  const headers = {
    'Content-Type': 'application/json',
  };
  if (authToken) headers['Authorization'] = `Bearer ${authToken}`;

  const response = await fetch(`${apiUrl}/ocr/extract-region`, {
    method:  'POST',
    headers,
    body,
  });

  if (!response.ok) {
    const text = await response.text();
    throw new Error(`API ${response.status}: ${text}`);
  }

  const json = await response.json();
  return json.data || json;
}

// ─── History ──────────────────────────────────────────────────────
async function saveToHistory(result) {
  const { ocrHistory = [] } = await chrome.storage.local.get('ocrHistory');
  const entry = {
    id:        result.id,
    timestamp: new Date().toISOString(),
    fields:    result.extractedFields || {},
    text:      (result.fullText || '').substring(0, 200),
    confidence: result.confidence,
    status:    result.status,
  };
  ocrHistory.unshift(entry);
  // Keep last 20 entries
  if (ocrHistory.length > 20) ocrHistory.splice(20);
  await chrome.storage.local.set({ ocrHistory });
}

async function getHistory() {
  const { ocrHistory = [] } = await chrome.storage.local.get('ocrHistory');
  return ocrHistory;
}