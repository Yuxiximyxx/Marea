// Marea doc/docx 阅读壳：docx 走 docx-preview 离线渲染，.doc 文本提取兜底。
// 菜单默认隐藏，点按正文经桥切换原生玻璃顶/底栏（对齐 epub 阅读页）。
(function () {
  var cfg = { dark: false, name: "", fraction: 0, insetTop: 0, insetBottom: 0 };
  try { cfg = Object.assign(cfg, JSON.parse(AndroidDoc.getConfig())); } catch (e) {}
  var root = document.documentElement;
  root.style.setProperty("--bg", cfg.dark ? "#111114" : "#ffffff");
  root.style.setProperty("--fg", cfg.dark ? "#e8e8ea" : "#1a1a1a");
  root.style.setProperty("--inset-top", (cfg.insetTop || 0) + "px");
  root.style.setProperty("--inset-bottom", (cfg.insetBottom || 0) + "px");
  document.body.classList.toggle("dark", !!cfg.dark);

  var docEl = document.getElementById("doc");
  var errEl = document.getElementById("err");
  function fail(msg) {
    errEl.style.display = "block";
    errEl.textContent = msg;
    try { AndroidDoc.onError(msg); } catch (e) {}
  }
  function fraction() {
    var max = document.documentElement.scrollHeight - window.innerHeight;
    return max > 0 ? Math.min(1, Math.max(0, window.scrollY / max)) : 0;
  }
  var ticking = false;
  window.addEventListener("scroll", function () {
    if (ticking) return; ticking = true;
    requestAnimationFrame(function () {
      ticking = false;
      try { AndroidDoc.onProgress(fraction()); } catch (e) {}
    });
  }, { passive: true });

  // 点按切换菜单：拖动滚动/选词/点链接不触发
  var downX = 0, downY = 0, downT = 0;
  document.addEventListener("touchstart", function (e) {
    var t = e.changedTouches[0]; downX = t.clientX; downY = t.clientY; downT = Date.now();
  }, { passive: true });
  document.addEventListener("touchend", function (e) {
    var t = e.changedTouches[0];
    if (Math.abs(t.clientX - downX) > 12 || Math.abs(t.clientY - downY) > 12) return;
    if (Date.now() - downT > 400) return;
    if (window.getSelection && String(window.getSelection()).length > 0) return;
    if (e.target.closest && e.target.closest("a")) return;
    try { AndroidDoc.toggleChrome(); } catch (err) {}
  }, { passive: true });

  window.MareaDoc = {
    goToFraction: function (f) {
      var max = document.documentElement.scrollHeight - window.innerHeight;
      window.scrollTo(0, Math.max(0, f) * Math.max(0, max));
    },
    setFontScale: function (s) { docEl.style.fontSize = (16 * s) + "px"; }
  };

  function restore() {
    if (cfg.fraction > 0.001) window.MareaDoc.goToFraction(cfg.fraction);
    try { AndroidDoc.onReady(); } catch (e) {}
  }

  // 旧版 .doc（OLE 二进制）：抽 UTF-16LE 可读文本段兜底
  function extractDocText(buf) {
    var bytes = new Uint8Array(buf), out = [], run = "";
    function flush() { if (run.trim().length >= 2) out.push(run.trim()); run = ""; }
    for (var i = 0; i + 1 < bytes.length; i += 2) {
      var code = bytes[i] | (bytes[i + 1] << 8);
      var ok = code === 0x0d || code === 0x0a || code === 0x09 ||
        (code >= 0x20 && code < 0xd800) || (code > 0xdfff && code < 0xfffe);
      if (ok && code !== 0xfffd) {
        run += (code === 0x0d || code === 0x0a) ? "\n" : String.fromCharCode(code);
      } else flush();
    }
    flush();
    return out.filter(function (s) { return /[\u4e00-\u9fffA-Za-z]{2,}/.test(s); }).join("\n\n");
  }

  fetch("/book/file").then(function (r) {
    if (!r.ok) throw new Error("文件读取失败");
    return r.arrayBuffer();
  }).then(function (buf) {
    var head = new Uint8Array(buf.slice(0, 4));
    var isZip = head[0] === 0x50 && head[1] === 0x4b; // PK -> docx
    if (isZip) {
      return docx.renderAsync(buf, docEl, null, {
        className: "docx", inWrapper: true,
        ignoreWidth: true, ignoreHeight: true, breakPages: false,
        renderHeaders: true, renderFooters: true,
        renderFootnotes: true, renderEndnotes: true,
        useBase64URL: true
      }).then(restore);
    }
    var text = extractDocText(buf);
    if (!text) throw new Error("旧版 .doc 未能提取正文，建议转存为 .docx 后打开");
    var pre = document.createElement("div");
    pre.id = "plain"; pre.textContent = text;
    docEl.appendChild(pre);
    restore();
  }).catch(function (e) {
    fail("打开失败：" + (e && e.message ? e.message : e));
  });
})();
