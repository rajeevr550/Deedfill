(function () {
  'use strict';

  var STORAGE_KEY = 'deedfill_webapp_state_v19';
  var DEMO_URL = 'https://demo.deedfill.app/';

  var DEED_TYPES = [
    { key: 'SALE_DEED', label: 'Sale Deed', shortLabel: 'Sale', mutation: 'Sale-Purchase' },
    { key: 'GIFT_DEED', label: 'Gift Deed', shortLabel: 'Gift', mutation: 'Gift' },
    { key: 'LEASE_DEED', label: 'Lease Deed', shortLabel: 'Lease', mutation: 'Lease' },
    { key: 'MORTGAGE_DEED', label: 'Mortgage Deed', shortLabel: 'Mortgage', mutation: 'Sale-Purchase' },
    { key: 'POWER_OF_ATTORNEY', label: 'Power of Attorney', shortLabel: 'POA', mutation: 'Sale-Purchase' },
    { key: 'PARTITION_DEED', label: 'Partition Deed', shortLabel: 'Partition', mutation: 'Partition' },
    { key: 'WILL_DEED', label: 'Will Deed', shortLabel: 'Will', mutation: 'Will' },
    { key: 'OTHER', label: 'Other Deed', shortLabel: 'Other', mutation: 'Sale-Purchase' }
  ];

  var CATEGORIES = [
    { key: 'REGISTRATION', label: 'Registration Details' },
    { key: 'PARTIES', label: 'Seller & Buyer Details' },
    { key: 'PROPERTY', label: 'Property & Land Details' },
    { key: 'FINANCIALS', label: 'Valuation & Stamp Duty' },
    { key: 'WITNESSES', label: 'Witnesses & Boundaries' }
  ];

  var FIELD_CATALOG = [
    { key: 'registrationNumber', label: 'Registration / Deed No.', cat: 'REGISTRATION', aliases: ['registration number', 'reg no', 'deed number', 'deed no', 'document number', 'doc no', 'registry number', 'रजिस्ट्री संख्या', 'दस्तावेज़ संख्या', 'लेख संख्या'] },
    { key: 'registrationDate', label: 'Registration Date', cat: 'REGISTRATION', aliases: ['registration date', 'reg date', 'date of registration', 'registry date', 'पंजीकरण तिथि', 'रजिस्ट्री दिनांक', 'निबंधन तिथि'] },
    { key: 'executionDate', label: 'Execution Date', cat: 'REGISTRATION', aliases: ['execution date', 'exec date', 'deed date', 'date of execution', 'निष्पादन तिथि'] },
    { key: 'subRegistrarOffice', label: 'Sub-Registrar Office (SRO)', cat: 'REGISTRATION', aliases: ['sub registrar', 'sro', 'registration office', 'उप निबंधक', 'निबंधक कार्यालय', 'कार्यालय'] },
    { key: 'bookNumber', label: 'Book No.', cat: 'REGISTRATION', aliases: ['book number', 'book no', 'bahi', 'बही संख्या'] },
    { key: 'volumeNumber', label: 'Volume / Jild No.', cat: 'REGISTRATION', aliases: ['volume number', 'volume no', 'vol no', 'jild', 'जिल्द संख्या'] },
    { key: 'pageNumber', label: 'Page / Serial No.', cat: 'REGISTRATION', aliases: ['page number', 'page no', 'serial no', 'पृष्ठ संख्या'] },

    { key: 'sellerName', label: 'Seller / Vendor Name', cat: 'PARTIES', aliases: ['seller name', 'vendor name', 'executant', 'first party', 'seller', 'vendor', 'विक्रेता का नाम', 'विक्रेता', 'प्रथम पक्ष'] },
    { key: 'sellerFatherOrSpouse', label: 'Seller Father / Spouse', cat: 'PARTIES', aliases: ['seller father', 'vendor father', 'executant father', 'seller spouse', 'विक्रेता पिता', 'विक्रेता के पिता'] },
    { key: 'sellerPan', label: 'Seller PAN', cat: 'PARTIES', aliases: ['seller pan', 'vendor pan', 'विक्रेता पैन'] },
    { key: 'sellerAddress', label: 'Seller Address', cat: 'PARTIES', multiline: true, aliases: ['seller address', 'vendor address', 'first party address', 'विक्रेता का पता', 'विक्रेता पता'] },
    { key: 'buyerName', label: 'Buyer / Vendee Name', cat: 'PARTIES', aliases: ['buyer name', 'purchaser name', 'applicant name', 'vendee', 'claimant', 'second party', 'buyer', 'क्रेता का नाम', 'आवेदक का नाम', 'क्रेता', 'द्वितीय पक्ष'] },
    { key: 'buyerFatherOrSpouse', label: 'Buyer Father / Husband Name', cat: 'PARTIES', aliases: ['buyer father', 'applicant father', 'purchaser father', 'father/husband name', 'father name', 'husband name', 'पिता/पति का नाम', 'पिता का नाम', 'क्रेता के पिता'] },
    { key: 'buyerRelation', label: 'Buyer Relation (S/O, W/O, D/O)', cat: 'PARTIES', aliases: ['relation', 'relationship', 'संबंध'] },
    { key: 'buyerMobile', label: 'Applicant / Buyer Mobile', cat: 'PARTIES', aliases: ['mobile number', 'mobile', 'phone', 'contact no', 'मोबाइल नंबर', 'मोबाइल'] },
    { key: 'buyerEmail', label: 'Applicant / Buyer Email', cat: 'PARTIES', aliases: ['email id', 'e-mail', 'email', 'ईमेल'] },
    { key: 'buyerPan', label: 'Buyer PAN', cat: 'PARTIES', aliases: ['buyer pan', 'purchaser pan', 'pan number', 'pan no', 'पैन नंबर'] },
    { key: 'buyerAddress', label: 'Buyer / Present Address', cat: 'PARTIES', multiline: true, aliases: ['buyer address', 'applicant address', 'present address', 'permanent address', 'purchaser address', 'क्रेता का पता', 'वर्तमान पता', 'स्थायी पता'] },

    { key: 'propertyType', label: 'Property Type', cat: 'PROPERTY', aliases: ['property type', 'land type', 'property category', 'संपत्ति प्रकार', 'भूमि प्रकार'] },
    { key: 'plotOrSurveyNumber', label: 'Plot / Survey / Khesra No.', cat: 'PROPERTY', aliases: ['khesra no', 'khasra no', 'plot no', 'survey no', 'khesra number', 'khasra number', 'plot number', 'खेसरा संख्या', 'खसरा संख्या', 'प्लॉट संख्या'] },
    { key: 'khataOrGataNumber', label: 'Khata / Gata / Khatauni No.', cat: 'PROPERTY', aliases: ['khata no', 'khata number', 'gata no', 'khatauni', 'jamabandi', 'खाता संख्या', 'खतौनी', 'गाटा संख्या'] },
    { key: 'areaSqFtOrSqM', label: 'Property Area / Rakba', cat: 'PROPERTY', aliases: ['total area', 'land area', 'plot area', 'rakba', 'area', 'रकबा', 'क्षेत्रफल'] },
    { key: 'propertyAddress', label: 'Property Address', cat: 'PROPERTY', multiline: true, aliases: ['property address', 'site address', 'premises address', 'संपत्ति का पता'] },
    { key: 'wardOrVillage', label: 'Village / Town / Mauza', cat: 'PROPERTY', aliases: ['village/town', 'revenue village', 'village', 'mauza', 'ward', 'mohalla', 'मौजा', 'गाँव', 'गांव', 'ग्राम', 'वार्ड'] },
    { key: 'tehsilOrTaluka', label: 'Circle / Anchal / Tehsil', cat: 'PROPERTY', aliases: ['anchal', 'circle', 'tehsil', 'taluka', 'block', 'अंचल', 'तहसील', 'तालुका'] },
    { key: 'district', label: 'District', cat: 'PROPERTY', aliases: ['district name', 'district', 'dist', 'zilla', 'जिला'] },
    { key: 'state', label: 'State', cat: 'PROPERTY', aliases: ['state name', 'state', 'राज्य'] },
    { key: 'pinCode', label: 'PIN Code', cat: 'PROPERTY', aliases: ['area pin code', 'pin code', 'pincode', 'postal code', 'पिन कोड'] },

    { key: 'considerationAmount', label: 'Consideration Amount (₹)', cat: 'FINANCIALS', aliases: ['consideration amount', 'sale amount', 'consideration', 'total price', 'amount', 'प्रतिफल राशि', 'विक्रय मूल्य', 'मूल्य'] },
    { key: 'marketValue', label: 'Circle / Market Value (₹)', cat: 'FINANCIALS', aliases: ['market value', 'circle rate', 'guideline value', 'valuation', 'बाजार मूल्य', 'सर्किल रेट'] },
    { key: 'stampDutyAmount', label: 'Stamp Duty Paid (₹)', cat: 'FINANCIALS', aliases: ['stamp duty', 'stamp amount', 'e-stamp', 'स्टाम्प शुल्क', 'मुद्रांक शुल्क'] },
    { key: 'registrationFeeAmount', label: 'Registration Fee (₹)', cat: 'FINANCIALS', aliases: ['registration fee', 'reg fee', 'निबंधन शुल्क', 'पंजीकरण शुल्क'] },

    { key: 'witness1Name', label: 'Witness 1 Name', cat: 'WITNESSES', aliases: ['witness 1', 'first witness', 'witness1', 'गवाह 1'] },
    { key: 'witness2Name', label: 'Witness 2 Name', cat: 'WITNESSES', aliases: ['witness 2', 'second witness', 'witness2', 'गवाह 2'] },
    { key: 'boundaries', label: 'Boundaries (Chauhaddi)', cat: 'WITNESSES', multiline: true, aliases: ['boundaries', 'boundary', 'chauhaddi', 'चौहद्दी', 'सीमाएं'] }
  ];

  var PORTAL_PRESETS = [
    { name: 'Bihar Bhumi Demo', url: DEMO_URL, isDemo: true },
    { name: 'Bihar Bhumi (Live)', url: 'https://biharbhumi.bihar.gov.in/Biharbhumi/', isDemo: false },
    { name: 'IGR Maharashtra', url: 'https://igrmaharashtra.gov.in/', isDemo: false },
    { name: 'IGRS UP', url: 'https://igrsup.gov.in/', isDemo: false },
    { name: 'Kaveri 2.0', url: 'https://kaveri.karnataka.gov.in/', isDemo: false },
    { name: 'NGDRS Portal', url: 'https://ngdrs.gov.in/', isDemo: false }
  ];

  var FORCE_REPLACE_KEYS = [
    'buyerName', 'buyerFatherOrSpouse', 'buyerRelation',
    'sellerName', 'sellerFatherOrSpouse', 'sellerRelation',
    'buyerAddress', 'sellerAddress', 'propertyAddress',
    'wardOrVillage', 'tehsilOrTaluka', 'district', 'state', 'pinCode'
  ];

  var DEFAULT_JAMABANDI_ROWS = [
    { khata: '110', khesra: '151', rakba: '0 ए 9.25 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' },
    { khata: '11', khesra: '153', rakba: '0 ए 2 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' },
    { khata: '10', khesra: '185/471', rakba: '0 ए 0 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' },
    { khata: '10', khesra: '313', rakba: '0 ए 67 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' },
    { khata: '10', khesra: '347', rakba: '0 ए 17 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' },
    { khata: '10', khesra: '350', rakba: '0 ए 25 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' },
    { khata: '10', khesra: '352', rakba: '0 ए 34 डि 0 हे', acre: '', decimal: '', north: '', south: '', east: '', west: '' }
  ];

  var SAMPLE_DEED_TEXT = [
    'Deed Type: Sale Deed',
    'Deed No: 4521/2026',
    'Registration Date: 2026-11-18',
    'Execution Date: 2026-11-16',
    'Sub Registrar: Sultanganj',
    'Book No: 1',
    'Volume No: 42',
    'Page No: 118',
    'Buyer Name: RAJEEV RANJAN',
    'Buyer Father: Ram Prasad Mandal',
    'Relation: Son of',
    'Buyer PAN: ABCDE1234F',
    'Buyer Address: Station Road, Sultanganj, Bhagalpur, Bihar - 813213',
    'Seller Name: Suresh Kumar Singh',
    'Seller Father: Late Mohan Singh',
    'Seller PAN: FGHIJ5678K',
    'Seller Address: Akbarnagar, Bhagalpur, Bihar - 812004',
    'Property Type: Agricultural / Residential',
    'Village: Sultanganj',
    'Anchal: Sultanganj',
    'District: Bhagalpur',
    'State: Bihar',
    'Pin Code: 813213',
    'Khata No: 10',
    'Khesra No: 313',
    'Area: 0 Acre 12.5 Decimal',
    'Boundaries: North - Road, South - Nij, East - Verma Ji, West - Lane',
    'Consideration Amount: 850000',
    'Market Value: 920000',
    'Stamp Duty: 51000',
    'Registration Fee: 17000',
    'Witness 1: Mahesh Prasad',
    'Witness 2: Sanjay Yadav',
    'Plot: Khata 110 | Khesra 151 | Acre 0 | Decimal 9.25 | North Rasta | South Nij | East Ram | West Mohan',
    'Plot: Khata 10 | Khesra 185/471 | Acre 0 | Decimal 4.5 | North Canal | South Road | East Sohan | West Hari',
    'Plot: Khata 10 | Khesra 313 | Acre 0 | Decimal 12.5 | North Road | South Nij | East Verma Ji | West Lane'
  ].join('\n');

  function uid(prefix) {
    return (prefix || 'id') + '_' + Date.now().toString(36) + '_' + Math.random().toString(36).slice(2, 7);
  }

  function toAsciiDigits(s) {
    var map = { '०': '0', '१': '1', '२': '2', '३': '3', '४': '4', '५': '5', '६': '6', '७': '7', '८': '8', '९': '9' };
    return (s || '').toString().replace(/[०-९]/g, function (ch) { return map[ch] || ch; });
  }

  function normPlotNum(s) {
    var t = toAsciiDigits(s).toLowerCase().replace(/\s*\/\s*/g, '/').replace(/\s+/g, '').replace(/[^0-9a-z\/\-]/g, '');
    if (!t) return '';
    return t.split('/').map(function (part) { return part.replace(/^0+(\d)/, '$1'); }).join('/');
  }

  function extractDomain(url) {
    try {
      return new URL(url.trim()).hostname.toLowerCase().replace(/^www\./, '');
    } catch (e) {
      return '';
    }
  }

  function createEmptyDeed(overrides) {
    var base = {
      id: uid('deed'),
      title: 'New Registered Deed',
      deedType: 'SALE_DEED',
      rawText: '',
      plots: [],
      updatedAt: new Date().toISOString()
    };
    FIELD_CATALOG.forEach(function (f) { base[f.key] = ''; });
    return Object.assign(base, overrides || {});
  }

  function createSampleDeed() {
    var d = createEmptyDeed({
      title: 'Sale Deed • Plot 313 (Sample)',
      deedType: 'SALE_DEED',
      rawText: SAMPLE_DEED_TEXT
    });
    return applyParsedToDeed(d, parseDeedText(SAMPLE_DEED_TEXT));
  }

  function defaultTemplates() {
    return [
      {
        id: 'tpl_biharbhumi',
        name: 'Bihar Bhumi Online Mutation',
        url: 'https://biharbhumi.bihar.gov.in/Biharbhumi/',
        domain: 'biharbhumi.bihar.gov.in',
        notes: 'Matches Applicant, Plot Details Popup, Buyer, Seller & Document tabs.',
        mappings: {}
      }
    ];
  }

  var state = {
    deeds: [],
    templates: [],
    activeDeedId: '',
    portalUrl: DEMO_URL,
    portalPlotRows: DEFAULT_JAMABANDI_ROWS.map(function (r) { return Object.assign({}, r); }),
    portalFormValues: {},
    zoomPercent: 100,
    deedTypeFilter: 'ALL',
    deedSearch: '',
    editingTemplateId: '',
    draftMappings: [],
    uploadedPhotos: []
  };

  function showStatus(msg, isWarn) {
    var box = document.getElementById('globalStatus');
    document.getElementById('globalStatusText').textContent = msg;
    box.classList.toggle('warn', !!isWarn);
    box.classList.add('show');
  }

  function hideStatus() {
    document.getElementById('globalStatus').classList.remove('show');
  }

  function copyText(text, btn) {
    function done() {
      if (btn) {
        var prev = btn.textContent;
        btn.textContent = 'Copied!';
        setTimeout(function () { btn.textContent = prev || 'Copy'; }, 1200);
      } else {
        showStatus('Copied to clipboard.');
      }
    }
    if (navigator.clipboard && navigator.clipboard.writeText) {
      navigator.clipboard.writeText(text).then(done).catch(function () { fallbackCopy(text, done); });
    } else {
      fallbackCopy(text, done);
    }
  }

  function fallbackCopy(text, cb) {
    try {
      var ta = document.createElement('textarea');
      ta.value = text;
      ta.style.position = 'fixed';
      ta.style.opacity = '0';
      document.body.appendChild(ta);
      ta.select();
      document.execCommand('copy');
      document.body.removeChild(ta);
      if (cb) cb();
    } catch (e) {}
  }

  function getActiveDeed() {
    return state.deeds.find(function (d) { return d.id === state.activeDeedId; }) || state.deeds[0] || null;
  }

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify({
        deeds: state.deeds,
        templates: state.templates,
        activeDeedId: state.activeDeedId,
        portalUrl: state.portalUrl,
        portalPlotRows: state.portalPlotRows,
        portalFormValues: state.portalFormValues,
        zoomPercent: state.zoomPercent
      }));
    } catch (e) {}
  }

  function loadState() {
    try {
      var raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        var saved = JSON.parse(raw);
        if (Array.isArray(saved.deeds) && saved.deeds.length) state.deeds = saved.deeds;
        if (Array.isArray(saved.templates)) state.templates = saved.templates;
        if (saved.activeDeedId) state.activeDeedId = saved.activeDeedId;
        if (saved.portalUrl) state.portalUrl = saved.portalUrl;
        if (Array.isArray(saved.portalPlotRows) && saved.portalPlotRows.length) state.portalPlotRows = saved.portalPlotRows;
        if (saved.portalFormValues && typeof saved.portalFormValues === 'object') state.portalFormValues = saved.portalFormValues;
        if (typeof saved.zoomPercent === 'number') state.zoomPercent = Math.min(140, Math.max(50, saved.zoomPercent));
      }
    } catch (e) {}

    if (!state.deeds.length) {
      var sample = createSampleDeed();
      state.deeds = [sample];
      state.activeDeedId = sample.id;
    }
    if (!state.templates.length) {
      state.templates = defaultTemplates();
    }
    if (!state.deeds.some(function (d) { return d.id === state.activeDeedId; })) {
      state.activeDeedId = state.deeds[0].id;
    }
  }

  function normalizeDeedType(raw) {
    var v = (raw || '').toString().toLowerCase();
    if (v.indexOf('gift') !== -1 || v.indexOf('दान') !== -1) return 'GIFT_DEED';
    if (v.indexOf('lease') !== -1 || v.indexOf('पट्टा') !== -1) return 'LEASE_DEED';
    if (v.indexOf('mort') !== -1 || v.indexOf('बंधक') !== -1) return 'MORTGAGE_DEED';
    if (v.indexOf('power') !== -1 || v.indexOf('poa') !== -1 || v.indexOf('मुख्तारनामा') !== -1) return 'POWER_OF_ATTORNEY';
    if (v.indexOf('part') !== -1 || v.indexOf('बंटवारा') !== -1) return 'PARTITION_DEED';
    if (v.indexOf('will') !== -1 || v.indexOf('वसीयत') !== -1) return 'WILL_DEED';
    if (v.indexOf('sale') !== -1 || v.indexOf('बैनामा') !== -1 || v.indexOf('केवाला') !== -1 || v.indexOf('विक्रय') !== -1) return 'SALE_DEED';
    return 'OTHER';
  }

  function normalizeRelation(raw) {
    var v = (raw || '').toString().toLowerCase();
    if (v.indexOf('wife') !== -1 || v.indexOf('w/o') !== -1 || v.indexOf('पत्नी') !== -1) return 'Wife of';
    if (v.indexOf('daughter') !== -1 || v.indexOf('d/o') !== -1 || v.indexOf('पुत्री') !== -1) return 'Daughter of';
    if (v.indexOf('son') !== -1 || v.indexOf('s/o') !== -1 || v.indexOf('पुत्र') !== -1) return 'Son of';
    return raw || '';
  }

  function escapeRegExp(s) {
    return s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  }

  function parsePlotEntries(text) {
    var out = [];
    var lines = (text || '').split(/\r?\n/);
    lines.forEach(function (rawLine) {
      var line = toAsciiDigits(rawLine).trim();
      if (!line) return;
      if (!/^plot\s*[:\-]/i.test(line) && line.indexOf('|') === -1) return;
      if (!/(khesra|khasra|खेसरा|khata|खाता)/i.test(line)) return;
      var parts = line.replace(/^plot\s*[:\-]\s*/i, '').split('|');
      var obj = {
        khataNumber: '', khesraNumber: '',
        transactedAreaAcre: '', transactedAreaDecimal: '',
        boundaryNorth: '', boundarySouth: '', boundaryEast: '', boundaryWest: ''
      };
      parts.forEach(function (p) {
        var seg = p.trim();
        var m;
        if ((m = seg.match(/^(?:khata|खाता)(?:\s*no)?\s*[:\-]?\s*(.+)$/i))) obj.khataNumber = m[1].trim();
        else if ((m = seg.match(/^(?:khesra|khasra|plot|खेसरा)(?:\s*no)?\s*[:\-]?\s*(.+)$/i))) obj.khesraNumber = m[1].trim();
        else if ((m = seg.match(/^(?:acre|एकड़)\s*[:\-]?\s*([0-9.]+)/i))) obj.transactedAreaAcre = m[1].trim();
        else if ((m = seg.match(/^(?:decimal|dismil|dec|डिसमील)\s*[:\-]?\s*([0-9.]+)/i))) obj.transactedAreaDecimal = m[1].trim();
        else if ((m = seg.match(/^(?:north|उत्तर)\s*[:\-]?\s*(.+)$/i))) obj.boundaryNorth = m[1].trim();
        else if ((m = seg.match(/^(?:south|दक्षिण)\s*[:\-]?\s*(.+)$/i))) obj.boundarySouth = m[1].trim();
        else if ((m = seg.match(/^(?:east|पूर्व)\s*[:\-]?\s*(.+)$/i))) obj.boundaryEast = m[1].trim();
        else if ((m = seg.match(/^(?:west|पश्चिम)\s*[:\-]?\s*(.+)$/i))) obj.boundaryWest = m[1].trim();
      });
      if (obj.khesraNumber || obj.khataNumber) out.push(obj);
    });
    return out;
  }

  function parseDeedText(text) {
    var result = { fields: {}, deedType: '', plots: parsePlotEntries(text) };
    var lines = (text || '').split(/\r?\n/);

    lines.forEach(function (rawLine) {
      var line = rawLine.trim();
      if (!line) return;
      var tm = line.match(/^(?:deed\s*type|mutation\s*type|प्रकार)\s*[:\-]\s*(.+)$/i);
      if (tm && tm[1]) {
        result.deedType = normalizeDeedType(tm[1]);
        return;
      }
      FIELD_CATALOG.forEach(function (meta) {
        if (result.fields[meta.key]) return;
        for (var i = 0; i < meta.aliases.length; i++) {
          var alias = meta.aliases[i];
          var rx = new RegExp('^' + escapeRegExp(alias) + '\\s*[:\\-]\\s*(.+)$', 'i');
          var m = line.match(rx);
          if (m && m[1]) {
            var val = m[1].trim();
            if (meta.key === 'buyerRelation') val = normalizeRelation(val);
            result.fields[meta.key] = val;
            break;
          }
        }
      });
    });

    if (!result.fields.khataOrGataNumber && result.plots.length && result.plots[0].khataNumber) {
      result.fields.khataOrGataNumber = result.plots[0].khataNumber;
    }
    if (!result.fields.plotOrSurveyNumber && result.plots.length && result.plots[0].khesraNumber) {
      result.fields.plotOrSurveyNumber = result.plots[0].khesraNumber;
    }
    return result;
  }

  function applyParsedToDeed(deed, parsed) {
    var updated = Object.assign({}, deed);
    if (parsed.deedType) updated.deedType = parsed.deedType;
    Object.keys(parsed.fields).forEach(function (k) {
      if (parsed.fields[k]) updated[k] = parsed.fields[k];
    });
    if (parsed.plots && parsed.plots.length) {
      updated.plots = parsed.plots;
    }
    var typeObj = DEED_TYPES.find(function (t) { return t.key === updated.deedType; }) || DEED_TYPES[0];
    if (!updated.title || updated.title === 'New Registered Deed') {
      var parts = [typeObj.label];
      if (updated.plotOrSurveyNumber) parts.push('Plot ' + updated.plotOrSurveyNumber);
      else if (updated.buyerName) parts.push(updated.buyerName);
      updated.title = parts.join(' • ');
    }
    updated.updatedAt = new Date().toISOString();
    return updated;
  }

  function countPopulatedFields(deed) {
    if (!deed) return 0;
    return FIELD_CATALOG.filter(function (f) { return (deed[f.key] || '').toString().trim() !== ''; }).length;
  }

  function buildEffectivePlotRows(deed) {
    if (!deed) return [];
    if (Array.isArray(deed.plots) && deed.plots.length) return deed.plots;
    if (!deed.plotOrSurveyNumber && !deed.khataOrGataNumber) return [];
    var row = {
      khataNumber: deed.khataOrGataNumber || '',
      khesraNumber: deed.plotOrSurveyNumber || '',
      transactedAreaAcre: '',
      transactedAreaDecimal: '',
      boundaryNorth: '',
      boundarySouth: '',
      boundaryEast: '',
      boundaryWest: ''
    };
    var areaNorm = toAsciiDigits(deed.areaSqFtOrSqM || '');
    var ma = areaNorm.match(/([0-9.]+)\s*(?:acre|एकड़)/i);
    var md = areaNorm.match(/([0-9.]+)\s*(?:decimal|dismil|dec|डिसमील)/i);
    if (ma) row.transactedAreaAcre = ma[1];
    if (md) row.transactedAreaDecimal = md[1];
    var b = deed.boundaries || '';
    var mn = b.match(/(?:north|उत्तर)\s*[:\-]?\s*([^,;|]+)/i);
    var ms = b.match(/(?:south|दक्षिण)\s*[:\-]?\s*([^,;|]+)/i);
    var me = b.match(/(?:east|पूर्व)\s*[:\-]?\s*([^,;|]+)/i);
    var mw = b.match(/(?:west|पश्चिम)\s*[:\-]?\s*([^,;|]+)/i);
    if (mn) row.boundaryNorth = mn[1].trim();
    if (ms) row.boundarySouth = ms[1].trim();
    if (me) row.boundaryEast = me[1].trim();
    if (mw) row.boundaryWest = mw[1].trim();
    return [row];
  }

  /* ================= PDF.JS REAL TEXT EXTRACTOR ================= */
  var pdfJsPromise = null;
  function loadPdfJs() {
    if (window.pdfjsLib) return Promise.resolve(window.pdfjsLib);
    if (pdfJsPromise) return pdfJsPromise;
    pdfJsPromise = new Promise(function (resolve, reject) {
      var script = document.createElement('script');
      script.src = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js';
      script.onload = function () {
        if (window.pdfjsLib) {
          window.pdfjsLib.GlobalWorkerOptions.workerSrc =
            'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
          resolve(window.pdfjsLib);
        } else {
          reject(new Error('PDF.js failed to initialize'));
        }
      };
      script.onerror = function () { reject(new Error('Could not load PDF reader library')); };
      document.head.appendChild(script);
    });
    return pdfJsPromise;
  }

  function handlePdfOrTextUpload(file) {
    if (!file) return;
    var name = (file.name || '').toLowerCase();
    if (name.endsWith('.txt') || file.type === 'text/plain') {
      var fr = new FileReader();
      fr.onload = function () {
        document.getElementById('deedRawTextInput').value = String(fr.result || '');
        extractIntoActiveDeed(false);
      };
      fr.readAsText(file);
      return;
    }
    showStatus('Reading text from PDF "' + file.name + '"...');
    file.arrayBuffer().then(function (buf) {
      return loadPdfJs().then(function (pdfjs) {
        return pdfjs.getDocument({ data: buf }).promise;
      });
    }).then(function (pdf) {
      var pagePromises = [];
      var maxPages = Math.min(pdf.numPages, 15);
      for (var p = 1; p <= maxPages; p++) {
        pagePromises.push(pdf.getPage(p).then(function (pg) {
          return pg.getTextContent().then(function (tc) {
            return tc.items.map(function (it) { return it.str; }).join(' ');
          });
        }));
      }
      return Promise.all(pagePromises);
    }).then(function (pages) {
      var combined = pages.join('\n').trim();
      if (!combined || combined.length < 15) {
        showStatus('This PDF looks like a scanned image without selectable text. Use the DeedFill Android APK for Gemini AI OCR extraction, or paste the deed text below.', true);
        return;
      }
      document.getElementById('deedRawTextInput').value = combined;
      extractIntoActiveDeed(false);
    }).catch(function (err) {
      showStatus('PDF read notice: ' + err.message + '. You can paste deed text below or use the Android APK.', true);
    });
  }

  function handlePhotosUpload(fileList) {
    var files = Array.prototype.slice.call(fileList || []).slice(0, 6);
    if (!files.length) return;
    state.uploadedPhotos = [];
    var done = 0;
    files.forEach(function (file) {
      var fr = new FileReader();
      fr.onload = function () {
        state.uploadedPhotos.push({ name: file.name, src: String(fr.result || '') });
        done++;
        if (done === files.length) {
          renderPhotoPreviews();
          showStatus(state.uploadedPhotos.length + ' photo(s) attached for visual reference. For automatic AI OCR from photos, use the DeedFill Android APK.', true);
        }
      };
      fr.readAsDataURL(file);
    });
  }

  function renderPhotoPreviews() {
    var grid = document.getElementById('photoPreviewGrid');
    while (grid.firstChild) grid.removeChild(grid.firstChild);
    state.uploadedPhotos.forEach(function (ph, idx) {
      var card = document.createElement('div');
      card.className = 'thumb-card';
      var img = document.createElement('img');
      img.src = ph.src;
      img.alt = ph.name || ('Photo ' + (idx + 1));
      var rm = document.createElement('button');
      rm.type = 'button';
      rm.className = 'thumb-remove';
      rm.textContent = '×';
      rm.setAttribute('aria-label', 'Remove photo');
      rm.addEventListener('click', function () {
        state.uploadedPhotos.splice(idx, 1);
        renderPhotoPreviews();
      });
      card.appendChild(img);
      card.appendChild(rm);
      grid.appendChild(card);
    });
  }

  /* ================= RENDERERS ================= */
  function switchAppTab(tabKey) {
    document.querySelectorAll('.app-tab-btn').forEach(function (b) {
      var active = b.getAttribute('data-app-tab') === tabKey;
      b.classList.toggle('active', active);
      b.setAttribute('aria-selected', active ? 'true' : 'false');
    });
    document.querySelectorAll('.workspace-pane').forEach(function (p) {
      p.classList.toggle('active', p.id === 'pane-' + tabKey);
    });
    if (tabKey === 'templates') refreshLiveScriptOutput();
    if (tabKey === 'autofill') renderActiveDeedDropdown();
  }

  function renderBadges() {
    document.getElementById('deedsCountBadge').textContent = String(state.deeds.length);
    document.getElementById('templatesCountBadge').textContent = String(state.templates.length);
  }

  function renderDeedTypeFilters() {
    var row = document.getElementById('deedTypeFilterRow');
    while (row.firstChild) row.removeChild(row.firstChild);
    var filters = [{ key: 'ALL', label: 'All' }].concat(DEED_TYPES.map(function (t) { return { key: t.key, label: t.shortLabel }; }));
    filters.forEach(function (f) {
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'chip' + (state.deedTypeFilter === f.key ? ' active' : '');
      btn.textContent = f.label;
      btn.addEventListener('click', function () {
        state.deedTypeFilter = f.key;
        renderDeedTypeFilters();
        renderDeedList();
      });
      row.appendChild(btn);
    });
  }

  function renderDeedList() {
    var list = document.getElementById('deedList');
    while (list.firstChild) list.removeChild(list.firstChild);
    var q = state.deedSearch.toLowerCase().trim();
    var filtered = state.deeds.filter(function (d) {
      if (state.deedTypeFilter !== 'ALL' && d.deedType !== state.deedTypeFilter) return false;
      if (!q) return true;
      var hay = [d.title, d.buyerName, d.sellerName, d.plotOrSurveyNumber, d.khataOrGataNumber, d.registrationNumber, d.district].join(' ').toLowerCase();
      return hay.indexOf(q) !== -1;
    });

    if (!filtered.length) {
      var empty = document.createElement('div');
      empty.className = 'tiny muted';
      empty.style.padding = '14px 4px';
      empty.textContent = 'No deeds match this filter.';
      list.appendChild(empty);
      return;
    }

    filtered.forEach(function (deed) {
      var item = document.createElement('div');
      item.className = 'deed-item' + (deed.id === state.activeDeedId ? ' active' : '');
      item.addEventListener('click', function () {
        state.activeDeedId = deed.id;
        saveState();
        renderAllDeedViews();
      });

      var top = document.createElement('div');
      top.className = 'deed-item-top';
      var title = document.createElement('div');
      title.className = 'deed-item-title';
      title.textContent = deed.title || 'Untitled Deed';
      var pill = document.createElement('span');
      pill.className = 'pill';
      var tObj = DEED_TYPES.find(function (t) { return t.key === deed.deedType; });
      pill.textContent = tObj ? tObj.shortLabel : 'Deed';
      top.appendChild(title);
      top.appendChild(pill);

      var meta = document.createElement('div');
      meta.className = 'deed-item-meta';
      var plotCount = (deed.plots || []).length;
      meta.textContent = (deed.buyerName || 'No buyer') + ' • ' + countPopulatedFields(deed) + ' fields' + (plotCount ? (' • ' + plotCount + ' plot(s)') : '');

      var actions = document.createElement('div');
      actions.className = 'deed-item-actions';
      var fillBtn = document.createElement('button');
      fillBtn.type = 'button';
      fillBtn.className = 'btn btn-primary btn-xs';
      fillBtn.textContent = 'Use in Auto-Fill';
      fillBtn.addEventListener('click', function (ev) {
        ev.stopPropagation();
        state.activeDeedId = deed.id;
        saveState();
        renderAllDeedViews();
        switchAppTab('autofill');
      });
      actions.appendChild(fillBtn);

      item.appendChild(top);
      item.appendChild(meta);
      item.appendChild(actions);
      list.appendChild(item);
    });
  }

  function buildEditorCategoriesOnce() {
    var host = document.getElementById('deedEditorCategories');
    while (host.firstChild) host.removeChild(host.firstChild);

    CATEGORIES.forEach(function (cat, idx) {
      var details = document.createElement('details');
      details.className = 'cat-section';
      if (idx <= 2) details.open = true;

      var summary = document.createElement('summary');
      var fields = FIELD_CATALOG.filter(function (f) { return f.cat === cat.key; });
      summary.textContent = cat.label + ' (' + fields.length + ')';
      details.appendChild(summary);

      var grid = document.createElement('div');
      grid.className = 'form-grid';
      fields.forEach(function (meta) {
        var wrap = document.createElement('div');
        wrap.className = 'form-field' + (meta.multiline ? ' full' : '');
        var lbl = document.createElement('label');
        lbl.className = 'field-label';
        lbl.setAttribute('for', 'ed_' + meta.key);
        lbl.textContent = meta.label;
        var inp = meta.multiline ? document.createElement('textarea') : document.createElement('input');
        if (!meta.multiline) inp.type = 'text';
        else inp.style.minHeight = '64px';
        inp.id = 'ed_' + meta.key;
        inp.addEventListener('input', function () {
          var deed = getActiveDeed();
          if (!deed) return;
          deed[meta.key] = inp.value;
          deed.updatedAt = new Date().toISOString();
          saveState();
          renderDeedList();
        });
        wrap.appendChild(lbl);
        wrap.appendChild(inp);
        grid.appendChild(wrap);
      });
      details.appendChild(grid);
      host.appendChild(details);
    });

    var typeSel = document.getElementById('editDeedType');
    while (typeSel.firstChild) typeSel.removeChild(typeSel.firstChild);
    DEED_TYPES.forEach(function (t) {
      var opt = document.createElement('option');
      opt.value = t.key;
      opt.textContent = t.label;
      typeSel.appendChild(opt);
    });
  }

  function renderActiveDeedEditor() {
    var deed = getActiveDeed();
    if (!deed) return;
    document.getElementById('editDeedTitle').value = deed.title || '';
    document.getElementById('editDeedType').value = deed.deedType || 'SALE_DEED';
    document.getElementById('deedRawTextInput').value = deed.rawText || '';
    document.getElementById('activeDeedMetaLabel').textContent =
      countPopulatedFields(deed) + ' / ' + FIELD_CATALOG.length + ' fields populated • ' + (deed.plots || []).length + ' plot row(s)';

    FIELD_CATALOG.forEach(function (meta) {
      var el = document.getElementById('ed_' + meta.key);
      if (el) el.value = deed[meta.key] || '';
    });
    renderEditorPlotTable();
  }

  function renderEditorPlotTable() {
    var deed = getActiveDeed();
    var rows = (deed && Array.isArray(deed.plots)) ? deed.plots : [];
    document.getElementById('editorPlotCount').textContent = String(rows.length);
    var tbody = document.getElementById('editorPlotTableBody');
    while (tbody.firstChild) tbody.removeChild(tbody.firstChild);

    var totalAcre = 0;
    var totalDec = 0;
    rows.forEach(function (row, idx) {
      var a = parseFloat(row.transactedAreaAcre);
      var d = parseFloat(row.transactedAreaDecimal);
      if (!isNaN(a)) totalAcre += a;
      if (!isNaN(d)) totalDec += d;

      var tr = document.createElement('tr');
      var srTd = document.createElement('td');
      srTd.textContent = String(idx + 1);
      tr.appendChild(srTd);

      ['khataNumber', 'khesraNumber', 'transactedAreaAcre', 'transactedAreaDecimal', 'boundaryNorth', 'boundarySouth', 'boundaryEast', 'boundaryWest'].forEach(function (k) {
        var td = document.createElement('td');
        var inp = document.createElement('input');
        inp.type = 'text';
        inp.value = row[k] || '';
        if (k.indexOf('boundary') === 0) inp.className = 'boundary-input';
        inp.addEventListener('input', function () {
          row[k] = inp.value;
          saveState();
          updateEditorPlotSummary(rows);
        });
        td.appendChild(inp);
        tr.appendChild(td);
      });

      var actTd = document.createElement('td');
      var rmBtn = document.createElement('button');
      rmBtn.type = 'button';
      rmBtn.className = 'btn btn-danger btn-xs';
      rmBtn.textContent = 'Del';
      rmBtn.addEventListener('click', function () {
        deed.plots.splice(idx, 1);
        saveState();
        renderEditorPlotTable();
        renderDeedList();
      });
      actTd.appendChild(rmBtn);
      tr.appendChild(actTd);
      tbody.appendChild(tr);
    });

    if (!rows.length) {
      var emptyTr = document.createElement('tr');
      var emptyTd = document.createElement('td');
      emptyTd.colSpan = 10;
      emptyTd.className = 'muted tiny';
      emptyTd.style.padding = '10px';
      emptyTd.textContent = 'No plot rows yet. Click "+ Add Plot" or paste "Plot: Khata ... | Khesra ..." lines and tap Extract Fields.';
      emptyTr.appendChild(emptyTd);
      tbody.appendChild(emptyTr);
    }
    updateEditorPlotSummary(rows);
  }

  function updateEditorPlotSummary(rows) {
    var totalAcre = 0;
    var totalDec = 0;
    (rows || []).forEach(function (r) {
      var a = parseFloat(r.transactedAreaAcre);
      var d = parseFloat(r.transactedAreaDecimal);
      if (!isNaN(a)) totalAcre += a;
      if (!isNaN(d)) totalDec += d;
    });
    document.getElementById('editorPlotSummary').textContent =
      'कुल परिमाप : ' + Number(totalAcre.toFixed(3)) + ' एकड़, ' + Number(totalDec.toFixed(3)) + ' डिसमील';
  }

  function renderActiveDeedDropdown() {
    var sel = document.getElementById('activeDeedSelect');
    while (sel.firstChild) sel.removeChild(sel.firstChild);
    state.deeds.forEach(function (d) {
      var opt = document.createElement('option');
      opt.value = d.id;
      opt.textContent = (d.title || 'Untitled Deed') + ' (' + countPopulatedFields(d) + ' fields)';
      sel.appendChild(opt);
    });
    sel.value = state.activeDeedId;
  }

  function renderPortalPresets() {
    var row = document.getElementById('portalPresetsRow');
    while (row.firstChild) row.removeChild(row.firstChild);
    PORTAL_PRESETS.forEach(function (p) {
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'chip' + (state.portalUrl === p.url ? ' active' : '');
      btn.textContent = p.name;
      btn.addEventListener('click', function () {
        state.portalUrl = p.url;
        document.getElementById('portalUrlInput').value = p.url;
        document.getElementById('openPortalExternalBtn').setAttribute('href', p.isDemo ? 'https://biharbhumi.bihar.gov.in/Biharbhumi/' : p.url);
        document.getElementById('livePortalBanner').style.display = p.isDemo ? 'none' : 'block';
        saveState();
        renderPortalPresets();
        refreshLiveScriptOutput();
      });
      row.appendChild(btn);
    });
    var currentPreset = PORTAL_PRESETS.find(function (p) { return p.url === state.portalUrl; });
    document.getElementById('portalUrlInput').value = state.portalUrl;
    document.getElementById('livePortalBanner').style.display = (currentPreset && !currentPreset.isDemo) ? 'block' : 'none';
  }

  function applyZoom() {
    var inner = document.getElementById('portalZoomInner');
    var scale = state.zoomPercent / 100;
    inner.style.transform = scale === 1 ? 'none' : ('scale(' + scale + ')');
    inner.style.width = scale < 1 ? (100 / scale) + '%' : '100%';
    document.getElementById('zoomPercentLabel').textContent = state.zoomPercent + '%';
    saveState();
  }

  function renderPortalPlotTable() {
    var tbody = document.getElementById('portalPlotTableBody');
    while (tbody.firstChild) tbody.removeChild(tbody.firstChild);
    var totalAcre = 0;
    var totalDec = 0;
    var filledRows = 0;

    state.portalPlotRows.forEach(function (r, idx) {
      var a = parseFloat(r.acre);
      var d = parseFloat(r.decimal);
      if (!isNaN(a)) totalAcre += a;
      if (!isNaN(d)) totalDec += d;
      if (r.acre || r.decimal || r.north || r.south || r.east || r.west) filledRows++;

      var tr = document.createElement('tr');
      [String(idx + 1), r.khata || '-', r.khesra || '-', r.rakba || '-'].forEach(function (txt) {
        var td = document.createElement('td');
        td.textContent = txt;
        tr.appendChild(td);
      });
      ['acre', 'decimal', 'north', 'south', 'east', 'west'].forEach(function (k) {
        var td = document.createElement('td');
        var inp = document.createElement('input');
        inp.type = 'text';
        inp.value = r[k] || '';
        if (k === 'north' || k === 'south' || k === 'east' || k === 'west') inp.className = 'boundary-input';
        if (r[k]) inp.classList.add('filled-glow');
        inp.addEventListener('input', function () {
          r[k] = inp.value;
          inp.classList.toggle('filled-glow', inp.value.trim() !== '');
          updatePortalPlotSummary();
          saveState();
        });
        td.appendChild(inp);
        tr.appendChild(td);
      });
      tbody.appendChild(tr);
    });
    updatePortalPlotSummary();
  }

  function updatePortalPlotSummary() {
    var totalAcre = 0;
    var totalDec = 0;
    var filledRows = 0;
    state.portalPlotRows.forEach(function (r) {
      var a = parseFloat(r.acre);
      var d = parseFloat(r.decimal);
      if (!isNaN(a)) totalAcre += a;
      if (!isNaN(d)) totalDec += d;
      if (r.acre || r.decimal || r.north || r.south || r.east || r.west) filledRows++;
    });
    var summary = 'कुल परिमाप : ' + Number(totalAcre.toFixed(3)) + ' एकड़, ' + Number(totalDec.toFixed(3)) + ' डिसमील (Filled: ' + filledRows + ' row)';
    document.getElementById('portalPlotSummary').textContent = summary;
    document.getElementById('modalPlotSummary').textContent = summary;
  }

  function restorePortalFormValues() {
    Object.keys(state.portalFormValues || {}).forEach(function (id) {
      var el = document.getElementById(id);
      if (el && state.portalFormValues[id]) {
        el.value = state.portalFormValues[id];
        el.classList.add('filled-glow');
      }
    });
    document.querySelectorAll('#portalZoomInner input[type="text"], #portalZoomInner select').forEach(function (el) {
      el.addEventListener('change', function () {
        if (el.id) {
          state.portalFormValues[el.id] = el.value;
          saveState();
        }
      });
    });
  }

  function runMirrorAutoFill() {
    var deed = getActiveDeed();
    if (!deed) return;
    var onlyEmpty = document.getElementById('onlyEmptyToggle').checked;
    var typeObj = DEED_TYPES.find(function (t) { return t.key === deed.deedType; }) || DEED_TYPES[0];
    var pairs = [
      ['f_applicantName', deed.buyerName, 'buyerName'],
      ['f_applicantFather', deed.buyerFatherOrSpouse, 'buyerFatherOrSpouse'],
      ['f_relation', normalizeRelation(deed.buyerRelation), 'buyerRelation'],
      ['f_mutationType', typeObj.mutation, 'deedType'],
      ['f_presentVillage', deed.wardOrVillage, 'wardOrVillage'],
      ['f_presentDistrict', deed.district, 'district'],
      ['f_presentState', deed.state, 'state'],
      ['f_presentPin', deed.pinCode, 'pinCode'],
      ['f_village', deed.wardOrVillage, 'wardOrVillage'],
      ['f_tehsil', deed.tehsilOrTaluka, 'tehsilOrTaluka'],
      ['f_khata', deed.khataOrGataNumber, 'khataOrGataNumber'],
      ['f_khesra', deed.plotOrSurveyNumber, 'plotOrSurveyNumber'],
      ['f_area', deed.areaSqFtOrSqM, 'areaSqFtOrSqM'],
      ['f_boundaries', deed.boundaries, 'boundaries'],
      ['f_buyerName', deed.buyerName, 'buyerName'],
      ['f_buyerFather', deed.buyerFatherOrSpouse, 'buyerFatherOrSpouse'],
      ['f_buyerPan', deed.buyerPan, 'buyerPan'],
      ['f_buyerAddress', deed.buyerAddress, 'buyerAddress'],
      ['f_sellerName', deed.sellerName, 'sellerName'],
      ['f_sellerFather', deed.sellerFatherOrSpouse, 'sellerFatherOrSpouse'],
      ['f_sellerPan', deed.sellerPan, 'sellerPan'],
      ['f_sellerAddress', deed.sellerAddress, 'sellerAddress'],
      ['f_deedNo', deed.registrationNumber, 'registrationNumber'],
      ['f_regDate', deed.registrationDate, 'registrationDate'],
      ['f_amount', deed.considerationAmount, 'considerationAmount'],
      ['f_sro', deed.subRegistrarOffice, 'subRegistrarOffice'],
      ['f_stampDuty', deed.stampDutyAmount, 'stampDutyAmount'],
      ['f_regFee', deed.registrationFeeAmount, 'registrationFeeAmount']
    ];

    var filled = 0;
    pairs.forEach(function (p) {
      var id = p[0], val = (p[1] || '').toString().trim(), key = p[2];
      var el = document.getElementById(id);
      if (!el || !val) return;
      var forceReplace = FORCE_REPLACE_KEYS.indexOf(key) !== -1;
      if (!forceReplace && onlyEmpty && el.value.trim() !== '') return;
      el.value = val;
      el.classList.add('filled-glow');
      state.portalFormValues[id] = val;
      filled++;
    });

    if (deed.wardOrVillage && deed.district) {
      document.getElementById('sameAsPresent').checked = true;
    }

    var effectivePlots = buildEffectivePlotRows(deed);
    var plotCells = 0;
    effectivePlots.forEach(function (src) {
      var sk = normPlotNum(src.khataNumber);
      var sp = normPlotNum(src.khesraNumber);
      var idx = -1;
      for (var i = 0; i < state.portalPlotRows.length; i++) {
        if (sk && sp && normPlotNum(state.portalPlotRows[i].khata) === sk && normPlotNum(state.portalPlotRows[i].khesra) === sp) {
          idx = i; break;
        }
      }
      if (idx === -1 && sp) {
        for (var j = 0; j < state.portalPlotRows.length; j++) {
          if (normPlotNum(state.portalPlotRows[j].khesra) === sp) { idx = j; break; }
        }
      }
      if (idx === -1) return;
      var row = state.portalPlotRows[idx];
      [
        ['acre', src.transactedAreaAcre],
        ['decimal', src.transactedAreaDecimal],
        ['north', src.boundaryNorth],
        ['south', src.boundarySouth],
        ['east', src.boundaryEast],
        ['west', src.boundaryWest]
      ].forEach(function (pair) {
        var val = (pair[1] || '').toString().trim();
        if (!val) return;
        if (onlyEmpty && (row[pair[0]] || '').toString().trim() !== '') return;
        row[pair[0]] = val;
        plotCells++;
      });
    });

    renderPortalPlotTable();
    saveState();
    showStatus('Auto-filled ' + filled + ' field(s) + ' + plotCells + ' Plot Details cell(s) (Name & Address replaced; Email/Mobile protected).');
  }

  function renderQuickCopyModal() {
    var deed = getActiveDeed();
    var host = document.getElementById('quickCopyList');
    while (host.firstChild) host.removeChild(host.firstChild);
    if (!deed) return;

    function addItem(label, val) {
      var item = document.createElement('div');
      item.className = 'copy-item';
      var wrap = document.createElement('div');
      wrap.style.minWidth = '0';
      var st = document.createElement('strong');
      st.textContent = label;
      var sp = document.createElement('span');
      sp.textContent = val;
      wrap.appendChild(st);
      wrap.appendChild(sp);
      var btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'btn btn-outline btn-xs';
      btn.textContent = 'Copy';
      btn.addEventListener('click', function () { copyText(val, btn); });
      item.appendChild(wrap);
      item.appendChild(btn);
      host.appendChild(item);
    }

    FIELD_CATALOG.forEach(function (m) {
      var v = (deed[m.key] || '').toString().trim();
      if (v) addItem(m.label, v);
    });
    buildEffectivePlotRows(deed).forEach(function (r, idx) {
      var p = r.khesraNumber ? ('Plot ' + r.khesraNumber) : ('Plot #' + (idx + 1));
      if (r.transactedAreaAcre) addItem(p + ' • Acre', r.transactedAreaAcre);
      if (r.transactedAreaDecimal) addItem(p + ' • Decimal', r.transactedAreaDecimal);
      if (r.boundaryNorth) addItem(p + ' • North', r.boundaryNorth);
      if (r.boundarySouth) addItem(p + ' • South', r.boundarySouth);
      if (r.boundaryEast) addItem(p + ' • East', r.boundaryEast);
      if (r.boundaryWest) addItem(p + ' • West', r.boundaryWest);
    });
  }

  /* ================= TEMPLATES & LIVE SCRIPT GENERATOR ================= */
  function renderDraftMappings() {
    var host = document.getElementById('templateMappingsList');
    while (host.firstChild) host.removeChild(host.firstChild);
    state.draftMappings.forEach(function (m, idx) {
      var row = document.createElement('div');
      row.className = 'mapping-row';

      var sel = document.createElement('select');
      FIELD_CATALOG.forEach(function (f) {
        var opt = document.createElement('option');
        opt.value = f.key;
        opt.textContent = f.label;
        sel.appendChild(opt);
      });
      sel.value = m.key || 'buyerName';
      sel.addEventListener('change', function () { m.key = sel.value; });

      var inp = document.createElement('input');
      inp.type = 'text';
      inp.placeholder = 'CSS selector e.g. #txtApplicantName';
      inp.value = m.selector || '';
      inp.addEventListener('input', function () { m.selector = inp.value; });

      var rm = document.createElement('button');
      rm.type = 'button';
      rm.className = 'btn btn-danger btn-xs';
      rm.textContent = '×';
      rm.addEventListener('click', function () {
        state.draftMappings.splice(idx, 1);
        renderDraftMappings();
      });

      row.appendChild(sel);
      row.appendChild(inp);
      row.appendChild(rm);
      host.appendChild(row);
    });
  }

  function renderSavedTemplates() {
    var host = document.getElementById('savedTemplatesList');
    while (host.firstChild) host.removeChild(host.firstChild);
    if (!state.templates.length) {
      var p = document.createElement('div');
      p.className = 'tiny muted';
      p.textContent = 'No custom templates saved yet.';
      host.appendChild(p);
      return;
    }
    state.templates.forEach(function (tpl) {
      var card = document.createElement('div');
      card.className = 'template-card';
      var title = document.createElement('strong');
      title.textContent = tpl.name;
      title.style.fontSize = '0.9rem';
      var sub = document.createElement('div');
      sub.className = 'tiny muted';
      var mapCount = Object.keys(tpl.mappings || {}).length;
      sub.textContent = (tpl.domain || tpl.url || 'No domain') + ' • ' + mapCount + ' custom mapping(s)';
      var acts = document.createElement('div');
      acts.style.display = 'flex';
      acts.style.gap = '6px';
      acts.style.marginTop = '8px';

      var editBtn = document.createElement('button');
      editBtn.type = 'button';
      editBtn.className = 'btn btn-outline btn-xs';
      editBtn.textContent = 'Edit';
      editBtn.addEventListener('click', function () {
        state.editingTemplateId = tpl.id;
        document.getElementById('templateFormHeading').textContent = 'Edit Template';
        document.getElementById('tplNameInput').value = tpl.name || '';
        document.getElementById('tplUrlInput').value = tpl.url || '';
        document.getElementById('tplNotesInput').value = tpl.notes || '';
        state.draftMappings = Object.keys(tpl.mappings || {}).map(function (k) { return { key: k, selector: tpl.mappings[k] }; });
        renderDraftMappings();
      });

      var delBtn = document.createElement('button');
      delBtn.type = 'button';
      delBtn.className = 'btn btn-danger btn-xs';
      delBtn.textContent = 'Delete';
      delBtn.addEventListener('click', function () {
        state.templates = state.templates.filter(function (x) { return x.id !== tpl.id; });
        saveState();
        renderSavedTemplates();
        renderBadges();
        refreshLiveScriptOutput();
      });

      acts.appendChild(editBtn);
      acts.appendChild(delBtn);
      card.appendChild(title);
      card.appendChild(sub);
      if (tpl.notes) {
        var note = document.createElement('div');
        note.className = 'tiny muted';
        note.style.marginTop = '4px';
        note.textContent = tpl.notes;
        card.appendChild(note);
      }
      card.appendChild(acts);
      host.appendChild(card);
    });
  }

  function buildLiveBiharBhumiScript() {
    var deed = getActiveDeed();
    if (!deed) return '// No active deed selected';
    var onlyEmpty = document.getElementById('onlyEmptyToggle').checked;
    var domain = extractDomain(state.portalUrl);
    var tpl = state.templates.find(function (t) { return t.domain && domain && (domain === t.domain || domain.endsWith('.' + t.domain)); });
    var payload = {
      onlyEmpty: onlyEmpty,
      forceReplace: FORCE_REPLACE_KEYS,
      fields: {},
      customMappings: tpl ? (tpl.mappings || {}) : {},
      plots: buildEffectivePlotRows(deed)
    };
    FIELD_CATALOG.forEach(function (f) {
      if (deed[f.key]) payload.fields[f.key] = deed[f.key];
    });

    var script = '(function(){' +
      'var D=' + JSON.stringify(payload) + ';' +
      'var toA=function(s){var m={"०":"0","१":"1","२":"2","३":"3","४":"4","५":"5","६":"6","७":"7","८":"8","९":"9"};return(s||"").toString().replace(/[०-९]/g,function(c){return m[c]||c;});};' +
      'var norm=function(s){return toA(s).toLowerCase().replace(/\\s*\\/\\s*/g,"/").replace(/[^0-9a-z\\/\\-]/g,"").split("/").map(function(p){return p.replace(/^0+(\\d)/,"$1");}).join("/");};' +
      'function fire(el){try{el.dispatchEvent(new Event("input",{bubbles:true}));el.dispatchEvent(new Event("change",{bubbles:true}));}catch(e){}}' +
      'function setVal(el,val,key){if(!el||!val)return false;var fr=D.forceReplace.indexOf(key)!==-1;if(!fr&&D.onlyEmpty&&(el.value||"").trim()!=="")return false;if(el.tagName==="SELECT"){var lv=val.toLowerCase();for(var i=0;i<el.options.length;i++){var o=el.options[i];if((o.text||"").toLowerCase().indexOf(lv)!==-1||(o.value||"").toLowerCase().indexOf(lv)!==-1){el.selectedIndex=i;fire(el);return true;}}return false;}el.value=val;fire(el);return true;}' +
      'var filled=0;' +
      'Object.keys(D.customMappings).forEach(function(k){var sel=D.customMappings[k];var val=D.fields[k];if(!sel||!val)return;try{var el=document.querySelector(sel);if(setVal(el,val,k))filled++;}catch(e){}});' +
      'var aliasMap={buyerName:["applicantname","buyername","txtapplicantname","क्रेता","आवेदक"],buyerFatherOrSpouse:["father","husband","guardian","पिता"],buyerAddress:["address","पता"],sellerName:["sellername","vendorname","विक्रेता"],sellerAddress:["selleraddress"],wardOrVillage:["village","mauza","मौजा","गाँव"],district:["district","जिला"],state:["state","राज्य"],pinCode:["pin","पिन"],registrationNumber:["deedno","regno","दस्तावेज़"],registrationDate:["regdate","तिथि"]};' +
      'var inputs=document.querySelectorAll("input[type=text],input:not([type]),textarea,select");' +
      'Object.keys(aliasMap).forEach(function(k){var val=D.fields[k];if(!val)return;var als=aliasMap[k];for(var i=0;i<inputs.length;i++){var el=inputs[i];if(el.offsetParent===null)continue;var hay=((el.id||"")+" "+(el.name||"")+" "+(el.placeholder||"")).toLowerCase();if(als.some(function(a){return hay.indexOf(a)!==-1;})){if(setVal(el,val,k)){filled++;break;}}}});' +
      'document.querySelectorAll("div,section,form,fieldset").forEach(function(el){var cs=getComputedStyle(el),r=el.getBoundingClientRect();if(r.width>260&&r.height>110&&(cs.position==="fixed"||cs.position==="absolute")&&(r.left<-4||parseFloat(cs.marginLeft||0)<-8)){el.style.setProperty("left","6px","important");el.style.setProperty("right","6px","important");el.style.setProperty("width","auto","important");el.style.setProperty("margin-left","0","important");el.style.setProperty("transform","none","important");el.style.setProperty("overflow-x","auto","important");}});' +
      'var tables=document.querySelectorAll("table");var pCells=0;' +
      'tables.forEach(function(t){var txt=t.textContent||"";if((txt.indexOf("खाता")===-1&&txt.indexOf("खेसरा")===-1)||txt.indexOf("Transacted")===-1)return;var rows=t.querySelectorAll("tr");D.plots.forEach(function(p){var sp=norm(p.khesraNumber);for(var ri=1;ri<rows.length;ri++){var tds=rows[ri].querySelectorAll("td");if(tds.length<6)continue;var kCell=norm((tds[2]?tds[2].textContent:""));if(sp&&kCell===sp){var ins=rows[ri].querySelectorAll("input[type=text],input:not([type])");var vals=[p.transactedAreaAcre,p.transactedAreaDecimal,p.boundaryNorth,p.boundarySouth,p.boundaryEast,p.boundaryWest];for(var ci=0;ci<ins.length&&ci<vals.length;ci++){if(vals[ci]&&(!D.onlyEmpty||!(ins[ci].value||"").trim())){ins[ci].value=vals[ci];fire(ins[ci]);pCells++;}}break;}}});});' +
      'alert("DeedFill: Filled "+filled+" field(s) and "+pCells+" plot cell(s)!");' +
      '})();';
    return script;
  }

  function refreshLiveScriptOutput() {
    var script = buildLiveBiharBhumiScript();
    document.getElementById('liveScriptOutput').value = script;
    document.getElementById('bookmarkletLink').setAttribute('href', 'javascript:' + encodeURIComponent(script));
  }

  function extractIntoActiveDeed(goAutoFill) {
    var raw = document.getElementById('deedRawTextInput').value;
    var deed = getActiveDeed();
    if (!deed) return;
    if (!raw.trim()) {
      showStatus('Paste deed text or upload a text PDF first.', true);
      return;
    }
    var parsed = parseDeedText(raw);
    deed.rawText = raw;
    var updated = applyParsedToDeed(deed, parsed);
    var idx = state.deeds.findIndex(function (d) { return d.id === deed.id; });
    if (idx !== -1) state.deeds[idx] = updated;
    saveState();
    renderAllDeedViews();
    var count = Object.keys(parsed.fields).length;
    showStatus('Extracted ' + count + ' field(s) and ' + parsed.plots.length + ' plot row(s) into "' + updated.title + '".');
    if (goAutoFill) {
      switchAppTab('autofill');
      runMirrorAutoFill();
    }
  }

  function renderAllDeedViews() {
    renderBadges();
    renderDeedList();
    renderActiveDeedEditor();
    renderActiveDeedDropdown();
    refreshLiveScriptOutput();
  }

  /* ================= BACKUP EXPORT / IMPORT ================= */
  function exportJson(filename, payload) {
    var blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    var url = URL.createObjectURL(blob);
    var a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
  }

  function importBackupFile(file) {
    if (!file) return;
    var fr = new FileReader();
    fr.onload = function () {
      try {
        var data = JSON.parse(String(fr.result || '{}'));
        if (Array.isArray(data.deeds) && data.deeds.length) {
          state.deeds = data.deeds;
          state.activeDeedId = data.deeds[0].id;
        }
        if (Array.isArray(data.templates)) state.templates = data.templates;
        saveState();
        renderAllDeedViews();
        renderSavedTemplates();
        showStatus('Backup restored: ' + state.deeds.length + ' deed(s), ' + state.templates.length + ' template(s).');
      } catch (e) {
        showStatus('Invalid JSON backup file.', true);
      }
    };
    fr.readAsText(file);
  }

  /* ================= WIRE EVENTS ================= */
  function wireEvents() {
    document.querySelectorAll('.app-tab-btn').forEach(function (btn) {
      btn.addEventListener('click', function () { switchAppTab(btn.getAttribute('data-app-tab')); });
    });
    document.getElementById('hideGlobalStatusBtn').addEventListener('click', hideStatus);

    document.getElementById('deedSearchInput').addEventListener('input', function (e) {
      state.deedSearch = e.target.value;
      renderDeedList();
    });

    document.getElementById('newDeedBtn').addEventListener('click', function () {
      var d = createEmptyDeed({ title: 'New Deed #' + (state.deeds.length + 1) });
      state.deeds.unshift(d);
      state.activeDeedId = d.id;
      saveState();
      renderAllDeedViews();
      showStatus('Created new deed.');
    });

    document.getElementById('loadSampleDeedBtn').addEventListener('click', function () {
      var sample = createSampleDeed();
      state.deeds.unshift(sample);
      state.activeDeedId = sample.id;
      saveState();
      renderAllDeedViews();
      showStatus('Loaded sample Bihar deed with 3 multi-plot rows.');
    });

    document.getElementById('deedPdfInput').addEventListener('change', function (e) {
      if (e.target.files && e.target.files[0]) handlePdfOrTextUpload(e.target.files[0]);
      e.target.value = '';
    });
    document.getElementById('deedPhotosInput').addEventListener('change', function (e) {
      handlePhotosUpload(e.target.files);
      e.target.value = '';
    });
    document.getElementById('deedRawTextInput').addEventListener('input', function (e) {
      var deed = getActiveDeed();
      if (deed) { deed.rawText = e.target.value; saveState(); }
    });
    document.getElementById('parseTextBtn').addEventListener('click', function () { extractIntoActiveDeed(false); });
    document.getElementById('extractAndFillBtn').addEventListener('click', function () { extractIntoActiveDeed(true); });

    document.getElementById('editDeedTitle').addEventListener('input', function (e) {
      var deed = getActiveDeed();
      if (deed) { deed.title = e.target.value; saveState(); renderDeedList(); renderActiveDeedDropdown(); }
    });
    document.getElementById('editDeedType').addEventListener('change', function (e) {
      var deed = getActiveDeed();
      if (deed) { deed.deedType = e.target.value; saveState(); renderDeedList(); }
    });

    document.getElementById('saveDeedBtn').addEventListener('click', function () {
      saveState();
      renderAllDeedViews();
      showStatus('Deed saved locally in your browser.');
    });
    document.getElementById('duplicateDeedBtn').addEventListener('click', function () {
      var deed = getActiveDeed();
      if (!deed) return;
      var copy = JSON.parse(JSON.stringify(deed));
      copy.id = uid('deed');
      copy.title = (deed.title || 'Deed') + ' (Copy)';
      state.deeds.unshift(copy);
      state.activeDeedId = copy.id;
      saveState();
      renderAllDeedViews();
      showStatus('Deed duplicated.');
    });
    document.getElementById('deleteDeedBtn').addEventListener('click', function () {
      if (state.deeds.length <= 1) {
        showStatus('Keep at least one deed in your library.', true);
        return;
      }
      var deed = getActiveDeed();
      if (!deed || !confirm('Delete "' + (deed.title || 'this deed') + '"?')) return;
      state.deeds = state.deeds.filter(function (d) { return d.id !== deed.id; });
      state.activeDeedId = state.deeds[0].id;
      saveState();
      renderAllDeedViews();
      showStatus('Deed deleted.');
    });

    document.getElementById('addEditorPlotRowBtn').addEventListener('click', function () {
      var deed = getActiveDeed();
      if (!deed) return;
      if (!Array.isArray(deed.plots)) deed.plots = [];
      deed.plots.push({
        khataNumber: deed.khataOrGataNumber || '',
        khesraNumber: '',
        transactedAreaAcre: '0',
        transactedAreaDecimal: '',
        boundaryNorth: '', boundarySouth: '', boundaryEast: '', boundaryWest: ''
      });
      saveState();
      renderEditorPlotTable();
    });
    document.getElementById('useDeedInAutoFillBtn').addEventListener('click', function () {
      switchAppTab('autofill');
      runMirrorAutoFill();
    });

    // Auto-Fill tab controls
    document.getElementById('activeDeedSelect').addEventListener('change', function (e) {
      state.activeDeedId = e.target.value;
      saveState();
      renderAllDeedViews();
    });
    document.getElementById('portalUrlInput').addEventListener('change', function (e) {
      state.portalUrl = e.target.value.trim() || DEMO_URL;
      saveState();
      renderPortalPresets();
      refreshLiveScriptOutput();
    });
    document.getElementById('copyLiveBookmarkletBtn').addEventListener('click', function () {
      copyText(buildLiveBiharBhumiScript(), document.getElementById('copyLiveBookmarkletBtn'));
      showStatus('Live Auto-Fill script copied! Open Bihar Bhumi → DevTools Console or use Bookmarklet in Templates.');
    });
    document.getElementById('zoomOutBtn').addEventListener('click', function () {
      state.zoomPercent = Math.max(50, state.zoomPercent - 10);
      applyZoom();
    });
    document.getElementById('zoomInBtn').addEventListener('click', function () {
      state.zoomPercent = Math.min(140, state.zoomPercent + 10);
      applyZoom();
    });
    document.getElementById('zoomResetBtn').addEventListener('click', function () {
      state.zoomPercent = 100;
      applyZoom();
    });
    document.getElementById('fitPopupBtn').addEventListener('click', function () {
      var backdrop = document.getElementById('plotModalBackdrop');
      if (backdrop.classList.contains('open')) {
        backdrop.querySelector('.modal-card').scrollLeft = 0;
        backdrop.querySelector('.modal-card').scrollTop = 0;
        showStatus('Plot Details popup centered inside viewport.');
      } else {
        openPlotModal();
        showStatus('Opened centered Plot Details popup with smooth horizontal scroll.');
      }
    });
    document.getElementById('toggleExpandToolbarBtn').addEventListener('click', function () {
      var shell = document.getElementById('autoFillShell');
      var expanded = shell.classList.toggle('expanded-toolbar');
      document.getElementById('toggleExpandToolbarBtn').textContent = expanded ? 'Bar' : 'Full';
    });

    document.querySelectorAll('[data-portal-tab]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var target = btn.getAttribute('data-portal-tab');
        document.querySelectorAll('[data-portal-tab]').forEach(function (b) {
          var active = b === btn;
          b.classList.toggle('active', active);
          b.setAttribute('aria-selected', active ? 'true' : 'false');
        });
        document.querySelectorAll('.tab-panel').forEach(function (p) {
          p.classList.toggle('active', p.id === 'panel-' + target);
        });
      });
    });

    document.getElementById('autoFillNowBtn').addEventListener('click', runMirrorAutoFill);
    document.getElementById('resetPortalFormBtn').addEventListener('click', function () {
      state.portalFormValues = {};
      document.querySelectorAll('#portalZoomInner input[type="text"], #portalZoomInner select').forEach(function (el) {
        el.value = '';
        el.classList.remove('filled-glow');
      });
      state.portalPlotRows = DEFAULT_JAMABANDI_ROWS.map(function (r) { return Object.assign({}, r); });
      document.getElementById('sameAsPresent').checked = false;
      renderPortalPlotTable();
      saveState();
      showStatus('Mirror form reset. Pre-filled Email & Mobile kept safe.');
    });
    document.getElementById('addPortalPlotRowBtn').addEventListener('click', function () {
      var khata = prompt('Khata No. (खाता सं०):', '') || '';
      var khesra = prompt('Khesra No. (खेसरा सं०):', '') || '';
      if (!khata.trim() && !khesra.trim()) return;
      state.portalPlotRows.push({ khata: khata.trim(), khesra: khesra.trim(), rakba: '-', acre: '', decimal: '', north: '', south: '', east: '', west: '' });
      renderPortalPlotTable();
      saveState();
    });

    // Plot Popup Modal
    var tableWrap = document.getElementById('inlinePlotTableHost');
    var anchorParent = tableWrap.parentElement;
    var plotBackdrop = document.getElementById('plotModalBackdrop');
    var modalHost = document.getElementById('modalPlotTableHost');

    function openPlotModal() {
      modalHost.appendChild(tableWrap);
      plotBackdrop.classList.add('open');
    }
    function closePlotModal() {
      var summaryBar = anchorParent.querySelector('.plot-summary-bar');
      anchorParent.insertBefore(tableWrap, summaryBar);
      plotBackdrop.classList.remove('open');
    }
    document.getElementById('openPlotPopupBtn').addEventListener('click', openPlotModal);
    document.getElementById('closePlotPopupBtn').addEventListener('click', closePlotModal);
    plotBackdrop.addEventListener('click', function (e) { if (e.target === plotBackdrop) closePlotModal(); });
    document.getElementById('modalAutoFillBtn').addEventListener('click', runMirrorAutoFill);

    // Quick-Copy Modal
    var qcBackdrop = document.getElementById('quickCopyBackdrop');
    document.getElementById('openQuickCopyBtn').addEventListener('click', function () {
      renderQuickCopyModal();
      qcBackdrop.classList.add('open');
    });
    document.getElementById('closeQuickCopyBtn').addEventListener('click', function () { qcBackdrop.classList.remove('open'); });
    qcBackdrop.addEventListener('click', function (e) { if (e.target === qcBackdrop) qcBackdrop.classList.remove('open'); });

    // Templates
    document.getElementById('addMappingRowBtn').addEventListener('click', function () {
      state.draftMappings.push({ key: 'buyerName', selector: '' });
      renderDraftMappings();
    });
    document.getElementById('resetTemplateFormBtn').addEventListener('click', function () {
      state.editingTemplateId = '';
      document.getElementById('templateFormHeading').textContent = 'New Portal Template';
      document.getElementById('tplNameInput').value = '';
      document.getElementById('tplUrlInput').value = '';
      document.getElementById('tplNotesInput').value = '';
      state.draftMappings = [];
      renderDraftMappings();
    });
    document.getElementById('saveTemplateBtn').addEventListener('click', function () {
      var name = document.getElementById('tplNameInput').value.trim();
      var url = document.getElementById('tplUrlInput').value.trim();
      if (!name || !url) {
        showStatus('Please enter both Template Name and Portal URL.', true);
        return;
      }
      var mappings = {};
      state.draftMappings.forEach(function (m) {
        if (m.key && m.selector && m.selector.trim()) mappings[m.key] = m.selector.trim();
      });
      var obj = {
        id: state.editingTemplateId || uid('tpl'),
        name: name,
        url: url,
        domain: extractDomain(url),
        notes: document.getElementById('tplNotesInput').value.trim(),
        mappings: mappings
      };
      var idx = state.templates.findIndex(function (t) { return t.id === obj.id; });
      if (idx !== -1) state.templates[idx] = obj;
      else state.templates.unshift(obj);
      state.editingTemplateId = '';
      saveState();
      renderSavedTemplates();
      renderBadges();
      refreshLiveScriptOutput();
      document.getElementById('resetTemplateFormBtn').click();
      showStatus('Template "' + name + '" saved.');
    });

    document.getElementById('generateScriptBtn').addEventListener('click', function () {
      refreshLiveScriptOutput();
      showStatus('Generated live auto-fill script for "' + (getActiveDeed() ? getActiveDeed().title : '') + '".');
    });
    document.getElementById('copyScriptBtn').addEventListener('click', function () {
      copyText(document.getElementById('liveScriptOutput').value, document.getElementById('copyScriptBtn'));
    });

    // Backups
    document.getElementById('exportDataBtn').addEventListener('click', function () {
      exportJson('deedfill-deeds-backup.json', { deeds: state.deeds, templates: state.templates });
    });
    document.getElementById('exportAllBtn').addEventListener('click', function () {
      exportJson('deedfill-full-backup.json', { deeds: state.deeds, templates: state.templates });
    });
    document.getElementById('importDataInput').addEventListener('change', function (e) {
      if (e.target.files && e.target.files[0]) importBackupFile(e.target.files[0]);
      e.target.value = '';
    });
    document.getElementById('importAllInput').addEventListener('change', function (e) {
      if (e.target.files && e.target.files[0]) importBackupFile(e.target.files[0]);
      e.target.value = '';
    });
    document.getElementById('wipeAllDataBtn').addEventListener('click', function () {
      if (!confirm('Reset all local deeds, plot rows, and templates?')) return;
      localStorage.removeItem(STORAGE_KEY);
      state.deeds = [createSampleDeed()];
      state.activeDeedId = state.deeds[0].id;
      state.templates = defaultTemplates();
      state.portalFormValues = {};
      state.portalPlotRows = DEFAULT_JAMABANDI_ROWS.map(function (r) { return Object.assign({}, r); });
      saveState();
      renderAllDeedViews();
      renderSavedTemplates();
      renderPortalPlotTable();
      showStatus('Local browser data reset.');
    });

    // Auto-wire GitHub release download URLs if hosted on a fork
    var host = window.location.hostname;
    if (host.endsWith('.github.io')) {
      var owner = host.replace('.github.io', '');
      var parts = window.location.pathname.split('/').filter(Boolean);
      if (owner && parts.length > 0) {
        var repoUrl = 'https://github.com/' + owner + '/' + parts[0];
        var releaseApk = repoUrl + '/releases/latest/download/DeedFill.apk';
        ['navDownloadBtn', 'primaryDownloadBtn', 'boxDownloadBtn'].forEach(function (id) {
          var el = document.getElementById(id);
          if (el) el.setAttribute('href', releaseApk);
        });
        document.getElementById('fallbackApkLink').setAttribute('href', repoUrl + '/raw/main/.build-outputs/app-debug.apk');
        document.getElementById('releasesPageLink').setAttribute('href', repoUrl + '/releases');
      }
    }
  }

  function init() {
    loadState();
    buildEditorCategoriesOnce();
    renderDeedTypeFilters();
    renderPortalPresets();
    renderAllDeedViews();
    renderSavedTemplates();
    renderDraftMappings();
    renderPortalPlotTable();
    restorePortalFormValues();
    applyZoom();
    wireEvents();
  }

  init();
})();
