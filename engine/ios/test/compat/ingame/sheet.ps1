param([string]$g,[string]$suf='_0',[int]$n=80,[int]$w=200,[int]$h=150)
Add-Type -AssemblyName System.Drawing
$base="%USERPROFILE%\rdx-check\qa\out\$g"
New-Item -ItemType Directory -Force "$base\fogli" | Out-Null
$fs=@(Get-ChildItem "$base\shots" -Filter "*$suf.png" | Sort-Object Name)
$font=New-Object System.Drawing.Font('Consolas',8)
for($k=0;$k -lt $fs.Count;$k+=$n){
 $m=[Math]::Min($n,$fs.Count-$k); $rows=[Math]::Ceiling($m/10)
 $b=New-Object System.Drawing.Bitmap ([int]($w*10)),([int](($h+12)*$rows)); $gr=[System.Drawing.Graphics]::FromImage($b); $gr.Clear([System.Drawing.Color]::Purple)
 for($i=0;$i -lt $m;$i++){ $im=[System.Drawing.Image]::FromFile($fs[$k+$i].FullName); $x=($i%10)*$w; $y=[Math]::Floor($i/10)*($h+12)
  $gr.DrawImage($im,[int]$x,[int]($y+12),($w-2),$h); $gr.DrawString($fs[$k+$i].BaseName,$font,[System.Drawing.Brushes]::Yellow,[single]$x,[single]$y); $im.Dispose() }
 $b.Save(("$base\fogli\{0}_{1:d2}.png" -f $suf.Trim('_'),[int]($k/$n))); $gr.Dispose(); $b.Dispose() }
$fs.Count
