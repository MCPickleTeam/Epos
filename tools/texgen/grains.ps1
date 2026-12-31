$root = Resolve-Path "$PSScriptRoot\..\.."
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing;
public class Grain {
  readonly Color[] green, ripe; readonly bool droops; readonly double tall; Bitmap b; Random r;
  public Grain(string[] green, string[] ripe, bool droops, double tall) { this.green = Ramp(green); this.ripe = Ramp(ripe); this.droops = droops; this.tall = tall; }
  static Color[] Ramp(string[] hex) { var c = new Color[hex.Length]; for (int i = 0; i < c.Length; i++) c[i] = ColorTranslator.FromHtml(hex[i]); return c; }
  void Dot(double x, double y, double tone, double gold) {
    int px = ((int)Math.Round(x) + 16) % 16, py = (int)Math.Round(y); if (py < 0 || py > 15) return;
    int t = Math.Max(0, Math.Min(green.Length - 1, (int)Math.Round(tone))); double k = Math.Round(Math.Max(0, Math.Min(1, gold)) * 3) / 3;
    Color g = green[t], o = ripe[t]; b.SetPixel(px, py, Color.FromArgb((int)(g.R + (o.R - g.R) * k), (int)(g.G + (o.G - g.G) * k), (int)(g.B + (o.B - g.B) * k)));
  }
  void Ear(double x, double y, int size, double gold) {
    if (droops) {
      Dot(x, y - 1, 2, gold);
      for (int i = 0; i < size; i += 2) { bool right = i % 4 == 0; int s = right ? 1 : -1; Dot(x, y + i, 1, gold); Dot(x, y + i + 1, 1, gold); Dot(x + s, y + i, 3, gold); Dot(x + s, y + i + 1, 2, gold); }
    } else {
      for (int i = 0; i < size; i++) { Dot(x, y + i, i % 3 == 2 ? 2 : 3, gold); Dot(x + 1, y + i, i % 3 == 0 ? 2 : i == size - 1 ? 0 : 1, gold); }
      Dot(x + 1, y - 1, 3, gold); if (size > 5) { Dot(x + 1, y - 2, 2, gold); Dot(x + 2, y + 1, 2, gold); }
    }
  }
  public void Draw(int seed, double grown, double[] stalks, bool wild, string file) {
    b = new Bitmap(16, 16); r = new Random(seed); double gold = wild ? 0.8 : (grown - 0.6) / 0.4; double[] lower = { 0, 4, 1.5, 5, 2.5 };
    for (int n = 0; n < stalks.Length; n++) {
      double h = Math.Max(2, 15 * tall * grown - lower[n % 5] * grown), lean = wild ? (stalks[n] - 7.5) * 0.7 : 0, x = stalks[n]; int side = n % 2 == 0 ? 1 : -1;
      for (int i = 0; i < h; i++) { double t = i / h; x = stalks[n] + lean * t * t; Dot(x, 15 - i, 0.4 + t * 1.8 + r.NextDouble() * 0.5, gold * (0.65 + 0.35 * t)); }
      double at = h * 0.4, lx = stalks[n] + lean * 0.16; Dot(lx + side, 15 - at, 1.6, gold * 0.4); if (grown > 0.35) Dot(lx + side, 14 - at, 2.6, gold * 0.4);
      if (grown < 0.6) Dot(x + side, 16 - h, 2.6, gold);
      if (grown > 0.6) Ear(x, 16 - h, (int)Math.Round((droops ? 6 : tall > 0.95 ? 6 : 5) * (wild ? 0.85 : grown)), gold);
    }
    b.Save(file, System.Drawing.Imaging.ImageFormat.Png); b.Dispose();
  }
  public void Kernels(string file, int seed) {
    b = new Bitmap(16, 16); r = new Random(seed); int[,] at = { {4,4},{9,3},{12,7},{6,8},{2,9},{10,11},{5,12} };
    for (int i = 0; i < 7; i++) { int s = r.Next(2) * 2 - 1, x = at[i, 0], y = at[i, 1]; Dot(x, y, 2, 1); Dot(x + 1, y, s > 0 ? 1 : 3, 1); Dot(x, y + 1, s > 0 ? 3 : 1, 1); Dot(x + 1, y + 1, 2, 1); Dot(s > 0 ? x + 2 : x - 1, y + 2, 0, 1); Dot(s > 0 ? x + 1 : x, y + 2, 1, 1); if (droops) Dot(s > 0 ? x - 1 : x + 2, y - 1, 3, 1); }
    b.Save(file, System.Drawing.Imaging.ImageFormat.Png); b.Dispose();
  }
}
'@
$block = "$root\src\main\resources\assets\epos\textures\block"; $item = "$root\src\main\resources\assets\epos\textures\item"
$rye = New-Object Grain @("#2C4433", "#456549", "#688A62", "#90AF84"), @("#6A5930", "#927E48", "#B8A468", "#D8C890"), $false, 1.0
$oat = New-Object Grain @("#38562A", "#547636", "#7A9C4A", "#A6C070"), @("#84703E", "#AE985C", "#D2BF88", "#EEE2B8"), $true, 0.92
$wheat = New-Object Grain @("#35521F", "#52742C", "#789638", "#A2B84C"), @("#7A5A1C", "#A67C28", "#CFA33C", "#EBCB64"), $false, 0.86
$rows = [double[]]@(1, 4, 7, 10, 13)
for ($age = 0; $age -lt 8; $age++) { $grown = 0.18 + $age * 0.82 / 7; $rye.Draw(7, $grown, $rows, $false, "$block\rye_stage$age.png"); $oat.Draw(12, $grown, $rows, $false, "$block\oat_stage$age.png") }
$wheat.Draw(4, 0.95, [double[]]@(5, 7, 10), $true, "$block\wild_wheat.png")
$rye.Draw(9, 0.95, [double[]]@(5, 8, 10), $true, "$block\wild_rye.png")
$oat.Draw(15, 0.95, [double[]]@(6, 8, 10), $true, "$block\wild_oats.png")
$rye.Kernels("$item\rye_grain.png", 3); $oat.Kernels("$item\oat_grain.png", 5)
if ($args.Count -gt 0) {
  $all = (0..7 | ForEach-Object { "$block\rye_stage$_.png" }) + (0..7 | ForEach-Object { "$block\oat_stage$_.png" }) + "$block\wild_wheat.png", "$block\wild_rye.png", "$block\wild_oats.png", "$item\rye_grain.png", "$item\oat_grain.png"
  if ($args.Count -gt 1) { $all += Get-ChildItem $args[1] -Filter "wheat*.png" -Recurse | Select-Object -Last 3 | ForEach-Object { $_.FullName } }
  $sheet = New-Object System.Drawing.Bitmap 1040, 390; $pen = [System.Drawing.Graphics]::FromImage($sheet); $pen.Clear([System.Drawing.ColorTranslator]::FromHtml("#A9C08A")); $pen.InterpolationMode = "NearestNeighbor"; $pen.PixelOffsetMode = "Half"
  for ($i = 0; $i -lt $all.Count; $i++) { $im = [System.Drawing.Image]::FromFile($all[$i]); $pen.DrawImage($im, ($i % 8) * 130, [Math]::Floor($i / 8) * 130, 128, 128); $im.Dispose() }
  $sheet.Save($args[0]); $pen.Dispose(); $sheet.Dispose()
}
