Add-Type -AssemblyName System.Drawing

$ErrorActionPreference = "Stop"

function New-Color {
    param(
        [string]$Hex,
        [int]$Alpha = 255
    )

    $clean = $Hex.TrimStart('#')
    $r = [Convert]::ToInt32($clean.Substring(0, 2), 16)
    $g = [Convert]::ToInt32($clean.Substring(2, 2), 16)
    $b = [Convert]::ToInt32($clean.Substring(4, 2), 16)
    return [System.Drawing.Color]::FromArgb($Alpha, $r, $g, $b)
}

function New-RoundedRectPath {
    param(
        [float]$X,
        [float]$Y,
        [float]$Width,
        [float]$Height,
        [float]$Radius
    )

    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $diameter = $Radius * 2

    $path.AddArc($X, $Y, $diameter, $diameter, 180, 90)
    $path.AddArc($X + $Width - $diameter, $Y, $diameter, $diameter, 270, 90)
    $path.AddArc($X + $Width - $diameter, $Y + $Height - $diameter, $diameter, $diameter, 0, 90)
    $path.AddArc($X, $Y + $Height - $diameter, $diameter, $diameter, 90, 90)
    $path.CloseFigure()
    return $path
}

function Set-GraphicsQuality {
    param([System.Drawing.Graphics]$Graphics)

    $Graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $Graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $Graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $Graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $Graphics.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit
}

function Fill-RoundedRect {
    param(
        [System.Drawing.Graphics]$Graphics,
        [System.Drawing.Brush]$Brush,
        [float]$X,
        [float]$Y,
        [float]$Width,
        [float]$Height,
        [float]$Radius
    )

    $path = New-RoundedRectPath -X $X -Y $Y -Width $Width -Height $Height -Radius $Radius
    $Graphics.FillPath($Brush, $path)
    $path.Dispose()
}

function Draw-RoundedRect {
    param(
        [System.Drawing.Graphics]$Graphics,
        [System.Drawing.Pen]$Pen,
        [float]$X,
        [float]$Y,
        [float]$Width,
        [float]$Height,
        [float]$Radius
    )

    $path = New-RoundedRectPath -X $X -Y $Y -Width $Width -Height $Height -Radius $Radius
    $Graphics.DrawPath($Pen, $path)
    $path.Dispose()
}

function Draw-StringBlock {
    param(
        [System.Drawing.Graphics]$Graphics,
        [string]$Text,
        [System.Drawing.Font]$Font,
        [System.Drawing.Brush]$Brush,
        [float]$X,
        [float]$Y,
        [float]$Width,
        [float]$Height,
        [string]$Align = "Near"
    )

    $format = New-Object System.Drawing.StringFormat
    $format.Alignment = [System.Drawing.StringAlignment]::$Align
    $format.LineAlignment = [System.Drawing.StringAlignment]::Near
    $Graphics.DrawString($Text, $Font, $Brush, [System.Drawing.RectangleF]::new($X, $Y, $Width, $Height), $format)
    $format.Dispose()
}

function Draw-GlowCircle {
    param(
        [System.Drawing.Graphics]$Graphics,
        [float]$CenterX,
        [float]$CenterY,
        [float]$Radius,
        [string]$Hex
    )

    foreach ($step in 0..5) {
        $alpha = [Math]::Max(10, 70 - ($step * 10))
        $scale = 1 + ($step * 0.22)
        $brush = New-Object System.Drawing.SolidBrush (New-Color -Hex $Hex -Alpha $alpha)
        $size = $Radius * 2 * $scale
        $offset = $size / 2
        $Graphics.FillEllipse($brush, $CenterX - $offset, $CenterY - $offset, $size, $size)
        $brush.Dispose()
    }
}

function Draw-PhoneMockup {
    param(
        [string]$ScreenshotPath,
        [string]$AccentHex,
        [string]$OutputPath,
        [int]$DeviceWidth = 640,
        [int]$DeviceHeight = 1380
    )

    $shadowMargin = 80
    $bmp = New-Object System.Drawing.Bitmap ($DeviceWidth + ($shadowMargin * 2)), ($DeviceHeight + ($shadowMargin * 2))
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    Set-GraphicsQuality -Graphics $g
    $g.Clear([System.Drawing.Color]::Transparent)

    $phoneX = $shadowMargin
    $phoneY = $shadowMargin
    $radius = 70

    foreach ($shadow in 0..5) {
        $alpha = [Math]::Max(10, 55 - ($shadow * 8))
        $shadowBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb($alpha, 0, 0, 0))
        $spread = 10 + ($shadow * 8)
        Fill-RoundedRect -Graphics $g -Brush $shadowBrush -X ($phoneX - ($spread / 2)) -Y ($phoneY + 14 + ($spread / 3)) -Width ($DeviceWidth + $spread) -Height ($DeviceHeight + $spread) -Radius ($radius + ($spread / 2))
        $shadowBrush.Dispose()
    }

    $outerBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "12131B")
    Fill-RoundedRect -Graphics $g -Brush $outerBrush -X $phoneX -Y $phoneY -Width $DeviceWidth -Height $DeviceHeight -Radius $radius
    $outerBrush.Dispose()

    $borderPen = New-Object System.Drawing.Pen (New-Color -Hex "2B2D3A"), 3
    Draw-RoundedRect -Graphics $g -Pen $borderPen -X $phoneX -Y $phoneY -Width $DeviceWidth -Height $DeviceHeight -Radius $radius
    $borderPen.Dispose()

    $innerPadding = 22
    $innerX = $phoneX + $innerPadding
    $innerY = $phoneY + $innerPadding
    $innerWidth = $DeviceWidth - ($innerPadding * 2)
    $innerHeight = $DeviceHeight - ($innerPadding * 2)

    $screenImage = [System.Drawing.Image]::FromFile($ScreenshotPath)
    try {
        $clipPath = New-RoundedRectPath -X $innerX -Y $innerY -Width $innerWidth -Height $innerHeight -Radius 50
        $state = $g.Save()
        $g.SetClip($clipPath)
        $g.DrawImage($screenImage, [System.Drawing.Rectangle]::new([int]$innerX, [int]$innerY, [int]$innerWidth, [int]$innerHeight))
        $g.Restore($state)
        $clipPath.Dispose()
    }
    finally {
        $screenImage.Dispose()
    }

    $speakerBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "5C5F70")
    Fill-RoundedRect -Graphics $g -Brush $speakerBrush -X ($phoneX + (($DeviceWidth - 110) / 2)) -Y ($phoneY + 20) -Width 110 -Height 12 -Radius 6
    $speakerBrush.Dispose()

    $accentPen = New-Object System.Drawing.Pen (New-Color -Hex $AccentHex -Alpha 90), 3
    Draw-RoundedRect -Graphics $g -Pen $accentPen -X ($innerX + 6) -Y ($innerY + 6) -Width ($innerWidth - 12) -Height ($innerHeight - 12) -Radius 44
    $accentPen.Dispose()

    $bmp.Save($OutputPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose()
    $bmp.Dispose()
}

function Save-StoreScreenshot {
    param(
        [hashtable]$Config,
        [string]$ProjectRoot
    )

    $outputDir = Join-Path $ProjectRoot "Playmarket\final-assets"
    $tempDir = Join-Path $outputDir "temp"
    New-Item -ItemType Directory -Path $outputDir -Force | Out-Null
    New-Item -ItemType Directory -Path $tempDir -Force | Out-Null

    $phoneTemp = Join-Path $tempDir "$($Config.slug)-phone.png"
    Draw-PhoneMockup -ScreenshotPath $Config.source -AccentHex $Config.accent -OutputPath $phoneTemp

    $canvas = New-Object System.Drawing.Bitmap 1080, 1920
    $g = [System.Drawing.Graphics]::FromImage($canvas)
    Set-GraphicsQuality -Graphics $g

    $backgroundBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        [System.Drawing.Rectangle]::new(0, 0, 1080, 1920),
        (New-Color -Hex "090A10"),
        (New-Color -Hex "111223"),
        60
    )
    $g.FillRectangle($backgroundBrush, 0, 0, 1080, 1920)
    $backgroundBrush.Dispose()

    Draw-GlowCircle -Graphics $g -CenterX 880 -CenterY 180 -Radius 160 -Hex $Config.accent
    Draw-GlowCircle -Graphics $g -CenterX 200 -CenterY 1500 -Radius 220 -Hex $Config.secondary

    $panelBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(45, 255, 255, 255))
    Fill-RoundedRect -Graphics $g -Brush $panelBrush -X 72 -Y 86 -Width 170 -Height 44 -Radius 22
    $panelBrush.Dispose()

    $badgeFont = New-Object System.Drawing.Font("Segoe UI Semibold", 16, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $titleFont = New-Object System.Drawing.Font("Segoe UI Semibold", 62, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $bodyFont = New-Object System.Drawing.Font("Segoe UI", 26, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $chipFont = New-Object System.Drawing.Font("Segoe UI Semibold", 18, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)

    $lightBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "F5F5F8")
    $mutedBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "B5B7C8")
    $accentBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex $Config.accent)

    Draw-StringBlock -Graphics $g -Text "PULCHI" -Font $badgeFont -Brush $lightBrush -X 88 -Y 96 -Width 140 -Height 28
    Draw-StringBlock -Graphics $g -Text $Config.title -Font $titleFont -Brush $lightBrush -X 72 -Y 170 -Width 760 -Height 220
    Draw-StringBlock -Graphics $g -Text $Config.subtitle -Font $bodyFont -Brush $mutedBrush -X 76 -Y 400 -Width 670 -Height 120

    $chipBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex $Config.accent -Alpha 38)
    Fill-RoundedRect -Graphics $g -Brush $chipBrush -X 76 -Y 540 -Width 250 -Height 54 -Radius 27
    $chipBrush.Dispose()
    Draw-StringBlock -Graphics $g -Text $Config.chip -Font $chipFont -Brush $accentBrush -X 96 -Y 554 -Width 210 -Height 26

    $phoneImage = [System.Drawing.Image]::FromFile($phoneTemp)
    try {
        $g.DrawImage($phoneImage, 170, 610, [int]($phoneImage.Width * 0.93), [int]($phoneImage.Height * 0.93))
    }
    finally {
        $phoneImage.Dispose()
    }

    $linePen = New-Object System.Drawing.Pen (New-Color -Hex "FFFFFF" -Alpha 18), 2
    $g.DrawLine($linePen, 820, 250, 980, 250)
    $g.DrawLine($linePen, 820, 280, 960, 280)
    $linePen.Dispose()

    $outPath = Join-Path $outputDir $Config.fileName
    $canvas.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)

    $accentBrush.Dispose()
    $lightBrush.Dispose()
    $mutedBrush.Dispose()
    $badgeFont.Dispose()
    $titleFont.Dispose()
    $bodyFont.Dispose()
    $chipFont.Dispose()
    $g.Dispose()
    $canvas.Dispose()
}

function Save-FeatureGraphic {
    param(
        [string]$ProjectRoot,
        [array]$Slides
    )

    $outputDir = Join-Path $ProjectRoot "Playmarket\final-assets"
    $tempDir = Join-Path $outputDir "temp"
    New-Item -ItemType Directory -Path $outputDir -Force | Out-Null
    New-Item -ItemType Directory -Path $tempDir -Force | Out-Null

    $phone1 = Join-Path $tempDir "feature-phone-1.png"
    $phone2 = Join-Path $tempDir "feature-phone-2.png"
    $phone3 = Join-Path $tempDir "feature-phone-3.png"
    Draw-PhoneMockup -ScreenshotPath $Slides[0].source -AccentHex $Slides[0].accent -OutputPath $phone1 -DeviceWidth 380 -DeviceHeight 820
    Draw-PhoneMockup -ScreenshotPath $Slides[1].source -AccentHex $Slides[1].accent -OutputPath $phone2 -DeviceWidth 340 -DeviceHeight 730
    Draw-PhoneMockup -ScreenshotPath $Slides[3].source -AccentHex $Slides[3].accent -OutputPath $phone3 -DeviceWidth 330 -DeviceHeight 710

    $canvas = New-Object System.Drawing.Bitmap 1024, 500
    $g = [System.Drawing.Graphics]::FromImage($canvas)
    Set-GraphicsQuality -Graphics $g

    $backgroundBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        [System.Drawing.Rectangle]::new(0, 0, 1024, 500),
        (New-Color -Hex "08090F"),
        (New-Color -Hex "13142A"),
        15
    )
    $g.FillRectangle($backgroundBrush, 0, 0, 1024, 500)
    $backgroundBrush.Dispose()

    Draw-GlowCircle -Graphics $g -CenterX 830 -CenterY 160 -Radius 120 -Hex "7C6FE0"
    Draw-GlowCircle -Graphics $g -CenterX 640 -CenterY 430 -Radius 90 -Hex "1D9E75"

    $logoBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(42, 255, 255, 255))
    Fill-RoundedRect -Graphics $g -Brush $logoBrush -X 48 -Y 38 -Width 130 -Height 36 -Radius 18
    $logoBrush.Dispose()

    $badgeFont = New-Object System.Drawing.Font("Segoe UI Semibold", 14, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $headlineFont = New-Object System.Drawing.Font("Segoe UI Semibold", 50, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $subFont = New-Object System.Drawing.Font("Segoe UI", 22, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)
    $pillFont = New-Object System.Drawing.Font("Segoe UI Semibold", 16, [System.Drawing.FontStyle]::Regular, [System.Drawing.GraphicsUnit]::Pixel)

    $lightBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "F5F5F8")
    $mutedBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "B5B7C8")
    $purpleBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "A78BFA")

    Draw-StringBlock -Graphics $g -Text "PULCHI" -Font $badgeFont -Brush $lightBrush -X 64 -Y 47 -Width 100 -Height 22
    Draw-StringBlock -Graphics $g -Text "Budget tracking,`nrefined." -Font $headlineFont -Brush $lightBrush -X 48 -Y 100 -Width 420 -Height 150
    Draw-StringBlock -Graphics $g -Text "A dark-first money app with fast entry, clear analytics, and elegant budget control." -Font $subFont -Brush $mutedBrush -X 52 -Y 252 -Width 410 -Height 100

    $pillBrush = New-Object System.Drawing.SolidBrush (New-Color -Hex "7C6FE0" -Alpha 44)
    Fill-RoundedRect -Graphics $g -Brush $pillBrush -X 52 -Y 372 -Width 200 -Height 40 -Radius 20
    $pillBrush.Dispose()
    Draw-StringBlock -Graphics $g -Text "Premium dark UI" -Font $pillFont -Brush $purpleBrush -X 74 -Y 381 -Width 160 -Height 20

    $images = @(
        @{ path = $phone2; x = 560; y = 120; angle = -12; scale = 0.78 },
        @{ path = $phone3; x = 760; y = 146; angle = 10; scale = 0.76 },
        @{ path = $phone1; x = 640; y = 70; angle = 0; scale = 0.88 }
    )

    foreach ($item in $images) {
        $img = [System.Drawing.Image]::FromFile($item.path)
        try {
            $g.TranslateTransform($item.x, $item.y)
            $g.RotateTransform($item.angle)
            $drawWidth = [int]($img.Width * $item.scale)
            $drawHeight = [int]($img.Height * $item.scale)
            $g.DrawImage($img, -($drawWidth / 2), -($drawHeight / 2), $drawWidth, $drawHeight)
            $g.ResetTransform()
        }
        finally {
            $img.Dispose()
        }
    }

    $outPath = Join-Path $outputDir "pulchi-feature-graphic.png"
    $canvas.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)

    $badgeFont.Dispose()
    $headlineFont.Dispose()
    $subFont.Dispose()
    $pillFont.Dispose()
    $lightBrush.Dispose()
    $mutedBrush.Dispose()
    $purpleBrush.Dispose()
    $g.Dispose()
    $canvas.Dispose()
}

$projectRoot = Split-Path -Parent $PSScriptRoot
$storeDir = Join-Path $projectRoot "Playmarket"

$slides = @(
    @{
        slug = "home"
        fileName = "pulchi-play-01-home.png"
        source = Join-Path $storeDir "photo_8_2026-05-25_01-52-38.jpg"
        title = "See your money clearly"
        subtitle = "Balance, recent activity, and budget context in one premium dark view."
        chip = "Daily financial snapshot"
        accent = "7C6FE0"
        secondary = "1D9E75"
    },
    @{
        slug = "analytics"
        fileName = "pulchi-play-02-analytics.png"
        source = Join-Path $storeDir "photo_7_2026-05-25_01-52-38.jpg"
        title = "Spot spending patterns"
        subtitle = "Category breakdowns and monthly trends designed for fast decisions."
        chip = "Insights that feel instant"
        accent = "EF9F27"
        secondary = "7C6FE0"
    },
    @{
        slug = "quick-add"
        fileName = "pulchi-play-03-quick-add.png"
        source = Join-Path $storeDir "photo_5_2026-05-25_01-52-38.jpg"
        title = "Add transactions fast"
        subtitle = "Minimal entry flow, smart categories, and a focused keypad."
        chip = "Quick capture"
        accent = "1D9E75"
        secondary = "7C6FE0"
    },
    @{
        slug = "goals"
        fileName = "pulchi-play-04-goals.png"
        source = Join-Path $storeDir "photo_4_2026-05-25_01-52-38.jpg"
        title = "Plan goals with calm"
        subtitle = "Savings, debt, and recurring plans in one clean dashboard."
        chip = "Stay future-ready"
        accent = "A78BFA"
        secondary = "E24B4A"
    },
    @{
        slug = "settings"
        fileName = "pulchi-play-05-settings.png"
        source = Join-Path $storeDir "photo_2_2026-05-25_01-52-38.jpg"
        title = "Shape the app around you"
        subtitle = "Tune theme, categories, and preferences without visual noise."
        chip = "Simple customization"
        accent = "8A7DFF"
        secondary = "1D9E75"
    },
    @{
        slug = "budgets"
        fileName = "pulchi-play-06-budgets.png"
        source = Join-Path $storeDir "photo_1_2026-05-25_01-52-38.jpg"
        title = "Control every category"
        subtitle = "Set budget limits and keep your spending boundaries visible."
        chip = "Budget-ready structure"
        accent = "EF9F27"
        secondary = "7C6FE0"
    }
)

foreach ($slide in $slides) {
    Save-StoreScreenshot -Config $slide -ProjectRoot $projectRoot
}

Save-FeatureGraphic -ProjectRoot $projectRoot -Slides $slides

Write-Host "Generated Play Store assets in $projectRoot\Playmarket\final-assets"
