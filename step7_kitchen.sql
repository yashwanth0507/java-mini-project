USE restaurant_db;

-- Adds a KITCHEN role and a kitchen login (the password is hashed automatically on first login)
ALTER TABLE users MODIFY role ENUM('ADMIN','CASHIER','KITCHEN') NOT NULL;

INSERT INTO users (username, password, role) VALUES ('kitchen', 'kitchen123', 'KITCHEN');
