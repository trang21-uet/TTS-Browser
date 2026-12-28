/*
 * Manual content-region picker. Installs window.__ttsPicker and starts picking:
 * taps are swallowed and the tapped element gets an orange outline. Kotlin drives it
 * through evaluateJavascript (see ElementPicker.kt): status(), parent(), selector(), exclude(),
 * showExcluded(), stop(). Blocks left out are faded and outlined in red.
 */
(function () {
  if (window.__ttsPicker) {
    window.__ttsPicker.start();
    return true;
  }
  var ATTR = "data-tts-picked";
  var EXCLUDED = "data-tts-left-out";
  var STYLE_ID = "__tts_picker_style";
  var picker = { el: null, active: false };

  function mark(el) {
    if (picker.el) picker.el.removeAttribute(ATTR);
    picker.el = el;
    if (el) el.setAttribute(ATTR, "");
  }

  function onClick(event) {
    if (!picker.active) return;
    event.preventDefault();
    event.stopPropagation();
    var target = event.target;
    if (target && target.nodeType !== 1) target = target.parentElement;
    if (target && target !== document.documentElement) mark(target);
  }

  function escape(value) {
    return window.CSS && CSS.escape ? CSS.escape(value) : value.replace(/[^a-zA-Z0-9_-]/g, "\\$&");
  }

  // Ids/classes with long digit runs are usually per-page (post-123456) and would not match other chapters.
  function stable(token) {
    return token && !/\d{3,}/.test(token);
  }

  function selectorFor(el) {
    var parts = [];
    for (var node = el; node && node.nodeType === 1 && node !== document.documentElement; node = node.parentElement) {
      if (node === document.body) {
        parts.unshift("body");
        break;
      }
      if (stable(node.id) && document.querySelectorAll("#" + escape(node.id)).length === 1) {
        parts.unshift("#" + escape(node.id));
        break;
      }
      var part = node.nodeName.toLowerCase();
      (node.getAttribute("class") || "").split(/\s+/).filter(stable).slice(0, 2).forEach(function (c) {
        part += "." + escape(c);
      });
      var parent = node.parentElement;
      if (parent) {
        var sameTag = Array.prototype.filter.call(parent.children, function (s) {
          return s.nodeName === node.nodeName;
        });
        if (sameTag.length > 1) part += ":nth-of-type(" + (sameTag.indexOf(node) + 1) + ")";
      }
      parts.unshift(part);
    }
    return parts.join(" > ");
  }

  function textLength(el) {
    return (el.textContent || "").replace(/\s+/g, " ").trim().length;
  }

  // Unlike the region, blocks to leave out must be found by what they are, not where they are: at the same
  // place the next chapter may have a paragraph of the story. Null when nothing but the place tells them apart.
  function selectorToExclude(el) {
    if (el === document.body) return null;
    if (stable(el.id)) return "#" + escape(el.id);
    var tag = el.nodeName.toLowerCase();
    var classes = (el.getAttribute("class") || "").split(/\s+/).filter(stable).slice(0, 6);
    if (classes.length) {
      var selector = tag + classes.map(function (c) { return "." + escape(c); }).join("");
      var matches = document.querySelectorAll(selector);
      var beside = Array.prototype.filter.call(el.parentElement.children, function (s) { return s.matches(selector); });
      var text = Array.prototype.reduce.call(matches, function (sum, m) { return sum + textLength(m); }, 0);
      if (beside.length <= 3 && text * 2 < textLength(document.body)) return selector;
    }
    var sameTag = Array.prototype.filter.call(el.parentElement.children, function (s) { return s.nodeName === el.nodeName; });
    return sameTag.length === 1 && textLength(el) * 2 < textLength(document.body) ? selectorFor(el) : null;
  }

  picker.start = function () {
    if (picker.active) return;
    picker.active = true;
    if (!document.getElementById(STYLE_ID)) {
      var style = document.createElement("style");
      style.id = STYLE_ID;
      style.textContent = "[" + ATTR + "]{outline:3px solid #ff9800 !important;outline-offset:-3px !important;" +
        "background-color:rgba(255,152,0,.12) !important}" +
        "[" + EXCLUDED + "]{outline:2px dashed #c62828 !important;opacity:.35 !important}";
      (document.head || document.documentElement).appendChild(style);
    }
    window.addEventListener("click", onClick, true);
  };

  picker.stop = function () {
    picker.active = false;
    mark(null);
    window.removeEventListener("click", onClick, true);
    var style = document.getElementById(STYLE_ID);
    if (style) style.remove();
    document.querySelectorAll("[" + EXCLUDED + "]").forEach(function (el) {
      el.removeAttribute(EXCLUDED);
    });
    return true;
  };

  // {active, picked: {label, textLength} | null}. Kotlin treats a missing picker (new document) as gone.
  picker.status = function () {
    var el = picker.el;
    var picked = null;
    if (el) {
      var label = el.nodeName.toLowerCase() + (el.id ? "#" + el.id : "");
      var cls = (el.getAttribute("class") || "").split(/\s+/).filter(Boolean).slice(0, 2);
      if (cls.length) label += "." + cls.join(".");
      picked = { label: label, textLength: (el.textContent || "").replace(/\s+/g, " ").trim().length };
    }
    return JSON.stringify({ active: picker.active, picked: picked });
  };

  picker.parent = function () {
    var el = picker.el;
    if (el && el.parentElement && el !== document.body && el.parentElement !== document.documentElement) {
      mark(el.parentElement);
    }
    return picker.status();
  };

  picker.selector = function () {
    if (!picker.el) return null;
    var selector = selectorFor(picker.el);
    return document.querySelector(selector) === picker.el ? selector : null;
  };

  picker.showExcluded = function (selectors) {
    selectors.forEach(function (selector) {
      try {
        document.querySelectorAll(selector).forEach(function (el) { el.setAttribute(EXCLUDED, ""); });
      } catch (e) {
        // A selector typed by hand may be invalid.
      }
    });
    return true;
  };

  picker.exclude = function () {
    var selector = picker.el && selectorToExclude(picker.el);
    if (!selector) return null;
    mark(null);
    picker.showExcluded([selector]);
    return selector;
  };

  window.__ttsPicker = picker;
  picker.start();
  return true;
})();
