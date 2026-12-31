$s = $PSScriptRoot
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -Path "$s\TexGen.cs"
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing;
public static class ParentRock {
  static double Hash(int x, int y, int s) { unchecked { uint h = (uint)(x * 374761393 + y * 668265263 + s * 974634777); h = (h ^ (h >> 13)) * 1274126177u; h ^= h >> 16; return (h % 10000) / 10000.0; } }
  static double Smooth(double x, double y, int cx, int cy, int s) {
    double u = x * cx / 16.0, v = y * cy / 16.0; int i = (int)Math.Floor(u), j = (int)Math.Floor(v); double a = u - i, b = v - j; a = a * a * (3 - 2 * a); b = b * b * (3 - 2 * b);
    double p = Hash(i % cx, j % cy, s), q = Hash((i + 1) % cx, j % cy, s), r = Hash(i % cx, (j + 1) % cy, s), t = Hash((i + 1) % cx, (j + 1) % cy, s);
    return (p * (1 - a) + q * a) * (1 - b) + (r * (1 - a) + t * a) * b;
  }
  static Color Tone(Color[] r, double t) { t = Math.Max(0, Math.Min(0.9999, t)) * r.Length; return r[(int)t]; }
  public static Bitmap Draw(string kind, Color[] r) {
    var o = new Bitmap(16, 16);
    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
      double n = Hash(x, y, 5), t = 0.5;
      if (kind == "banded") {
        double wave = 1.3 * Math.Sin(x * Math.PI / 8) + 0.8 * Math.Sin(x * Math.PI / 4 + 1.2);
        double band = Math.Sin((y + wave) * Math.PI / 4) * 0.6 + Math.Sin((y + wave) * Math.PI / 2 + 0.8) * 0.4;
        t = 0.5 + band * 0.27 + (Smooth(x, y, 5, 16, 3) - 0.5) * 0.4 + (n - 0.5) * 0.12;
      } else if (kind == "bedded") {
        t = 0.52 + (Smooth(x, y, 3, 5, 7) - 0.5) * 0.4 + (Hash(x / 2, y, 14) - 0.5) * 0.36 + (n - 0.5) * 0.14;
      } else if (kind == "grainy") {
        t = 0.48 + (Smooth(x, y, 5, 5, 9) - 0.5) * 0.45 + (Hash(x / 2, y, 12) - 0.5) * 0.5;
        if (n > 0.95) t = 0.95;
      } else if (kind == "shelly") {
        t = 0.62 + (Smooth(x, y, 4, 4, 21) - 0.5) * 0.45 + (n - 0.5) * 0.22;
      } else if (kind == "crystal") {
        t = 0.5 + (Smooth(x, y, 4, 4, 33) - 0.5) * 0.5 + (Hash((x + y) % 16, y / 4, 35) - 0.5) * 0.5;
      }
      o.SetPixel(x, y, Tone(r, t));
    }
    if (kind == "shelly") {
      int[,] shells = { {2,3},{9,1},{13,6},{5,9},{11,12},{1,13} };
      for (int i = 0; i < 6; i++) { int a = shells[i, 0], b = shells[i, 1], f = i % 2 == 0 ? 1 : -1;
        int[,] arc = { {0,0,4},{1,-1,4},{2,-1,4},{3,0,4},{1,0,1},{2,0,0},{f > 0 ? 3 : 0,1,1} };
        for (int k = 0; k < 7; k++) o.SetPixel((a + arc[k, 0] + 16) % 16, (b + arc[k, 1] + 16) % 16, r[arc[k, 2]]); }
      int[,] holes = { {7,5},{0,8},{15,1},{8,15},{14,10},{6,13} };
      for (int i = 0; i < 6; i++) o.SetPixel(holes[i, 0], holes[i, 1], r[0]);
    }
    return o;
  }
  public static void KeepMoss(Bitmap to, Bitmap from) { for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { var m = from.GetPixel(x, y); if (m.G > m.R + 8 && m.G > m.B + 8) to.SetPixel(x, y, m); } }
}
'@
$dir = (Resolve-Path "$s\..\..\src\main\resources\assets\epos\textures\block").Path
function Pal { [TexGen]::Ramp([string[]]$args) }
$rocks = [ordered]@{
  gneiss          = @("banded", (Pal "#5F5A5B" "#76706E" "#8E8682" "#A69C95" "#BDB2AA"))
  buff_sandstone  = @("bedded", (Pal "#8A7F6C" "#978C78" "#A29783" "#ACA18D" "#B7AC98"))
  greywacke       = @("grainy", (Pal "#565A50" "#666A5E" "#76796C" "#86897B" "#989A8B"))
  dark_slate      = @("", (Pal "#2F363F" "#39414B" "#434C57" "#4F5964" "#5D6772"))
  gypsum          = @("crystal", (Pal "#A9ABA6" "#BBBDB7" "#CACCC5" "#D7D9D2" "#E6E8E2"))
  shell_limestone = @("shelly", (Pal "#9A8560" "#B7A27A" "#CDBA93" "#DDCDA9" "#EBDFC2"))
}
foreach ($id in $rocks.Keys) {
  $kind = $rocks[$id][0]; $ramp = $rocks[$id][1]
  $raw = if ($kind) { [ParentRock]::Draw($kind, $ramp) } else { [TexGen]::Recolour("$dir\red_slate.png", $ramp) }
  [TexGen]::Save($raw, "$dir\$id.png")
  foreach ($part in 'polished', 'bricks', 'tiles_bricks', 'bricks_mossy') {
    $like = "$dir\limestone_$part.png"; $img = [TexGen]::Recolour($like, $ramp)
    if ($part -eq 'bricks_mossy') { $img.Dispose(); $img = [TexGen]::Recolour("$dir\limestone_bricks.png", $ramp); $moss = New-Object System.Drawing.Bitmap $like; [ParentRock]::KeepMoss($img, $moss); $moss.Dispose() }
    [TexGen]::Save($img, "$dir\${id}_$part.png")
  }
}
