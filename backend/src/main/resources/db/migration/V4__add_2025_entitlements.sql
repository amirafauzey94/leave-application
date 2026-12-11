INSERT INTO leave_entitlement (employee_id, leave_type_id, year, total_days, carried_forward_days)
SELECT e.id, t.id, 2025, t.default_days_per_year, 0
FROM employee e
         CROSS JOIN leave_type t
WHERE t.default_days_per_year IS NOT NULL
    ON CONFLICT (employee_id, leave_type_id, year) DO NOTHING;