-- PostgreSQL ONLY. Manual migration candidate; NOT automatically run by Spring.
-- Execute only on an isolated restored database first, after verifying a backup.
-- Use a schema-owner/migration account, NOT the application runtime role.
BEGIN;
LOCK TABLE student_groups, student_group_members IN ACCESS EXCLUSIVE MODE;

-- Fail instead of deleting or silently changing existing memberships.
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM student_group_members m
    JOIN student_groups g ON g.id = m.group_id
    GROUP BY g.term_id, m.user_id HAVING COUNT(*) > 1
  ) THEN
    RAISE EXCEPTION 'Duplicate same-term membership; resolve with the client before migration';
  END IF;
  IF EXISTS (
    SELECT 1 FROM student_group_members m
    LEFT JOIN student_groups g ON g.id = m.group_id
    WHERE g.id IS NULL OR g.term_id IS NULL OR m.user_id IS NULL
  ) THEN
    RAISE EXCEPTION 'Invalid group membership; migration stopped';
  END IF;
END $$;

ALTER TABLE student_group_members ADD COLUMN term_id bigint;
UPDATE student_group_members m SET term_id = g.term_id
FROM student_groups g WHERE g.id = m.group_id;
ALTER TABLE student_group_members ALTER COLUMN term_id SET NOT NULL;
ALTER TABLE student_groups ADD CONSTRAINT uq_group_id_term UNIQUE (id, term_id);
ALTER TABLE student_group_members ADD CONSTRAINT fk_member_group_term
  FOREIGN KEY (group_id, term_id) REFERENCES student_groups (id, term_id);
ALTER TABLE student_group_members ADD CONSTRAINT uq_member_term_user
  UNIQUE (term_id, user_id);

-- The existing Hibernate join table writes group_id and user_id only.
-- Derive term_id on every insert/update, including direct SQL writes.
CREATE FUNCTION populate_group_member_term() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  SELECT term_id INTO STRICT NEW.term_id FROM student_groups WHERE id = NEW.group_id;
  RETURN NEW;
END $$;
CREATE TRIGGER trg_group_member_term BEFORE INSERT OR UPDATE ON student_group_members
FOR EACH ROW EXECUTE FUNCTION populate_group_member_term();

COMMIT;
