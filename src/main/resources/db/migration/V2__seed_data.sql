-- Skills
INSERT INTO skills (name) VALUES ('General Service'), ('EV Certified'), ('Transmission');

-- Service Types
INSERT INTO service_types (name, duration_minutes) VALUES
    ('Oil Change', 60),
    ('Full Service', 180),
    ('EV Battery Check', 90),
    ('Transmission Repair', 120);

-- service_type_skills
INSERT INTO service_type_skills VALUES (1, 1);
INSERT INTO service_type_skills VALUES (2, 1);
INSERT INTO service_type_skills VALUES (3, 2);
INSERT INTO service_type_skills VALUES (4, 3);

-- Dealership
INSERT INTO dealerships (name, address) VALUES ('Keyloop Central', '123 Auto Street');

-- Service Bays
INSERT INTO service_bays (dealership_id, name) VALUES (1, 'Bay 1'), (1, 'Bay 2'), (1, 'Bay 3');

-- Technicians
INSERT INTO technicians (dealership_id, name) VALUES
    (1, 'Alice Smith'),
    (1, 'Bob Johnson'),
    (1, 'Carol White');

-- technician_skills
INSERT INTO technician_skills VALUES (1, 1), (1, 2);
INSERT INTO technician_skills VALUES (2, 1), (2, 3);
INSERT INTO technician_skills VALUES (3, 1);

-- Customer + Vehicle
INSERT INTO customers (name, email, phone) VALUES ('John Doe', 'john@example.com', '555-0100');
INSERT INTO vehicles (customer_id, vin, make, model, year)
    VALUES (1, '1HGBH41JXMN109186', 'Honda', 'Civic', 2020);
