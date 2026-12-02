CREATE SCHEMA booking;
CREATE TABLE booking.course (
    id integer PRIMARY KEY,
    title varchar(80) NOT NULL
);
CREATE TABLE booking.reservation (
    course_id integer NOT NULL REFERENCES booking.course(id),
    student_no varchar(20) NOT NULL CHECK (student_no ~ '^[A-Za-z0-9]{3,20}$'),
    created_at timestamp DEFAULT CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (course_id, student_no)
);
INSERT INTO booking.course VALUES (1, 'Database Systems'), (2, 'Operating Systems');
GRANT USAGE ON SCHEMA booking TO course_app;
GRANT SELECT ON booking.course TO course_app;
GRANT SELECT, INSERT ON booking.reservation TO course_app;
