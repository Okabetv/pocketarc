param([string]$out, [string]$list)
Add-Type -AssemblyName System.Drawing
$dir = '%USERPROFILE%\AppData\Local\Temp\claude\s\286474635013\scratchpad\shots'
$fs = $list.Split(',')
$cols = 3; $w = 480; $h = 360
$rows = [math]::Ceiling($fs.Count / $cols)
$bmp = New-Object System.Drawing.Bitmap(($cols*$w), ($rows*$h))
$g = [System.Drawing.Graphics]::FromImage($bmp)
for ($i=0; $i -lt $fs.Count; $i++) {
  $im = [System.Drawing.Image]::FromFile((Join-Path $dir ($fs[$i] + '.png')))
  $src = New-Object System.Drawing.Rectangle(390, 0, 1440, 1080)
  if ($im.Width -lt 2000) { $src = New-Object System.Drawing.Rectangle(0,0,$im.Width,$im.Height) }
  $dst = New-Object System.Drawing.Rectangle((($i % $cols)*$w), ([math]::Floor($i/$cols)*$h), $w, $h)
  $g.DrawImage($im, $dst, $src, [System.Drawing.GraphicsUnit]::Pixel)
  $im.Dispose()
}
$bmp.Save((Join-Path $dir ($out + '.png')))
