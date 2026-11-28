-- Create schema
CREATE SCHEMA IF NOT EXISTS oms;

-- Orders table
CREATE TABLE IF NOT EXISTS oms.orders (
    id VARCHAR(255) PRIMARY KEY NOT NULL,
    order_id VARCHAR(255) UNIQUE,
    customer_id VARCHAR(255),
    order_date VARCHAR(255),
    payment_method VARCHAR(255),
    billing_address TEXT,
    shipping_address TEXT,
    state_code VARCHAR(10),
    customer_email VARCHAR(255),
    customer_phone VARCHAR(50),
    special_instructions TEXT,
    order_coupon_code VARCHAR(50),
    gift_message TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    revision TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Order items table
CREATE TABLE IF NOT EXISTS oms.order_items (
    id VARCHAR(255) PRIMARY KEY NOT NULL,
    order_id VARCHAR(255),
    product_id VARCHAR(255),
    product_name VARCHAR(255),
    product_quantity INTEGER,
    product_unit_price NUMERIC(12, 2),
    gst_rate NUMERIC(5, 2),
    product_category VARCHAR(255),
    product_weight_grams VARCHAR(100),
    product_warehouse_region VARCHAR(50),
    product_hsn_code VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT order_product_unique UNIQUE (order_id, product_id),
    CONSTRAINT fk_order_and_order_items FOREIGN KEY (order_id) REFERENCES oms.orders (order_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS oms.order_processing (
  id VARCHAR(255) PRIMARY KEY NOT NULL,
  order_id VARCHAR(255) NOT NULL UNIQUE,
  currency VARCHAR(20),
  order_stage VARCHAR(50),
  rejection_reason TEXT,
  validation_status VARCHAR(20),
  items_subtotal DECIMAL(10, 2),
  tax_type VARCHAR(20),
  cgst DECIMAL(10, 2),
  sgst DECIMAL(10, 2),
  igst DECIMAL(10, 2),
  tax_amount DECIMAL(10, 2),
  discount_amount DECIMAL(10, 2),
  shipping_cost DECIMAL(10, 2),
  total_amount DECIMAL(10, 2),
  coupon_applied VARCHAR(50),
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  last_updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_order_and_order_processing FOREIGN KEY (order_id) REFERENCES oms.orders (order_id) ON DELETE CASCADE
);
