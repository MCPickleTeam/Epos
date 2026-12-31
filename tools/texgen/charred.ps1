param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures").Path
function Wrap([double]$d) { $d = [Math]::Abs($d) % 16; return [Math]::Min($d, 16 - $d) }
$r = New-Object Random 41
$cells = 1..8 | ForEach-Object { , @(($r.NextDouble() * 16), ($r.NextDouble() * 16), $r.NextDouble()) }
$edge = New-Object 'double[,]' 16, 16; $lump = New-Object 'double[,]' 16, 16
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
  $a = 99.0; $b = 99.0; $tone = 0.0
  foreach ($c in $cells) { $u = Wrap ($x + 0.5 - $c[0]); $v = Wrap ($y + 0.5 - $c[1]); $d = [Math]::Sqrt($u * $u + $v * $v); if ($d -lt $a) { $b = $a; $a = $d; $tone = $c[2] } elseif ($d -lt $b) { $b = $d } }
  $edge[$x, $y] = $b - $a; $lump[$x, $y] = $tone
} }
$ramp = @(@(14, 12, 13), @(27, 24, 24), @(42, 38, 37), @(60, 55, 53), @(84, 78, 75), @(112, 106, 102))
function Tone([double]$t) {
  $t = [Math]::Max(0.0, [Math]::Min(1.0, $t)) * 5; $i = [int][Math]::Min(4, [Math]::Floor($t)); $f = $t - $i
  return 0..2 | ForEach-Object { [int]($ramp[$i][$_] + ($ramp[$i + 1][$_] - $ramp[$i][$_]) * $f) }
}
function Char([string]$from, [string]$to, [double]$cracks, [double]$light) {
  $wood = New-Object System.Drawing.Bitmap "$tex\$from.png"; $w = $wood.Width; $h = $wood.Height; $out = New-Object System.Drawing.Bitmap $w, $h
  $least = 1.0; $most = 0.0
  for ($x = 0; $x -lt $w; $x++) { for ($y = 0; $y -lt $h; $y++) { $p = $wood.GetPixel($x, $y); if ($p.A -gt 0) { $k = $p.GetBrightness(); $least = [Math]::Min($least, $k); $most = [Math]::Max($most, $k) } } }
  for ($x = 0; $x -lt $w; $x++) { for ($y = 0; $y -lt $h; $y++) {
    $p = $wood.GetPixel($x, $y); if ($p.A -eq 0) { continue }
    $grain = ($p.GetBrightness() - $least) / [Math]::Max(0.01, $most - $least); $i = $x % 16; $j = $y % 16; $up = ($j + 15) % 16
    $t = $light + 0.34 * $grain
    if ($cracks -gt 0) {
      $t += ($lump[$i, $j] - 0.5) * 0.16 * $cracks
      if ($edge[$i, $j] -lt 0.6) { $t -= 0.3 * $cracks } elseif ($edge[$i, $up] -lt 0.6) { $t += 0.2 * $cracks }
    }
    $c = Tone $t; $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($p.A, $c[0], $c[1], $c[2]))
  } }
  $wood.Dispose(); $out.Save("$tex\$to.png"); $out.Dispose()
}
Char 'block\pine_log_side' 'block\charred_log_side' 1.0 0.1
Char 'block\pine_log_top' 'block\charred_log_top' 0.5 0.12
Char 'block\stripped_pine_log_side' 'block\stripped_charred_log_side' 1.0 0.2
Char 'block\stripped_pine_log_top' 'block\stripped_charred_log_top' 0.5 0.16
Char 'block\pine_planks' 'block\charred_planks' 0.8 0.17
Char 'block\pine_planks_door_bottom' 'block\charred_planks_door_bottom' 0.6 0.15
Char 'block\pine_planks_door_top' 'block\charred_planks_door_top' 0.6 0.15
Char 'block\pine_planks_trapdoor' 'block\charred_planks_trapdoor' 0.6 0.15
Char 'block\pine_beam' 'block\charred_beam' 0.8 0.14
Char 'block\pine_beam_top' 'block\charred_beam_top' 0.4 0.12
Char 'item\pine_plank' 'item\charred_plank' 0.0 0.16
Char 'item\pine_firewood' 'item\charred_firewood' 0.0 0.14
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap 1210, 690; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::FromArgb(139, 139, 139)); $n = 0
  $veins = [System.Drawing.Image]::FromFile("$tex\block\ember_veins.png")
  foreach ($name in 'charred_log_side', 'charred_log_top', 'stripped_charred_log_side', 'charred_planks', 'charred_beam', 'charred_planks_door_top', 'charred_planks_trapdoor') {
    $i = [System.Drawing.Image]::FromFile("$tex\block\$name.png"); $x = ($n % 4) * 300 + 5; $y = [Math]::Floor($n / 4) * 345 + 5
    for ($a = 0; $a -lt 2; $a++) { for ($b = 0; $b -lt 2; $b++) { $q = New-Object System.Drawing.Rectangle ([int]($x + $a * 144)), ([int]($y + $b * 144)), 144, 144; $g.DrawImage($i, $q); if ($n -eq 3 -and $a -eq 1) { $g.DrawImage($veins, $q, 0, 0, 16, 16, 'Pixel') } } }
    $i.Dispose(); $n++
  }
  $k = 0; foreach ($name in 'charred_plank', 'charred_firewood') { $i = [System.Drawing.Image]::FromFile("$tex\item\$name.png"); $g.DrawImage($i, 905 + $k * 150, 350, 144, 144); $i.Dispose(); $k++ }
  $shot.Save($sheet)
}
