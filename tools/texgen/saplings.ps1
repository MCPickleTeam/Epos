param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures\block").Path
$round = "................", ".....##.........", "...######.##....", "..###########...", "..############..", ".#############..", ".##############.", "..#############.", "..############..", "...####t#####...", "....##.t.##.....", ".......tt.......", "......tt........", ".......t........", ".......t........", ".......t........"
$tall = "......##........", ".....####.......", "....######......", "....#######.....", "...########.....", "...#########....", "..##########....", "..##########....", "...#########....", "...####t###.....", "....##tt.##.....", ".......t........", ".......t........", ".......tt.......", ".......t........", ".......t........"
$cone = ".......#........", ".......##.......", "......###.......", "......####......", ".....####.......", "....#######.....", ".....######.....", "....########....", "...########.....", "..###########...", "...##########...", "..############..", ".#####.tt.####..", ".......t........", ".......t........", ".......t........"
$weeping = "................", ".....####.......", "...########.....", "..###########...", ".#############..", ".#############..", ".####t##t#####..", ".#.##.tt.##.##..", ".#.#..t...#.#...", ".#.#..t...#.#...", "...#..t...#.....", "...#..tt........", ".......t........", ".......t........", ".......t........", ".......t........"
$fan = "................", "...##....##.....", "..####..####....", ".##..####..##...", ".#...####...#...", "...########.....", "..####t####.....", ".##...t...##....", ".#....t....#....", "......tt........", ".......t........", ".......t........", ".......t........", "......tt........", "......t.........", "......t........."
$woods = [ordered]@{ beech = $tall; hornbeam = $round; linden = $round; maple = $round; mahogany = $tall; baobab = $round; olive = $round; willow = $weeping; palm = $fan; pine = $cone; fir = $cone; larch = $cone; cypress = $tall }
$mirrored = 'hornbeam', 'maple', 'olive', 'fir', 'cypress'
function Tones($name) {
  $b = New-Object System.Drawing.Bitmap "$dir\$name.png"; $all = @()
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $p = $b.GetPixel($x, $y); if ($p.A -gt 0) { $all += $p } } }
  $b.Dispose(); return @($all | Sort-Object { $_.GetBrightness() })
}
$n = 0
foreach ($wood in $woods.Keys) {
  $n++; $dice = New-Object System.Random ($n * 7919); $leaf = Tones "${wood}_leaves"; $bark = Tones "${wood}_log_side"; $rows = $woods[$wood]
  $b = New-Object System.Drawing.Bitmap 16, 16
  $at = { param($i, $j) if ($i -lt 0 -or $i -gt 15 -or $j -lt 0 -or $j -gt 15) { '.' } else { $rows[$j][$i] } }
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $cell = & $at $x $y
    if ($cell -eq '.') { continue }
    if ($cell -eq 't') { $rank = 0.3 + 0.4 * $dice.NextDouble(); $tones = $bark }
    else {
      $rim = (& $at $x ($y - 1)) -eq '.' -or (& $at ($x - 1) $y) -eq '.'; $under = (& $at $x ($y + 1)) -eq '.' -or (& $at ($x + 1) $y) -eq '.'
      if ($dice.NextDouble() -lt $(if ($rim -or $under) { 0.12 } else { 0.05 })) { continue }
      $rank = 0.42 + 0.3 * $dice.NextDouble() + $(if ($rim) { 0.2 } elseif ($under) { -0.32 } else { 0.0 }); $tones = $leaf
    }
    $to = if ($mirrored -contains $wood) { 15 - $x } else { $x }
    $b.SetPixel($to, $y, $tones[[int](($tones.Count - 1) * [Math]::Max(0.0, [Math]::Min(1.0, $rank)))])
  } }
  $b.Save("$dir\${wood}_sapling.png"); $b.Dispose()
}
if ($sheet) {
  $s = New-Object System.Drawing.Bitmap 1300, 620; $g = [System.Drawing.Graphics]::FromImage($s); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::FromArgb(139, 139, 139)); $n = 0
  foreach ($wood in $woods.Keys) { $i = [System.Drawing.Image]::FromFile("$dir\${wood}_sapling.png"); $g.DrawImage($i, [int]($n * 100 + 2), 4, 96, 96); $i.Dispose(); $n++ }
  $r = 0; foreach ($wood in 'beech', 'hornbeam', 'linden', 'maple') { $c = 0; foreach ($part in 'log_side', 'log_top', 'planks', 'leaves', 'beam', 'planks_door_top', 'planks_trapdoor') { $i = [System.Drawing.Image]::FromFile("$dir\${wood}_$part.png"); $g.DrawImage($i, [int]($c * 126 + 4), [int](110 + $r * 126), 120, 120); $i.Dispose(); $c++ }; $r++ }
  $s.Save($sheet)
}
