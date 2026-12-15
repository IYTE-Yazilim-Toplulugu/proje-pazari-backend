-- The retry queue now covers users as well as projects.
ALTER TABLE pending_index RENAME COLUMN project_id TO entity_id;
ALTER TABLE pending_index ADD COLUMN entity_type VARCHAR(10) NOT NULL DEFAULT 'PROJECT';

DROP INDEX ux_pending_index_project_pending;
CREATE UNIQUE INDEX ux_pending_index_entity_pending
    ON pending_index (entity_type, entity_id)
    WHERE status = 'PENDING';
