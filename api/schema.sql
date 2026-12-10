CREATE SEQUENCE seq_users START WITH 1;
CREATE SEQUENCE seq_clients START WITH 1;
CREATE SEQUENCE seq_deliveries START WITH 1;
CREATE SEQUENCE seq_items START WITH 1;
CREATE SEQUENCE seq_messages START WITH 1;
CREATE SEQUENCE seq_alerts START WITH 1;

CREATE TABLE users (
    user_id        NUMBER PRIMARY KEY,
    username       VARCHAR2(50)  NOT NULL,
    password_hash  VARCHAR2(255) NOT NULL,
    full_name      VARCHAR2(100) NOT NULL,
    email          VARCHAR2(100),
    phone          VARCHAR2(20),
    role           VARCHAR2(20)  NOT NULL,
    profile_photo  VARCHAR2(255),
    is_active      NUMBER(1)     DEFAULT 1 NOT NULL,
    created_at     DATE          DEFAULT SYSDATE NOT NULL,
    CONSTRAINT ck_users_role CHECK (role IN ('CONTROLLER', 'DELIVERER')),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE clients (
    client_id   NUMBER PRIMARY KEY,
    full_name   VARCHAR2(100) NOT NULL,
    phone       VARCHAR2(20),
    address     VARCHAR2(255),
    city        VARCHAR2(100),
    created_at  DATE DEFAULT SYSDATE NOT NULL
);

CREATE TABLE deliveries (
    delivery_id       NUMBER PRIMARY KEY,
    order_number      VARCHAR2(50) NOT NULL,
    client_id         NUMBER NOT NULL,
    deliverer_id      NUMBER NOT NULL,
    status            VARCHAR2(20) DEFAULT 'PENDING' NOT NULL,
    amount            NUMBER(10,2),
    payment_method    VARCHAR2(20),
    nb_articles       NUMBER(5) DEFAULT 1,
    delivery_address  VARCHAR2(255),
    delivery_city     VARCHAR2(100),
    latitude          NUMBER(10,7),
    longitude         NUMBER(10,7),
    stop_order        NUMBER(5) DEFAULT 0,
    scheduled_date    DATE DEFAULT TRUNC(SYSDATE) NOT NULL,
    failure_reason    VARCHAR2(500),
    delivered_at      DATE,
    failed_at         DATE,
    updated_at        DATE DEFAULT SYSDATE,
    created_at        DATE DEFAULT SYSDATE NOT NULL,
    CONSTRAINT ck_deliveries_status CHECK (status IN ('PENDING', 'DELIVERED', 'FAILED')),
    CONSTRAINT ck_deliveries_pay CHECK (payment_method IN ('CASH', 'CARD', 'PREPAID')),
    CONSTRAINT uq_deliveries_order UNIQUE (order_number),
    CONSTRAINT fk_deliveries_client FOREIGN KEY (client_id) REFERENCES clients (client_id),
    CONSTRAINT fk_deliveries_deliverer FOREIGN KEY (deliverer_id) REFERENCES users (user_id)
);

CREATE TABLE order_items (
    item_id      NUMBER PRIMARY KEY,
    delivery_id  NUMBER NOT NULL,
    label        VARCHAR2(200) NOT NULL,
    reference    VARCHAR2(100),
    quantity     NUMBER(5) DEFAULT 1,
    unit_price   NUMBER(10,2),
    CONSTRAINT fk_items_delivery FOREIGN KEY (delivery_id) REFERENCES deliveries (delivery_id)
);

CREATE TABLE messages (
    message_id   NUMBER PRIMARY KEY,
    sender_id    NUMBER NOT NULL,
    receiver_id  NUMBER NOT NULL,
    content      VARCHAR2(2000) NOT NULL,
    is_read      NUMBER(1) DEFAULT 0 NOT NULL,
    sent_at      DATE DEFAULT SYSDATE NOT NULL,
    CONSTRAINT fk_msg_sender FOREIGN KEY (sender_id) REFERENCES users (user_id),
    CONSTRAINT fk_msg_receiver FOREIGN KEY (receiver_id) REFERENCES users (user_id)
);

CREATE TABLE emergency_alerts (
    alert_id       NUMBER PRIMARY KEY,
    deliverer_id   NUMBER NOT NULL,
    delivery_id    NUMBER,
    alert_type     VARCHAR2(50) NOT NULL,
    description    VARCHAR2(1000),
    location_name  VARCHAR2(255),
    latitude       NUMBER(10,7),
    longitude      NUMBER(10,7),
    is_resolved    NUMBER(1) DEFAULT 0 NOT NULL,
    resolved_at    DATE,
    sent_at        DATE DEFAULT SYSDATE NOT NULL,
    CONSTRAINT fk_alert_deliverer FOREIGN KEY (deliverer_id) REFERENCES users (user_id),
    CONSTRAINT fk_alert_delivery FOREIGN KEY (delivery_id) REFERENCES deliveries (delivery_id)
);

CREATE OR REPLACE VIEW v_active_deliveries_today AS
SELECT d.delivery_id, d.order_number, d.status, d.amount, d.payment_method,
       d.nb_articles, d.scheduled_date, d.stop_order, d.delivery_address,
       d.delivery_city, d.latitude, d.longitude, d.failure_reason, d.failed_at,
       d.delivered_at, c.full_name AS client_name, c.phone AS client_phone,
       u.full_name AS deliverer_name, u.user_id AS deliverer_id
FROM deliveries d
JOIN clients c ON c.client_id = d.client_id
JOIN users u ON u.user_id = d.deliverer_id
WHERE d.scheduled_date = TRUNC(SYSDATE)
  AND d.status IN ('PENDING', 'FAILED');

CREATE OR REPLACE VIEW v_driver_tour AS
SELECT d.delivery_id, d.order_number, d.status, d.stop_order, d.amount,
       d.payment_method, d.nb_articles, d.delivery_address, d.delivery_city,
       d.latitude, d.longitude, d.deliverer_id,
       c.full_name AS client_name, c.phone AS client_phone
FROM deliveries d
JOIN clients c ON c.client_id = d.client_id
WHERE d.scheduled_date = TRUNC(SYSDATE);

CREATE OR REPLACE TRIGGER trg_users_id BEFORE INSERT ON users FOR EACH ROW
BEGIN
    IF :NEW.user_id IS NULL THEN :NEW.user_id := seq_users.NEXTVAL; END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_clients_id BEFORE INSERT ON clients FOR EACH ROW
BEGIN
    IF :NEW.client_id IS NULL THEN :NEW.client_id := seq_clients.NEXTVAL; END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_deliveries_id BEFORE INSERT ON deliveries FOR EACH ROW
BEGIN
    IF :NEW.delivery_id IS NULL THEN :NEW.delivery_id := seq_deliveries.NEXTVAL; END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_items_id BEFORE INSERT ON order_items FOR EACH ROW
BEGIN
    IF :NEW.item_id IS NULL THEN :NEW.item_id := seq_items.NEXTVAL; END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_messages_id BEFORE INSERT ON messages FOR EACH ROW
BEGIN
    IF :NEW.message_id IS NULL THEN :NEW.message_id := seq_messages.NEXTVAL; END IF;
END;
/

CREATE OR REPLACE TRIGGER trg_alerts_id BEFORE INSERT ON emergency_alerts FOR EACH ROW
BEGIN
    IF :NEW.alert_id IS NULL THEN :NEW.alert_id := seq_alerts.NEXTVAL; END IF;
END;
/
