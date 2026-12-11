-- V1: create core tables for the leave application

CREATE TABLE leave_type (
                            id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                            code                  VARCHAR(20)  NOT NULL UNIQUE,
                            name                  VARCHAR(50)  NOT NULL,
                            default_days_per_year NUMERIC(4,1),
                            CONSTRAINT chk_leave_type_days CHECK (default_days_per_year IS NULL OR default_days_per_year >= 0)
);

CREATE TABLE employee (
                          id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          employee_no   VARCHAR(20)  NOT NULL UNIQUE,
                          name          VARCHAR(100) NOT NULL,
                          email         VARCHAR(150) NOT NULL UNIQUE,
                          password_hash VARCHAR(100) NOT NULL,
                          role          VARCHAR(20)  NOT NULL,
                          manager_id    BIGINT REFERENCES employee (id),
                          active        BOOLEAN      NOT NULL DEFAULT TRUE,
                          CONSTRAINT chk_employee_role CHECK (role IN ('STAFF', 'MANAGER')),
                          CONSTRAINT chk_employee_not_own_manager CHECK (manager_id IS NULL OR manager_id <> id)
);

CREATE TABLE leave_entitlement (
                                   id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                   employee_id          BIGINT       NOT NULL REFERENCES employee (id),
                                   leave_type_id        BIGINT       NOT NULL REFERENCES leave_type (id),
                                   year                 INT          NOT NULL,
                                   total_days           NUMERIC(4,1) NOT NULL,
                                   carried_forward_days NUMERIC(4,1) NOT NULL DEFAULT 0,
                                   version              BIGINT       NOT NULL DEFAULT 0,
                                   CONSTRAINT uq_entitlement UNIQUE (employee_id, leave_type_id, year),
                                   CONSTRAINT chk_entitlement_total CHECK (total_days >= 0),
                                   CONSTRAINT chk_entitlement_carried CHECK (carried_forward_days >= 0)
);

CREATE TABLE leave_request (
                               id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                               employee_id   BIGINT       NOT NULL REFERENCES employee (id),
                               leave_type_id BIGINT       NOT NULL REFERENCES leave_type (id),
                               start_date    DATE         NOT NULL,
                               end_date      DATE         NOT NULL,
                               day_part      VARCHAR(10)  NOT NULL DEFAULT 'FULL',
                               days          NUMERIC(4,1) NOT NULL,
                               reason        VARCHAR(500) NOT NULL,
                               status        VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
                               decided_by    BIGINT REFERENCES employee (id),
                               decided_at    TIMESTAMP WITH TIME ZONE,
                               created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                               updated_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                               version       BIGINT       NOT NULL DEFAULT 0,
                               CONSTRAINT chk_request_dates CHECK (end_date >= start_date),
                               CONSTRAINT chk_request_days CHECK (days > 0),
                               CONSTRAINT chk_request_day_part CHECK (day_part IN ('FULL', 'AM', 'PM')),
                               CONSTRAINT chk_request_half_day CHECK (day_part = 'FULL' OR start_date = end_date),
                               CONSTRAINT chk_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);

CREATE INDEX idx_leave_request_employee ON leave_request (employee_id);
CREATE INDEX idx_leave_request_status ON leave_request (status);

CREATE TABLE public_holiday (
                                id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                holiday_date DATE         NOT NULL UNIQUE,
                                name         VARCHAR(100) NOT NULL
);