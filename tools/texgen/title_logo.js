const fs = require('fs'), path = require('path'), zlib = require('zlib');
const W = 256, H = 64, UNIT = 4, DEPTH = 8, TOP = 9;
const LETTERS = {
  E: ['###########', '.###.....##', '.###......#', '.###.......', '.###...#...', '.#######...', '.###...#...', '.###.......', '.###......#', '.###.....##', '###########'],
  P: ['#########..', '.###...###.', '.###....###', '.###....###', '.###....###', '.###...###.', '.#######...', '.###.......', '.###.......', '.###.......', '######.....'],
  S: ['..#######.#', '.###...####', '###......##', '###.......#', '.######....', '..#######..', '....######.', '#.......###', '##......###', '####...###.', '#.#######..'],
};
const RING = 48, GAP = 7;
const face = new Uint8Array(W * H);
const set = (x, y, v) => { if (x >= 0 && y >= 0 && x < W && y < H) face[y * W + x] = v; };
const at = (x, y) => x < 0 || y < 0 || x >= W || y >= H ? 0 : face[y * W + x];
let left = Math.round((W - (3 * 11 * UNIT + RING + 3 * GAP)) / 2);
for (const letter of 'EPOS') {
  if (letter === 'O') {
    const cx = left + RING / 2, cy = TOP + 22;
    const unit = 260 / 24;
    const flame = (tip, waist) => (x, y) => {
      const i = Math.abs(x) * unit, j = Math.abs(y) * unit;
      for (let k = 0, px = 0, py = tip; k < 24; k++) {
        const s = (k + 1) / 24, nx = 2 * s * (1 - s) * waist + s * s * tip, ny = (1 - s) * (1 - s) * tip + 2 * s * (1 - s) * waist;
        if (i >= px && i <= nx) return j <= py + (ny - py) * (i - px) / (nx - px);
        px = nx; py = ny;
      }
      return false;
    };
    const bone = flame(156, 32), dark = flame(108, 26), ember = flame(84, 20);
    for (let y = cy - 30; y < cy + 30; y++) for (let x = left; x < left + RING; x++) {
      const dx = x + 0.5 - cx, dy = y + 0.5 - cy, far = Math.hypot(dx, dy), turn = Math.atan2(dy, dx) * 180 / Math.PI;
      const cut = turn > -98.6 && turn < -30 || turn > 81.4 && turn < 98.6;
      const long = Math.abs(dx) * unit / 28 + Math.abs(dy) * unit / 324 <= 1, wide = Math.abs(dx) * unit / 212 + Math.abs(dy) * unit / 32 <= 1;
      const v = ember(dx, dy) ? 2 : dark(dx, dy) ? 4 : long || wide || bone(dx, dy) || far <= 24 && far >= 18.5 && !cut ? 1 : 0;
      if (v) set(x, y, v);
    }
    left += RING + GAP;
    continue;
  }
  LETTERS[letter].forEach((row, r) => [...row].forEach((c, i) => {
    if (c === '#') for (let a = 0; a < UNIT; a++) for (let b = 0; b < UNIT; b++) set(left + i * UNIT + a, TOP + r * UNIT + b, 1);
  }));
  left += 11 * UNIT + GAP;
}
const noise = (x, y, s) => { let n = Math.imul(x * 374761393 + y * 668265263 + s * 1274126177, 1103515245); n = Math.imul(n ^ (n >>> 13), 1274126177); return ((n ^ (n >>> 16)) >>> 0) / 4294967296; };
const SCALE = 4, FINE = 2, OUT_W = W * SCALE, OUT_H = H * SCALE, BIG_W = OUT_W * FINE, BIG_H = OUT_H * FINE;
const TILT = 24 * Math.PI / 180, FAR = 250, THICK = 20, STEP = 0.2, LINE = 9, SHIFT = -3;
const cos = Math.cos(TILT), sin = Math.sin(TILT);
const mul = (c, m) => c.map(v => Math.max(0, Math.min(255, Math.round(v * m))));
const STONE = [226, 211, 180], SIDE = [132, 110, 86], UNDER = [92, 72, 55], EMBER = [240, 122, 42], CORE = [255, 210, 120], EDGE = [18, 12, 10];
const cell = (x, y) => at(Math.floor(x + W / 2), Math.floor(TOP + 22 - y));
function front(x, y, v) {
  const i = Math.floor(x + W / 2), j = Math.floor(TOP + 22 - y);
  if (v === 4) return mul(EDGE, 1.3);
  if (v > 1) return mul(v === 2 ? EMBER : CORE, 0.94 + 0.12 * noise(i >> 1, j >> 1, 3));
  let m = 0.84 + 0.2 * noise(i >> 1, j >> 1, 1) + 0.1 * noise(i >> 2, j >> 2, 2) - (j - TOP) / 44 * 0.14;
  if (!at(i, j - 1) || !at(i - 1, j)) m *= 1.13;
  else if (!at(i, j + 1) || !at(i + 1, j)) m *= 0.8;
  else if (noise(i >> 1, j >> 1, 7) > 0.95) m *= 0.74;
  return mul(STONE, m);
}
function ray(sx, sy) {
  const dx = sx, dy = sy, dz = -FAR;
  const oy = FAR * -sin, oz = FAR * cos;
  const ry = dy * cos - dz * sin, rz = dy * sin + dz * cos;
  let k = -oz / rz;
  const x0 = dx * k, y0 = oy + ry * k, first = cell(x0, y0);
  if (first) return front(x0, y0, first);
  let px0 = x0, py0 = y0;
  for (let z = STEP; z <= THICK; z += STEP) {
    k = (-z - oz) / rz;
    const x = dx * k, y = oy + ry * k, v = cell(x, y);
    if (v) {
      const under = cell(px0, y) !== 0 || Math.floor(px0 + W / 2) === Math.floor(x + W / 2);
      const along = under ? Math.floor(x + W / 2) >> 1 : Math.floor(TOP + 22 - y) >> 1;
      const shade = (1 - z / THICK * 0.45) * (0.86 + 0.26 * noise(along, Math.floor(z / 2), under ? 5 : 6));
      return mul(v > 1 ? [170, 62, 20] : under ? UNDER : SIDE, shade);
    }
    px0 = x; py0 = y;
  }
  return null;
}
const big = new Uint8Array(BIG_W * BIG_H * 4);
for (let y = 0; y < BIG_H; y++) for (let x = 0; x < BIG_W; x++) {
  const c = ray((x + 0.5) / (SCALE * FINE) - W / 2, H / 2 - (y + 0.5) / (SCALE * FINE) + SHIFT);
  if (c) big.set([...c, 255], (y * BIG_W + x) * 4);
}
const full = Uint8Array.from(big), ring = [];
for (let a = -LINE; a <= LINE; a++) for (let b = -LINE; b <= LINE; b++) if (a * a + b * b <= LINE * LINE) ring.push([a, b]);
for (let y = 0; y < BIG_H; y++) for (let x = 0; x < BIG_W; x++) {
  if (!full[(y * BIG_W + x) * 4 + 3]) continue;
  if (x && y && x < BIG_W - 1 && y < BIG_H - 1 && full[(y * BIG_W + x - 1) * 4 + 3] && full[(y * BIG_W + x + 1) * 4 + 3] && full[((y - 1) * BIG_W + x) * 4 + 3] && full[((y + 1) * BIG_W + x) * 4 + 3]) continue;
  for (const [a, b] of ring) {
    const i = x + a, j = y + b, o = (j * BIG_W + i) * 4;
    if (i >= 0 && j >= 0 && i < BIG_W && j < BIG_H && !full[o + 3]) big.set([...EDGE, 255], o);
  }
}
const px = Buffer.alloc(OUT_W * OUT_H * 4);
for (let y = 0; y < OUT_H; y++) for (let x = 0; x < OUT_W; x++) {
  const sum = [0, 0, 0, 0];
  for (let a = 0; a < FINE; a++) for (let b = 0; b < FINE; b++) {
    const o = ((y * FINE + b) * BIG_W + x * FINE + a) * 4, alpha = big[o + 3];
    for (let k = 0; k < 3; k++) sum[k] += big[o + k] * alpha;
    sum[3] += alpha;
  }
  const o = (y * OUT_W + x) * 4;
  for (let k = 0; k < 3; k++) px[o + k] = sum[3] ? Math.round(sum[k] / sum[3]) : 0;
  px[o + 3] = Math.round(sum[3] / (FINE * FINE));
}
const table = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xEDB88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = b => { let c = 0xFFFFFFFF; for (const v of b) c = table[(c ^ v) & 255] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };
const chunk = (type, data) => { const body = Buffer.concat([Buffer.from(type), data]), o = Buffer.alloc(body.length + 8); o.writeUInt32BE(data.length, 0); body.copy(o, 4); o.writeUInt32BE(crc(body), body.length + 4); return o; };
const png = (w, h, data) => { const head = Buffer.alloc(13); head.writeUInt32BE(w, 0); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = 6; const raw = Buffer.alloc(h * (w * 4 + 1)); for (let y = 0; y < h; y++) data.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]); };
fs.writeFileSync(path.join(__dirname, '../../src/main/resources/assets/epos/epos_menu/branding/logo.png'), png(OUT_W, OUT_H, px));
if (process.argv[2]) {
  const shown = Buffer.from(px);
  for (let o = 0; o < shown.length; o += 4) {
    const a = shown[o + 3] / 255;
    [70, 28, 24].forEach((v, k) => shown[o + k] = Math.round(shown[o + k] * a + v * (1 - a)));
    shown[o + 3] = 255;
  }
  fs.writeFileSync(process.argv[2], png(OUT_W, OUT_H, shown));
}
