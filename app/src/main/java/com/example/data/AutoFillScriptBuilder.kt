package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object AutoFillScriptBuilder {

    fun buildPayloadJson(
        deed: RegisteredDeed,
        customMappings: Map<String, String> = emptyMap(),
        onlyFillEmpty: Boolean = true
    ): JSONObject {
        val valuesObj = JSONObject()
        valuesObj.put("deedType", deed.parsedType.label)
        for (meta in DeedFieldCatalog.fields) {
            val v = deed.fieldValue(meta.key).trim()
            if (v.isNotEmpty()) valuesObj.put(meta.key, v)
        }

        val aliasesObj = JSONObject()
        aliasesObj.put(
            "deedType",
            JSONArray(
                listOf(
                    "deed type", "document type", "instrument type", "deed category",
                    "mutation type", "select mutation type", "दाखिल खारिज के प्रकार",
                    "विलेख प्रकार", "दस्तावेज़ प्रकार"
                )
            )
        )
        for (meta in DeedFieldCatalog.fields) {
            aliasesObj.put(meta.key, JSONArray(meta.aliases))
        }

        val labelsObj = JSONObject()
        labelsObj.put("deedType", "Deed / Mutation Type")
        for (meta in DeedFieldCatalog.fields) {
            labelsObj.put(meta.key, meta.label)
        }

        val mappingsObj = JSONObject()
        for ((fieldKey, selectorOrHint) in customMappings) {
            if (fieldKey.isNotBlank() && selectorOrHint.isNotBlank()) {
                mappingsObj.put(fieldKey.trim(), selectorOrHint.trim())
            }
        }

        val effectivePlotRows = buildEffectivePlotRows(deed)
        val plotRowsArray = DeedPlotCodec.toJsonArray(effectivePlotRows)

        return JSONObject().apply {
            put("values", valuesObj)
            put("aliases", aliasesObj)
            put("labels", labelsObj)
            put("customMappings", mappingsObj)
            put("plotRows", plotRowsArray)
            put("onlyFillEmpty", onlyFillEmpty)
            put("deedTypeCode", deed.parsedType.name)
        }
    }

    private fun buildEffectivePlotRows(deed: RegisteredDeed): List<DeedPlotRow> {
        val explicit = deed.parsedPlotRows()
        if (explicit.isNotEmpty()) return explicit

        // Fallback for older deeds saved before v1.5 (e.g. "Sale Deed - Plot 313")
        val khesra = deed.plotOrSurveyNumber.trim()
        val khata = deed.khataOrGataNumber.trim()
        val area = deed.areaSqFtOrSqM.trim()
        val bounds = deed.boundaries.trim()
        if (khesra.isEmpty() && khata.isEmpty() && area.isEmpty() && bounds.isEmpty()) return emptyList()

        val acreMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:acre|acres|एकड़)""", RegexOption.IGNORE_CASE).find(area)
        val decMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:decimal|decimals|dismil|dec|डिसमील|डिसमिल)""", RegexOption.IGNORE_CASE).find(area)
        val acre = acreMatch?.groupValues?.get(1) ?: if (decMatch != null) "0" else ""
        val decimal = decMatch?.groupValues?.get(1) ?: ""

        fun extractDir(labels: List<String>): String {
            for (lbl in labels) {
                val m = Regex("""(?:^|[,;\n|])\s*$lbl\s*[:\-–]?\s*([^,;\n|]+)""", RegexOption.IGNORE_CASE).find(bounds)
                if (m != null) return m.groupValues[1].trim()
            }
            return ""
        }

        val fallback = DeedPlotRow(
            khataNumber = khata,
            khesraNumber = khesra.split(',', ';').firstOrNull()?.trim().orEmpty(),
            transactedAreaAcre = acre,
            transactedAreaDecimal = decimal,
            boundaryNorth = extractDir(listOf("north", "n", "उत्तर")),
            boundarySouth = extractDir(listOf("south", "s", "दक्षिण")),
            boundaryEast = extractDir(listOf("east", "e", "पूर्व")),
            boundaryWest = extractDir(listOf("west", "w", "पश्चिम"))
        )
        return if (fallback.hasAnyValue()) listOf(fallback) else emptyList()
    }

    fun buildInjectScript(
        deed: RegisteredDeed,
        customMappings: Map<String, String> = emptyMap(),
        onlyFillEmpty: Boolean = true
    ): String {
        val payloadLiteral = buildPayloadJson(deed, customMappings, onlyFillEmpty).toString()
        return """
(function() {
  try {
    var payload = $payloadLiteral;
    var values = payload.values || {};
    var aliases = payload.aliases || {};
    var labels = payload.labels || {};
    var customMappings = payload.customMappings || {};
    var plotRows = payload.plotRows || [];
    var onlyFillEmpty = payload.onlyFillEmpty !== false;
    var deedTypeCode = payload.deedTypeCode || 'SALE_DEED';

    // Always clear & replace Name and Address fields even when "Only Empty" is ON (keeps Email & Mobile protected)
    var FORCE_REPLACE_KEYS = [
      'buyerName', 'buyerFatherOrSpouse', 'buyerRelation',
      'sellerName', 'sellerFatherOrSpouse', 'sellerRelation',
      'buyerAddress', 'sellerAddress', 'propertyAddress',
      'wardOrVillage', 'tehsilOrTaluka', 'district', 'state', 'pinCode'
    ];
    function shouldSkipExisting(fieldKey, el) {
      if (!hasExistingValue(el)) return false;
      if (FORCE_REPLACE_KEYS.indexOf(fieldKey) !== -1) return false;
      return onlyFillEmpty;
    }

    function toAsciiDigits(s) {
      var map = {'०':'0','१':'1','२':'2','३':'3','४':'4','५':'5','६':'6','७':'7','८':'8','९':'9'};
      return (s || '').toString().replace(/[०-९]/g, function(ch) { return map[ch] || ch; });
    }

    function normPlotNum(s) {
      var t = toAsciiDigits(s).toLowerCase().replace(/\s*\/\s*/g, '/').replace(/\s+/g, '').replace(/[^0-9a-z\/\-]/g, '');
      if (!t) return '';
      return t.split('/').map(function(part) {
        return part.replace(/^0+(\d)/, '$1');
      }).join('/');
    }

    function norm(s) {
      return (s || '').toString().toLowerCase().replace(/[_\-\.\*:\(\)\[\]\/]+/g, ' ').replace(/\s+/g, ' ').trim();
    }

    function collectDocs(win, out) {
      try {
        if (!win || !win.document) return;
        out.push(win.document);
        var frames = win.document.querySelectorAll('iframe, frame');
        for (var i = 0; i < frames.length; i++) {
          try {
            if (frames[i].contentWindow) collectDocs(frames[i].contentWindow, out);
          } catch (e) {}
        }
      } catch (e) {}
    }

    var docs = [];
    collectDocs(window, docs);

    function hasExistingValue(el) {
      var tag = el.tagName.toLowerCase();
      if (tag === 'select') {
        var idx = el.selectedIndex;
        if (idx <= 0) return false;
        var txt = norm(el.options[idx] ? el.options[idx].text : '');
        var val = norm(el.value);
        if (!val || val === '0' || val === '-1' || txt.indexOf('select') !== -1 || txt.indexOf('चयन') !== -1) return false;
        return true;
      }
      return (el.value || '').toString().trim().length > 0;
    }

    function mutationKeywords(code) {
      switch (code) {
        case 'SALE_DEED': return ['sale', 'purchase', 'sale purchase', 'बिक्री', 'क्रय', 'विक्रय', 'बैनामा', 'केवाला'];
        case 'GIFT_DEED': return ['gift', 'दान'];
        case 'WILL_DEED': return ['will', 'वसीयत'];
        case 'PARTITION_DEED': return ['partition', 'बंटवारा', 'बँटवारा'];
        case 'LEASE_DEED': return ['lease', 'पट्टा'];
        default: return ['sale', 'purchase', 'other', 'अन्य'];
      }
    }

    function relationKeywords(val) {
      var v = norm(val);
      if (v.indexOf('husband') !== -1 || v.indexOf('w/o') !== -1 || v.indexOf('wife') !== -1 || v.indexOf('पति') !== -1) {
        return ['husband', 'spouse', 'w/o', 'पति'];
      }
      if (v.indexOf('mother') !== -1 || v.indexOf('माता') !== -1) {
        return ['mother', 'माता'];
      }
      if (v.indexOf('daughter') !== -1 || v.indexOf('d/o') !== -1 || v.indexOf('पुत्री') !== -1) {
        return ['father', 'daughter', 'd/o', 'पिता', 'पुत्री'];
      }
      return ['father', 'son', 's/o', 'पिता', 'पुत्र'];
    }

    function setNativeValue(el, val, fieldKey) {
      var tag = el.tagName.toLowerCase();
      if (tag === 'select') {
        var targets = [norm(val)];
        if (fieldKey === 'deedType') targets = targets.concat(mutationKeywords(deedTypeCode));
        if (fieldKey === 'buyerRelation' || fieldKey === 'sellerRelation') targets = targets.concat(relationKeywords(val));
        var bestIdx = -1;
        for (var ti = 0; ti < targets.length && bestIdx === -1; ti++) {
          var t = norm(targets[ti]);
          if (!t) continue;
          for (var i = 0; i < el.options.length; i++) {
            var optText = norm(el.options[i].text);
            var optVal = norm(el.options[i].value);
            if (!optVal && !optText) continue;
            if (optText.indexOf('select') === 0 || optText.indexOf('चयन') === 0) continue;
            if (optText === t || optVal === t) { bestIdx = i; break; }
            if (optText.indexOf(t) !== -1 || (t.length >= 3 && optVal.indexOf(t) !== -1)) {
              bestIdx = i;
              break;
            }
          }
        }
        if (bestIdx >= 0) {
          el.selectedIndex = bestIdx;
          el.dispatchEvent(new Event('input', { bubbles: true }));
          el.dispatchEvent(new Event('change', { bubbles: true }));
          el.dispatchEvent(new Event('blur', { bubbles: true }));
          return true;
        }
        return false;
      }

      var type = (el.getAttribute('type') || '').toLowerCase();
      if (type === 'date' && val) {
        var m = val.match(/^(\d{2})[\/\-](\d{2})[\/\-](\d{4})$/);
        if (m) val = m[3] + '-' + m[2] + '-' + m[1];
      }

      var proto = tag === 'textarea' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      var desc = Object.getOwnPropertyDescriptor(proto, 'value');
      if (desc && desc.set) {
        desc.set.call(el, val);
      } else {
        el.value = val;
      }
      el.dispatchEvent(new Event('input', { bubbles: true }));
      el.dispatchEvent(new Event('change', { bubbles: true }));
      el.dispatchEvent(new Event('blur', { bubbles: true }));
      return true;
    }

    function highlight(el) {
      try {
        var oldOutline = el.style.outline;
        var oldBg = el.style.backgroundColor;
        el.style.outline = '2px solid #0D5C54';
        el.style.backgroundColor = '#E7F6F3';
        setTimeout(function() {
          el.style.outline = oldOutline;
          el.style.backgroundColor = oldBg;
        }, 3800);
      } catch (e) {}
    }

    function getFieldMetaText(doc, el) {
      var parts = [];
      parts.push(el.getAttribute('id') || '');
      parts.push(el.getAttribute('name') || '');
      parts.push(el.getAttribute('placeholder') || '');
      parts.push(el.getAttribute('aria-label') || '');
      parts.push(el.getAttribute('title') || '');
      parts.push(el.getAttribute('data-field') || '');
      var id = el.getAttribute('id');
      if (id) {
        var lbl = doc.querySelector('label[for="' + id.replace(/"/g, '') + '"]');
        if (lbl) parts.push(lbl.innerText || lbl.textContent || '');
      }
      var parentLbl = el.closest && el.closest('label');
      if (parentLbl) parts.push(parentLbl.innerText || parentLbl.textContent || '');
      var td = el.closest && el.closest('td');
      if (td) {
        if (td.previousElementSibling) {
          parts.push(td.previousElementSibling.innerText || td.previousElementSibling.textContent || '');
        }
        // Bihar Bhumi Present/Permanent table puts the Hindi label in the NEXT sibling cell for Present Address
        if (td.nextElementSibling && !td.nextElementSibling.querySelector('input,select,textarea')) {
          parts.push(td.nextElementSibling.innerText || td.nextElementSibling.textContent || '');
        }
      }
      var prev = el.previousElementSibling;
      if (prev && (prev.tagName === 'LABEL' || prev.tagName === 'SPAN' || prev.tagName === 'DIV')) {
        parts.push(prev.innerText || prev.textContent || '');
      }
      return norm(parts.join(' '));
    }

    function isFillable(el) {
      if (el.disabled || el.readOnly) return false;
      var tag = el.tagName.toLowerCase();
      if (tag === 'input') {
        var t = (el.getAttribute('type') || 'text').toLowerCase();
        if (['hidden', 'submit', 'button', 'reset', 'file', 'image', 'checkbox', 'radio', 'password'].indexOf(t) !== -1) return false;
      }
      var rect = el.getBoundingClientRect ? el.getBoundingClientRect() : { width: 1, height: 1 };
      return rect.width > 0 || rect.height > 0 || tag === 'select';
    }

    var usedElements = [];
    var matchedLabels = [];
    var filledKeys = {};
    var skippedExisting = 0;
    var plotFilledCount = 0;
    var plotTableDetected = false;

    function markFilled(el, key) {
      usedElements.push(el);
      filledKeys[key] = true;
      matchedLabels.push(labels[key] || key);
      highlight(el);
    }

    // Pass 0: Multi-Plot Table Auto-Fill (Bihar Bhumi "Plot Details" popup with Khata/Khesra/Acre/Decimal/Boundaries)
    function detectPlotTableColumns(table) {
      var rows = table.querySelectorAll('tr');
      var headerRowIdx = -1;
      var colMap = { khata: -1, khesra: -1, acre: -1, decimal: -1, north: -1, south: -1, east: -1, west: -1 };
      var isPlotTable = false;

      for (var r = 0; r < Math.min(rows.length, 4); r++) {
        var cells = rows[r].querySelectorAll('th, td');
        if (cells.length < 6) continue;
        var rowText = norm(rows[r].innerText || rows[r].textContent || '');
        var hasKhataOrKhesra = rowText.indexOf('khata') !== -1 || rowText.indexOf('खाता') !== -1 ||
                               rowText.indexOf('khesra') !== -1 || rowText.indexOf('khasra') !== -1 ||
                               rowText.indexOf('खेसरा') !== -1 || rowText.indexOf('प्लाट') !== -1;
        var hasTransactedOrBoundary = rowText.indexOf('transacted') !== -1 || rowText.indexOf('boundary') !== -1 ||
                                      rowText.indexOf('चौहद्दी') !== -1 || rowText.indexOf('डिसमील') !== -1 ||
                                      rowText.indexOf('एकड़') !== -1 || rowText.indexOf('area1') !== -1;
        if (hasKhataOrKhesra && hasTransactedOrBoundary) {
          isPlotTable = true;
          headerRowIdx = r;
          var visualIdx = 0;
          for (var c = 0; c < cells.length; c++) {
            var span = parseInt(cells[c].getAttribute('colspan') || '1', 10) || 1;
            var ct = norm(cells[c].innerText || cells[c].textContent || '');
            if (colMap.khata === -1 && (ct.indexOf('खाता') !== -1 || ct.indexOf('khata') !== -1)) colMap.khata = visualIdx;
            if (colMap.khesra === -1 && (ct.indexOf('खेसरा') !== -1 || ct.indexOf('khesra') !== -1 || ct.indexOf('khasra') !== -1 || ct.indexOf('प्लाट') !== -1 || ct.indexOf('plot') !== -1)) colMap.khesra = visualIdx;
            if (colMap.acre === -1 && (ct.indexOf('एकड़') !== -1 || ct.indexOf('acre') !== -1 || ct.indexOf('area1') !== -1)) colMap.acre = visualIdx;
            if (colMap.decimal === -1 && (ct.indexOf('डिसमील') !== -1 || ct.indexOf('decimal') !== -1 || ct.indexOf('dismil') !== -1 || ct.indexOf('area2') !== -1)) colMap.decimal = visualIdx;
            if (colMap.north === -1 && (ct.indexOf('north') !== -1 || ct.indexOf('उत्तर') !== -1)) colMap.north = visualIdx;
            if (colMap.south === -1 && (ct.indexOf('south') !== -1 || ct.indexOf('दक्षिण') !== -1)) colMap.south = visualIdx;
            if (colMap.east === -1 && (ct.indexOf('east') !== -1 || ct.indexOf('पूर्व') !== -1)) colMap.east = visualIdx;
            if (colMap.west === -1 && (ct.indexOf('west') !== -1 || ct.indexOf('पश्चिम') !== -1)) colMap.west = visualIdx;
            visualIdx += span;
          }
          break;
        }
      }
      return isPlotTable ? { headerRowIdx: headerRowIdx, colMap: colMap } : null;
    }

    function getCellInput(row, visualTargetIdx) {
      if (visualTargetIdx < 0) return null;
      var cells = row.querySelectorAll('td');
      var idx = 0;
      for (var c = 0; c < cells.length; c++) {
        var span = parseInt(cells[c].getAttribute('colspan') || '1', 10) || 1;
        if (idx === visualTargetIdx || (visualTargetIdx > idx && visualTargetIdx < idx + span)) {
          var inp = cells[c].querySelector('input, textarea');
          if (inp && isFillable(inp)) return inp;
          return null;
        }
        idx += span;
      }
      return null;
    }

    function getCellText(row, visualTargetIdx) {
      if (visualTargetIdx < 0) return '';
      var cells = row.querySelectorAll('td');
      var idx = 0;
      for (var c = 0; c < cells.length; c++) {
        var span = parseInt(cells[c].getAttribute('colspan') || '1', 10) || 1;
        if (idx === visualTargetIdx) {
          return (cells[c].innerText || cells[c].textContent || '').trim();
        }
        idx += span;
      }
      return '';
    }

    function fillPlotTables() {
      var usedPlotIndexes = {};
      for (var d = 0; d < docs.length; d++) {
        var tables = docs[d].querySelectorAll('table');
        for (var ti = 0; ti < tables.length; ti++) {
          var table = tables[ti];
          var meta = detectPlotTableColumns(table);
          if (!meta) continue;

          // Collect data rows containing fillable inputs
          var allRows = table.querySelectorAll('tr');
          var dataRows = [];
          for (var r = meta.headerRowIdx + 1; r < allRows.length; r++) {
            var row = allRows[r];
            var inputs = [];
            var rawInputs = row.querySelectorAll('input, textarea');
            for (var ii = 0; ii < rawInputs.length; ii++) {
              if (isFillable(rawInputs[ii])) inputs.push(rawInputs[ii]);
            }
            if (inputs.length >= 4) {
              dataRows.push({ row: row, inputs: inputs });
              // Protect all plot table inputs so Pass 3 never dumps unrelated flat fields into them
              for (var pi = 0; pi < inputs.length; pi++) {
                if (usedElements.indexOf(inputs[pi]) === -1) usedElements.push(inputs[pi]);
              }
            }
          }
          if (!dataRows.length) continue;
          plotTableDetected = true;
          if (!plotRows.length) continue;

          for (var dr = 0; dr < dataRows.length; dr++) {
            var entry = dataRows[dr];
            var row = entry.row;
            var rowKhata = normPlotNum(getCellText(row, meta.colMap.khata >= 0 ? meta.colMap.khata : 1));
            var rowKhesra = normPlotNum(getCellText(row, meta.colMap.khesra >= 0 ? meta.colMap.khesra : 2));
            var rowLeadTokens = [];
            var leadCells = row.querySelectorAll('td');
            for (var lc = 0; lc < Math.min(leadCells.length, 4); lc++) {
              var tok = normPlotNum(leadCells[lc].innerText || leadCells[lc].textContent || '');
              if (tok) rowLeadTokens.push(tok);
            }

            var matchedPlotIdx = -1;
            // Priority 1: Exact Khata + Khesra match
            if (rowKhata && rowKhesra) {
              for (var p = 0; p < plotRows.length; p++) {
                if (usedPlotIndexes[p]) continue;
                if (normPlotNum(plotRows[p].khataNumber) === rowKhata && normPlotNum(plotRows[p].khesraNumber) === rowKhesra) {
                  matchedPlotIdx = p;
                  break;
                }
              }
            }
            // Priority 2: Exact Khesra match (mapped column or any of cells[0..3])
            if (matchedPlotIdx === -1) {
              for (var p = 0; p < plotRows.length; p++) {
                if (usedPlotIndexes[p]) continue;
                var targetK = normPlotNum(plotRows[p].khesraNumber);
                if (!targetK) continue;
                if ((rowKhesra && targetK === rowKhesra) || rowLeadTokens.indexOf(targetK) !== -1) {
                  matchedPlotIdx = p;
                  break;
                }
              }
            }
            // Priority 3: Single-plot deed & single data row
            if (matchedPlotIdx === -1 && dataRows.length === 1 && plotRows.length === 1 && !usedPlotIndexes[0]) {
              matchedPlotIdx = 0;
            }
            if (matchedPlotIdx === -1) continue;

            var pr = plotRows[matchedPlotIdx];
            usedPlotIndexes[matchedPlotIdx] = true;

            // Resolve 6 inputs either by header column index or fallback order
            var inps = entry.inputs;
            var fieldSpecs = [
              { el: getCellInput(row, meta.colMap.acre) || (inps.length >= 6 ? inps[0] : null), val: pr.transactedAreaAcre || '' },
              { el: getCellInput(row, meta.colMap.decimal) || (inps.length >= 6 ? inps[1] : null), val: pr.transactedAreaDecimal || '' },
              { el: getCellInput(row, meta.colMap.north) || (inps.length >= 6 ? inps[2] : null), val: pr.boundaryNorth || '' },
              { el: getCellInput(row, meta.colMap.south) || (inps.length >= 6 ? inps[3] : null), val: pr.boundarySouth || '' },
              { el: getCellInput(row, meta.colMap.east) || (inps.length >= 6 ? inps[4] : null), val: pr.boundaryEast || '' },
              { el: getCellInput(row, meta.colMap.west) || (inps.length >= 6 ? inps[5] : null), val: pr.boundaryWest || '' }
            ];

            var rowFilled = 0;
            for (var fi = 0; fi < fieldSpecs.length; fi++) {
              var spec = fieldSpecs[fi];
              if (!spec.el || !spec.val.toString().trim()) continue;
              if (onlyFillEmpty && hasExistingValue(spec.el)) {
                skippedExisting++;
                continue;
              }
              if (setNativeValue(spec.el, spec.val.toString().trim(), 'plotField')) {
                highlight(spec.el);
                rowFilled++;
                plotFilledCount++;
              }
            }
            if (rowFilled > 0) {
              var tag = pr.khesraNumber ? ('Plot ' + pr.khesraNumber) : ('Row ' + (dr + 1));
              matchedLabels.push(tag + ' (' + rowFilled + ')');
            }
          }
        }
      }
    }

    try { fillPlotTables(); } catch (e) {}

    // Pass 1: Custom Domain Mappings (CSS selector, #id, name)
    Object.keys(customMappings).forEach(function(fieldKey) {
      var val = values[fieldKey];
      if (!val || filledKeys[fieldKey]) return;
      var hint = customMappings[fieldKey];
      var filled = false;
      for (var d = 0; d < docs.length && !filled; d++) {
        var doc = docs[d];
        var el = null;
        try { el = doc.querySelector(hint); } catch (e) {}
        if (!el) {
          el = doc.querySelector('[name="' + hint.replace(/"/g, '') + '"], [id="' + hint.replace(/"/g, '') + '"]');
        }
        if (el && isFillable(el) && usedElements.indexOf(el) === -1) {
          if (shouldSkipExisting(fieldKey, el)) {
            skippedExisting++;
            filledKeys[fieldKey] = true;
            filled = true;
          } else if (setNativeValue(el, val, fieldKey)) {
            markFilled(el, fieldKey);
            filled = true;
          }
        }
      }
    });

    // Pass 2: Bihar Bhumi & Indian Portal Smart Multi-Signal Matching (English + Hindi)
    function isBiharBhumiHost() {
      return (location.hostname || '').indexOf('biharbhumi') !== -1 ||
             (document.title || '').toLowerCase().indexOf('mutation') !== -1;
    }

    var candidates = [];
    for (var d = 0; d < docs.length; d++) {
      var doc = docs[d];
      var els = doc.querySelectorAll('input, textarea, select');
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (!isFillable(el) || usedElements.indexOf(el) !== -1) continue;
        candidates.push({ doc: doc, el: el, meta: getFieldMetaText(doc, el) });
      }
    }

    var extraBiharMatches = [
      { key: 'buyerName', phrases: ['आवेदक का पूरा नाम', 'applicant name', 'buyer name', 'क्रेता का नाम', 'name of buyer'] },
      { key: 'buyerFatherOrSpouse', phrases: ['enter father', 'husband/represented', 'आवेदक के पिता', 'पिता/पति का नाम', 'father/husband'] },
      { key: 'buyerRelation', phrases: ['select relation', 'आवेदक और पिता', 'संबंध को चुने', 'relation'] },
      { key: 'deedType', phrases: ['mutation type', 'दाखिल खारिज के प्रकार', 'दस्तावेज का प्रकार', 'deed type'] },
      { key: 'wardOrVillage', phrases: ['please enter your village', 'village/town', 'गाँव/शहर का नाम', 'मौजा'] },
      { key: 'buyerAddress', phrases: ['please enter your address', 'पता लिखें', 'वर्तमान पता', 'स्थायी पता'] },
      { key: 'district', phrases: ['please enter your district', 'जिला का नाम लिखें'] },
      { key: 'state', phrases: ['please enter your state', 'राज्य का नाम लिखें'] },
      { key: 'pinCode', phrases: ['please enter your area pin', 'पिन कोड लिखें'] },
      { key: 'plotOrSurveyNumber', phrases: ['khesra', 'khasra', 'खेसरा', 'plot no'] },
      { key: 'khataOrGataNumber', phrases: ['khata', 'खाता संख्या', 'खाता'] },
      { key: 'areaSqFtOrSqM', phrases: ['rakba', 'area', 'रकबा', 'क्षेत्रफल', 'decimal', 'acre'] },
      { key: 'registrationNumber', phrases: ['deed number', 'deed no', 'document no', 'दस्तावेज़ संख्या', 'दस्तावेज संख्या', 'reg no'] },
      { key: 'registrationDate', phrases: ['deed date', 'registration date', 'पंजीकरण तिथि', 'तिथि'] },
      { key: 'considerationAmount', phrases: ['amount', 'consideration', 'मूल्य', 'राशि'] },
      { key: 'subRegistrarOffice', phrases: ['court', 'sro', 'sub registrar', 'office', 'उप निबंधक'] }
    ];

    if (isBiharBhumiHost()) {
      for (var bi = 0; bi < extraBiharMatches.length; bi++) {
        var rule = extraBiharMatches[bi];
        var val = values[rule.key];
        if (!val) continue;
        // For address columns (village, address, district, state, pinCode), fill ALL matching empty inputs (Present + Permanent)
        var allowMultiple = ['wardOrVillage', 'buyerAddress', 'district', 'state', 'pinCode'].indexOf(rule.key) !== -1;
        for (var ci = 0; ci < candidates.length; ci++) {
          var cand = candidates[ci];
          if (usedElements.indexOf(cand.el) !== -1) continue;
          if (!allowMultiple && filledKeys[rule.key]) continue;
          var hit = false;
          for (var pi = 0; pi < rule.phrases.length; pi++) {
            var p = norm(rule.phrases[pi]);
            if (p && cand.meta.indexOf(p) !== -1) { hit = true; break; }
          }
          if (hit) {
            if (shouldSkipExisting(rule.key, cand.el)) {
              skippedExisting++;
              if (!allowMultiple) filledKeys[rule.key] = true;
            } else if (setNativeValue(cand.el, val, rule.key)) {
              usedElements.push(cand.el);
              if (!filledKeys[rule.key]) {
                filledKeys[rule.key] = true;
                matchedLabels.push(labels[rule.key] || rule.key);
              }
              highlight(cand.el);
            }
          }
        }
      }
    }

    // Pass 3: General multi-signal fuzzy match for remaining fields
    var keys = Object.keys(values).filter(function(k) { return !filledKeys[k]; });
    var scores = [];
    for (var ki = 0; ki < keys.length; ki++) {
      var k = keys[ki];
      var aliasList = aliases[k] || [k];
      for (var ci = 0; ci < candidates.length; ci++) {
        var cand = candidates[ci];
        if (!cand.meta || usedElements.indexOf(cand.el) !== -1) continue;
        var bestScore = 0;
        for (var ai = 0; ai < aliasList.length; ai++) {
          var alias = norm(aliasList[ai]);
          if (!alias) continue;
          var score = 0;
          if (cand.meta === alias) score = 100;
          else if (norm(cand.el.getAttribute('name')) === alias || norm(cand.el.getAttribute('id')) === alias) score = 95;
          else if (cand.meta.indexOf(alias) !== -1) score = 60 + Math.min(alias.length, 30);
          else {
            var words = alias.split(' ');
            var hits = 0;
            for (var wi = 0; wi < words.length; wi++) {
              if (words[wi].length >= 2 && cand.meta.indexOf(words[wi]) !== -1) hits++;
            }
            if (words.length > 0 && hits === words.length) score = 50 + words.length * 4;
          }
          if (score > bestScore) bestScore = score;
        }
        if (bestScore >= 54) {
          scores.push({ key: k, cand: cand, score: bestScore });
        }
      }
    }

    scores.sort(function(a, b) { return b.score - a.score; });
    for (var si = 0; si < scores.length; si++) {
      var item = scores[si];
      if (filledKeys[item.key] || usedElements.indexOf(item.cand.el) !== -1) continue;
      if (shouldSkipExisting(item.key, item.cand.el)) {
        skippedExisting++;
        filledKeys[item.key] = true;
        continue;
      }
      if (setNativeValue(item.cand.el, values[item.key], item.key)) {
        markFilled(item.cand.el, item.key);
      }
    }

    // Pass 4: Auto-tick "Same as Present" checkbox if present on Bihar Bhumi when Permanent matches
    try {
      for (var d = 0; d < docs.length; d++) {
        var cbs = docs[d].querySelectorAll('input[type="checkbox"]');
        for (var i = 0; i < cbs.length; i++) {
          var cb = cbs[i];
          var cbMeta = getFieldMetaText(docs[d], cb);
          if (cbMeta.indexOf('same as present') !== -1 && !cb.checked && matchedLabels.length > 0) {
            cb.click();
          }
        }
      }
    } catch (e) {}

    // Subtle confirmation toast inside the webpage
    try {
      var existingToast = document.getElementById('deedfill-toast');
      if (existingToast) existingToast.remove();
      var toast = document.createElement('div');
      toast.id = 'deedfill-toast';
      var totalFilled = matchedLabels.length;
      if (plotFilledCount > 0) {
        // Report accurate field count including multi-plot cells filled
        var nonPlotCount = matchedLabels.filter(function(lbl) { return lbl.indexOf('Plot ') !== 0 && lbl.indexOf('Row ') !== 0; }).length;
        totalFilled = nonPlotCount + plotFilledCount;
      }
      var extra = skippedExisting > 0 ? ' (' + skippedExisting + ' kept)' : '';
      toast.textContent = 'DeedFill: ' + totalFilled + ' field(s) filled' + extra;
      toast.style.cssText = 'position:fixed;bottom:16px;left:50%;transform:translateX(-50%);z-index:999999;background:#0D5C54;color:#fff;padding:10px 18px;border-radius:999px;font:600 13px sans-serif;box-shadow:0 8px 24px rgba(0,0,0,0.22);pointer-events:none;';
      document.body.appendChild(toast);
      setTimeout(function() { if (toast.parentNode) toast.remove(); }, 3400);
    } catch (e) {}

    var finalFilledCount = matchedLabels.length;
    if (plotFilledCount > 0) {
      var nonPlotLabels = matchedLabels.filter(function(lbl) { return lbl.indexOf('Plot ') !== 0 && lbl.indexOf('Row ') !== 0; }).length;
      finalFilledCount = nonPlotLabels + plotFilledCount;
    }

    var diagError = null;
    if (finalFilledCount === 0 && plotTableDetected) {
      diagError = plotRows.length === 0
        ? 'Plot table open hai — deed PDF ko re-scan karein ya editor me Plot Details Table bharein.'
        : 'Plot table open hai par koi matching Khesra nahi mila (' + plotRows.length + ' plot row checked).';
    }

    return JSON.stringify({
      filledCount: finalFilledCount,
      totalFields: Object.keys(values).length + (plotRows.length * 6),
      matchedLabels: matchedLabels,
      error: diagError
    });
  } catch (err) {
    return JSON.stringify({
      filledCount: 0,
      totalFields: 0,
      matchedLabels: [],
      error: String(err)
    });
  }
})();
        """.trimIndent()
    }

    fun parseResult(rawJsResult: String?): AutoFillResult {
        if (rawJsResult.isNullOrBlank() || rawJsResult == "null") {
            return AutoFillResult(0, 0, emptyList(), "No response from page.")
        }
        return try {
            val unwrapped = if (rawJsResult.startsWith("\"") && rawJsResult.endsWith("\"")) {
                org.json.JSONTokener(rawJsResult).nextValue().toString()
            } else {
                rawJsResult
            }
            val obj = JSONObject(unwrapped)
            val arr = obj.optJSONArray("matchedLabels")
            val labels = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) add(arr.optString(i))
                }
            }
            val err = obj.optString("error", "").takeIf { it.isNotBlank() }
            AutoFillResult(
                filledCount = obj.optInt("filledCount", 0),
                totalFields = obj.optInt("totalFields", 0),
                matchedLabels = labels,
                error = err
            )
        } catch (_: Exception) {
            AutoFillResult(0, 0, emptyList(), "Could not read fill summary.")
        }
    }
}
