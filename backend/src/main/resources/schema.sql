-- ============================================
-- 成本分摊计算器数据库初始化脚本
-- ============================================
SET NAMES utf8mb4;

-- 创建数据库
CREATE DATABASE IF NOT EXISTS cost_sharing_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE cost_sharing_db;

-- ============================================
-- 卡片配置表
-- ============================================
CREATE TABLE IF NOT EXISTS cards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    type VARCHAR(10) NOT NULL UNIQUE COMMENT '卡片类型：lizi 或 gezi',
    name VARCHAR(100) NOT NULL COMMENT '卡片名称',
    description VARCHAR(200) COMMENT '描述语',
    avatar VARCHAR(10) COMMENT '头像（emoji）',
    background VARCHAR(500) COMMENT '背景图片路径',
    enable_background BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否启用背景图',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='卡片配置表';

-- ============================================
-- 李子账单表
-- ============================================
CREATE TABLE IF NOT EXISTS lizi_bills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    month INT NOT NULL COMMENT '月份 (1-12)',
    year INT NOT NULL COMMENT '年份',
    total_days INT NOT NULL COMMENT '月份总天数',
    water_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '水费',
    electric_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '电费',
    gas_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '燃气费',
    owner_days INT NOT NULL DEFAULT 0 COMMENT '房主居住天数',
    total_amount DECIMAL(10, 2) NOT NULL COMMENT '总费用',
    owner_amount DECIMAL(10, 2) NOT NULL COMMENT '房主应承担费用',
    remaining_amount DECIMAL(10, 2) NOT NULL COMMENT '剩余费用',
    sister_amount DECIMAL(10, 2) NOT NULL COMMENT '谢林珠应承担费用',
    datou_amount DECIMAL(10, 2) NOT NULL COMMENT '张锦豪应承担费用',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_month_year (month, year),
    INDEX idx_year (year),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='李子账单表';

-- ============================================
-- 鸽子账单表
-- ============================================
CREATE TABLE IF NOT EXISTS gezi_bills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    month INT NOT NULL COMMENT '月份 (1-12)',
    year INT NOT NULL COMMENT '年份',
    water_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '水费',
    electric_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '电费',
    gas_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '燃气费',
    split_rule VARCHAR(20) NOT NULL COMMENT '分账规则：普通分账 或 特殊分账',
    total_amount DECIMAL(10, 2) NOT NULL COMMENT '总费用',
    lizi_amount DECIMAL(10, 2) COMMENT '李子应承担费用',
    gezi_amount DECIMAL(10, 2) COMMENT '鸽子应承担费用',
    chunfeng_amount DECIMAL(10, 2) COMMENT '春风应承担费用',
    chengzi_amount DECIMAL(10, 2) COMMENT '橙子应承担费用',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_month_year (month, year),
    INDEX idx_year (year),
    INDEX idx_split_rule (split_rule),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='鸽子账单表';

-- ============================================
-- 初始化卡片数据
-- ============================================
INSERT INTO cards (type, name, description, avatar, background, enable_background) VALUES
('lizi', '李子的分账计算器', '分账让生活更简单', '🍐', '', true),
('gezi', '鸽子的分账计算器', '记录每一份美好小账单', '🕊️', '', true)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    description = VALUES(description),
    avatar = VALUES(avatar);

-- ============================================
-- 可配置计算器（人员和规则在 config JSON 里）
-- ============================================
CREATE TABLE IF NOT EXISTS calculators (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(100) NOT NULL COMMENT '计算器名称',
    description VARCHAR(200) COMMENT '描述语',
    avatar VARCHAR(10) COMMENT '头像（emoji）',
    background LONGTEXT COMMENT '背景图片',
    enable_background BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否启用背景图',
    archived BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已归档隐藏',
    pinned BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否置顶显示',
    legacy_key VARCHAR(10) UNIQUE COMMENT '旧数据来源：lizi 或 gezi，新建的为空',
    config JSON NOT NULL COMMENT '人员、输入项和分账规则',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='分账计算器';

-- ============================================
-- 通用账单（每人金额在 shares JSON 里，带当时的名字）
-- ============================================
CREATE TABLE IF NOT EXISTS bill_migrations (
    source VARCHAR(10) PRIMARY KEY COMMENT '已完成的账单或规则迁移'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账单迁移标记';

CREATE TABLE IF NOT EXISTS bills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    calculator_id BIGINT NOT NULL COMMENT '所属计算器',
    year INT NOT NULL COMMENT '年份',
    month INT NOT NULL COMMENT '月份',
    water_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '水费',
    electric_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '电费',
    gas_bill DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '燃气费',
    total_days INT COMMENT '月份总天数',
    owner_days INT COMMENT '居住天数',
    member_days JSON COMMENT '可选：每人独立入住天数映射',
    rule_name VARCHAR(50) COMMENT '使用的规则名',
    note VARCHAR(300) COMMENT '账单备注',
    total_amount DECIMAL(10, 2) NOT NULL COMMENT '总费用',
    shares JSON NOT NULL COMMENT '每人金额，含当时的名字和头像',
    fees JSON COMMENT '自定义费用明细，含当时的名称、头像和金额；旧账为空时使用原三列',
    payers JSON COMMENT '可选：垫付人映射（* 或 feeKey -> memberKey）',
    paid_amounts JSON COMMENT '可选：按成员汇总的先行垫付金额映射（memberKey -> amount）',
    transfers JSON COMMENT '可选：净转账清单与逐条已收状态',
    unsettled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否存在未结清转账',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_bill_calculator_month (calculator_id, year, month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通用账单';

-- ============================================
-- 记账本（默认个人账本 + 多人共享账本）
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_books (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(60) NOT NULL COMMENT '账本名称',
    icon VARCHAR(16) NOT NULL DEFAULT '📒' COMMENT '账本图标',
    avatar_url VARCHAR(500) COMMENT '可选：账本自定义头像（云文件ID或URL）',
    owner_id BIGINT NOT NULL COMMENT '创建者账号ID',
    is_personal BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否个人默认账本',
    default_calculator_id BIGINT COMMENT '默认关联的分账计算器ID',
    background VARCHAR(500) COMMENT '可选：账本封面背景图（云文件ID或URL）',
    enable_background BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否启用账本封面背景图',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_ledger_book_owner_personal (owner_id, is_personal)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账本主表';

CREATE TABLE IF NOT EXISTS ledger_book_members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '账本ID',
    account_id BIGINT NOT NULL COMMENT '成员账号ID',
    role VARCHAR(16) NOT NULL DEFAULT 'MEMBER' COMMENT '角色：OWNER / MEMBER',
    joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
    UNIQUE KEY uk_ledger_book_member (book_id, account_id),
    INDEX idx_ledger_member_account (account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账本成员关系表';

CREATE TABLE IF NOT EXISTS ledger_book_invitations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '账本ID',
    token_hash VARCHAR(64) NOT NULL UNIQUE COMMENT '邀请令牌SHA-256摘要',
    expires_at TIMESTAMP NOT NULL COMMENT '过期时间',
    revoked BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已撤销',
    accepted_by BIGINT COMMENT '接受邀请的账号ID',
    INDEX idx_ledger_invite_book (book_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='共享账本微信邀请记录';

-- ============================================
-- AI 语音记账簿流水表（支持个人与共享账本）
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT COMMENT '所属账本ID',
    account_id BIGINT NOT NULL COMMENT '记账人/付款人账号ID',
    type VARCHAR(16) NOT NULL DEFAULT 'EXPENSE' COMMENT '类型：EXPENSE 支出 / INCOME 收入',
    amount DECIMAL(10, 2) NOT NULL COMMENT '金额',
    category_key VARCHAR(40) NOT NULL COMMENT '分类标识',
    category_name VARCHAR(40) NOT NULL COMMENT '分类名称',
    category_emoji VARCHAR(16) NOT NULL DEFAULT '📝' COMMENT '分类图标',
    title VARCHAR(100) NOT NULL COMMENT '消费/收入摘要标题',
    note VARCHAR(300) COMMENT '补充备注',
    entry_date DATE NOT NULL COMMENT '记账日期',
    year INT NOT NULL COMMENT '年份',
    month INT NOT NULL COMMENT '月份 (1-12)',
    payment_method VARCHAR(32) NOT NULL DEFAULT '微信支付' COMMENT '支付方式',
    source_type VARCHAR(16) NOT NULL DEFAULT 'MANUAL' COMMENT '来源：VOICE / TEXT / MANUAL',
    raw_input VARCHAR(500) COMMENT '原始口述或文本输入',
    linked_bill_id BIGINT COMMENT '关联分账账单ID',
    linked_calculator_id BIGINT COMMENT '关联分账计算器ID',
    linked_calculator_name VARCHAR(100) COMMENT '关联分账计算器名称',
    split_shares JSON COMMENT '可选：分账回写后的成员实际承担份额列表',
    split_synced BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已完成分账实际承担回写',
    split_fee_name VARCHAR(60) COMMENT '可选：分账归属费用项名称',
    origin_entry_id BIGINT COMMENT '跨账本流转根源流水ID（血缘去重）',
    wallet_id BIGINT COMMENT '可选：支取来源攒钱荷包ID',
    wallet_name VARCHAR(60) COMMENT '可选：支取来源攒钱荷包名称快照',
    wallet_wish_id BIGINT COMMENT '可选：关联荷包心愿单ID（心愿买单或A1应急挪用）',
    wallet_wish_title VARCHAR(60) COMMENT '可选：关联荷包心愿单名称快照',
    wallet_wish_effect VARCHAR(16) COMMENT '可选：SPEND心愿买单 / BORROW应急挪用',
    wallet_category_id BIGINT COMMENT '可选：荷包内子分类ID',
    wallet_category_name VARCHAR(60) COMMENT '可选：荷包内子分类名称快照',
    exclude_from_budget BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否不计入月度预算（仅支出有效）',
    exclude_from_summary BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否不计入总收支与图表统计（为真时自动不计入预算）',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_ledger_book_origin (book_id, origin_entry_id),
    INDEX idx_ledger_account_month (account_id, year, month),
    INDEX idx_ledger_account_date (account_id, entry_date),
    INDEX idx_ledger_book_month (book_id, year, month),
    INDEX idx_ledger_book_date (book_id, entry_date),
    INDEX idx_ledger_book_ym_date (book_id, year, month, entry_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='AI语音记账簿流水';

-- ============================================
-- 记账本内攒钱荷包与资金变动明细
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_wallets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '所属记账本ID',
    name VARCHAR(60) NOT NULL COMMENT '荷包名称（如旅游基金/日常攒钱）',
    icon VARCHAR(32) NOT NULL DEFAULT 'wallet' COMMENT '图标标识',
    color VARCHAR(24) NOT NULL DEFAULT 'pink' COMMENT '主题色：pink/teal/amber/blue/purple',
    background VARCHAR(500) COMMENT '可选：荷包详情大卡封面图（云文件ID或URL）',
    enable_background BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否启用荷包封面图',
    balance DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '当前余额',
    target_amount DECIMAL(12, 2) COMMENT '可选：攒钱目标金额',
    monthly_plan_amount DECIMAL(12, 2) COMMENT '可选：每月建议存入金额',
    exclude_from_budget BOOLEAN NOT NULL DEFAULT TRUE COMMENT '支取是否不占日常月度预算',
    archived BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已归档',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序值',
    created_by BIGINT NOT NULL COMMENT '创建人账号ID',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_ledger_wallet_book (book_id, archived, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账本攒钱荷包';

CREATE TABLE IF NOT EXISTS ledger_wallet_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    wallet_id BIGINT NOT NULL COMMENT '所属荷包ID',
    book_id BIGINT NOT NULL COMMENT '所属记账本ID',
    account_id BIGINT NOT NULL COMMENT '操作人账号ID',
    tx_type VARCHAR(20) NOT NULL COMMENT '类型：DEPOSIT存入 / ENTRY_EXPENSE记账支取 / MANUAL_OUT手动转出',
    source_type VARCHAR(24) NOT NULL COMMENT '来源：MONTHLY_SURPLUS结余转入 / DIRECT直接存入 / LEDGER_ENTRY记账支取 / MANUAL手动转出',
    amount DECIMAL(12, 2) NOT NULL COMMENT '变动金额（正数）',
    balance_after DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '该笔变动后的荷包余额快照',
    tx_date DATE NOT NULL COMMENT '发生日期',
    year INT NOT NULL COMMENT '年份',
    month INT NOT NULL COMMENT '月份(1-12)',
    source_year INT COMMENT '结余来源年份（MONTHLY_SURPLUS时有值）',
    source_month INT COMMENT '结余来源月份（MONTHLY_SURPLUS时有值）',
    linked_entry_id BIGINT COMMENT '关联的记账流水ID（ENTRY_EXPENSE时有值且唯一）',
    wallet_category_id BIGINT COMMENT '可选：荷包内子分类ID',
    wallet_category_name VARCHAR(60) COMMENT '可选：荷包内子分类名称快照',
    wish_id BIGINT COMMENT '可选：关联心愿单ID（存入/心愿买单/A1应急挪用）',
    wish_title VARCHAR(60) COMMENT '可选：关联心愿单名称快照',
    wish_amount DECIMAL(12, 2) COMMENT '可选：本笔流水中归属心愿单的精确金额',
    wish_effect VARCHAR(16) COMMENT '可选：SPEND心愿买单 / BORROW应急挪用',
    title VARCHAR(100) NOT NULL COMMENT '摘要标题',
    note VARCHAR(300) COMMENT '备注',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_wallet_tx_entry (linked_entry_id),
    INDEX idx_wtx_wallet_ym (wallet_id, year, month, tx_date),
    INDEX idx_wtx_wallet_cat (wallet_id, wallet_category_id),
    INDEX idx_wtx_wallet_wish (wallet_id, wish_id),
    INDEX idx_wtx_book_surplus (book_id, account_id, source_type, source_year, source_month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='攒钱荷包资金变动明细';

CREATE TABLE IF NOT EXISTS ledger_wallet_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    wallet_id BIGINT NOT NULL COMMENT '所属荷包ID',
    book_id BIGINT NOT NULL COMMENT '所属记账本ID',
    name VARCHAR(40) NOT NULL COMMENT '分类名称（如海南旅行/深圳旅行）',
    icon VARCHAR(32) NOT NULL DEFAULT 'tag' COMMENT '图标标识',
    color VARCHAR(24) NOT NULL DEFAULT 'pink' COMMENT '主题色：pink/teal/amber/blue/purple',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序值',
    created_by BIGINT NOT NULL COMMENT '创建人账号ID',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_wallet_cat_name (wallet_id, name),
    INDEX idx_wallet_cat_wallet (wallet_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='攒钱荷包自定义分类';

CREATE TABLE IF NOT EXISTS ledger_wallet_wishes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    wallet_id BIGINT NOT NULL COMMENT '所属荷包ID',
    book_id BIGINT NOT NULL COMMENT '所属记账本ID',
    title VARCHAR(60) NOT NULL COMMENT '心愿名称（如海南三亚五日游）',
    icon VARCHAR(32) NOT NULL DEFAULT 'sparkles' COMMENT '图标标识',
    background VARCHAR(500) COMMENT '可选：心愿自定义背景图 URL / cloud:// 文件 ID',
    target_amount DECIMAL(12, 2) NOT NULL COMMENT '目标攒钱金额',
    allocated_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '从荷包已有自由余额划拨给该心愿的金额',
    note VARCHAR(200) COMMENT '心愿寄语/备注',
    category_id BIGINT COMMENT '可选：关联的荷包分类ID',
    achieved BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已圆梦（锁定永久点亮高光）',
    achieved_at TIMESTAMP NULL COMMENT '圆梦时间',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '优先点亮排序值',
    created_by BIGINT NOT NULL COMMENT '创建人账号ID',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_wallet_wish_wallet (wallet_id, achieved, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='攒钱荷包心愿单';

-- ============================================
-- 月度预算与分类预算（按账本维度）
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_budgets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '所属账本ID',
    category_key VARCHAR(40) NOT NULL COMMENT '分类标识；__TOTAL__ 表示账本月总预算',
    amount DECIMAL(10, 2) NOT NULL COMMENT '预算金额',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_ledger_budget_book_cat (book_id, category_key),
    INDEX idx_ledger_budget_book (book_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='记账本预算设置';

-- ============================================
-- 自定义分类（按账本维度，自动注入 AI 解析 Prompt）
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_custom_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '所属账本ID',
    type VARCHAR(16) NOT NULL DEFAULT 'EXPENSE' COMMENT '类型：EXPENSE / INCOME',
    category_key VARCHAR(48) NOT NULL COMMENT '唯一分类标识',
    parent_key VARCHAR(48) DEFAULT NULL COMMENT '所属一级大类标识（如 cat_food / cat_life）',
    name VARCHAR(24) NOT NULL COMMENT '分类名称',
    icon_name VARCHAR(32) NOT NULL DEFAULT 'tag' COMMENT '线性图标名称',
    color VARCHAR(16) NOT NULL DEFAULT '#ff6b9d' COMMENT '图标主色',
    bg_color VARCHAR(16) NOT NULL DEFAULT '#fff0f6' COMMENT '图标背景色',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_ledger_custom_cat_key (book_id, category_key),
    INDEX idx_ledger_custom_cat_book (book_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='自定义记账分类';

-- ============================================
-- 快捷记账模板 & 固定周期账单
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_templates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '所属账本ID',
    account_id BIGINT NOT NULL COMMENT '创建人账号ID',
    name VARCHAR(60) NOT NULL COMMENT '模板名称',
    type VARCHAR(16) NOT NULL DEFAULT 'EXPENSE' COMMENT '类型：EXPENSE / INCOME',
    amount DECIMAL(10, 2) NOT NULL COMMENT '默认金额',
    category_key VARCHAR(48) NOT NULL COMMENT '分类标识',
    category_name VARCHAR(40) NOT NULL COMMENT '分类名称',
    category_emoji VARCHAR(16) NOT NULL DEFAULT '📝' COMMENT '分类图标',
    title VARCHAR(100) NOT NULL COMMENT '默认消费事项',
    note VARCHAR(300) COMMENT '默认备注',
    payment_method VARCHAR(32) NOT NULL DEFAULT '微信支付' COMMENT '默认支付方式',
    recurring BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否每月固定周期账单',
    day_of_month INT COMMENT '固定入账日（1-31）',
    last_applied_month VARCHAR(7) COMMENT '最近一次一键入账年月 YYYY-MM',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_ledger_template_book (book_id),
    INDEX idx_ledger_template_book_account (book_id, account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='快捷记账模板与固定周期账单';

-- ============================================
-- 共享账本月度 AA 清算与结清记录
-- ============================================
CREATE TABLE IF NOT EXISTS ledger_settlements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    book_id BIGINT NOT NULL COMMENT '所属账本ID',
    year INT NOT NULL COMMENT '年份',
    month INT NOT NULL COMMENT '月份 (1-12)',
    total_expense DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '清算时月总支出',
    per_person_amount DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '清算时人均金额',
    transfers_json TEXT COMMENT '清算转账明细 JSON 快照',
    settled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否已标记结清',
    settled_by BIGINT COMMENT '标记结清的操作人账号ID',
    settled_at TIMESTAMP NULL COMMENT '标记结清时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_ledger_settlement_book_ym (book_id, year, month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='共享账本月度AA清算记录';

-- ============================================
-- 小程序埋点行为事件表（活跃度 / 漏斗 / 功能热力）
-- ============================================
CREATE TABLE IF NOT EXISTS analytics_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    account_id BIGINT NOT NULL COMMENT '用户账号ID',
    session_id VARCHAR(64) COMMENT '单次打开会话ID',
    event_name VARCHAR(64) NOT NULL COMMENT '埋点事件名',
    page VARCHAR(64) COMMENT '所属页面',
    book_id BIGINT COMMENT '关联账本ID（可选）',
    props_json TEXT COMMENT '脱敏后的结构化属性JSON',
    client_version VARCHAR(32) COMMENT '客户端版本',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上报时间',
    INDEX idx_ae_created_event (created_at, event_name),
    INDEX idx_ae_account_created (account_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='小程序埋点事件';

-- ============================================
-- 小程序统计手动排除账号表（审核机器人 / 测试号）
-- ============================================
CREATE TABLE IF NOT EXISTS analytics_excluded_accounts (
    account_id BIGINT PRIMARY KEY COMMENT '需排除的用户账号ID',
    reason VARCHAR(32) NOT NULL DEFAULT 'AUDIT_BOT' COMMENT '排除原因',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '标记时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='统计排除账号';

-- ============================================
-- 微信一次性订阅消息提醒偏好与配额表
-- ============================================
CREATE TABLE IF NOT EXISTS user_reminder_preferences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    account_id BIGINT NOT NULL UNIQUE COMMENT '用户账号ID',
    daily_reminder_enabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否开启每日晚间记账提醒',
    daily_remind_hour INT NOT NULL DEFAULT 21 COMMENT '每日提醒小时（6-23）',
    daily_remind_minute INT NOT NULL DEFAULT 0 COMMENT '每日提醒分钟（0-59）',
    daily_quota INT NOT NULL DEFAULT 0 COMMENT '每日提醒剩余一次性订阅次数',
    last_daily_sent_date DATE NULL COMMENT '最近一次每日提醒发送日期',
    partner_notify_enabled BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否开启共享账本同伴入账提醒',
    partner_quota INT NOT NULL DEFAULT 0 COMMENT '同伴动态提醒剩余一次性订阅次数',
    last_partner_sent_at TIMESTAMP NULL COMMENT '最近一次同伴动态提醒发送时间',
    last_error_code INT NULL COMMENT '最近一次微信发送错误码',
    last_error_msg VARCHAR(200) NULL COMMENT '最近一次微信发送错误信息',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_urp_daily_active (daily_reminder_enabled, daily_quota),
    INDEX idx_urp_partner_active (partner_notify_enabled, partner_quota)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='微信订阅消息提醒偏好';

-- ============================================
-- 查询语句示例
-- ============================================

-- 查询所有卡片
-- SELECT * FROM cards;

-- 查询指定类型的卡片
-- SELECT * FROM cards WHERE type = 'lizi';

-- 查询李子的最近账单
-- SELECT * FROM lizi_bills ORDER BY year DESC, month DESC LIMIT 10;

-- 查询李子指定月份的账单
-- SELECT * FROM lizi_bills WHERE year = 2024 AND month = 1;

-- 查询鸽子的最近账单
-- SELECT * FROM gezi_bills ORDER BY created_at DESC LIMIT 10;

-- 统计李子某年的总费用
-- SELECT
--     year,
--     SUM(total_amount) as total_yearly_amount,
--     COUNT(*) as bill_count
-- FROM lizi_bills
-- WHERE year = 2024
-- GROUP BY year;
