public class Page {
    public static final String HTML = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<title>Unified Trip Feed</title>
<style>
  body { font-family: Arial, Helvetica, sans-serif; background: #eef2f7; color: #1f2937; margin: 0; }
  .top { background: #0b3d6e; color: #fff; padding: 18px 30px; }
  .top h1 { margin: 0; font-size: 24px; }
  .top p { margin: 4px 0 0 0; font-size: 13px; color: #cfe0f5; }
  .wrap { width: 1040px; margin: 20px auto; }
  .col { float: left; width: 506px; }
  .col.r { float: right; }
  .clear { clear: both; }
  .card { background: #fff; border: 1px solid #d5dde8; border-radius: 8px; padding: 16px 18px; margin-bottom: 16px; }
  .card h2 { margin: 0 0 12px 0; font-size: 16px; color: #0b3d6e; }
  label { display: block; font-size: 12px; color: #6b7280; margin: 8px 0 3px 0; }
  input, select { width: 100%; box-sizing: border-box; padding: 8px; border: 1px solid #c4cfdd; border-radius: 5px; font-size: 14px; background: #fff; }
  button { background: #0b3d6e; color: #fff; border: 0; border-radius: 5px; padding: 9px 14px; font-size: 13px; cursor: pointer; margin: 10px 6px 0 0; }
  button.w { background: #b45309; }
  button.g { background: #15803d; }
  button.x { background: #6b7280; }
  .msg { padding: 9px 12px; border-radius: 5px; font-size: 13px; margin-top: 12px; }
  .ok { background: #dcfce7; color: #166534; }
  .err { background: #fee2e2; color: #991b1b; }
  .none { display: none; }
  table { width: 100%; border-collapse: collapse; font-size: 13px; }
  th { text-align: left; font-size: 11px; color: #6b7280; text-transform: uppercase; padding: 6px; border-bottom: 2px solid #e5e9f0; }
  td { padding: 8px 6px; border-bottom: 1px solid #edf0f5; vertical-align: top; }
  .badge { display: inline-block; padding: 2px 8px; border-radius: 10px; font-size: 11px; font-weight: bold; white-space: nowrap; }
  .Ride { background: #dbeafe; color: #1e40af; }
  .Parcel { background: #fef3c7; color: #92400e; }
  .full { color: #b91c1c; font-weight: bold; }
  .bookbox { display: flex; gap: 6px; align-items: center; }
  .bookbox input { width: 70px; padding: 6px; }
  .bookbox button { margin: 0; padding: 7px 10px; }
  .searchrow { display: flex; gap: 8px; align-items: center; }
  .searchrow input { width: 260px; }
  .searchrow button { margin: 0; }
  .muted { color: #6b7280; font-size: 12px; }
</style>
</head>
<body>
<div class="top">
  <h1>Unified Trip Feed</h1>
  <p>Ride share seats and parcel delivery space, listed together and sorted by departure</p>
</div>
<div class="wrap">
  <div class="col">
    <div class="card">
      <h2>Publish Ride Share</h2>
      <label>Origin</label><input id="r_origin" placeholder="e.g. Chennai">
      <label>Destination</label><input id="r_dest" placeholder="e.g. Trichy">
      <label>Departure</label><input id="r_dep" type="datetime-local">
      <label>Driver name</label><input id="r_driver">
      <label>Vehicle</label><input id="r_vehicle" placeholder="e.g. Swift">
      <label>Seats</label><input id="r_seats" type="number" min="1" value="3">
      <label>Price per seat (Rs.)</label><input id="r_price" type="number" min="1" value="200">
      <button onclick="publishRide()">Publish ride</button>
    </div>
  </div>
  <div class="col r">
    <div class="card">
      <h2>Publish Parcel Trip</h2>
      <label>Origin</label><input id="p_origin" placeholder="e.g. Chennai">
      <label>Destination</label><input id="p_dest" placeholder="e.g. Madurai">
      <label>Departure</label><input id="p_dep" type="datetime-local">
      <label>Courier name</label><input id="p_courier">
      <label>Capacity (kg)</label><input id="p_cap" type="number" min="1" value="30">
      <label>Price per kg (Rs.)</label><input id="p_price" type="number" min="1" value="20">
      <button class="g" onclick="publishParcel()">Publish parcel trip</button>
    </div>
  </div>
  <div class="clear"></div>
  <div id="msg" class="msg none"></div>

  <div class="card" style="margin-top:16px">
    <h2>Unified Feed</h2>
    <div class="searchrow">
      <input id="origin" placeholder="Search by origin, e.g. Chennai">
      <button onclick="loadFeed()">Search</button>
      <button class="x" onclick="clearSearch()">Show all</button>
    </div>
    <table style="margin-top:12px">
      <thead><tr><th>ID</th><th>Type</th><th>Route</th><th>Departure</th><th>Provider</th><th>Details</th><th>Book</th></tr></thead>
      <tbody id="rows"></tbody>
    </table>
  </div>
</div>
<script>
function $(id) { return document.getElementById(id); }
function enc(v) { return encodeURIComponent(v); }
function esc(s) { return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;'); }

function api(method, url, data, cb) {
  var x = new XMLHttpRequest();
  x.open(method, url, true);
  x.setRequestHeader('Content-Type', 'application/x-www-form-urlencoded');
  x.onreadystatechange = function () {
    if (x.readyState == 4) {
      var r;
      try { r = JSON.parse(x.responseText); } catch (e) { r = { ok: false, message: 'Server error' }; }
      cb(r);
    }
  };
  x.send(data || null);
}

function showMsg(r) {
  var m = $('msg');
  m.className = 'msg ' + (r.ok ? 'ok' : 'err');
  m.textContent = (r.ok ? 'Success: ' : 'Rejected: ') + r.message;
}

function publishRide() {
  var d = 'origin=' + enc($('r_origin').value) + '&destination=' + enc($('r_dest').value) +
          '&departure=' + enc($('r_dep').value) + '&driver=' + enc($('r_driver').value) +
          '&vehicle=' + enc($('r_vehicle').value) + '&seats=' + enc($('r_seats').value) +
          '&price=' + enc($('r_price').value);
  api('POST', '/api/publish-ride', d, function (r) { showMsg(r); loadFeed(); });
}

function publishParcel() {
  var d = 'origin=' + enc($('p_origin').value) + '&destination=' + enc($('p_dest').value) +
          '&departure=' + enc($('p_dep').value) + '&courier=' + enc($('p_courier').value) +
          '&capacity=' + enc($('p_cap').value) + '&price=' + enc($('p_price').value);
  api('POST', '/api/publish-parcel', d, function (r) { showMsg(r); loadFeed(); });
}

function book(id) {
  var qty = $('q' + id).value;
  api('POST', '/api/book', 'id=' + id + '&qty=' + enc(qty), function (r) { showMsg(r); loadFeed(); });
}

function clearSearch() { $('origin').value = ''; loadFeed(); }

function loadFeed() {
  var o = $('origin').value.trim();
  api('GET', '/api/feed?origin=' + enc(o), null, function (list) {
    var h = '', i, t;
    if (!list.length) h = '<tr><td colspan="7" class="muted">No listings found</td></tr>';
    for (i = 0; i < list.length; i++) {
      t = list[i];
      h += '<tr><td>' + t.id + '</td>' +
           '<td><span class="badge ' + (t.category == 'Parcel' ? 'Parcel' : 'Ride') + '">' + esc(t.category) + '</span></td>' +
           '<td>' + esc(t.origin) + ' &rarr; ' + esc(t.destination) + '</td>' +
           '<td>' + esc(t.departure) + '</td>' +
           '<td>' + esc(t.provider) + '</td>' +
           '<td class="muted">' + esc(t.details) + '</td><td>';
      if (t.open) {
        h += '<div class="bookbox"><input id="q' + t.id + '" type="number" min="1" value="1">' +
             '<button class="w" onclick="book(' + t.id + ')">Book</button></div>' +
             '<span class="muted">' + esc(t.unit) + '</span>';
      } else {
        h += '<span class="full">Full</span>';
      }
      h += '</td></tr>';
    }
    $('rows').innerHTML = h;
  });
}

loadFeed();
</script>
</body>
</html>
""";
}
