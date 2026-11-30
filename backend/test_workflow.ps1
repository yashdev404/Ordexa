$ErrorActionPreference = "Stop"

$ts = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
$poNumber = "PO-DEMO-$ts"
$grnRef = "GRN-$ts"

Write-Host "=== 1. Ingest Purchase Order ($poNumber) ==="
$orderBody = @{
    companyId = "00000000-0000-0000-0000-000000000001"
    factoryId = "00000000-0000-0000-0000-000000000010"
    customerId = "00000000-0000-0000-0000-000000000200"
    externalPoNumber = $poNumber
    orderDate = "2026-11-30"
    requestedDeliveryDate = "2026-12-05"
    priority = "High"
    supplierName = "Apex Automotive Ltd"
    shipToAddress = "Plot 12, Sector 18, Gurugram, HR"
    billToAddress = "Plot 12, Sector 18, Gurugram, HR"
    deliveryInstructions = "Deliver before 17:00 IST via gate 3"
    lineItems = @(
        @{
            productId = "00000000-0000-0000-0000-000000000300"
            sku = "SKU-BRK-001"
            description = "Brembo Brake Rotor Disc 320mm"
            uom = "PCS"
            quantity = 50
            unitPrice = 4200.00
        }
    )
} | ConvertTo-Json -Depth 5

$orderRes = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/orders/ingest" -Method Post -Body $orderBody -ContentType "application/json"
Write-Host "ORDER INGESTED: ID=$($orderRes.id), Status=$($orderRes.status), Total=$($orderRes.totalAmount)"

Write-Host "`n=== 2. Record GRN Inventory Receipt ($grnRef) ==="
$grnBody = @{
    warehouseId = "00000000-0000-0000-0000-000000000100"
    productId = "00000000-0000-0000-0000-000000000300"
    sku = "SKU-BRK-001"
    quantity = 200
    grnReference = $grnRef
    performedBy = "00000000-0000-0000-0000-000000001000"
    approvedBy = "00000000-0000-0000-0000-000000001000"
} | ConvertTo-Json

$invRes = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/inventory/grn" -Method Post -Body $grnBody -ContentType "application/json"
Write-Host "INVENTORY UPDATED: SKU=$($invRes.sku), PhysicalQty=$($invRes.physicalQty)"

Write-Host "`n=== 3. Assign Logistics Truck ==="
$truckBody = @{
    shipmentId = "00000000-0000-0000-0000-000000000500"
    truckId = "00000000-0000-0000-0000-000000000400"
} | ConvertTo-Json

$assignRes = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/dispatch/assign-truck" -Method Post -Body $truckBody -ContentType "application/json"
Write-Host "TRUCK ASSIGNED: Shipment=$($assignRes.shipmentNumber), Status=$($assignRes.status), TruckId=$($assignRes.truckId)"

Write-Host "`n=== 4. Approve & Dispatch Shipment ==="
$dispatchRes = Invoke-RestMethod -Uri "http://localhost:8080/api/v1/dispatch/shipments/00000000-0000-0000-0000-000000000500/approve" -Method Post -ContentType "application/json"
Write-Host "SHIPMENT DISPATCHED: Shipment=$($dispatchRes.shipmentNumber), Status=$($dispatchRes.status), ApprovedBy=$($dispatchRes.approvedBy)"

Write-Host "`n=== WORKFLOW COMPLETE & VERIFIED SUCCESSFULLY ==="
