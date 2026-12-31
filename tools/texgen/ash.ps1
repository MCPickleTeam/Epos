$out = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures\block").Path
Add-Type -AssemblyName System.Drawing
function Wrap([double]$d) { $d = [Math]::Abs($d) % 16; return [Math]::Min($d, 16 - $d) }
function Mix($a, $b, [double]$f) { return 0..2 | ForEach-Object { [int]($a[$_] + ($b[$_] - $a[$_]) * $f) } }
$ramp = @(@(92, 89, 87), @(118, 115, 112), @(143, 140, 136), @(166, 163, 158), @(188, 185, 180), @(208, 206, 201))
function Tone([double]$t) { $t = [Math]::Max(0.0, [Math]::Min(1.0, $t)) * 5; $i = [int][Math]::Min(4, [Math]::Floor($t)); return Mix $ramp[$i] $ramp[$i + 1] ($t - $i) }
function Field($r, [int]$count) {
  $p = 1..$count | ForEach-Object { , @(($r.NextDouble() * 16), ($r.NextDouble() * 16), ($r.NextDouble() * 2 - 1), (2.0 + $r.NextDouble() * 3.0)) }
  $f = New-Object 'double[,]' 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $s = 0.0
    foreach ($c in $p) { $u = Wrap ($x + 0.5 - $c[0]); $v = Wrap ($y + 0.5 - $c[1]); $s += $c[2] * [Math]::Exp(-($u * $u + $v * $v) / ($c[3] * $c[3])) }; $f[$x, $y] = $s } }
  return , $f
}
function Ash([int]$seed, [int]$coals, [int]$sticks, [string]$name) {
  $r = New-Object Random $seed; $high = Field $r 14; $soot = Field $r 6; $bmp = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
    $slope = $high[$x, $y] - $high[(($x + 1) % 16), (($y + 1) % 16)]
    $near = [Math]::Min([Math]::Min($x, 15 - $x), [Math]::Min($y, 15 - $y)); $in = [Math]::Min(1.0, ($near + 0.5) / 4.5)
    $t = 0.56 + $in * (0.12 * $high[$x, $y] - 0.52 * $slope - 0.13 * [Math]::Min(1.0, [Math]::Max(0.0, ($soot[$x, $y])))) + ($r.NextDouble() - 0.5) * 0.13
    $flake = $r.Next(40); if ($flake -eq 0) { $t += 0.22 } elseif ($flake -eq 1) { $t -= 0.2 }
    $c = Tone $t; $warm = [Math]::Max(0.0, -($soot[$x, $y])) * 4 * $in
    $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb([Math]::Min(255, $c[0] + [int]$warm), $c[1], [Math]::Max(0, $c[2] - [int]$warm)))
  } }
  $coal = @(@(28, 25, 25), @(44, 40, 39), @(66, 61, 59)); $shade = { param($x, $y) $x = ($x + 16) % 16; $y = ($y + 16) % 16; $q = $bmp.GetPixel($x, $y); if ($q.R -gt 80) { $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb([int]($q.R * 0.82), [int]($q.G * 0.82), [int]($q.B * 0.82))) } }
  $dot = { param($x, $y, $c) $bmp.SetPixel((($x + 16) % 16), (($y + 16) % 16), [System.Drawing.Color]::FromArgb($c[0], $c[1], $c[2])) }
  for ($n = 0; $n -lt $sticks; $n++) { $x = 5 + $r.Next(6); $y = 3 + $r.Next(6); $len = 3 + $r.Next(3); $dx = if ($r.Next(2)) { 1 } else { -1 }; $flat = $r.Next(3)
    for ($i = 0; $i -lt $len; $i++) { & $shade $x ($y + 1); $k = if ($i -eq 0 -or $i -eq $len - 1) { 2 } else { $r.Next(2) }; & $dot $x $y $coal[$k]; if ($flat -ne 0) { $x += $dx }; if ($flat -ne 1 -or $i % 2) { $y += 1 } } }
  for ($n = 0; $n -lt $coals; $n++) { $x = 2 + $r.Next(11); $y = 2 + $r.Next(11); & $shade ($x + 1) ($y + 1); & $shade $x ($y + 1); & $dot $x $y $coal[$r.Next(2)]; & $shade ($x + 2) ($y + 1); & $dot ($x + 1) $y $coal[2]; if ($r.Next(2)) { & $dot $x ($y + 1) $coal[1]; & $shade $x ($y + 2) } }
  $bmp.Save("$out\$name.png"); return $bmp
}
Ash 7 1 1 'ash_layer' | Out-Null; Ash 19 3 0 'ash_layer_look1' | Out-Null; Ash 33 0 1 'ash_layer_look2' | Out-Null; Ash 58 1 0 'ash_layer_look3' | Out-Null; Ash 71 0 0 'ash_layer_look4' | Out-Null
