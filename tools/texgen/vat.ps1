param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures").Path
$r = New-Object Random 77
function Mix($ramp, [double]$t) {
  $t = [Math]::Max(0.0, [Math]::Min(0.999, $t)) * ($ramp.Count - 1); $i = [int][Math]::Floor($t); $f = [Math]::Round(($t - $i) * 2) / 2
  $c = 0..2 | ForEach-Object { [int]($ramp[$i][$_] + ($ramp[$i + 1][$_] - $ramp[$i][$_]) * $f) }
  return [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2])
}
function Paint([string]$name, $ramp, [scriptblock]$tone) {
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $t = & $tone $x $y; if ($null -ne $t) { $b.SetPixel($x, $y, (Mix $ramp $t)) } } }
  $b.Save("$tex\$name.png"); return $b
}
$oak = @(@(52, 36, 22), @(84, 60, 36), @(116, 86, 52), @(146, 112, 70), @(172, 138, 92))
$withy = @(@(44, 30, 20), @(74, 50, 30), @(108, 76, 44), @(140, 104, 62))
$copper = @(@(74, 34, 24), @(120, 58, 38), @(168, 88, 58), @(204, 120, 84), @(232, 160, 122))
$bronze = @(@(66, 46, 22), @(104, 76, 36), @(144, 110, 54), @(180, 144, 78), @(214, 184, 116))
$iron = @(@(28, 28, 30), @(46, 46, 50), @(68, 68, 74), @(94, 94, 100))
$grey = @(@(150, 150, 150), @(190, 190, 190), @(225, 225, 225), @(255, 255, 255))
$potash = @(@(128, 124, 120), @(168, 164, 158), @(204, 200, 194), @(236, 232, 226), @(252, 250, 246))
$shade = 0..15 | ForEach-Object { $r.NextDouble() }; $grain = New-Object 'double[,]' 16, 16
for ($x = 0; $x -lt 16; $x++) { $v = $r.NextDouble(); for ($y = 0; $y -lt 16; $y++) { if ($r.NextDouble() -lt 0.22) { $v = $r.NextDouble() }; $grain[$x, $y] = $v } }
$made = @()
$made += Paint 'block\vat_side' $oak { param($x, $y) $s = [Math]::Floor($x / 3); if ($x % 3 -eq 2) { 0.08 + 0.12 * $grain[$x, $y] } else { 0.42 + 0.2 * $shade[$s] + 0.24 * $grain[$x, $y] - $(if ($y -gt 13) { 0.16 } else { 0 }) } }
$made += Paint 'block\vat_planks' $oak { param($x, $y) $s = [Math]::Floor($y / 4); if ($y % 4 -eq 3) { 0.1 } else { 0.38 + 0.22 * $shade[$s + 7] + 0.22 * $grain[$y, $x] } }
$made += Paint 'block\vat_hoop' $withy { param($x, $y) $(if (($x + $y * 2) % 5 -eq 0) { 0.2 } else { 0.5 + 0.35 * $grain[$x, $y] }) }
$dent = New-Object 'double[,]' 16, 16; $spots = 1..7 | ForEach-Object { , @(($r.NextDouble() * 16), ($r.NextDouble() * 16)) }
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $m = 99.0; foreach ($p in $spots) { $u = [Math]::Abs($x - $p[0]); $v = [Math]::Abs($y - $p[1]); $u = [Math]::Min($u, 16 - $u); $v = [Math]::Min($v, 16 - $v); $m = [Math]::Min($m, [Math]::Sqrt($u * $u + $v * $v)) }; $dent[$x, $y] = $m / 6 } }
foreach ($metal in @(@('copper', $copper), @('bronze', $bronze))) { $made += Paint "block\$($metal[0])_kettle" $metal[1] { param($x, $y) 0.72 - 0.32 * $dent[$x, $y] + 0.14 * $grain[$x, $y] - 0.02 * $y } }
$made += Paint 'block\kettle_iron' $iron { param($x, $y) 0.3 + 0.5 * $grain[$x, $y] }
$made += Paint 'block\tar_still' $grey { param($x, $y) 0.75 - 0.5 * $dent[$x, $y] + $(if ($dent[$x, $y] -lt 0.18) { 0.25 } else { 0 }) }
$heap = '................', '................', '................', '................', '................', '.......##.......', '......####......', '.....######.....', '....########....', '...##########...', '..###########...', '..############..', '.#############..', '..###########...', '................', '................'
$made += Paint 'item\potash' $potash { param($x, $y) if ($heap[$y][$x] -eq '#') { $edge = $y -eq 13 -or $heap[$y][$x - 1] -ne '#' -or $heap[$y + 1][$x] -ne '#'; $(if ($edge) { 0.12 } else { 0.9 - 0.045 * ($x - 4) + 0.3 * ($grain[$x, $y] - 0.5) }) } }
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap (100 * $made.Count), 100; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $n = 0
  foreach ($b in $made) { $g.DrawImage($b, $n, 0, 96, 96); $n += 100 }; $shot.Save($sheet)
}
