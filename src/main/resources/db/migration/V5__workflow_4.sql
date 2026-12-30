ALTER TABLE shifts ADD COLUMN status VARCHAR(20) DEFAULT 'PLANNED' NOT NULL;
ALTER TABLE shifts ADD COLUMN note VARCHAR(1000);
CREATE TABLE work_logs (
 id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 shift_worker_id BIGINT NOT NULL REFERENCES shift_workers(id),
 started_at TIMESTAMP NOT NULL, ended_at TIMESTAMP,
 kind VARCHAR(16) NOT NULL,
 CHECK(ended_at IS NULL OR ended_at > started_at)
);
CREATE INDEX log_assignment ON work_logs(shift_worker_id);
