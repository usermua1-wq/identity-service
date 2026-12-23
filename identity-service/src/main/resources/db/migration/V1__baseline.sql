-- Schema as of 2026-12-23, when Flyway took over from Hibernate's ddl-auto.
-- A database that already has tables is marked as version 1 and does not run this file; an empty one does.
-- Never edit a migration that has run anywhere: add a new V<n>__<name>.sql instead.
SET FOREIGN_KEY_CHECKS = 0;

CREATE TABLE `absence_notices` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `created_by` varchar(255) NOT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `status` enum('ACTIVE','CANCELLED') NOT NULL,
  `makeup_session_id` varchar(255) DEFAULT NULL,
  `session_id` varchar(255) NOT NULL,
  `student_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK6kbw8jnoi840ergnvje7252a` (`makeup_session_id`),
  KEY `FK5rtc6vhfdyl3g1c5qf8if96n` (`session_id`),
  KEY `FKrhctix7dsa79h1khq8iv3wlf4` (`student_id`),
  CONSTRAINT `FK5rtc6vhfdyl3g1c5qf8if96n` FOREIGN KEY (`session_id`) REFERENCES `sessions` (`id`),
  CONSTRAINT `FK6kbw8jnoi840ergnvje7252a` FOREIGN KEY (`makeup_session_id`) REFERENCES `sessions` (`id`),
  CONSTRAINT `FKrhctix7dsa79h1khq8iv3wlf4` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `account_students` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `student_id` varchar(255) NOT NULL,
  `user_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_account_student` (`user_id`,`student_id`),
  KEY `FKicvurdttcienwm37i9luhvllj` (`student_id`),
  CONSTRAINT `FKgvmthtulrmea1sb4ymf406mjr` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKicvurdttcienwm37i9luhvllj` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `announcement_recipients` (
  `id` varchar(255) NOT NULL,
  `ack_at` datetime(6) DEFAULT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `announcement_id` varchar(255) NOT NULL,
  `user_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_announcement_recipient` (`announcement_id`,`user_id`),
  KEY `idx_announcement_recipients_user` (`user_id`),
  CONSTRAINT `FKks36dfgd6rcs2qbw2nnsj994q` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKtl5akq21n30126w7ndqjjl0pi` FOREIGN KEY (`announcement_id`) REFERENCES `announcements` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `announcements` (
  `id` varchar(255) NOT NULL,
  `attachment` varchar(1000) DEFAULT NULL,
  `audience` enum('BOTH','FAMILIES','TEACHERS') DEFAULT NULL,
  `content` tinytext NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `recipient_count` int NOT NULL,
  `require_ack` bit(1) NOT NULL,
  `scheduled_at` datetime(6) DEFAULT NULL,
  `scope` enum('ALL','CLASS','DEBTORS','SUBJECT') NOT NULL,
  `scope_ref` varchar(255) DEFAULT NULL,
  `sent_at` datetime(6) DEFAULT NULL,
  `status` enum('CANCELLED','SCHEDULED','SENT') NOT NULL,
  `title` varchar(200) NOT NULL,
  `sender_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_announcements_status` (`status`,`scheduled_at`),
  KEY `FKnfenw8q9a1fbe4v33enorh1mr` (`sender_id`),
  CONSTRAINT `FKnfenw8q9a1fbe4v33enorh1mr` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `app_settings` (
  `setting_key` enum('ABSENCE_NOTICE_LEAD_MINUTES','ATTENDANCE_EDIT_HOURS','FEE_REMINDER_DAYS','FREQUENT_ABSENCES','INVOICE_DAY','INVOICE_DUE_DAYS','LOW_SCORE_PERCENT','MAX_MAKEUPS_PER_MONTH') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `updated_by` varchar(255) DEFAULT NULL,
  `setting_value` int NOT NULL,
  PRIMARY KEY (`setting_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `attendances` (
  `id` varchar(255) NOT NULL,
  `marked_at` datetime(6) NOT NULL,
  `marked_by` varchar(255) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `status` enum('ABSENT_NOTIFIED','ABSENT_UNNOTIFIED','LATE','PRESENT') NOT NULL,
  `session_id` varchar(255) NOT NULL,
  `student_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_attendance` (`session_id`,`student_id`),
  KEY `FK7bm4q4wptspkenhrsjgatdmk0` (`student_id`),
  CONSTRAINT `FK24t12atd4p5tqm2227iqfm11y` FOREIGN KEY (`session_id`) REFERENCES `sessions` (`id`),
  CONSTRAINT `FK7bm4q4wptspkenhrsjgatdmk0` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `audit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` varchar(40) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `ip` varchar(64) DEFAULT NULL,
  `new_value` longtext,
  `old_value` longtext,
  `record_id` varchar(255) DEFAULT NULL,
  `table_name` varchar(64) NOT NULL,
  `user_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_audit_log_created_at` (`created_at`),
  KEY `idx_audit_log_user_id` (`user_id`),
  KEY `idx_audit_log_table_name` (`table_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `class_schedules` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `end_time` time(6) NOT NULL,
  `start_time` time(6) NOT NULL,
  `weekday` int NOT NULL,
  `class_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FKd4fidccuckfhabn3u91coqo6g` (`class_id`),
  CONSTRAINT `FKd4fidccuckfhabn3u91coqo6g` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `class_tests` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `date` date NOT NULL,
  `max_score` decimal(5,1) NOT NULL,
  `name` varchar(200) NOT NULL,
  `published` bit(1) NOT NULL,
  `published_at` datetime(6) DEFAULT NULL,
  `class_id` varchar(255) NOT NULL,
  `teacher_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_class_tests_class` (`class_id`),
  KEY `FK61pyr2ow3f5dwq7132xo1n0q2` (`teacher_id`),
  CONSTRAINT `FK2w7pvau05d9q197h916shnii7` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`),
  CONSTRAINT `FK61pyr2ow3f5dwq7132xo1n0q2` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `classes` (
  `id` varchar(255) NOT NULL,
  `closed` bit(1) NOT NULL,
  `closed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `end_date` date NOT NULL,
  `max_students` int NOT NULL,
  `name` varchar(255) NOT NULL,
  `start_date` date NOT NULL,
  `level_id` varchar(255) NOT NULL,
  `room_id` varchar(255) NOT NULL,
  `subject_id` varchar(255) NOT NULL,
  `teacher_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK50gy8ctobyp3hp4bbfmsfspra` (`level_id`),
  KEY `FKrs15kq5uo0v2a7olcmbtuidaw` (`room_id`),
  KEY `FKcaops3x4cgf4peavqc3gh87k1` (`subject_id`),
  KEY `FK8td8h5k21lq8jax2h6oobm9l0` (`teacher_id`),
  CONSTRAINT `FK50gy8ctobyp3hp4bbfmsfspra` FOREIGN KEY (`level_id`) REFERENCES `levels` (`id`),
  CONSTRAINT `FK8td8h5k21lq8jax2h6oobm9l0` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`),
  CONSTRAINT `FKcaops3x4cgf4peavqc3gh87k1` FOREIGN KEY (`subject_id`) REFERENCES `subjects` (`id`),
  CONSTRAINT `FKrs15kq5uo0v2a7olcmbtuidaw` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `comments` (
  `id` varchar(255) NOT NULL,
  `content` varchar(2000) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `period` varchar(7) DEFAULT NULL,
  `type` enum('MONTHLY','SESSION') NOT NULL,
  `updated_at` datetime(6) DEFAULT NULL,
  `class_id` varchar(255) NOT NULL,
  `session_id` varchar(255) DEFAULT NULL,
  `student_id` varchar(255) NOT NULL,
  `teacher_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_comment_session` (`session_id`,`student_id`),
  UNIQUE KEY `uk_comment_monthly` (`class_id`,`student_id`,`period`),
  KEY `idx_comments_student` (`student_id`),
  KEY `FK9lwcqgdupco92edyqsenspsg9` (`teacher_id`),
  CONSTRAINT `FK47aji0p0uy9ih5248kjyd8v7e` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`),
  CONSTRAINT `FK9lwcqgdupco92edyqsenspsg9` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`),
  CONSTRAINT `FKfrq0v1c9mqaws5dxw6amjatlm` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`),
  CONSTRAINT `FKi1mo4h3ew1ksgg1jmvqmhxmjb` FOREIGN KEY (`session_id`) REFERENCES `sessions` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `conversations` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `last_message_at` datetime(6) DEFAULT NULL,
  `family_id` varchar(255) NOT NULL,
  `staff_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_conversation_pair` (`family_id`,`staff_id`),
  KEY `FKkqj4jhw5anomkjvrrg2led1vo` (`staff_id`),
  CONSTRAINT `FK5odhudj8qucpt3q4pg3122jp9` FOREIGN KEY (`family_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKkqj4jhw5anomkjvrrg2led1vo` FOREIGN KEY (`staff_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `enrollment_holds` (
  `id` varchar(255) NOT NULL,
  `from_date` date NOT NULL,
  `to_date` date DEFAULT NULL,
  `enrollment_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_enrollment_holds_enrollment` (`enrollment_id`),
  CONSTRAINT `FK1et0fk9i4alj8mdswy2nqw4ex` FOREIGN KEY (`enrollment_id`) REFERENCES `enrollments` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `enrollments` (
  `id` varchar(255) NOT NULL,
  `billable_from` date DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `discount_percent` int NOT NULL,
  `discount_reason` enum('OTHER','PREPAID','SCHOLARSHIP','SIBLING') DEFAULT NULL,
  `held_at` date DEFAULT NULL,
  `joined_at` date NOT NULL,
  `left_at` date DEFAULT NULL,
  `status` enum('ACTIVE','LEFT','ON_HOLD','TRIAL') NOT NULL,
  `transferred_from_id` varchar(255) DEFAULT NULL,
  `class_id` varchar(255) NOT NULL,
  `student_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_enrollments_status` (`status`),
  KEY `FKloh1q3o1ua6yuw9mwqdvhc54u` (`class_id`),
  KEY `FK8kf1u1857xgo56xbfmnif2c51` (`student_id`),
  CONSTRAINT `FK8kf1u1857xgo56xbfmnif2c51` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`),
  CONSTRAINT `FKloh1q3o1ua6yuw9mwqdvhc54u` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `fee_plans` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `effective_from` date NOT NULL,
  `type` enum('MONTHLY','PER_SESSION') NOT NULL,
  `unit_price` bigint NOT NULL,
  `class_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKijsjkw9eai9r7nnqeefqfrk8n` (`class_id`,`effective_from`),
  CONSTRAINT `FKr2hdsixwwbm4i1tbwm5vttpmv` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `homework` (
  `id` varchar(255) NOT NULL,
  `assigned_on` date NOT NULL,
  `attachment` varchar(1000) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `due_date` date NOT NULL,
  `title` varchar(200) NOT NULL,
  `class_id` varchar(255) NOT NULL,
  `session_id` varchar(255) DEFAULT NULL,
  `teacher_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_homework_class` (`class_id`),
  KEY `FK5k57flhrk7v4943d04784uqf7` (`session_id`),
  KEY `FK495eip8kx1mmsmxk4txxdawo7` (`teacher_id`),
  CONSTRAINT `FK2kjghv6wiyvvmx7r1iqeagac8` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`),
  CONSTRAINT `FK495eip8kx1mmsmxk4txxdawo7` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`),
  CONSTRAINT `FK5k57flhrk7v4943d04784uqf7` FOREIGN KEY (`session_id`) REFERENCES `sessions` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `homework_results` (
  `id` varchar(255) NOT NULL,
  `alerted_at` datetime(6) DEFAULT NULL,
  `comment` varchar(1000) DEFAULT NULL,
  `marked_at` datetime(6) NOT NULL,
  `score` decimal(5,1) DEFAULT NULL,
  `status` enum('DONE','LATE','NOT_DONE') NOT NULL,
  `homework_id` varchar(255) NOT NULL,
  `student_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_homework_result` (`homework_id`,`student_id`),
  KEY `FKmbnm705w88n2e7a3cgkc0yg61` (`student_id`),
  CONSTRAINT `FKeeut438srdn4alyll26h7eixn` FOREIGN KEY (`homework_id`) REFERENCES `homework` (`id`),
  CONSTRAINT `FKmbnm705w88n2e7a3cgkc0yg61` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `invalidated_token` (
  `id` varchar(255) NOT NULL,
  `cre_date` datetime(6) DEFAULT NULL,
  `created_by` varchar(255) DEFAULT NULL,
  `upd_date` datetime(6) DEFAULT NULL,
  `updated_by` varchar(255) DEFAULT NULL,
  `expiry_date` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `invoice_lines` (
  `id` varchar(255) NOT NULL,
  `amount` bigint NOT NULL,
  `billable_sessions` int NOT NULL,
  `created_by` varchar(255) DEFAULT NULL,
  `description` varchar(300) NOT NULL,
  `discount` bigint NOT NULL,
  `discount_percent` int NOT NULL,
  `fee_type` enum('MONTHLY','PER_SESSION') DEFAULT NULL,
  `kind` enum('ADJUSTMENT','CHARGE','MANUAL') NOT NULL,
  `period` varchar(7) NOT NULL,
  `planned_sessions` int NOT NULL,
  `reason` varchar(500) DEFAULT NULL,
  `sort_order` int NOT NULL,
  `unit_price` bigint NOT NULL,
  `enrollment_id` varchar(255) DEFAULT NULL,
  `invoice_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_invoice_lines_enrollment` (`enrollment_id`),
  KEY `FKsgudq2lwpa9wc92a23nggah1w` (`invoice_id`),
  CONSTRAINT `FKc8f08vowedh8921b6tgn6fkvh` FOREIGN KEY (`enrollment_id`) REFERENCES `enrollments` (`id`),
  CONSTRAINT `FKsgudq2lwpa9wc92a23nggah1w` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `invoices` (
  `id` varchar(255) NOT NULL,
  `amount_due` bigint NOT NULL,
  `carried_to_id` varchar(255) DEFAULT NULL,
  `code` varchar(20) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `discount` bigint NOT NULL,
  `due_date` date DEFAULT NULL,
  `due_soon_at` datetime(6) DEFAULT NULL,
  `issued_at` datetime(6) DEFAULT NULL,
  `paid_amount` bigint NOT NULL,
  `period` varchar(7) NOT NULL,
  `previous_debt` bigint NOT NULL,
  `reminded_at` datetime(6) DEFAULT NULL,
  `status` enum('DRAFT','ISSUED','OVERDUE','PAID','PARTIAL','VOID') NOT NULL,
  `total` bigint NOT NULL,
  `void_reason` varchar(500) DEFAULT NULL,
  `student_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKl7i209lwsrro13pm1h0vlyc6k` (`code`),
  KEY `idx_invoices_period` (`period`),
  KEY `idx_invoices_student` (`student_id`),
  CONSTRAINT `FKhgr2h1f3jyw86inwynpvfb9` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `levels` (
  `id` varchar(255) NOT NULL,
  `grade` enum('THCS','THPT') DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKe1ejnmsswocdocld1t1iwsvr5` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `messages` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `content` varchar(2000) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `conversation_id` varchar(255) NOT NULL,
  `sender_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_messages_conversation` (`conversation_id`,`created_at`),
  KEY `FK4ui4nnwntodh6wjvck53dbk9m` (`sender_id`),
  CONSTRAINT `FK4ui4nnwntodh6wjvck53dbk9m` FOREIGN KEY (`sender_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKt492th6wsovh1nush5yl5jj8e` FOREIGN KEY (`conversation_id`) REFERENCES `conversations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `announcement_id` varchar(255) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `invoice_id` varchar(255) DEFAULT NULL,
  `message` varchar(1000) DEFAULT NULL,
  `read_at` datetime(6) DEFAULT NULL,
  `session_id` varchar(255) DEFAULT NULL,
  `student_id` varchar(255) DEFAULT NULL,
  `title` varchar(255) NOT NULL,
  `type` enum('ABSENCE_ALERT','ANNOUNCEMENT','HOMEWORK_MISSED','INVOICE_ISSUED','LOW_SCORE','MAKEUP_REMOVED','MAKEUP_SCHEDULED','PAYMENT_DUE_SOON','PAYMENT_REMINDER','SCORE_CHANGED','TEST_PUBLISHED') NOT NULL,
  `user_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_notifications_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `payments` (
  `id` varchar(255) NOT NULL,
  `amount` bigint NOT NULL,
  `code` varchar(20) NOT NULL,
  `method` enum('CASH','TRANSFER') NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `paid_at` datetime(6) NOT NULL,
  `received_by` varchar(255) NOT NULL,
  `invoice_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqokk0ntd0xjlssmf3rfs0u88w` (`code`),
  KEY `idx_payments_invoice` (`invoice_id`),
  KEY `idx_payments_paid_at` (`paid_at`),
  CONSTRAINT `FKrbqec6be74wab8iifh8g3i50i` FOREIGN KEY (`invoice_id`) REFERENCES `invoices` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `rooms` (
  `id` varchar(255) NOT NULL,
  `capacity` int NOT NULL,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK1kuqhbfxed2e8t571uo82n545` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `schools` (
  `id` varchar(255) NOT NULL,
  `name` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKehwqlfa7xseucba45p6wlqfgn` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `sessions` (
  `id` varchar(255) NOT NULL,
  `content` varchar(2000) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `date` date NOT NULL,
  `end_time` time(6) NOT NULL,
  `note` varchar(500) DEFAULT NULL,
  `origin_date` date DEFAULT NULL,
  `origin_start_time` time(6) DEFAULT NULL,
  `start_time` time(6) NOT NULL,
  `status` enum('CANCELLED','DONE','SCHEDULED') NOT NULL,
  `type` enum('MAKEUP','REGULAR') NOT NULL,
  `whole_class` bit(1) NOT NULL,
  `class_id` varchar(255) NOT NULL,
  `room_id` varchar(255) NOT NULL,
  `teacher_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_origin` (`class_id`,`origin_date`,`origin_start_time`),
  KEY `idx_sessions_date` (`date`),
  KEY `FKllu7qjrru66od7usrj7t7fm3v` (`room_id`),
  KEY `FK1tfswblnr5bj6ycbfh8tn7cd0` (`teacher_id`),
  CONSTRAINT `FK1tfswblnr5bj6ycbfh8tn7cd0` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`),
  CONSTRAINT `FK4vg18mvn9bmhvgbhb0h157f69` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`),
  CONSTRAINT `FKllu7qjrru66od7usrj7t7fm3v` FOREIGN KEY (`room_id`) REFERENCES `rooms` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `students` (
  `id` varchar(255) NOT NULL,
  `code` varchar(20) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `dob` date DEFAULT NULL,
  `full_name` varchar(255) NOT NULL,
  `note` varchar(1000) DEFAULT NULL,
  `parent_name` varchar(255) DEFAULT NULL,
  `parent_phone` varchar(20) DEFAULT NULL,
  `school_grade` varchar(50) DEFAULT NULL,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `level_id` varchar(255) DEFAULT NULL,
  `school_id` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKeqa1d4jiyg5m5rnuja7ifgw73` (`code`),
  KEY `idx_students_full_name` (`full_name`),
  KEY `idx_students_parent_phone` (`parent_phone`),
  KEY `FKf387qaaiqu3c7yueklkmoa2oy` (`level_id`),
  KEY `FKdojmg8v3rw2ow4dev2b8q5oqq` (`school_id`),
  CONSTRAINT `FKdojmg8v3rw2ow4dev2b8q5oqq` FOREIGN KEY (`school_id`) REFERENCES `schools` (`id`),
  CONSTRAINT `FKf387qaaiqu3c7yueklkmoa2oy` FOREIGN KEY (`level_id`) REFERENCES `levels` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `subjects` (
  `id` varchar(255) NOT NULL,
  `grade` enum('THCS','THPT') DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_subjects_name_grade` (`name`,`grade`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `teacher_subjects` (
  `teacher_id` varchar(255) NOT NULL,
  `subject_id` varchar(255) NOT NULL,
  PRIMARY KEY (`teacher_id`,`subject_id`),
  KEY `FKdweqkwxroox2u7pbmksehx04i` (`subject_id`),
  CONSTRAINT `FK6dcl3ihufp4v0j1fuxlw4ksoj` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`),
  CONSTRAINT `FKdweqkwxroox2u7pbmksehx04i` FOREIGN KEY (`subject_id`) REFERENCES `subjects` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `teachers` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `status` enum('ACTIVE','INACTIVE') NOT NULL,
  `type` enum('FULL_TIME','PART_TIME') NOT NULL,
  `user_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKcd1k6xwg9jqtiwx9ybnxpmoh9` (`user_id`),
  CONSTRAINT `FKb8dct7w2j1vl1r2bpstw5isc0` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `teaching_registration_days` (
  `registration_id` varchar(255) NOT NULL,
  `weekday` int NOT NULL,
  PRIMARY KEY (`registration_id`,`weekday`),
  CONSTRAINT `FKrhb8t1gi50qn6lu2onvfs47vn` FOREIGN KEY (`registration_id`) REFERENCES `teaching_registrations` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `teaching_registrations` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `end_date` date NOT NULL,
  `end_time` time(6) NOT NULL,
  `start_date` date NOT NULL,
  `start_time` time(6) NOT NULL,
  `class_id` varchar(255) DEFAULT NULL,
  `level_id` varchar(255) NOT NULL,
  `subject_id` varchar(255) NOT NULL,
  `teacher_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK9xvx5r1oxftfylta75ijx3et6` (`class_id`),
  KEY `FKtnjg78xf1q41oexctrc4p2ttd` (`level_id`),
  KEY `FK9k45f6rw9lf5qbx390vnvyxdo` (`subject_id`),
  KEY `FKkbeyotwpsoatw5bjbvggme5cw` (`teacher_id`),
  CONSTRAINT `FK2aiu7qewn4o10ucv6i73ixnvu` FOREIGN KEY (`class_id`) REFERENCES `classes` (`id`),
  CONSTRAINT `FK9k45f6rw9lf5qbx390vnvyxdo` FOREIGN KEY (`subject_id`) REFERENCES `subjects` (`id`),
  CONSTRAINT `FKkbeyotwpsoatw5bjbvggme5cw` FOREIGN KEY (`teacher_id`) REFERENCES `teachers` (`id`),
  CONSTRAINT `FKtnjg78xf1q41oexctrc4p2ttd` FOREIGN KEY (`level_id`) REFERENCES `levels` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `test_scores` (
  `id` varchar(255) NOT NULL,
  `score` decimal(5,1) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `student_id` varchar(255) NOT NULL,
  `test_id` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_test_score` (`test_id`,`student_id`),
  KEY `FKoh7epf5rvhorr5tpvkdcoegdc` (`student_id`),
  CONSTRAINT `FKoh7epf5rvhorr5tpvkdcoegdc` FOREIGN KEY (`student_id`) REFERENCES `students` (`id`),
  CONSTRAINT `FKsetvmhg6qdmftpn49dvphba0d` FOREIGN KEY (`test_id`) REFERENCES `class_tests` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `users` (
  `id` varchar(255) NOT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `failed_login_count` int NOT NULL,
  `full_name` varchar(255) DEFAULT NULL,
  `last_login` datetime(6) DEFAULT NULL,
  `locked_until` datetime(6) DEFAULT NULL,
  `must_change_password` bit(1) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `role` enum('ADMIN','FAMILY','TEACHER') NOT NULL,
  `status` enum('ACTIVE','LOCKED') NOT NULL,
  `username` varchar(255) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKr43af9ap4edm43mmtq01oddj6` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
