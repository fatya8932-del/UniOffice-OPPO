if (window.pdfjsLib) {
  pdfjsLib.GlobalWorkerOptions.workerSrc = 'https://cloudflare.com';
}

var currentApp = 'WORD', currentMode = 'TEXT', penTool = 'PEN';
var activeWordTable = null, selectedExcelCell = null, selectedSlide = null;
var inkUndoStack = [], inkRedoStack = [];
var savedSelectionRange = null;
var currentZoom = 1.0;

document.addEventListener('selectionchange', function() {
  var sel = window.getSelection();
  if (sel && sel.rangeCount > 0) {
    var range = sel.getRangeAt(0);
    var container = range.commonAncestorContainer;
    var node = container.nodeType === 3 ? container.parentNode : container;
    if (node && node.closest && (node.closest('.doc-body') || node.closest('.ppt-slide') || node.closest('.header-area') || node.closest('.footer-area'))) {
      savedSelectionRange = range.cloneRange();
    }
  }
});

function toggleRibbon() {
  var ribbon = document.getElementById('main-ribbon');
  var btn = document.getElementById('btn-toggle-ribbon');
  ribbon.classList.toggle('collapsed');
  btn.innerText = ribbon.classList.contains('collapsed') ? '▼ กางแถบ' : '▲ ซ่อนแถบ';
}

function switchApp(app) {
  currentApp = app;
  document.body.className = 'mode-' + app.toLowerCase();
  document.getElementById('tab-word').classList.toggle('active', app === 'WORD');
  document.getElementById('tab-excel').classList.toggle('active', app === 'EXCEL');
  document.getElementById('tab-ppt').classList.toggle('active', app === 'PPT');
  document.getElementById('word-workspace').style.display = (app === 'WORD') ? 'flex' : 'none';
  document.getElementById('excel-workspace').style.display = (app === 'EXCEL') ? 'block' : 'none';
  document.getElementById('ppt-workspace').style.display = (app === 'PPT') ? 'flex' : 'none';
  if (app === 'WORD') initAllCanvases();
}

function switchMode(mode) {
  currentMode = mode;
  var btnText = document.getElementById('btn-mode-text');
  var btnPen = document.getElementById('btn-mode-pen');
  if (btnText) btnText.classList.toggle('active-tool', mode === 'TEXT');
  if (btnPen) btnPen.classList.toggle('active-tool', mode === 'PEN');

  document.querySelectorAll('.a4-page').forEach(function(p) {
    var editables = p.querySelectorAll('[contenteditable]');
    var canvas = p.querySelector('.ink-canvas');
    if (mode === 'PEN') {
      if (document.activeElement) document.activeElement.blur();
      editables.forEach(function(el) { el.setAttribute('contenteditable', 'false'); });
      canvas.style.pointerEvents = 'auto';
    } else {
      editables.forEach(function(el) { el.setAttribute('contenteditable', 'true'); });
      canvas.style.pointerEvents = 'none';
    }
  });
}

function selectPenTool(tool) {
  penTool = tool;
  var tools = { PEN: 'tool-pen', HIGHLIGHTER: 'tool-high', ERASER: 'tool-eraser', LINE: 'tool-line', RECT: 'tool-rect', CIRCLE: 'tool-circle' };
  Object.keys(tools).forEach(function(k) {
    var el = document.getElementById(tools[k]);
    if (el) el.classList.toggle('active-tool', k === tool);
  });
}

function initAllCanvases() {
  document.querySelectorAll('.a4-page').forEach(function(page) {
    var canvas = page.querySelector('.ink-canvas');
    var preview = page.querySelector('.preview-canvas');
    var pdfBg = page.querySelector('.pdf-bg-canvas');
    if (canvas.dataset.ready === '1') return;
    canvas.dataset.ready = '1';

    var w = page.offsetWidth || 794, h = page.offsetHeight || 1123;
    var tempImg = canvas.toDataURL();
    canvas.width = w; canvas.height = h;
    preview.width = w; preview.height = h;
    if (!pdfBg.width) { pdfBg.width = w; pdfBg.height = h; }

    var ctx = canvas.getContext('2d'), pCtx = preview.getContext('2d');
    var img = new Image();
    img.onload = function() { ctx.drawImage(img, 0, 0); };
    img.src = tempImg;

    var drawing = false, startX = 0, startY = 0;

    function getPos(e) {
      var rect = canvas.getBoundingClientRect();
      var cx = (e.touches && e.touches.length > 0) ? e.touches[0].clientX : e.clientX;
      var cy = (e.touches && e.touches.length > 0) ? e.touches[0].clientY : e.clientY;
      return { x: (cx - rect.left) / currentZoom, y: (cy - rect.top) / currentZoom };
    }

    function onStart(e) {
      if (currentMode !== 'PEN') return;
      var stylusType = document.getElementById('stylus-type').value;
      if (stylusType === 'ACTIVE_PEN' && e.pointerType && e.pointerType !== 'pen') return;
      if (e.cancelable) e.preventDefault();

      var activeToolNow = (e.buttons === 32 || e.pointerType === 'eraser') ? 'ERASER' : penTool;

      saveInkSnapshot(canvas);
      drawing = true;

      var pos = getPos(e);
      startX = pos.x; startY = pos.y;
      var baseSize = parseFloat(document.getElementById('pen-size').value);
      ctx.lineCap = 'round'; ctx.lineJoin = 'round';
      pCtx.lineCap = 'round'; pCtx.lineJoin = 'round';

      if (activeToolNow === 'ERASER') {
        ctx.globalCompositeOperation = 'destination-out'; ctx.lineWidth = baseSize * 4; ctx.globalAlpha = 1.0;
        ctx.beginPath(); ctx.moveTo(startX, startY);
      } else if (activeToolNow === 'HIGHLIGHTER') {
        ctx.globalCompositeOperation = 'source-over'; ctx.strokeStyle = '#ffeb3b'; ctx.lineWidth = 18; ctx.globalAlpha = 0.35;
        ctx.beginPath(); ctx.moveTo(startX, startY);
      } else if (activeToolNow === 'PEN') {
        ctx.globalCompositeOperation = 'source-over'; ctx.strokeStyle = document.getElementById('pen-color').value;
        ctx.lineWidth = (e.pointerType === 'pen' && e.pressure > 0) ? baseSize * (e.pressure * 1.4) : baseSize; ctx.globalAlpha = 1.0;
        ctx.beginPath(); ctx.moveTo(startX, startY);
      }
    }

    function onMove(e) {
      if (!drawing) return;
      var stylusType = document.getElementById('stylus-type').value;
      if (stylusType === 'ACTIVE_PEN' && e.pointerType && e.pointerType !== 'pen') return;
      if (e.cancelable) e.preventDefault();
      var pos = getPos(e);
      var activeToolNow = (e.buttons === 32 || e.pointerType === 'eraser') ? 'ERASER' : penTool;

      if (activeToolNow === 'PEN' || activeToolNow === 'HIGHLIGHTER' || activeToolNow === 'ERASER') {
        ctx.lineTo(pos.x, pos.y); ctx.stroke();
      } else {
        pCtx.clearRect(0, 0, preview.width, preview.height);
        pCtx.strokeStyle = document.getElementById('pen-color').value;
        pCtx.lineWidth = parseFloat(document.getElementById('pen-size').value);
        drawShape(pCtx, activeToolNow, startX, startY, pos.x, pos.y);
      }
    }

    function onEnd() {
      if (!drawing) return;
      drawing = false;
      if (penTool === 'LINE' || penTool === 'RECT' || penTool === 'CIRCLE') {
        ctx.globalCompositeOperation = 'source-over'; ctx.globalAlpha = 1.0;
        ctx.drawImage(preview, 0, 0);
        pCtx.clearRect(0, 0, preview.width, preview.height);
      }
      ctx.globalCompositeOperation = 'source-over'; ctx.globalAlpha = 1.0;
      triggerAutoSave();
    }

    canvas.addEventListener('pointerdown', onStart); canvas.addEventListener('pointermove', onMove); canvas.addEventListener('pointerup', onEnd);
    canvas.addEventListener('touchstart', onStart, { passive: false }); canvas.addEventListener('touchmove', onMove, { passive: false }); canvas.addEventListener('touchend', onEnd);
  });
}
function drawShape(c, type, x1, y1, x2, y2) {
  c.beginPath();
  if (type === 'LINE') { c.moveTo(x1, y1); c.lineTo(x2, y2); }
  else if (type === 'RECT') { c.strokeRect(x1, y1, x2 - x1, y2 - y1); return; }
  else if (type === 'CIRCLE') { c.ellipse((x1 + x2) / 2, (y1 + y2) / 2, Math.abs(x2 - x1) / 2, Math.abs(y2 - y1) / 2, 0, 0, 2 * Math.PI); }
  c.stroke();
}

function loadPdfDocument(event) {
  var file = event.target.files[0];
  if (!file || !window.pdfjsLib) return alert('ไม่สามารถโหลดตัวอ่าน PDF ได้');
  switchApp('WORD');
  var reader = new FileReader();
  reader.onload = function(e) {
    pdfjsLib.getDocument(new Uint8Array(e.target.result)).promise.then(function(pdf) {
      var ws = document.getElementById('word-workspace');
      ws.innerHTML = '';
      for (var pageNum = 1; pageNum <= pdf.numPages; pageNum++) {
        (function(num) {
          var div = document.createElement('div');
          div.className = 'a4-page'; div.id = 'page-' + num;
          div.innerHTML = '<div class="header-area" contenteditable="true">เอกสาร PDF - หน้า ' + num + '</div>' +
            '<div class="doc-body" contenteditable="true"></div>' +
            '<div class="footer-area" contenteditable="true">หน้า ' + num + ' / ' + pdf.numPages + '</div>' +
            '<canvas class="pdf-bg-canvas"></canvas><canvas class="ink-canvas"></canvas><canvas class="preview-canvas"></canvas>';
          ws.appendChild(div);
          pdf.getPage(num).then(function(page) {
            var pdfCanvas = div.querySelector('.pdf-bg-canvas');
            var viewport = page.getViewport({ scale: 1.3 });
            pdfCanvas.width = viewport.width; pdfCanvas.height = viewport.height;
            div.style.minHeight = viewport.height + 'px';
            page.render({ canvasContext: pdfCanvas.getContext('2d'), viewport: viewport }).promise.then(function() {
              initAllCanvases(); switchMode('PEN');
            });
          });
        })(pageNum);
      }
      alert('✅ โหลดไฟล์ PDF สำเร็จ (' + pdf.numPages + ' หน้า) สลับเป็นโหมดปากกาอัตโนมัติแล้ว');
    });
  };
  reader.readAsArrayBuffer(file);
}

function exportPdfWithInk() {
  switchApp('WORD');
  setTimeout(function() {
    if (window.AndroidBridge && window.AndroidBridge.printDocument) {
      window.AndroidBridge.printDocument();
    } else {
      window.print();
    }
  }, 200);
}

function insertWordTable() {
  if (currentMode === 'PEN') return;
  document.execCommand('insertHTML', false, '<table class="word-table" onclick="activeWordTable=this"><tr><td>หัวข้อ 1</td><td>หัวข้อ 2</td><td>หัวข้อ 3</td></tr><tr><td>ข้อมูล</td><td>ข้อมูล</td><td>ข้อมูล</td></tr></table><p><br></p>');
  triggerAutoSave();
}

document.getElementById('word-workspace').addEventListener('click', function(e) {
  var tbl = e.target.closest('table.word-table');
  if (tbl) activeWordTable = tbl;
});

function addWordTableRow() {
  if (!activeWordTable) return alert('กรุณาแตะในตารางก่อนครับ');
  var cols = activeWordTable.rows[0].cells.length, row = activeWordTable.insertRow(-1);
  for (var i = 0; i < cols; i++) row.insertCell(i).innerHTML = '&nbsp;';
  triggerAutoSave();
}

function addWordTableCol() {
  if (!activeWordTable) return alert('กรุณาแตะในตารางก่อนครับ');
  for (var i = 0; i < activeWordTable.rows.length; i++) activeWordTable.rows[i].insertCell(-1).innerHTML = '&nbsp;';
  triggerAutoSave();
}

function exportDocFile() {
  var bodyContent = '';
  document.querySelectorAll('.doc-body').forEach(function(b) { bodyContent += b.innerHTML + '<br><hr><br>'; });
  var wordHtml = '<html xmlns:o="urn:schemas-microsoft-com:office:office" xmlns:w="urn:schemas-microsoft-com:office:word" xmlns="http://w3.org"><head><meta charset="utf-8"></head><body>' + bodyContent + '</body></html>';
  if (window.AndroidBridge && window.AndroidBridge.saveCustomFile) window.AndroidBridge.saveCustomFile(wordHtml, 'doc', false);
}

function exportXlsFile() {
  var tblClone = document.getElementById('main-excel-table').cloneNode(true);
  var excelHtml = '<html xmlns:o="urn:schemas-microsoft-com:office:office" xmlns:x="urn:schemas-microsoft-com:office:excel" xmlns="http://w3.org"><head><meta charset="utf-8"></head><body><table border="1">' + tblClone.innerHTML + '</table></body></html>';
  if (window.AndroidBridge && window.AndroidBridge.saveCustomFile) window.AndroidBridge.saveCustomFile(excelHtml, 'xls', false);
}

function saveInkSnapshot(canvas) {
  inkUndoStack.push({ canvas: canvas, data: canvas.toDataURL() });
  if (inkUndoStack.length > 25) inkUndoStack.shift();
  inkRedoStack = [];
}

function doUndo() {
  if (currentMode === 'TEXT') document.execCommand('undo', false, null);
  else if (inkUndoStack.length > 0) {
    var last = inkUndoStack.pop();
    inkRedoStack.push({ canvas: last.canvas, data: last.canvas.toDataURL() });
    restoreCanvasData(last.canvas, last.data);
  }
}

function doRedo() {
  if (currentMode === 'TEXT') document.execCommand('redo', false, null);
  else if (inkRedoStack.length > 0) {
    var next = inkRedoStack.pop();
    inkUndoStack.push({ canvas: next.canvas, data: next.canvas.toDataURL() });
    restoreCanvasData(next.canvas, next.data);
  }
}

function restoreCanvasData(canvas, dataUrl) {
  var ctx = canvas.getContext('2d'), img = new Image();
  img.onload = function() { ctx.clearRect(0, 0, canvas.width, canvas.height); ctx.drawImage(img, 0, 0); triggerAutoSave(); };
  img.src = dataUrl;
}

function execCmd(cmd, val) {
  if (currentMode === 'PEN') return;

  if (savedSelectionRange) {
    try {
      var sel = window.getSelection();
      sel.removeAllRanges();
      sel.addRange(savedSelectionRange);
    } catch (e) {}
  }

  document.execCommand('styleWithCSS', false, true);

  if (cmd === 'fontName' && val) {
    var selNow = window.getSelection();
    if (selNow && !selNow.isCollapsed && selNow.toString().trim().length > 0) {
      document.execCommand('fontName', false, val);
    } else {
      var fontCss = "'" + val + "', sans-serif";
      if (currentApp === 'WORD') {
        document.querySelectorAll('.doc-body, .header-area, .footer-area').forEach(function(el) {
          el.style.fontFamily = fontCss;
          el.querySelectorAll('*').forEach(function(child) {
            child.style.fontFamily = fontCss;
          });
        });
      } else if (currentApp === 'PPT') {
        document.querySelectorAll('.ppt-title, .ppt-content').forEach(function(el) {
          el.style.fontFamily = fontCss;
          el.querySelectorAll('*').forEach(function(child) {
            child.style.fontFamily = fontCss;
          });
        });
      }
      document.execCommand('fontName', false, val);
    }
  } else {
    document.execCommand(cmd, false, val || null);
  }

  triggerAutoSave();
}

function changeLineHeight(lh) { document.querySelectorAll('.doc-body').forEach(function(el) { el.style.lineHeight = lh; }); triggerAutoSave(); }
function changePaperStyle(styleClass) {
  document.querySelectorAll('.a4-page').forEach(function(p) {
    p.classList.remove('paper-ruled', 'paper-grid');
    if (styleClass !== 'NONE') p.classList.add(styleClass);
  });
  triggerAutoSave();
}

function changePageMargin(marginClass) {
  document.querySelectorAll('.a4-page').forEach(function(p) {
    p.classList.remove('margin-narrow', 'margin-wide');
    if (marginClass !== 'NORMAL') p.classList.add(marginClass);
  });
  triggerAutoSave();
}

function changePageOrientation(orient) {
  document.querySelectorAll('.a4-page').forEach(function(p) {
    p.classList.toggle('landscape', orient === 'LANDSCAPE');
    var canvas = p.querySelector('.ink-canvas');
    if (canvas) canvas.dataset.ready = '0';
  });
  initAllCanvases();
  triggerAutoSave();
}

function changeZoom(delta) {
  currentZoom = Math.min(1.5, Math.max(0.6, currentZoom + delta));
  document.getElementById('word-workspace').style.transform = 'scale(' + currentZoom + ')';
}

function addNewWordPage() {
  var ws = document.getElementById('word-workspace'), pageNum = ws.children.length + 1;
  var div = document.createElement('div');
  div.className = 'a4-page'; div.id = 'page-' + pageNum;
  div.innerHTML = '<div class="header-area" contenteditable="true" oninput="triggerAutoSave()">หัวกระดาษ - หน้า ' + pageNum + '</div><div class="doc-body" contenteditable="true" oninput="triggerAutoSave()"><p>พิมพ์เนื้อหาหน้า ' + pageNum + '...</p></div><div class="footer-area" contenteditable="true" oninput="triggerAutoSave()">หน้า ' + pageNum + '</div><canvas class="pdf-bg-canvas"></canvas><canvas class="ink-canvas"></canvas><canvas class="preview-canvas"></canvas>';
  ws.appendChild(div); initAllCanvases(); switchMode(currentMode); triggerAutoSave();
}

function insertImageFile(event) {
  var file = event.target.files[0];
  if (!file) return;
  var reader = new FileReader();
  reader.onload = function(e) { document.execCommand('insertHTML', false, '<img src="' + e.target.result + '" style="width:320px;"><p><br></p>'); triggerAutoSave(); };
  reader.readAsDataURL(file);
}

var excelTable = document.getElementById('main-excel-table'), fxInput = document.getElementById('excel-fx-input');
excelTable.addEventListener('focusin', function(e) {
  var td = e.target.closest('td'); if (!td) return;
  selectedExcelCell = td;
  var f = td.getAttribute('data-formula');
  fxInput.value = f ? f : td.innerText;
  if (f) td.innerText = f;
});
excelTable.addEventListener('focusout', function(e) {
  var td = e.target.closest('td'); if (!td) return;
  saveAndCalcExcelCell(td, td.innerText.trim());
});
function applyFxInput() { if (selectedExcelCell) saveAndCalcExcelCell(selectedExcelCell, fxInput.value.trim()); }
function saveAndCalcExcelCell(td, val) {
  if (val.charAt(0) === '=') td.setAttribute('data-formula', val.toUpperCase());
  else { td.setAttribute('data-formula', ''); td.innerText = val; }
  recalcExcelSheet(); triggerAutoSave();
}
function insertExcelFormulaTemplate(formula) {
  if (!formula) return;
  if (!selectedExcelCell) return alert('กรุณาแตะเลือกช่อง Excel ก่อนครับ');
  fxInput.value = formula;
  saveAndCalcExcelCell(selectedExcelCell, formula);
}
function excelAlignCell(align) {
  if (!selectedExcelCell) return;
  selectedExcelCell.style.textAlign = align;
  triggerAutoSave();
}
function excelAddRow() {
  var rIdx = excelTable.rows.length, cols = excelTable.rows[0].cells.length, row = excelTable.insertRow(-1);
  var th = document.createElement('th'); th.innerText = rIdx; row.appendChild(th);
  for (var i = 1; i < cols; i++) { var td = row.insertCell(i); td.setAttribute('contenteditable', 'true'); td.setAttribute('data-formula', ''); }
  triggerAutoSave();
}
function excelAddCol() {
  var colIdx = excelTable.rows[0].cells.length, letter = String.fromCharCode(64 + colIdx);
  for (var i = 0; i < excelTable.rows.length; i++) {
    if (i === 0) { var th = document.createElement('th'); th.innerText = letter; excelTable.rows[i].appendChild(th); }
    else { var td = excelTable.rows[i].insertCell(-1); td.setAttribute('contenteditable', 'true'); td.setAttribute('data-formula', ''); }
  }
  triggerAutoSave();
}
function recalcExcelSheet() {
  var vals = {};
  for (var r = 1; r < excelTable.rows.length; r++) {
    for (var c = 1; c < excelTable.rows[r].cells.length; c++) {
      var cell = excelTable.rows[r].cells[c], key = String.fromCharCode(64 + c) + r;
      if (!cell.getAttribute('data-formula')) vals[key] = parseFloat(cell.innerText) || 0;
    }
  }
  for (var r = 1; r < excelTable.rows.length; r++) {
    for (var c = 1; c < excelTable.rows[r].cells.length; c++) {
      var cell = excelTable.rows[r].cells[c], f = cell.getAttribute('data-formula');
      if (f && f.charAt(0) === '=') {
        try {
          var expr = f.substring(1)
            .replace(/SUM\(([A-Z]+\d+):([A-Z]+\d+)\)/g, function(_, s, e) { return calcRange(s, e, vals, 'SUM'); })
            .replace(/AVERAGE\(([A-Z]+\d+):([A-Z]+\d+)\)/g, function(_, s, e) { return calcRange(s, e, vals, 'AVG'); })
            .replace(/MIN\(([A-Z]+\d+):([A-Z]+\d+)\)/g, function(_, s, e) { return calcRange(s, e, vals, 'MIN'); })
            .replace(/MAX\(([A-Z]+\d+):([A-Z]+\d+)\)/g, function(_, s, e) { return calcRange(s, e, vals, 'MAX'); })
            .replace(/COUNT\(([A-Z]+\d+):([A-Z]+\d+)\)/g, function(_, s, e) { return calcRange(s, e, vals, 'COUNT'); })
            .replace(/[A-Z]+\d+/g, function(m) { return vals[m] !== undefined ? vals[m] : 0; });
          var res = Function('"use strict";return (' + expr + ')')();
          cell.innerText = isFinite(res) ? Number(res.toFixed(2)) : '#ERROR';
          vals[String.fromCharCode(64 + c) + r] = parseFloat(cell.innerText) || 0;
        } catch (err) { cell.innerText = '#ERROR'; }
      }
    }
  }
}
function calcRange(start, end, vals, mode) {
  var c1 = start.charCodeAt(0) - 64, r1 = parseInt(start.substring(1)), c2 = end.charCodeAt(0) - 64, r2 = parseInt(end.substring(1));
  var nums = [];
  for (var r = r1; r <= r2; r++) {
    for (var c = c1; c <= c2; c++) {
      var v = vals[String.fromCharCode(64 + c) + r];
      if (v !== undefined) nums.push(v);
    }
  }
  if (nums.length === 0) return 0;
  if (mode === 'SUM') return nums.reduce(function(a, b) { return a + b; }, 0);
  if (mode === 'AVG') return nums.reduce(function(a, b) { return a + b; }, 0) / nums.length;
  if (mode === 'MIN') return Math.min.apply(null, nums);
  if (mode === 'MAX') return Math.max.apply(null, nums);
  if (mode === 'COUNT') return nums.length;
  return 0;
}

function selectSlide(el) {
  selectedSlide = el;
  document.querySelectorAll('.ppt-slide').forEach(function(s) { s.classList.remove('active-slide'); });
  el.classList.add('active-slide');
}
function addNewSlide() {
  switchApp('PPT');
  var ppt = document.getElementById('ppt-workspace'), slide = document.createElement('div');
  slide.className = 'ppt-slide';
  slide.setAttribute('onclick', 'selectSlide(this)');
  slide.innerHTML = '<div class="ppt-title" contenteditable="true" oninput="triggerAutoSave()">หัวข้อสไลด์ใหม่</div><div class="ppt-content" contenteditable="true" oninput="triggerAutoSave()"><ul><li>เพิ่มรายละเอียดที่นี่</li></ul></div>';
  ppt.appendChild(slide); selectSlide(slide); triggerAutoSave();
}
function deleteCurrentSlide() {
  var slides = document.querySelectorAll('.ppt-slide');
  if (slides.length <= 1) return alert('ต้องเหลือสไลด์ไว้อย่างน้อย 1 หน้าครับ');
  var target = selectedSlide || slides[slides.length - 1];
  target.remove();
  selectedSlide = null;
  triggerAutoSave();
}
function changeSlideTheme(themeClass) {
  var target = selectedSlide || document.querySelector('.ppt-slide');
  if (!target) return;
  target.classList.remove('theme-dark', 'theme-modern');
  if (themeClass !== 'NONE') target.classList.add(themeClass);
  triggerAutoSave();
}
function toggleSlideshow() { switchApp('PPT'); document.body.classList.toggle('slideshow-active'); }

var saveTimer = null;
function triggerAutoSave() {
  document.getElementById('autosave-status').innerText = '⏳ กำลังบันทึก...';
  clearTimeout(saveTimer);
  saveTimer = setTimeout(function() {
    localStorage.setItem('UNIOFFICE_AUTOSAVE_V2', JSON.stringify(collectAllData()));
    document.getElementById('autosave-status').innerText = '💾 บันทึกอัตโนมัติ';
  }, 800);
}
function collectAllData() {
  var pagesData = [];
  document.querySelectorAll('.a4-page').forEach(function(p) {
    pagesData.push({ header: p.querySelector('.header-area').innerHTML, body: p.querySelector('.doc-body').innerHTML, footer: p.querySelector('.footer-area').innerHTML, ink: p.querySelector('.ink-canvas').toDataURL(), style: p.className });
  });
  return { wordPages: pagesData, excelHTML: document.getElementById('main-excel-table').innerHTML, pptHTML: document.getElementById('ppt-workspace').innerHTML };
}
function restoreAllData(data) {
  if (!data) return;
  if (data.wordPages && data.wordPages.length > 0) {
    var ws = document.getElementById('word-workspace'); ws.innerHTML = '';
    data.wordPages.forEach(function(pg, idx) {
      var div = document.createElement('div'); div.className = pg.style || 'a4-page'; div.id = 'page-' + (idx + 1);
      div.innerHTML = '<div class="header-area" contenteditable="true" oninput="triggerAutoSave()">' + pg.header + '</div><div class="doc-body" contenteditable="true" oninput="triggerAutoSave()">' + pg.body + '</div><div class="footer-area" contenteditable="true" oninput="triggerAutoSave()">' + pg.footer + '</div><canvas class="pdf-bg-canvas"></canvas><canvas class="ink-canvas"></canvas><canvas class="preview-canvas"></canvas>';
      ws.appendChild(div);
      var canvas = div.querySelector('.ink-canvas'); canvas.width = div.offsetWidth || 794; canvas.height = div.offsetHeight || 1123;
      var img = new Image(); img.onload = function() { canvas.getContext('2d').drawImage(img, 0, 0); }; img.src = pg.ink;
    });
    initAllCanvases();
  }
  if (data.excelHTML) document.getElementById('main-excel-table').innerHTML = data.excelHTML;
  if (data.pptHTML) document.getElementById('ppt-workspace').innerHTML = data.pptHTML;
}

function exportProjectFile() {
  var jsonStr = JSON.stringify(collectAllData());
  if (window.AndroidBridge && window.AndroidBridge.saveCustomFile) window.AndroidBridge.saveCustomFile(jsonStr, 'unioffice', false);
}

function importProjectFile(event) {
  var file = event.target.files[0]; if (!file) return;
  var reader = new FileReader();
  reader.onload = function(e) { try { restoreAllData(JSON.parse(e.target.result)); triggerAutoSave(); alert('✅ เปิดไฟล์งานสำเร็จ'); } catch (err) { alert('❌ รูปแบบไฟล์ไม่ถูกต้อง'); } };
  reader.readAsText(file);
}

function printDoc() { if (window.AndroidBridge) window.AndroidBridge.printDocument(); else window.print(); }

window.addEventListener('load', function() {
  var saved = localStorage.getItem('UNIOFFICE_AUTOSAVE_V2');
  if (saved) { try { restoreAllData(JSON.parse(saved)); } catch (e) {} }
  initAllCanvases();
});
