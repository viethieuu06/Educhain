-- BR07: thu hoi bat buoc co ly do va so quyet dinh thu hoi
ALTER TABLE revocation_requests ADD COLUMN decision_no VARCHAR(50) NOT NULL DEFAULT '';
