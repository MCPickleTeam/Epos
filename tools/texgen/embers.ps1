param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures\block").Path
function Wrap([double]$d) { $d = [Math]::Abs($d) % 16; return [Math]::Min($d, 16 - $d) }
function Mix($a, $b, [double]$t) { $t = [Math]::Max(0.0, [Math]::Min(1.0, $t)); return 0..2 | ForEach-Object { [int]($a[$_] + ($b[$_] - $a[$_]) * $t) } }
function Cells([int]$seed, [int]$count) { $r = New-Object Random $seed; return , @(1..$count | ForEach-Object { , @(($r.NextDouble() * 16), ($r.NextDouble() * 16), $r.NextDouble()) }) }
function Near($cells, [int]$x, [int]$y) {
  $a = 99.0; $b = 99.0; $tone = 0.0
  foreach ($c in $cells) { $d = [Math]::Sqrt([Math]::Pow((Wrap ($x + 0.5 - $c[0])), 2) + [Math]::Pow((Wrap ($y + 0.5 - $c[1])), 2)); if ($d -lt $a) { $b = $a; $a = $d; $tone = $c[2] } elseif ($d -lt $b) { $b = $d } }
  return @($a, $b, $tone)
}
$lumps = Cells 41 8; $gaps = Cells 8 9; $frames = 6
$veins = New-Object System.Drawing.Bitmap 16, (16 * $frames)
$specks = New-Object System.Drawing.Bitmap 16, (16 * $frames)
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
  $n = Near $lumps $x $y; $edge = $n[1] - $n[0]
  $gap = (Near $gaps $x $y)[2]
  if ($edge -gt 0.68 -or $gap -lt 0.3) { continue }
  for ($f = 0; $f -lt $frames; $f++) {
    $breath = 0.5 + 0.5 * [Math]::Sin(2 * [Math]::PI * ($f / $frames + $n[2] + $x / 32.0))
    $heat = (1.0 - $edge / 0.68) * 0.7 + $breath * 0.35
    $v = if ($heat -gt 0.62) { Mix @(255, 122, 26) @(255, 214, 96) (($heat - 0.62) / 0.48) } else { Mix @(176, 40, 10) @(255, 122, 26) ($heat / 0.62) }
    $veins.SetPixel($x, $y + 16 * $f, [System.Drawing.Color]::FromArgb(255, $v[0], $v[1], $v[2]))
    if ($edge -lt 0.5 -and $gap -gt 0.62) { $v = Mix @(120, 26, 8) @(255, 122, 26) ($heat * 0.85); $specks.SetPixel($x, $y + 16 * $f, [System.Drawing.Color]::FromArgb(255, $v[0], $v[1], $v[2])) }
  }
} }
$veins.Save("$tex\ember_veins.png")
$specks.Save("$tex\ember_specks.png")
Set-Content -Encoding ascii "$tex\ember_veins.png.mcmeta", "$tex\ember_specks.png.mcmeta" '{ "animation": { "frametime": 14, "interpolate": true } }'
$bits = Cells 5 22; $pile = New-Object System.Drawing.Bitmap 16, 16
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
  $n = Near $bits $x $y; $up = Near $bits $x (($y + 15) % 16)
  $t = $n[2] * 0.5 + 0.2; if ($n[1] - $n[0] -lt 0.4) { $t = 0.0 } elseif ($up[1] - $up[0] -lt 0.4) { $t += 0.35 }
  $c = Mix @(17, 16, 18) @(84, 80, 82) $t
  $pile.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2]))
} }
$pile.Save("$tex\charcoal_pile.png")
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap 1040, 340; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'
  for ($i = 0; $i -lt 2; $i++) { for ($j = 0; $j -lt 2; $j++) {
    $g.DrawImage($veins, (New-Object System.Drawing.Rectangle (10 + $i * 160), (10 + $j * 160), 160, 160), 0, 0, 16, 16, 'Pixel')
    $g.DrawImage($pile, 350 + $i * 160, 10 + $j * 160, 160, 160)
    $g.DrawImage($veins, (New-Object System.Drawing.Rectangle (690 + $i * 160), (10 + $j * 160), 160, 160), 0, 48, 16, 16, 'Pixel')
  } }
  $shot.Save($sheet)
}
$sprites = New-Object System.Drawing.Bitmap ((Resolve-Path "$tex\..\..\epos_menu\animation\ember_sprites.png").Path)
New-Item -ItemType Directory -Force "$tex\..\particle" | Out-Null
for ($stage = 0; $stage -lt 4; $stage++) {
  $spark = New-Object System.Drawing.Bitmap 9, 9
  for ($x = 0; $x -lt 9; $x++) { for ($y = 0; $y -lt 9; $y++) { $spark.SetPixel($x, $y, $sprites.GetPixel($stage * 9 + $x, 18 + $y)) } }
  $spark.Save("$tex\..\particle\spark_$stage.png")
}
