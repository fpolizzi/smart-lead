-- Every lead type now has categories, not only SUPPORT. The old CHECK constraint has a generated name that
-- differs between databases, so the column is replaced instead of altering the constraint.
ALTER TABLE ticket ADD COLUMN category_new VARCHAR(255)
    CONSTRAINT ticket_category_values CHECK (category_new IN (
        'ENTERPRISE', 'TECHNICAL_EVALUATION', 'NEW_QUOTE', 'UPGRADE', 'CONTRACT', 'INTEGRATION', 'RESELLER',
        'CO_MARKETING', 'BUG', 'FAILURE', 'BILLING', 'ACCOUNT', 'COMPLIANCE', 'GENERAL', 'OTHER'));
UPDATE ticket SET category_new = category;
ALTER TABLE ticket DROP COLUMN category;
ALTER TABLE ticket RENAME COLUMN category_new TO category;
