INSERT IGNORE INTO `user` (id, username, password, nickname, phone, avatar, role, status) VALUES
(1, 'admin', '$2a$10$RO0.AwKyywfVXIMD7ejce.5iM2QbdsqF98ovGQc4LACN2GAujOuMm', '系统管理员', '13800000000', NULL, 'ADMIN', 1),
(2, 'user1', '$2a$10$RO0.AwKyywfVXIMD7ejce.5iM2QbdsqF98ovGQc4LACN2GAujOuMm', '测试用户', '13800000001', NULL, 'USER', 1);

INSERT IGNORE INTO category (id, parent_id, name, icon, sort, status) VALUES
(1, 0, '手机数码', 'CellPhone', 1, 1),
(2, 0, '服饰鞋包', 'ShoppingBag', 2, 1),
(3, 0, '家居生活', 'House', 3, 1),
(4, 0, '食品生鲜', 'Food', 4, 1),
(11, 1, '智能手机', NULL, 1, 1),
(12, 1, '耳机音响', NULL, 2, 1),
(13, 1, '智能穿戴', NULL, 3, 1),
(21, 2, '男装', NULL, 1, 1),
(22, 2, '女装', NULL, 2, 1),
(23, 2, '运动鞋', NULL, 3, 1),
(31, 3, '厨房用品', NULL, 1, 1),
(32, 3, '收纳整理', NULL, 2, 1),
(41, 4, '休闲零食', NULL, 1, 1),
(42, 4, '新鲜水果', NULL, 2, 1);

INSERT IGNORE INTO product (id, category_id, name, subtitle, main_image, images, price, original_price, stock, sales, detail, status, version) VALUES
(1, 11, '星耀 Pro 智能手机 12GB+256GB', '旗舰影像 · 骁龙芯片 · 超长续航', '/seed/p1.svg', '["/seed/p1.svg","/seed/p1b.svg"]', 3999.00, 4599.00, 100, 320, '<p>6.7 英寸 AMOLED 屏幕，5000mAh 大电池，支持 120W 快充。</p><p>后置 5000 万像素三摄，夜拍更清晰。</p>', 1, 0),
(2, 11, '轻羽 5G 手机 8GB+128GB', '轻薄机身 · 学生优选', '/seed/p2.svg', '["/seed/p2.svg"]', 1299.00, 1599.00, 200, 560, '<p>仅 178g 轻薄机身，5G 双卡双待，满足日常学习娱乐需求。</p>', 1, 0),
(3, 12, '静界 主动降噪蓝牙耳机', '深度降噪 · 40 小时续航', '/seed/p3.svg', '["/seed/p3.svg"]', 499.00, 699.00, 150, 890, '<p>混合主动降噪，蓝牙 5.3，单次续航 10 小时，配合充电仓 40 小时。</p>', 1, 0),
(4, 13, '脉动 智能运动手表', '心率监测 · 50 米防水', '/seed/p4.svg', '["/seed/p4.svg"]', 799.00, 999.00, 80, 210, '<p>1.43 英寸 AMOLED 表盘，支持 100+ 运动模式，血氧与心率全天监测。</p>', 1, 0),
(5, 21, '简约纯棉圆领 T 恤', '精梳棉 · 舒适透气', '/seed/p5.svg', '["/seed/p5.svg"]', 79.00, 129.00, 500, 1200, '<p>220g 精梳棉面料，亲肤透气，多色可选。</p>', 1, 0),
(6, 22, '法式碎花连衣裙', '轻盈雪纺 · 显瘦版型', '/seed/p6.svg', '["/seed/p6.svg"]', 239.00, 359.00, 120, 430, '<p>V 领设计修饰颈部线条，收腰剪裁显瘦，适合春夏日常通勤。</p>', 1, 0),
(7, 23, '飞驰 轻质缓震跑鞋', '透气网面 · 回弹中底', '/seed/p7.svg', '["/seed/p7.svg"]', 329.00, 459.00, 260, 760, '<p>工程网面透气排汗，高回弹中底，适合日常慢跑与通勤。</p>', 1, 0),
(8, 31, '不粘炒锅 30cm', '少油不粘 · 电磁炉通用', '/seed/p8.svg', '["/seed/p8.svg"]', 159.00, 229.00, 90, 180, '<p>麦饭石不粘涂层，锅体轻量，燃气灶/电磁炉通用。</p>', 1, 0),
(9, 32, '可折叠收纳箱 60L', '大容量 · 防尘防潮', '/seed/p9.svg', '["/seed/p9.svg"]', 49.90, 79.00, 300, 950, '<p>加厚牛津布材质，可折叠省空间，侧边拉链取物方便。</p>', 1, 0),
(10, 41, '每日坚果礼盒 30 包', '6 种坚果 · 独立小包', '/seed/p10.svg', '["/seed/p10.svg"]', 89.90, 129.00, 400, 1500, '<p>精选 6 种坚果果干，独立小包装，锁鲜便携。</p>', 1, 0);
