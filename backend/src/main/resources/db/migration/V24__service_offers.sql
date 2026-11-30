CREATE TABLE service_offers (
    id BIGSERIAL PRIMARY KEY,
    service_id BIGINT NOT NULL UNIQUE REFERENCES supplier_services(id) ON DELETE CASCADE,
    offer_price NUMERIC(12, 2) NOT NULL,
    start_date DATE,
    end_date DATE,
    time_zone VARCHAR(100),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT service_offer_price_nonnegative CHECK (offer_price >= 0),
    CONSTRAINT service_offer_dates_ordered CHECK (start_date IS NULL OR end_date IS NULL OR start_date <= end_date)
);
