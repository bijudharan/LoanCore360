-- ============================================================
-- LoanCore360 — minimal seed data for local development.
--
-- HOW TO USE
--   1. Make sure product-service and loan-app-mngmt-service have started
--      at least once (Hibernate creates the tables on first boot).
--   2. Open MySQL Workbench → File → Run SQL Script → pick this file.
--
-- WHAT THIS DOES
--   - Wipes existing seed data (idempotent — safe to re-run).
--   - Creates 1 sample loan product with an interest rule + processing fee.
--   - Creates 1 sample customer.
--
-- TABLE/COLUMN NAMING NOTE
--   Spring's CamelCaseToUnderscoresNamingStrategy lowercased and snake_cased
--   the entity names: @Table(name="LoanProduct") → loan_product,
--   @Column(name="ProductID") → productid (consecutive caps collapse),
--   @Column(name="MinAmount") → min_amount, etc.
-- ============================================================


-- ────────────────────────────────────────────────────────────
-- product_db
-- ────────────────────────────────────────────────────────────
USE product_db;

-- Clean previous seed
DELETE FROM interest_rule WHERE productid IN (SELECT productid FROM loan_product WHERE name = 'Personal Loan — Demo');
DELETE FROM charge_rule   WHERE productid IN (SELECT productid FROM loan_product WHERE name = 'Personal Loan — Demo');
DELETE FROM loan_product  WHERE name = 'Personal Loan — Demo';

-- 1 active product
INSERT INTO loan_product
    (name,                    category,   min_amount, max_amount,  min_tenure, max_tenure, interest_method, status,   is_deleted)
VALUES
    ('Personal Loan — Demo',  'TermLoan', 50000.00,   1000000.00,  6,          60,         'Reducing',      'ACTIVE', 0);

SET @productId = LAST_INSERT_ID();

-- One interest rule (currently active = effective_to is NULL)
INSERT INTO interest_rule (productid, rate,  effective_from, effective_to, is_deleted)
VALUES                    (@productId, 12.50, CURDATE(),     NULL,         0);

-- One processing-fee charge rule
INSERT INTO charge_rule (productid, charge_type,  amount,  mode,      is_deleted)
VALUES                  (@productId, 'Processing', 1.00,    'Percent', 0);


-- ────────────────────────────────────────────────────────────
-- loan_app_mngmt_db (customers + applications)
-- ────────────────────────────────────────────────────────────
USE loan_app_mngmt_db;

-- Clean previous seed
DELETE FROM loan_document    WHERE application_id IN (SELECT application_id FROM loan_application WHERE remarks LIKE '%[seed]%');
DELETE FROM loan_application WHERE remarks LIKE '%[seed]%';
DELETE FROM customer         WHERE name LIKE 'Demo %';

-- 1 demo customer
-- NOTE: contact_info is UNIQUE. Change the email below if re-seeding.
INSERT INTO customer
    (name,           dob,          contact_info,        kyc_status, segment, customer_status, user_id)
VALUES
    ('Demo Customer','1990-01-15', 'demo@customer.com', 'VERIFIED', 'RETAIL','ACTIVE',         NULL);


-- ────────────────────────────────────────────────────────────
-- Verify
-- ────────────────────────────────────────────────────────────
SELECT '--- Products ---' AS info;
SELECT productid, name, category, status, min_amount, max_amount FROM product_db.loan_product WHERE is_deleted = 0;

SELECT '--- Interest rules ---' AS info;
SELECT ir.ruleid, lp.name, ir.rate, ir.effective_from FROM product_db.interest_rule ir
JOIN product_db.loan_product lp ON lp.productid = ir.productid WHERE ir.is_deleted = 0;

SELECT '--- Customers ---' AS info;
SELECT customer_id, name, kyc_status, segment, customer_status FROM loan_app_mngmt_db.customer;
