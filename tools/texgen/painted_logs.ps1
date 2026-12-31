param([string]$sheet, [string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures\block").Path
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($name) {
  $s = $zip.GetEntry("assets/minecraft/textures/block/$name.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
$bark = Vanilla 'spruce_log'; $cut = Vanilla 'spruce_log_top'; $plank = Vanilla 'spruce_planks'; $zip.Dispose()
$round = 0.92, 1.12, 1.2, 1.16, 1.06, 0.94, 0.78, 0.5
$paints = [ordered]@{ plain = '#000000'; '' = '#DDD6C2'; white = '#F4F4F0'; orange = '#D9782E'; magenta = '#B85AAE'; light_blue = '#7FB4D6'; yellow = '#E3BC4A'; lime = '#8DB840'; pink = '#E09AAE'; gray = '#6E7276'
  light_gray = '#A9ABA6'; cyan = '#3E9A9C'; purple = '#8650A8'; blue = '#4A5FB4'; brown = '#9A6A44'; green = '#66803A'; red = '#B0392F'; black = '#0C0B0E' }
function Drawn($kind, $x, $y) {
  if ($plain) { return $false }
  $ex = [Math]::Min($x, 15 - $x); $ey = [Math]::Min($y, 15 - $y); $dx = 7 - $ex; $dy = 7 - $ey
  if ($kind -in '_frame', '_ends') { if ($y -eq 13 -or ($y -eq 2 -and $x % 4 -in 1, 2)) { return $true } }
  elseif ($ex -eq 1 -and $ey -eq 1) { return $true }
  if ($kind -notin '_frame', '_sides' -and $ex -eq 1 -and $dy -eq 0) { return $true }
  if ($kind -notin '_frame', '_ends' -and $ey -eq 1 -and $dx -eq 0) { return $true }
  return ($dx + $dy) -in 0, 4
}
$all = @{}
foreach ($name in $paints.Keys) {
  $p = [System.Drawing.ColorTranslator]::FromHtml($paints[$name]); $plain = $name -eq 'plain'; $id = if ($plain) { 'log_wall' } elseif ($name) { "painted_logs_$name" } else { 'painted_logs' }
  foreach ($kind in '', '_sides', '_ends', '_frame', '_corners') {
    $out = New-Object System.Drawing.Bitmap 16, 16
    for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
      $c = $bark.GetPixel($y, $x); $k = $round[$y % 8]
      $ex = [Math]::Min($x, 15 - $x); $row = $y % 8
      if ($kind -in '_frame', '_ends' -and $y -in 0, 1, 14, 15) {
        $c = $plank.GetPixel($x, 1 + $y % 2); $k = @{ 0 = 1.42; 1 = 1.12; 14 = 1.3; 15 = 0.72 }[$y]
      }
      elseif ($kind -in '_frame', '_sides' -and $ex -le 4) {
        $rim = $ex -in 0, 3 -or $row -in 0, 6
        if ($ex -eq 4 -or $row -eq 7 -or ($ex -in 0, 3 -and $row -in 0, 6)) { $k = 0.38 }
        elseif ($rim) { $k = 1.25 }
        else { $c = $cut.GetPixel(4 + $ex, 4 + $row); $k = if ($row -eq 3) { 0.82 } else { 1.12 } }
      }
      elseif (Drawn $kind $x $y) { $c = $p; $k = 0.9 + ($bark.GetPixel($y, $x).R % 24) / 160 }
      $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int][Math]::Min(255, $c.R * $k), [int][Math]::Min(255, $c.G * $k), [int][Math]::Min(255, $c.B * $k)))
    } }
    $out.Save("$dir\$id$kind.png"); $all["$name$kind"] = $out
  }
}
if ($sheet) {
  $b = New-Object System.Drawing.Bitmap 960, 480; $g = [System.Drawing.Graphics]::FromImage($b); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'
  function Put($name, $across, $along) {
    foreach ($qx in 0, 1) { foreach ($qy in 0, 1) {
      $h = if ($qx) { $across -lt 2 } else { $across -gt 0 }; $v = if ($along -lt 0) { $false } elseif ($qy) { $along -lt 1 } else { $along -gt 0 }
      $kind = if ($h -and $v) { '' } elseif ($h) { '_ends' } elseif ($v) { '_sides' } else { '_frame' }
      $row = if ($along -lt 0) { 0 } else { $along + 1 }
      $g.DrawImage($all["$name$kind"], (New-Object System.Drawing.Rectangle (($script:left + $across * 160 + $qx * 80), ($row * 160 + $qy * 80), 80, 80)), ($qx * 8), ($qy * 8), 8, 8, 'Pixel')
    } }
  }
  $script:left = 0; foreach ($i in 0, 1, 2) { Put '' $i (-1); Put '' $i 0; Put '' $i 1 }
  $script:left = 480; foreach ($i in 0, 1, 2) { Put 'red' $i (-1); Put 'plain' $i 0; Put 'light_blue' $i 1 }
  $b.Save($sheet)
}
