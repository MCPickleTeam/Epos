const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const COLORS = {
  c: 'cbbd9e', d: '8a7d68', r: '9c1f1f', R: 'd13a31', g: '5f7340', G: '3f4f2d',
  s: 'a3a5ad', S: '6b6d74', k: '0c0808', b: 'a36b30', B: '6b4222', o: 'e88a2e',
};
const SYMBOLS = [[
  '................',
  '......cc........',
  '.....cccc.......',
  '..cc.cccc.cc....',
  '.ccccdccdcccc...',
  '.cccdrRRrdccc...',
  '..ccdRooRdcc....',
  '....dRooRd......',
  '..ccdrRRrdcc....',
  '.cccdccccdccc...',
  '.ccc.cccc.ccc...',
  '......cc........',
  '......gG..gg....',
  '..gg..gG.ggG....',
  '..Ggg.gGggG.....',
  '....GggGG.......',
], [
  '................',
  '...sssssss......',
  '..ssssssssss....',
  '..sSSSSSSSSSs...',
  '..sSSSkkSSSSSs..',
  '..SSSSkkSSSSSS..',
  '..SSSSbBSSSS....',
  '......bB........',
  '......bB........',
  '......bB........',
  '......bB........',
  '......bB........',
  '......bB........',
  '......rr........',
  '......bB........',
  '......BB........',
], [
  '.......R........',
  '.....R.o.R......',
  '......oco.......',
  '...rRRoooRRr....',
  '................',
  'ssssssssssssss..',
  '.sSSSSSSSSSSSSs.',
  '..SSSSSSSSSSSS..',
  '....SSSSSSSS....',
  '......SSSS......',
  '......SkkS......',
  '......SSSS......',
  '....SSSSSSSS....',
  '...SSSSSSSSSS...',
  '..bbbbbbbbbbbb..',
  '..BBBBBBBBBBBB..',
]];

const size = 16;
const width = size * SYMBOLS.length;
const raw = Buffer.alloc(size * (1 + width * 4));
SYMBOLS.forEach((rows, n) => rows.forEach((row, y) => {
  if (row.length !== size) throw new Error(`symbol ${n}, row ${y}: ${row.length}`);
  [...row].forEach((mark, x) => {
    if (mark === '.') return;
    Buffer.from(COLORS[mark] + 'ff', 'hex').copy(raw, y * (1 + width * 4) + 1 + (n * size + x) * 4);
  });
}));

function chunk(type, data) {
  const body = Buffer.concat([Buffer.from(type), data]);
  const out = Buffer.alloc(body.length + 8);
  out.writeUInt32BE(data.length, 0);
  body.copy(out, 4);
  out.writeUInt32BE(zlib.crc32(body), body.length + 4);
  return out;
}

const head = Buffer.alloc(13);
head.writeUInt32BE(width, 0);
head.writeUInt32BE(size, 4);
head.set([8, 6, 0, 0, 0], 8);
fs.writeFileSync(path.join(__dirname, '../../src/main/resources/assets/epos/epos_menu/play_styles.png'), Buffer.concat([
  Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
