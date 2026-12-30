-- Keep the originally chosen day for monthly standing instructions. For
-- existing rows, the current due date is the only available anchor.
ALTER TABLE scheduled_payments ADD COLUMN monthly_day integer;
UPDATE scheduled_payments
SET monthly_day = EXTRACT(DAY FROM next_due_date)::integer;
ALTER TABLE scheduled_payments ALTER COLUMN monthly_day SET NOT NULL;
ALTER TABLE scheduled_payments ADD CONSTRAINT scheduled_payments_monthly_day_check
    CHECK (monthly_day BETWEEN 1 AND 31);
