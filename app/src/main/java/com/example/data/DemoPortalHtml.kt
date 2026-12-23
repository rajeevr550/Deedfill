package com.example.data

object DemoPortalHtml {
    val content: String = """
<!DOCTYPE html>
<html lang="hi">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>Bihar Bhumi Online Mutation — Demo Mirror</title>
<style>
  * { box-sizing: border-box; }
  body { margin: 0; font-family: Arial, "Noto Sans Devanagari", sans-serif; background: #eef1f5; color: #1b242c; padding-bottom: 84px; }
  .banner { background: #fff; border-bottom: 3px solid #1e429f; padding: 10px 12px; text-align: center; }
  .banner .gov { font-size: 15px; font-weight: 700; color: #311b92; }
  .banner .dept { font-size: 13px; font-weight: 700; color: #111; margin-top: 2px; }
  .demo-pill { display: inline-block; background: #e7f6f3; color: #0D5C54; border: 1px solid #0D5C54; font-size: 10px; font-weight: 700; padding: 2px 8px; border-radius: 999px; margin-top: 4px; }
  .tabs { display: flex; overflow-x: auto; gap: 4px; padding: 8px 8px 0; background: #eef1f5; }
  .tab { border: 1px solid #8aa2b8; border-bottom: none; background: #e6eef5; color: #0d47a1; font-size: 11px; font-weight: 700; padding: 6px 8px; border-radius: 4px 4px 0 0; white-space: nowrap; cursor: pointer; }
  .tab.active { background: #fff; color: #0D5C54; border-top: 2px solid #0D5C54; }
  .panel { background: #fff; margin: 0 8px 12px; border: 1px solid #cfd8dc; padding: 10px; display: none; }
  .panel.active { display: block; }
  .panel h2 { margin: 0 0 8px; font-size: 13px; color: #0D5C54; text-align: center; font-style: italic; border-bottom: 1px solid #e0e6ea; padding-bottom: 4px; }
  table { width: 100%; border-collapse: collapse; font-size: 12px; }
  td { padding: 5px 4px; vertical-align: middle; }
  .lbl { font-weight: 600; color: #263238; width: 42%; }
  .lbl-center { text-align: center; font-weight: 600; font-size: 11px; color: #37474f; }
  input[type="text"], input[type="date"], input[type="email"], select, textarea {
    width: 100%; padding: 6px 8px; border: 1px solid #90caf9; border-radius: 3px; font-size: 12px; background: #fbfdff; color: #1b242c;
  }
  .btn-next { display: block; width: 100%; margin-top: 10px; padding: 10px; background: #e3f2fd; border: 1px solid #64b5f6; color: #0d47a1; font-weight: 700; border-radius: 4px; cursor: pointer; }
  #receipt { display: none; margin: 10px 8px; padding: 12px; background: #e7f6f3; border: 1px solid #0D5C54; border-radius: 8px; font-size: 12px; }
</style>
</head>
<body>
<div class="banner">
  <div class="gov">बिहार सरकार — राजस्व एवं भूमि सुधार विभाग</div>
  <div class="dept">Application for Online Mutation (दाखिल खारिज)</div>
  <span class="demo-pill">DEMO MIRROR • SAFE TEST FORM</span>
</div>

<div class="tabs">
  <button type="button" class="tab active" onclick="showTab(0)">Applicant Details</button>
  <button type="button" class="tab" onclick="showTab(1)">Plot Details</button>
  <button type="button" class="tab" onclick="showTab(2)">Buyer Details</button>
  <button type="button" class="tab" onclick="showTab(3)">Seller Details</button>
  <button type="button" class="tab" onclick="showTab(4)">Document Details</button>
</div>

<!-- Tab 1: Applicant Details -->
<div class="panel active" id="tab0">
  <h2>Applicant Details</h2>
  <table>
    <tr>
      <td class="lbl">आवेदक का पूरा नाम</td>
      <td><input type="text" name="txtApplicantName" placeholder="Full Name" /></td>
    </tr>
    <tr>
      <td class="lbl">आवेदक के पिता/पति का नाम</td>
      <td><input type="text" name="txtGuardianName" placeholder="Enter Father's/Husband/Represented Name" /></td>
    </tr>
    <tr>
      <td class="lbl">आवेदक और पिता/पति के बीच के संबंध को चुने</td>
      <td>
        <select name="ddlRelation">
          <option value="0">Select Relation</option>
          <option value="Father">Father</option>
          <option value="Husband">Husband</option>
          <option value="Mother">Mother</option>
        </select>
      </td>
    </tr>
    <tr>
      <td class="lbl">दाखिल खारिज के प्रकार का चयन करें</td>
      <td>
        <select name="ddlMutationType">
          <option value="0">--Select Mutation Type--</option>
          <option value="Sale">Sale / Purchase</option>
          <option value="Gift">Gift</option>
          <option value="Will">Will</option>
          <option value="Partition">Partition</option>
        </select>
      </td>
    </tr>
    <tr>
      <td class="lbl">ईमेल</td>
      <td><input type="email" name="txtEmail" placeholder="applicant@example.com" /></td>
    </tr>
    <tr>
      <td class="lbl">मोबाइल नंबर</td>
      <td><input type="text" name="txtMobile" placeholder="10-digit mobile" /></td>
    </tr>
  </table>
  <table style="margin-top:8px;">
    <tr>
      <td style="width:38%;color:#880e4f;font-weight:700;">Present Address (वर्तमान पता) *</td>
      <td style="width:24%;text-align:center;"><label style="font-size:11px;"><input type="checkbox" id="chkSame" onchange="copyAddr()" /> Same as Present</label></td>
      <td style="width:38%;color:#880e4f;font-weight:700;">Permanent Address (स्थायी पता) *</td>
    </tr>
    <tr>
      <td><input type="text" id="pre_vil" placeholder="Village/Town" /></td>
      <td class="lbl-center">गाँव/शहर का नाम</td>
      <td><input type="text" id="per_vil" placeholder="Please enter your Village/Town Name" /></td>
    </tr>
    <tr>
      <td><textarea id="pre_addr" rows="2" placeholder="Address"></textarea></td>
      <td class="lbl-center">पता लिखें</td>
      <td><textarea id="per_addr" rows="2" placeholder="Please enter your Address"></textarea></td>
    </tr>
    <tr>
      <td><input type="text" id="pre_dist" placeholder="District" /></td>
      <td class="lbl-center">जिला का नाम लिखें</td>
      <td><input type="text" id="per_dist" placeholder="Please enter your District Name" /></td>
    </tr>
    <tr>
      <td><input type="text" id="pre_state" placeholder="State" /></td>
      <td class="lbl-center">राज्य का नाम लिखें</td>
      <td><input type="text" id="per_state" placeholder="Please enter your State Name" /></td>
    </tr>
    <tr>
      <td><input type="text" id="pre_pin" placeholder="PIN Code" /></td>
      <td class="lbl-center">पिन कोड लिखें</td>
      <td><input type="text" id="per_pin" placeholder="Please enter your Area Pin Code" /></td>
    </tr>
  </table>
  <button type="button" class="btn-next" onclick="showTab(1)">Save &amp; Next → Plot Details</button>
</div>

<!-- Tab 2: Plot Details -->
<div class="panel" id="tab1">
  <h2>Plot Details (खसरा / भूमि विवरण)</h2>
  <table>
    <tr><td class="lbl">खाता संख्या (Khata No.)</td><td><input type="text" name="txtKhataNo" /></td></tr>
    <tr><td class="lbl">खेसरा / प्लॉट संख्या (Khesra / Plot No.)</td><td><input type="text" name="txtKhesraNo" /></td></tr>
    <tr><td class="lbl">रकबा / क्षेत्रफल (Area)</td><td><input type="text" name="txtArea" /></td></tr>
    <tr><td class="lbl">मौजा / ग्राम (Village / Mauza)</td><td><input type="text" name="txtMauza" /></td></tr>
    <tr><td class="lbl">अंचल / तहसील (Circle / Tehsil)</td><td><input type="text" name="txtCircle" /></td></tr>
    <tr><td class="lbl">चौहद्दी (Boundaries)</td><td><textarea name="txtBoundary" rows="2"></textarea></td></tr>
  </table>
  <button type="button" class="btn-next" onclick="showTab(2)">Save &amp; Next → Buyer Details</button>
</div>

<!-- Tab 3: Buyer Details -->
<div class="panel" id="tab2">
  <h2>Buyer Details (क्रेता विवरण)</h2>
  <table>
    <tr><td class="lbl">क्रेता का नाम (Buyer Name)</td><td><input type="text" name="txtBuyerName" /></td></tr>
    <tr><td class="lbl">क्रेता के पिता/पति का नाम</td><td><input type="text" name="txtBuyerFather" /></td></tr>
    <tr><td class="lbl">क्रेता पैन (Buyer PAN)</td><td><input type="text" name="txtBuyerPan" /></td></tr>
    <tr><td class="lbl">क्रेता पता (Buyer Address)</td><td><textarea name="txtBuyerAddr" rows="2"></textarea></td></tr>
  </table>
  <button type="button" class="btn-next" onclick="showTab(3)">Save &amp; Next → Seller Details</button>
</div>

<!-- Tab 4: Seller Details -->
<div class="panel" id="tab3">
  <h2>Seller Details (विक्रेता विवरण)</h2>
  <table>
    <tr><td class="lbl">विक्रेता का नाम (Seller Name)</td><td><input type="text" name="txtSellerName" /></td></tr>
    <tr><td class="lbl">विक्रेता के पिता/पति का नाम</td><td><input type="text" name="txtSellerFather" /></td></tr>
    <tr><td class="lbl">विक्रेता पैन (Seller PAN)</td><td><input type="text" name="txtSellerPan" /></td></tr>
    <tr><td class="lbl">विक्रेता पता (Seller Address)</td><td><textarea name="txtSellerAddr" rows="2"></textarea></td></tr>
  </table>
  <button type="button" class="btn-next" onclick="showTab(4)">Save &amp; Next → Document Details</button>
</div>

<!-- Tab 5: Document Details -->
<div class="panel" id="tab4">
  <h2>Document Details (दस्तावेज़ विवरण)</h2>
  <table>
    <tr><td class="lbl">दस्तावेज़ संख्या (Deed / Reg No.)</td><td><input type="text" name="txtDeedNo" /></td></tr>
    <tr><td class="lbl">पंजीकरण तिथि (Deed Date)</td><td><input type="date" name="txtDeedDate" /></td></tr>
    <tr><td class="lbl">प्रतिफल राशि (Amount ₹)</td><td><input type="text" name="txtAmount" /></td></tr>
    <tr><td class="lbl">स्टाम्प शुल्क (Stamp Duty ₹)</td><td><input type="text" name="txtStampDuty" /></td></tr>
    <tr><td class="lbl">उप निबंधक कार्यालय (SRO)</td><td><input type="text" name="txtCourt" /></td></tr>
  </table>
  <button type="button" class="btn-next" onclick="preview()">Verify Demo Summary</button>
</div>

<div id="receipt"></div>

<script>
function showTab(idx) {
  var tabs = document.querySelectorAll('.tab');
  var panels = document.querySelectorAll('.panel');
  for (var i = 0; i < tabs.length; i++) {
    tabs[i].classList.toggle('active', i === idx);
    panels[i].classList.toggle('active', i === idx);
  }
}
function copyAddr() {
  if (document.getElementById('chkSame').checked) {
    document.getElementById('per_vil').value = document.getElementById('pre_vil').value;
    document.getElementById('per_addr').value = document.getElementById('pre_addr').value;
    document.getElementById('per_dist').value = document.getElementById('pre_dist').value;
    document.getElementById('per_state').value = document.getElementById('pre_state').value;
    document.getElementById('per_pin').value = document.getElementById('pre_pin').value;
  }
}
function preview() {
  var filled = 0;
  document.querySelectorAll('input[type="text"],input[type="email"],input[type="date"],textarea').forEach(function(el) {
    if ((el.value || '').trim().length > 0) filled++;
  });
  var box = document.getElementById('receipt');
  box.innerHTML = '<strong>Demo Check Complete:</strong> ' + filled + ' fields populated across tabs. Nothing leaves your device.';
  box.style.display = 'block';
}
</script>
</body>
</html>
    """.trimIndent()
}
