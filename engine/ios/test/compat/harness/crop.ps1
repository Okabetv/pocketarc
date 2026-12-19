param([string]$in,[int]$x,[int]$y,[int]$w,[int]$h,[double]$s=1)
Add-Type -AssemblyName System.Drawing
$dir='%USERPROFILE%\AppData\Local\Temp\claude\s\286474635013\scratchpad\shots'
$i=[System.Drawing.Image]::FromFile("$dir\$in.png")
$b=New-Object System.Drawing.Bitmap([int]($w*$s),[int]($h*$s))
$g=[System.Drawing.Graphics]::FromImage($b)
$g.DrawImage($i,(New-Object System.Drawing.Rectangle(0,0,[int]($w*$s),[int]($h*$s))),(New-Object System.Drawing.Rectangle($x,$y,$w,$h)),[System.Drawing.GraphicsUnit]::Pixel)
$b.Save("$dir\crop.png")
