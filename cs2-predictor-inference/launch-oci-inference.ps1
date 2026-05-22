# Retries launching the OCI Ampere A1 instance across all ADs until capacity is available.
# Run this and leave it — it will stop as soon as the instance is created.

$T          = "ocid1.tenancy.oc1..aaaaaaaa2uk4457oohkn362fs7irv3qqztbzldnbmy7tdihgtxwrl2ye7xeq"
$SubnetId   = "ocid1.subnet.oc1.eu-frankfurt-1.aaaaaaaayu7sf5wqvujs2i7jivjwvxmtnpbhjbcd5ogrcn7agqymzynk6zca"
$ImageId    = "ocid1.image.oc1.eu-frankfurt-1.aaaaaaaab2msc7qxe4auh5mhnfqx746egseojithkvoe7fnqqzau67u7qhba"
$SshKeyFile = "$env:USERPROFILE\.ssh\cs2_oci_inference.pub"
$ADs        = @(
    "bept:EU-FRANKFURT-1-AD-1",
    "bept:EU-FRANKFURT-1-AD-2",
    "bept:EU-FRANKFURT-1-AD-3"
)
$RetryDelaySec = 60   # wait between full AD sweeps

while ($true) {
    foreach ($AD in $ADs) {
        Write-Host "$(Get-Date -Format 'HH:mm:ss')  Trying $AD ..." -ForegroundColor Cyan
        $result = oci compute instance launch `
            --compartment-id $T `
            --availability-domain $AD `
            --shape "VM.Standard.A1.Flex" `
            --shape-config '{"ocpus":2,"memoryInGBs":12}' `
            --image-id $ImageId `
            --subnet-id $SubnetId `
            --assign-public-ip true `
            --display-name "cs2-predictor-inference" `
            --ssh-authorized-keys-file $SshKeyFile `
            --user-data-file "$PSScriptRoot\oci-cloud-init.sh" `
            --boot-volume-size-in-gbs 50 2>&1

        if ($result -match "ocid1.instance") {
            $instanceId = ($result | ConvertFrom-Json).data.id
            Write-Host "Instance launched: $instanceId" -ForegroundColor Green
            Write-Host "Waiting for RUNNING state..."
            oci compute instance get --instance-id $instanceId `
                --wait-for-state RUNNING | Out-Null
            $ip = oci compute instance list-vnics `
                --instance-id $instanceId `
                --query "data[0].`"public-ip`"" --raw-output 2>/dev/null
            Write-Host "Public IP: $ip" -ForegroundColor Green
            Write-Host "SSH: ssh -i $env:USERPROFILE\.ssh\cs2_oci_inference ubuntu@$ip"
            exit 0
        } else {
            $msg = if ($result -match '"message": "([^"]+)"') { $Matches[1] } else { "unknown error" }
            Write-Host "  Failed: $msg" -ForegroundColor Yellow
        }
    }
    Write-Host "All ADs full. Retrying in $RetryDelaySec s...`n" -ForegroundColor DarkYellow
    Start-Sleep -Seconds $RetryDelaySec
}
