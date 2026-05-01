CREATE TABLE customers (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    email       VARCHAR(255) NOT NULL,
    phone       VARCHAR(50),
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE vehicles (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    vin         VARCHAR(17) NOT NULL UNIQUE,
    make        VARCHAR(100) NOT NULL,
    model       VARCHAR(100) NOT NULL,
    year        INT NOT NULL,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_vehicle_customer FOREIGN KEY (customer_id) REFERENCES customers(id)
);

CREATE TABLE dealerships (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(255) NOT NULL,
    address     TEXT,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE skills (
    id      BIGINT AUTO_INCREMENT PRIMARY KEY,
    name    VARCHAR(255) NOT NULL UNIQUE
);

CREATE TABLE service_types (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    name                VARCHAR(255) NOT NULL,
    duration_minutes    INT NOT NULL
);

CREATE TABLE service_type_skills (
    service_type_id BIGINT NOT NULL,
    skill_id        BIGINT NOT NULL,
    PRIMARY KEY (service_type_id, skill_id),
    FOREIGN KEY (service_type_id) REFERENCES service_types(id),
    FOREIGN KEY (skill_id) REFERENCES skills(id)
);

CREATE TABLE service_bays (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    dealership_id   BIGINT NOT NULL,
    name            VARCHAR(100) NOT NULL,
    FOREIGN KEY (dealership_id) REFERENCES dealerships(id)
);

CREATE TABLE technicians (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    dealership_id   BIGINT NOT NULL,
    name            VARCHAR(255) NOT NULL,
    FOREIGN KEY (dealership_id) REFERENCES dealerships(id)
);

CREATE TABLE technician_skills (
    technician_id   BIGINT NOT NULL,
    skill_id        BIGINT NOT NULL,
    PRIMARY KEY (technician_id, skill_id),
    FOREIGN KEY (technician_id) REFERENCES technicians(id),
    FOREIGN KEY (skill_id) REFERENCES skills(id)
);

CREATE TABLE appointments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id     BIGINT NOT NULL,
    vehicle_id      BIGINT NOT NULL,
    dealership_id   BIGINT NOT NULL,
    service_type_id BIGINT NOT NULL,
    bay_id          BIGINT NOT NULL,
    technician_id   BIGINT NOT NULL,
    start_time      DATETIME NOT NULL,
    end_time        DATETIME NOT NULL,
    status          VARCHAR(50) NOT NULL DEFAULT 'CONFIRMED',
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (customer_id)     REFERENCES customers(id),
    FOREIGN KEY (vehicle_id)      REFERENCES vehicles(id),
    FOREIGN KEY (dealership_id)   REFERENCES dealerships(id),
    FOREIGN KEY (service_type_id) REFERENCES service_types(id),
    FOREIGN KEY (bay_id)          REFERENCES service_bays(id),
    FOREIGN KEY (technician_id)   REFERENCES technicians(id)
);

CREATE TABLE bay_slots (
    bay_id          BIGINT NOT NULL,
    slot_date       DATE NOT NULL,
    slot_time       TIME NOT NULL,
    appointment_id  BIGINT NOT NULL,
    PRIMARY KEY (bay_id, slot_date, slot_time),
    FOREIGN KEY (bay_id)         REFERENCES service_bays(id),
    FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);

CREATE TABLE technician_slots (
    technician_id   BIGINT NOT NULL,
    slot_date       DATE NOT NULL,
    slot_time       TIME NOT NULL,
    appointment_id  BIGINT NOT NULL,
    PRIMARY KEY (technician_id, slot_date, slot_time),
    FOREIGN KEY (technician_id)  REFERENCES technicians(id),
    FOREIGN KEY (appointment_id) REFERENCES appointments(id)
);
