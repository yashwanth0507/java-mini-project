CREATE DATABASE IF NOT EXISTS restaurant_db;
USE restaurant_db;

CREATE TABLE IF NOT EXISTS users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) UNIQUE NOT NULL,
    password VARCHAR(100) NOT NULL,
    role ENUM('ADMIN','CASHIER') NOT NULL
);

CREATE TABLE IF NOT EXISTS menu (
    item_id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL,
    price DECIMAL(8,2) NOT NULL
);

CREATE TABLE IF NOT EXISTS orders (
    order_id INT AUTO_INCREMENT PRIMARY KEY,
    table_no INT NOT NULL,
    order_date DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS order_items (
    id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    item_id INT NOT NULL,
    quantity INT NOT NULL,
    FOREIGN KEY (order_id) REFERENCES orders(order_id),
    FOREIGN KEY (item_id) REFERENCES menu(item_id)
);

CREATE TABLE IF NOT EXISTS bills (
    bill_id INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT NOT NULL,
    subtotal DECIMAL(10,2),
    tax DECIMAL(10,2),
    discount DECIMAL(10,2),
    total DECIMAL(10,2),
    FOREIGN KEY (order_id) REFERENCES orders(order_id)
);

-- Sample data (passwords are plain text for now; we will hash them later)
INSERT INTO users (username, password, role) VALUES
('admin', 'admin123', 'ADMIN'),
('cashier', 'cash123', 'CASHIER');

INSERT INTO menu (name, category, price) VALUES
('Masala Dosa', 'Breakfast', 60.00),
('Idli (2 pcs)', 'Breakfast', 40.00),
('Paneer Butter Masala', 'Main Course', 220.00),
('Veg Biryani', 'Main Course', 180.00),
('Butter Naan', 'Breads', 35.00),
('Gulab Jamun', 'Dessert', 50.00),
('Filter Coffee', 'Beverages', 30.00),
('Fresh Lime Soda', 'Beverages', 45.00);
