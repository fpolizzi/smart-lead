-- Reverses V4__lead_categories.sql. Categories of non-support leads are lost.
UPDATE ticket SET category = NULL WHERE lead_type <> 'SUPPORT';
ALTER TABLE ticket DROP CONSTRAINT ticket_category_values;
ALTER TABLE ticket ADD CONSTRAINT ticket_category_check
    CHECK (category IN ('BUG', 'FAILURE', 'BILLING', 'ACCOUNT', 'OTHER'));
