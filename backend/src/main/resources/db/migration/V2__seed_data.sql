-- V2: demo seed data (2026 and 2027)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1) Leave types (UNPAID has no limit, so default_days_per_year is NULL)
INSERT INTO leave_type (code, name, default_days_per_year) VALUES
                                                               ('ANNUAL', 'Annual Leave', 14),
                                                               ('SICK',   'Sick Leave',   14),
                                                               ('UNPAID', 'Unpaid Leave', NULL);

-- 2) Employees (all demo accounts use the password: password123)
-- Level 1: senior manager (no manager)
INSERT INTO employee (employee_no, name, email, password_hash, role, manager_id) VALUES
    ('E001', 'Aisyah Rahman', 'aisyah.rahman@company.com',
     crypt('password123', gen_salt('bf', 10)), 'MANAGER', NULL);

-- Level 2: manager, reports to the senior manager
INSERT INTO employee (employee_no, name, email, password_hash, role, manager_id) VALUES
    ('E002', 'Hafiz Ismail', 'hafiz.ismail@company.com',
     crypt('password123', gen_salt('bf', 10)), 'MANAGER',
     (SELECT id FROM employee WHERE employee_no = 'E001'));

-- Level 3: staff, report to the manager
INSERT INTO employee (employee_no, name, email, password_hash, role, manager_id) VALUES
                                                                                     ('E003', 'Nurul Huda', 'nurul.huda@company.com',
                                                                                      crypt('password123', gen_salt('bf', 10)), 'STAFF',
                                                                                      (SELECT id FROM employee WHERE employee_no = 'E002')),
                                                                                     ('E004', 'Daniel Tan', 'daniel.tan@company.com',
                                                                                      crypt('password123', gen_salt('bf', 10)), 'STAFF',
                                                                                      (SELECT id FROM employee WHERE employee_no = 'E002')),
                                                                                     ('E005', 'Priya Nair', 'priya.nair@company.com',
                                                                                      crypt('password123', gen_salt('bf', 10)), 'STAFF',
                                                                                      (SELECT id FROM employee WHERE employee_no = 'E002')),
                                                                                     ('E006', 'Faiz Hassan', 'faiz.hassan@company.com',
                                                                                      crypt('password123', gen_salt('bf', 10)), 'STAFF',
                                                                                      (SELECT id FROM employee WHERE employee_no = 'E002'));

-- 3) Entitlements: Annual and Sick for 2026 and 2027, for everyone
INSERT INTO leave_entitlement (employee_id, leave_type_id, year, total_days)
SELECT e.id, lt.id, y.year, lt.default_days_per_year
FROM employee e
         CROSS JOIN leave_type lt
         CROSS JOIN (VALUES (2026), (2027)) AS y(year)
WHERE lt.code IN ('ANNUAL', 'SICK');

-- Carry-forward demo (2027 Annual): up to 5 days, unused days from 2026
UPDATE leave_entitlement le
SET carried_forward_days = v.cf
    FROM employee e, leave_type lt,
     (VALUES ('E003', 5.0), ('E004', 4.0)) AS v(emp_no, cf)
WHERE le.employee_id = e.id
  AND e.employee_no = v.emp_no
  AND le.leave_type_id = lt.id
  AND lt.code = 'ANNUAL'
  AND le.year = 2027;

-- 4) Public holidays (federal / KL / Selangor).
INSERT INTO public_holiday (holiday_date, name) VALUES
                                                    -- 2026
                                                    (DATE '2026-01-01', 'New Year''s Day'),
                                                    (DATE '2026-02-01', 'Thaipusam / Federal Territory Day'),
                                                    (DATE '2026-02-02', 'Thaipusam Holiday'),
                                                    (DATE '2026-02-03', 'Federal Territory Day Holiday (KL)'),
                                                    (DATE '2026-02-17', 'Chinese New Year'),
                                                    (DATE '2026-02-18', 'Chinese New Year (second day)'),
                                                    (DATE '2026-03-07', 'Nuzul Al-Quran'),
                                                    (DATE '2026-03-21', 'Hari Raya Aidilfitri'),
                                                    (DATE '2026-03-22', 'Hari Raya Aidilfitri (second day)'),
                                                    (DATE '2026-03-23', 'Hari Raya Aidilfitri Holiday'),
                                                    (DATE '2026-05-01', 'Labour Day'),
                                                    (DATE '2026-05-27', 'Hari Raya Haji'),
                                                    (DATE '2026-05-31', 'Wesak Day'),
                                                    (DATE '2026-06-01', 'Agong''s Birthday / Wesak Day Holiday'),
                                                    (DATE '2026-06-17', 'Awal Muharram'),
                                                    (DATE '2026-08-25', 'Prophet Muhammad''s Birthday'),
                                                    (DATE '2026-08-31', 'Merdeka Day'),
                                                    (DATE '2026-09-16', 'Malaysia Day'),
                                                    (DATE '2026-11-08', 'Deepavali'),
                                                    (DATE '2026-11-09', 'Deepavali Holiday'),
                                                    (DATE '2026-12-11', 'Sultan of Selangor''s Birthday'),
                                                    (DATE '2026-12-25', 'Christmas Day'),
                                                    -- 2027
                                                    (DATE '2027-01-01', 'New Year''s Day'),
                                                    (DATE '2027-01-22', 'Thaipusam'),
                                                    (DATE '2027-02-01', 'Federal Territory Day (KL)'),
                                                    (DATE '2027-02-06', 'Chinese New Year'),
                                                    (DATE '2027-02-07', 'Chinese New Year (second day)'),
                                                    (DATE '2027-02-08', 'Chinese New Year Holiday'),
                                                    (DATE '2027-02-24', 'Nuzul Al-Quran'),
                                                    (DATE '2027-03-10', 'Hari Raya Aidilfitri'),
                                                    (DATE '2027-03-11', 'Hari Raya Aidilfitri (second day)'),
                                                    (DATE '2027-05-01', 'Labour Day'),
                                                    (DATE '2027-05-17', 'Hari Raya Haji'),
                                                    (DATE '2027-05-20', 'Wesak Day'),
                                                    (DATE '2027-06-06', 'Awal Muharram'),
                                                    (DATE '2027-06-07', 'Agong''s Birthday'),
                                                    (DATE '2027-06-08', 'Awal Muharram Holiday'),
                                                    (DATE '2027-08-15', 'Prophet Muhammad''s Birthday'),
                                                    (DATE '2027-08-16', 'Prophet Muhammad''s Birthday Holiday'),
                                                    (DATE '2027-08-31', 'Merdeka Day'),
                                                    (DATE '2027-09-16', 'Malaysia Day'),
                                                    (DATE '2027-10-28', 'Deepavali'),
                                                    (DATE '2027-12-11', 'Sultan of Selangor''s Birthday'),
                                                    (DATE '2027-12-25', 'Christmas Day');

-- 5) Sample leave requests (days = working days, holidays excluded)
INSERT INTO leave_request
(employee_id, leave_type_id, start_date, end_date, day_part, days, reason, status, decided_by, decided_at)
SELECT e.id, lt.id, v.start_date, v.end_date, v.day_part, v.days, v.reason, v.status, d.id, v.decided_at
FROM (VALUES
          -- 2026 history (explains the carry-forward amounts)
          ('E003', 'ANNUAL', DATE '2026-03-02', DATE '2026-03-06', 'FULL', 5.0, 'Family holiday',
           'APPROVED', 'E002', TIMESTAMPTZ '2026-02-10 10:00:00+08'),
          ('E003', 'ANNUAL', DATE '2026-08-10', DATE '2026-08-13', 'FULL', 4.0, 'Short break',
           'APPROVED', 'E002', TIMESTAMPTZ '2026-07-20 10:00:00+08'),
          ('E004', 'ANNUAL', DATE '2026-05-04', DATE '2026-05-08', 'FULL', 5.0, 'Travel',
           'APPROVED', 'E002', TIMESTAMPTZ '2026-04-15 10:00:00+08'),
          -- Spans two years: 28 Dec 2026 to 4 Jan 2027 (1 Jan is a holiday), deducted from 2026
          ('E004', 'ANNUAL', DATE '2026-12-28', DATE '2027-01-04', 'FULL', 5.0, 'Year-end holiday',
           'APPROVED', 'E002', TIMESTAMPTZ '2026-12-01 10:00:00+08'),
          -- Staff requests in various statuses
          ('E003', 'ANNUAL', DATE '2027-02-08', DATE '2027-02-12', 'FULL', 4.0, 'Family trip',
           'PENDING', NULL, NULL),
          ('E003', 'SICK', DATE '2027-01-18', DATE '2027-01-19', 'FULL', 2.0, 'Medical procedure',
           'APPROVED', 'E002', TIMESTAMPTZ '2026-12-07 10:00:00+08'),
          ('E005', 'ANNUAL', DATE '2027-04-14', DATE '2027-04-14', 'AM', 0.5, 'Personal errand',
           'PENDING', NULL, NULL),
          ('E005', 'ANNUAL', DATE '2027-05-10', DATE '2027-05-12', 'FULL', 3.0, 'Short break',
           'REJECTED', 'E002', TIMESTAMPTZ '2026-12-05 09:30:00+08'),
          ('E006', 'ANNUAL', DATE '2027-06-14', DATE '2027-06-16', 'FULL', 3.0, 'Personal matters',
           'CANCELLED', NULL, NULL),
          ('E006', 'UNPAID', DATE '2027-07-05', DATE '2027-07-09', 'FULL', 5.0, 'Extended family event',
           'PENDING', NULL, NULL),
          -- Manager requests (approved by the senior manager)
          ('E002', 'ANNUAL', DATE '2027-03-22', DATE '2027-03-23', 'FULL', 2.0, 'Personal matters',
           'APPROVED', 'E001', TIMESTAMPTZ '2026-12-03 14:00:00+08'),
          ('E002', 'ANNUAL', DATE '2027-08-02', DATE '2027-08-06', 'FULL', 5.0, 'Family holiday',
           'PENDING', NULL, NULL),
          -- Senior manager has no approver: auto-approved
          ('E001', 'ANNUAL', DATE '2027-09-20', DATE '2027-09-22', 'FULL', 3.0, 'Break',
           'APPROVED', 'E001', TIMESTAMPTZ '2026-12-07 11:00:00+08')
     ) AS v(emp_no, type_code, start_date, end_date, day_part, days, reason, status, decider_no, decided_at)
         JOIN employee e    ON e.employee_no = v.emp_no
         JOIN leave_type lt ON lt.code = v.type_code
         LEFT JOIN employee d ON d.employee_no = v.decider_no;