/*
 * The IG publisher's own scripts.
 *
 * IG pages have no inline scripts and no event handlers (on the ci-build their content security policy refuses
 * both): what the publisher generates puts its values in data- attributes on the page, and this sets the page up from
 * them when it has loaded. What a click, a change or typing does is named by a data-fhir-action attribute, and done by
 * the actions below (one listener per kind of event, for the whole page). An action's arguments come from data-
 * attributes, and are only ever used as data (ids, text), never run.
 *
 * The publisher writes this file beside fhir-table-scripts.js, and the templates load it on every page.
 */

/* Column toggles (HierarchicalTableGenerator): show or hide the cells of a column, wherever it is on the page */
function htColApply(k, show) {
  document.querySelectorAll('[data-col="' + k + '"]').forEach(function (c) { c.style.display = show ? '' : 'none'; });
  document.querySelectorAll('input[data-col-toggle="' + k + '"]').forEach(function (c) { c.checked = show; });
}

/* A column toggle checkbox changed: remember it for the whole site (ht-col-[key]), and apply it */
function htColToggle(cb) {
  var k = cb.getAttribute('data-col-toggle');
  try {
    if (cb.checked) {
      localStorage.removeItem('ht-col-' + k);
    } else {
      localStorage.setItem('ht-col-' + k, 'false');
    }
  } catch (e) { }
  htColApply(k, cb.checked);
}

/*
 * "Show Usage" (IP statements): move the hidden content into view. After the swap, focus goes to the first link
 * in the content shown, since the button that had focus is gone (keyboard users would be sent to the top of the page)
 */
function fhirShowUsage(tid, sid) {
  var t = document.getElementById(tid);
  var s = document.getElementById(sid);
  if (s.innerHTML != '') {
    t.innerHTML = s.innerHTML;
    s.innerHTML = '';
    var a = t.querySelector('a, button');
    if (a) a.focus();
  }
}

/* "Show n more" (IP statements, StructureDefinition usage lists): replace the button with the rest of the list */
function fhirShowMore(sid, mid) {
  var s = document.getElementById(sid);
  s.innerHTML = document.getElementById(mid).innerHTML;
  var a = s.querySelector('a');
  if (a) a.focus();
}

/* qa.html: show or hide a message's reasoning, or a file's validation information */
function fhirQaSwitch(id, showText, hideText) {
  var span = document.getElementById('s' + id);
  var div = document.getElementById(id);
  if (span == null || div == null) return;
  var show = span.textContent == showText;
  div.style.display = show ? 'block' : 'none';
  span.textContent = show ? hideText : showText;
}

function fhirById(id) {
  return id ? document.getElementById(id) : null;
}

/*
 * The actions: data-fhir-action names one of these. el is the element with the attribute, ev the event. The functions
 * they call that aren't defined here come from the template's scripts (fhir-table-scripts.js, togglechanges.js, table.js)
 */
var fhirActions = {
  click: {
    // HierarchicalTableGenerator
    'ht-col-toggle': function (el) { htColToggle(el); },
    'ht-row': function (el) { if (typeof tableRowAction === 'function') tableRowAction(el); },
    'ht-filter-panel': function (el) {
      if (typeof showPanel === 'function') showPanel(el, fhirById(el.dataset.fhirTable), fhirById('pp' + el.dataset.fhirTable));
    },
    'ht-filter-desc': function (el) {
      if (typeof filterDesc === 'function') filterDesc(fhirById(el.dataset.fhirTable), el.dataset.fhirValue, el.checked, fhirById('pp' + el.dataset.fhirTable));
    },
    // copy some text (e.g. a code as XML or JSON)
    'copy': function (el) { if (navigator.clipboard) navigator.clipboard.writeText(el.dataset.fhirText || ''); },
    // IP statements, StructureDefinition usage lists
    'show-usage': function (el) { fhirShowUsage(el.dataset.fhirTarget, el.dataset.fhirSource); },
    'show-more': function (el) { fhirShowMore(el.dataset.fhirTarget, el.dataset.fhirSource); },
    // show an element that is hidden
    'show': function (el) { var t = fhirById(el.dataset.fhirTarget); if (t) t.style.display = 'block'; },
    // the extensions cross view (CrossViewRenderer, with table.js in the template)
    'clear-filters': function (el) { if (typeof clearAllFilters === 'function') clearAllFilters(el.dataset.fhirTable); },
    // the data set detail page (datasets.js): show or hide the resource's JSON
    'toggle-json': function () { if (typeof toggleJson === 'function') toggleJson(); },
    // qa.html
    'qa-reasoning': function (el) { fhirQaSwitch(el.dataset.fhirTarget, 'Show Reasoning', 'Hide Reasoning'); },
    'qa-validation': function (el) { fhirQaSwitch(el.dataset.fhirTarget, 'Show Validation Information', 'Hide Validation Information'); },
    'qa-codes': function () {
      Array.prototype.forEach.call(document.getElementsByClassName('code-value'), function (c) { c.classList.toggle('code-hidden'); });
    }
  },
  input: {
    'ht-filter': function (el) { if (typeof filterTree === 'function') filterTree(fhirById(el.dataset.fhirTable), el.value); }
  },
  change: {
    // the template's "show changes" switch (togglechanges.js)
    'toggle-changes': function () { if (typeof toggleChanges === 'function') toggleChanges(); }
  }
};

Object.keys(fhirActions).forEach(function (type) {
  document.addEventListener(type, function (ev) {
    var el = ev.target && ev.target.closest ? ev.target.closest('[data-fhir-action]') : null;
    if (el == null) return;
    var name = el.getAttribute('data-fhir-action');
    // only the actions above: not anything else an object has (constructor, __proto__...)
    if (Object.prototype.hasOwnProperty.call(fhirActions[type], name) && typeof fhirActions[type][name] === 'function') {
      fhirActions[type][name](el, ev);
    }
  });
});

function fhirPublisherInit() {
  // older templates hide the page until it has loaded (they used <body onload>, and event handlers aren't allowed)
  if (document.body) document.body.style.opacity = '1';
  // active tables (HierarchicalTableGenerator): restore the rows that were collapsed (fhir-table-scripts.js)
  if (typeof fhirTableInit === 'function') {
    document.querySelectorAll('[data-fhir-table-init]').forEach(function (img) { fhirTableInit(img); });
  }

  // tree filters (HierarchicalTableGenerator): restore the checkboxes from local storage, and apply them
  document.querySelectorAll('[data-fhir-ht-filters]').forEach(function (t) {
    var mid = t.getAttribute('data-fhir-ht-table');
    t.getAttribute('data-fhir-ht-filters').split(' ').forEach(function (v) {
      if (!v) return;
      var cb = document.getElementById('cb' + mid + '-' + v);
      if (cb == null) return;
      var s = null;
      try { s = localStorage.getItem('ht-table-states-' + v); } catch (e) { }
      cb.checked = 'false' != s;
      if (typeof filterDesc === 'function') {
        filterDesc(document.getElementById(mid), v, cb.checked, document.getElementById('pp' + mid));
      }
    });
  });

  // column toggles (HierarchicalTableGenerator): hide the columns that are turned off
  document.querySelectorAll('[data-fhir-ht-col-toggles] input[data-col-toggle]').forEach(function (cb) {
    var k = cb.getAttribute('data-col-toggle');
    var s = null;
    try { s = localStorage.getItem('ht-col-' + k); } catch (e) { }
    if (s === 'false') {
      htColApply(k, false);
    }
  });

  // example pages: the validator command line for this resource, relative to where the page is
  document.querySelectorAll('[data-fhir-validate-ig]').forEach(function (c) {
    var x = window.location.href;
    c.textContent = 'java -jar [path]/org.hl7.fhir.validator.jar -ig ' + c.getAttribute('data-fhir-validate-ig') + ' '
      + x.substr(0, x.lastIndexOf('.')).replace('file:///', '') + '.json';
  });

  // the plain language summary (HL7 IGs on the ci-build): plain-lang.js fills it in
  var pl = document.getElementById('plain-lang-box');
  if (pl != null && pl.hasAttribute('data-pl-package') && typeof showPlainLanguage === 'function') {
    showPlainLanguage(pl.getAttribute('data-pl-package'), pl.getAttribute('data-pl-version'));
  }

  // data set pages (datasets.js): the search page has its configuration, the detail page shows one resource
  var ds = document.querySelector('[data-ds-config]');
  if (ds != null && typeof init === 'function') {
    init(JSON.parse(ds.getAttribute('data-ds-config')));
  }
  if (document.querySelector('[data-ds-detail]') != null && typeof loadResource === 'function' && typeof getIdParam === 'function') {
    loadResource(getIdParam());
  }
}

if (document.readyState === 'loading') {
  document.addEventListener('DOMContentLoaded', fhirPublisherInit);
} else {
  fhirPublisherInit();
}
