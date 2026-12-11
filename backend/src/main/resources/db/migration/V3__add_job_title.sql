ALTER TABLE employee ADD COLUMN job_title VARCHAR(100);

UPDATE employee SET job_title = 'Head of Engineering' WHERE employee_no = 'E001';
UPDATE employee SET job_title = 'Engineering Manager' WHERE employee_no = 'E002';
UPDATE employee SET job_title = 'Software Engineer'    WHERE employee_no = 'E003';
UPDATE employee SET job_title = 'QA Engineer'          WHERE employee_no = 'E004';
UPDATE employee SET job_title = 'UI/UX Designer'       WHERE employee_no = 'E005';
UPDATE employee SET job_title = 'Junior Developer'     WHERE employee_no = 'E006';