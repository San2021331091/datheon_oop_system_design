-- Card activation lifecycle: newly issued cards start INACTIVE and must be
-- activated before use. Widen the V2 status check constraint (V2 untouched).
ALTER TABLE bank_cards DROP CONSTRAINT IF EXISTS bank_cards_status_check;
ALTER TABLE bank_cards ADD CONSTRAINT bank_cards_status_check
    CHECK (status IN ('INACTIVE', 'ACTIVE', 'FROZEN', 'BLOCKED'));
