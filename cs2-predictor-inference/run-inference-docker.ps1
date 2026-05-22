$ImageName = "cs2-predictor-inference"
$HubImage  = "sulimaivan/${ImageName}:latest"

# 1. Build
Write-Host "==> Building $ImageName ..." -ForegroundColor Cyan
docker build -t $ImageName "$PSScriptRoot"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

# 2. Tag + push
Write-Host "==> Pushing $HubImage ..." -ForegroundColor Cyan
docker tag "${ImageName}:latest" $HubImage
docker push $HubImage
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

# 3. Run (foreground — Ctrl+C to stop)
Write-Host "==> Starting $ImageName ..." -ForegroundColor Cyan
docker rm -f $ImageName 2>$null
docker run --name $ImageName --dns 8.8.8.8 $HubImage
