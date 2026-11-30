-- Seed Operational Test & Demonstration Entities

-- 1. Map Neha Sharma (Factory Manager) to Factory A
INSERT INTO user_factory_roles (user_id, factory_id)
VALUES ('00000000-0000-0000-0000-000000001000', '00000000-0000-0000-0000-000000000010')
ON CONFLICT DO NOTHING;

-- 2. Customers
INSERT INTO customers (id, company_id, name, code, ship_to_address, bill_to_address)
VALUES
    ('00000000-0000-0000-0000-000000000200', '00000000-0000-0000-0000-000000000001', 'Apex Automotive Ltd', 'CUST-APEX', 'Plot 12, Sector 18, Gurugram, HR 122015', 'Plot 12, Sector 18, Gurugram, HR 122015'),
    ('00000000-0000-0000-0000-000000000201', '00000000-0000-0000-0000-000000000001', 'Delta Motors Corp', 'CUST-DELTA', 'Plot 45, Phase 2, Manesar, HR 122051', 'Plot 45, Phase 2, Manesar, HR 122051')
ON CONFLICT DO NOTHING;

-- 3. Products
INSERT INTO products (id, company_id, sku, name, uom, unit_price)
VALUES
    ('00000000-0000-0000-0000-000000000300', '00000000-0000-0000-0000-000000000001', 'SKU-BRK-001', 'Brembo Brake Rotor Disc 320mm', 'PCS', 4200.00),
    ('00000000-0000-0000-0000-000000000301', '00000000-0000-0000-0000-000000000001', 'SKU-CLT-002', 'Ceramic Clutch Plate Assembly', 'SET', 6800.00),
    ('00000000-0000-0000-0000-000000000302', '00000000-0000-0000-0000-000000000001', 'SKU-FLT-003', 'Heavy Duty Air Filter FilterMax', 'PCS', 950.00)
ON CONFLICT DO NOTHING;

-- 4. Initial Warehouse Stock Levels
INSERT INTO inventory_stock (id, warehouse_id, product_id, sku, physical_qty, reserved_qty, version)
VALUES
    ('00000000-0000-0000-0000-000000000350', '00000000-0000-0000-0000-000000000100', '00000000-0000-0000-0000-000000000300', 'SKU-BRK-001', 1500, 300, 0),
    ('00000000-0000-0000-0000-000000000351', '00000000-0000-0000-0000-000000000100', '00000000-0000-0000-0000-000000000301', 'SKU-CLT-002', 850, 150, 0),
    ('00000000-0000-0000-0000-000000000352', '00000000-0000-0000-0000-000000000100', '00000000-0000-0000-0000-000000000302', 'SKU-FLT-003', 2400, 200, 0)
ON CONFLICT DO NOTHING;

-- 5. Fleet Logistics Trucks
INSERT INTO trucks (id, factory_id, vehicle_number, driver_name, driver_phone, capacity_weight_kg, route_name, status)
VALUES
    ('00000000-0000-0000-0000-000000000400', '00000000-0000-0000-0000-000000000010', 'HR-55-AN-4821', 'Rajesh Kumar', '+91 98765 43210', 12000.00, 'Delhi NCR (Gurugram / Noida)', 'Available'),
    ('00000000-0000-0000-0000-000000000401', '00000000-0000-0000-0000-000000000010', 'PB-10-CZ-9102', 'Balwinder Singh', '+91 98123 45678', 16000.00, 'Punjab & Chandigarh Express', 'Available'),
    ('00000000-0000-0000-0000-000000000402', '00000000-0000-0000-0000-000000000010', 'UP-16-BT-7733', 'Virender Yadav', '+91 99887 76655', 10000.00, 'UP Industrial Corridor', 'Available')
ON CONFLICT DO NOTHING;

-- 6. Seed Shipment for Dispatch Demo
INSERT INTO shipments (id, factory_id, shipment_number, destination_city, status, total_units, loaded_units, created_by)
VALUES
    ('00000000-0000-0000-0000-000000000500', '00000000-0000-0000-0000-000000000010', 'SHP-2026-001', 'Delhi NCR', 'READY_FOR_ASSIGNMENT', 500, 500, '00000000-0000-0000-0000-000000001000')
ON CONFLICT DO NOTHING;
