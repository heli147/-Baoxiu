-- 演示维修员种子数据（可选执行，幂等：重复执行不会重复创建）
-- 登录密码统一为 worker123，账号如下：
--   worker02 李师傅（电路、其他）
--   worker03 王师傅（空调、电路）
--   worker04 赵师傅（水管、其他）
--   worker05 陈师傅（水管、空调）
-- 使用方式：
--   mysql -udorm_repair -p --default-character-set=utf8mb4 < sql/demo-workers.sql

USE dorm_repair_day02;

INSERT IGNORE INTO app_user (username, password_hash, role, display_name, enabled, skill_note) VALUES
('worker02', '$2a$10$o8wlv1qaGCvj0EV2rTeXS.L3WcCk39WzZI1QiBYcOg.4fwD22onqu', 'WORKER', '李师傅', 1, '电路检修 · 灯具门锁'),
('worker03', '$2a$10$cundBSKY/2ItWz0BO2Vgyee6qemTmOAK9KSC8bgYsPJ8E2/e4gmPK', 'WORKER', '王师傅', 1, '空调制冷 · 电路排查'),
('worker04', '$2a$10$CClA06SmvSYG3mN.HiPOCOsGkqH1LVFKqe/D.NSEIxr9pAbBEZNVO', 'WORKER', '赵师傅', 1, '水管疏通 · 家具门窗'),
('worker05', '$2a$10$LjEL/TF1NHSZvtIV8TruieYRiTIZcD1wliStYTFIn1sc4DLPM4asG', 'WORKER', '陈师傅', 1, '水电综合 · 空调');

INSERT IGNORE INTO worker_skill (user_id, category)
SELECT id, 'ELECTRICAL' FROM app_user WHERE username = 'worker02'
UNION ALL SELECT id, 'OTHER' FROM app_user WHERE username = 'worker02'
UNION ALL SELECT id, 'AC' FROM app_user WHERE username = 'worker03'
UNION ALL SELECT id, 'ELECTRICAL' FROM app_user WHERE username = 'worker03'
UNION ALL SELECT id, 'OTHER' FROM app_user WHERE username = 'worker04'
UNION ALL SELECT id, 'PLUMBING' FROM app_user WHERE username = 'worker04'
UNION ALL SELECT id, 'AC' FROM app_user WHERE username = 'worker05'
UNION ALL SELECT id, 'PLUMBING' FROM app_user WHERE username = 'worker05';