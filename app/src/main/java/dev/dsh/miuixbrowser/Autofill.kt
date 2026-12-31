package dev.dsh.miuixbrowser

import android.view.View
import android.webkit.WebView

/**
 * 系统自动填充（路线 A）：Marea 不存密码，只把网页登录框正确暴露给系统
 * Autofill 框架，由用户选定的密码管理器（Monica / Keyguard 等）填充与保存。
 *
 * 三件事：
 * 1. WebView 标 importantForAutofill=YES（关开关 / 无痕时 NO_EXCLUDE_DESCENDANTS，
 *    连虚拟结构都不给管理器）；
 * 2. WebView 的 Context 用 MutableContextWrapper，附着到窗口时换成 Activity
 *    （见 BrowserScreen），否则 appContext 下填充会话常弹不出来；
 * 3. 页面加载后注入 [ANNOTATE_JS] 给登录表单补 autocomplete 标注：
 *    很多站点不写或写 autocomplete=off，Chromium 的字段分类会认不出
 *    用户名 / 密码，管理器也就匹配不到条目。只改标注，不读不传任何字段值。
 */
object Autofill {

    fun apply(webView: WebView, enabled: Boolean) {
        webView.importantForAutofill =
            if (enabled) View.IMPORTANT_FOR_AUTOFILL_YES
            else View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
    }

    /**
     * 给登录表单补 autocomplete：
     * - 密码框 → current-password（页面像注册 / 改密时 new-password）；
     * - 同表单内密码框之前的文本 / 邮箱 / 电话框 → username / email / tel；
     * - 已有正确标注的不动；autocomplete=off 的登录字段改写（管理器口径）。
     * SPA 登录框常是后插入的，用 MutationObserver 兜底，防抖且只观察子节点增删。
     */
    val ANNOTATE_JS: String = """
        (function () {
          if (window.__mareaAutofill) { window.__mareaAutofill(); return; }
          function hint(el) {
            return ((el.name || '') + ' ' + (el.id || '') + ' ' +
              (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();
          }
          function isSignup(form) {
            var t = (form ? (form.action || '') + ' ' + (form.id || '') + ' ' + (form.className || '') : '') +
              ' ' + location.pathname;
            return /sign[-_ ]?up|register|join|create[-_ ]?account|注册|新用户/i.test(t);
          }
          function annotate() {
            var pwds = document.querySelectorAll('input[type="password"]');
            pwds.forEach(function (pwd) {
              var form = pwd.form;
              var many = form ? form.querySelectorAll('input[type="password"]').length > 1 : false;
              var want = (many || isSignup(form)) ? 'new-password' : 'current-password';
              var cur = (pwd.getAttribute('autocomplete') || '').toLowerCase();
              if (cur !== want && cur !== 'current-password' && cur !== 'new-password') {
                pwd.setAttribute('autocomplete', want);
              }
              var scope = form || document;
              var inputs = Array.prototype.slice.call(
                scope.querySelectorAll('input:not([type="password"]):not([type="hidden"])' +
                  ':not([type="submit"]):not([type="button"]):not([type="checkbox"])' +
                  ':not([type="radio"]):not([type="file"])'));
              // 密码框之前最后一个可填字段视为账号框
              var before = inputs.filter(function (i) {
                return i.compareDocumentPosition(pwd) & Node.DOCUMENT_POSITION_FOLLOWING;
              });
              var acct = before[before.length - 1];
              if (!acct) return;
              var ac = (acct.getAttribute('autocomplete') || '').toLowerCase();
              if (ac && ac !== 'off' && ac !== 'on') return;
              var h = hint(acct);
              var token = 'username';
              if (acct.type === 'email' || /e-?mail|邮箱/.test(h)) token = 'email';
              else if (acct.type === 'tel' || /phone|mobile|tel|手机|电话/.test(h)) token = 'tel';
              acct.setAttribute('autocomplete', token);
            });
          }
          var timer = null;
          function schedule() {
            if (timer) return;
            timer = setTimeout(function () { timer = null; annotate(); }, 300);
          }
          window.__mareaAutofill = annotate;
          annotate();
          try {
            new MutationObserver(schedule).observe(document.documentElement,
              { childList: true, subtree: true });
          } catch (e) {}
        })();
    """.trimIndent()
}
