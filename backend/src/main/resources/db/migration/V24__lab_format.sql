ALTER TABLE labs ADD COLUMN format text NOT NULL DEFAULT 'chat' CHECK (format IN ('board', 'chat'));

UPDATE labs SET format = 'board' WHERE EXISTS (SELECT 1 FROM lab_events e WHERE e.lab_id = labs.id);
