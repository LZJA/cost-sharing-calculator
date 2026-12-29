/**
 * 默认彩绘类目图片库（144 枚统一手绘彩绘描边风格透明底 PNG，托管于阿里云 OSS）
 *
 * 作用：
 * 1. 全面取代默认黑白矢量图标，作为全站所有一二级类目与自定义类目的默认视觉底座；
 * 2. 驱动「类目图片库」弹窗（支持左侧分组、顶部关键词搜索、外部相册上传与主题专属图库切换）；
 * 3. 当用户切换官方主题时，若该主题已有个性图标则优先显示主题图，未覆盖的子类或自建类目自动平滑回退至此默认图片库。
 */

export const DEFAULT_CATEGORY_LIBRARY_BASE_URL =
  'https://image.higheq.top/cost-sharing/category-library/default'

export const DEFAULT_LIBRARY_VERSION = 'v1'

export function defaultLibraryIconUrl(id) {
  const clean = String(id || '').trim().toLowerCase()
  if (!clean) return ''
  return `${DEFAULT_CATEGORY_LIBRARY_BASE_URL}/${clean}.png?v=${DEFAULT_LIBRARY_VERSION}`
}

/**
 * 144 枚默认彩绘类目图标完整字典
 * [id, label, keywords]
 */
const RAW_LIBRARY_ITEMS = [
  // 一级大类 & 核心通用（16）
  ['cat_food', '餐饮', '吃饭 美食 餐具 堂食'],
  ['cat_beauty', '美妆', '化妆 美容 护肤 变美'],
  ['cat_life', '日常', '生活 居家 日用 家庭'],
  ['cat_shopping', '购物', '买买买 消费 逛街 剁手'],
  ['cat_travel', '交通', '出行 通勤 坐车'],
  ['cat_leisure', '娱乐', '休闲 玩乐 放松'],
  ['cat_social', '社交', '人情 朋友 关系'],
  ['cat_trip', '旅游', '旅行 度假 出游 出差'],
  ['cat_medical', '医疗', '健康 看病 医院 医药'],
  ['cat_education', '学习', '教育 课程 成长 校园'],
  ['cat_other_expense', '其他支出', '其他 杂项 默认 通用'],
  ['cat_work_income', '工作收入', '收入 薪资 职业 工资'],
  ['cat_asset_income', '理财投资', '资产 收益 基金 投资'],
  ['cat_social_income', '人情退款', '礼金 退款 红包 收入'],
  ['cat_other_income', '其他收入', '收入 进账 零钱 杂项'],
  ['piggy_bank', '攒钱储蓄', '存钱 荷包 储蓄 零花钱 理财'],

  // 餐饮美食（16）
  ['breakfast', '早餐', '早饭 煎蛋 面包 豆浆 包子'],
  ['fruit', '水果', '西瓜 菠萝 草莓 苹果 鲜果'],
  ['lunch', '午餐', '午饭 工作餐 盖饭 简餐'],
  ['snack', '零食', '薯片 膨化 瓜子 坚果 小吃'],
  ['dinner', '晚餐', '晚饭 约会 聚餐 烛光'],
  ['supper', '夜宵', '宵夜 撸串 烤串 炸鸡'],
  ['dining', '三餐', '正餐 食堂 吃饭 餐馆'],
  ['beverage', '饮料', '可乐 汽水 果汁 矿泉水'],
  ['drink', '奶茶', '饮料 果茶 珍珠奶茶 饮品 喜茶 霸王茶姬 水'],
  ['coffee', '咖啡', '饮料 拿铁 美式 瑞幸 星巴克 茶饮 饮品'],
  ['dessert', '甜品', '蛋糕 冰淇淋 甜点 烘焙 圣代'],
  ['fresh_produce', '买菜', '生鲜 蔬菜 肉蛋 菜市场'],
  ['hotpot', '火锅', '麻辣烫 串串 涮肉 冒菜'],
  ['bbq', '烧烤', '烤肉 铁板烧 炙烤'],
  ['alcohol', '烟酒', '喝酒 啤酒 红酒 白酒 香烟'],
  ['takeout', '外卖', '美团 饿了么 点餐 配送'],

  // 美妆服饰（16）
  ['face_cream', '面霜', '乳液 精华 护肤 补水'],
  ['lipstick', '口红', '唇釉 唇膏 彩妆'],
  ['cleanser', '洗面奶', '洁面 卸妆 清洁'],
  ['foundation', '粉底', '气垫 遮瑕 散粉 定妆'],
  ['hair_acc', '头饰', '发夹 发绳 蝴蝶结 发箍 配饰'],
  ['eyeshadow', '眼影', '腮红 眉笔 睫毛膏 彩妆盘'],
  ['beauty', '护肤品', '水乳 套装 精华 爽肤水'],
  ['face_mask', '面膜', '贴片 涂抹 补水 护肤'],
  ['perfume', '香水', '香薰 淡香 礼物'],
  ['spa', 'SPA', '按摩 美容院 推拿 养生 护理'],
  ['nail_art', '美甲', '美睫 指甲油 做指甲'],
  ['hair_salon', '美发', '烫发 染发 吹风机 造型'],
  ['shopping', '服饰', '衣服 穿搭 上衣 裤子 裙子 服装'],
  ['shoes', '鞋靴', '运动鞋 球鞋 拖鞋 高跟鞋 鞋子'],
  ['handbag', '箱包', '包包 背包 钱包 奢侈品'],
  ['jewelry', '首饰', '戒指 项链 耳环 手链 黄金 珠宝'],

  // 日常居家（16）
  ['daily_goods', '日用品', '纸巾 洗洁精 洗衣液 香皂 生活用品'],
  ['home_furnish', '居家', '家居 抱枕 床品 软装 沙发'],
  ['communication', '通讯', '话费 流量 手机费 充值'],
  ['electricity', '电费', '用电 充电机 电表 水电'],
  ['water_fee', '水费', '自来水 桶装水 饮用水'],
  ['broadband', '宽带', '网费 wifi 路由器 光纤'],
  ['gas_fee', '燃气', '煤气 天然气 暖气 供暖'],
  ['haircut', '理发', '剪头发 托尼 洗剪吹'],
  ['property_fee', '物业费', '小区 管理费 垃圾费 物业'],
  ['housing', '房租', '租房 住宿 押金 公寓'],
  ['utilities', '水电燃气', '水电费 生活缴费 账单'],
  ['appliance', '电器', '家电 洗衣机 冰箱 空调 电视'],
  ['furniture', '家具', '灯具 台灯 桌椅 柜子'],
  ['renovation', '装修', '家装 建材 油漆 维修 软装'],
  ['flower_plant', '鲜花绿植', '园艺 盆栽 买花 多肉 植物'],
  ['cleaning', '家政保洁', '打扫 阿姨 保姆 洗衣 干洗'],

  // 购物数码旅游演出（16）
  ['digital', '数码', '平板 ipad 电子产品 配件 键盘'],
  ['express_service', '快递', '寄件 运费 跑腿 闪送 顺丰'],
  ['online_shopping', '网购', '淘宝 京东 拼多多 抖音 电商'],
  ['supermarket', '超市', '便利店 盒马 山姆 采购 商超'],
  ['lottery', '彩票', '刮刮乐 双色球 抽奖 运气'],
  ['glasses', '眼镜', '墨镜 隐形眼镜 护目镜 配镜'],
  ['phone', '手机', 'iphone 换机 手机壳 贴膜'],
  ['laptop', '电脑', '笔记本 台式机 mac 办公 外设'],
  ['headphones', '耳机', 'airpods 音响 蓝牙 音乐'],
  ['camera', '相机', '单反 拍立得 镜头 摄影器材'],
  ['hotel', '酒店住宿', '民宿 宾馆 露营 开房 住店'],
  ['ticket', '门票', '景点 景区 博物馆 公园 入场券'],
  ['trip_gear', '旅行装备', '户外 露营 登山包 行李'],
  ['concert', '演出门票', '演唱会 音乐节 话剧 脱口秀 追星'],
  ['blind_box', '盲盒潮玩', '泡泡玛特 手办 谷子 周边 抽盒'],
  ['photography', '摄影写真', '约拍 冲印 胶片 证件照'],

  // 交通汽车（16）
  ['flight', '飞机', '机票 航空 航班 出差 托运'],
  ['train_flight', '火车', '高铁 动车 车票 12306'],
  ['subway', '地铁', '轻轨 轨道交通 刷卡 通勤'],
  ['bus', '公交', '大巴 巴士 班车 公交车'],
  ['transport', '出租车', '打车 滴滴 网约车 顺风车'],
  ['bike_commute', '共享单车', '骑行 电动车 哈啰 美团单车'],
  ['parking', '停车', '停车费 车位 月卡 车库'],
  ['fuel_parking', '加油', '油费 汽油 柴油 加油站'],
  ['ev_charge', '充电', '新能源 充电桩 充换电 电动车'],
  ['car_wash', '洗车', '精洗 打蜡 汽车美容'],
  ['car_repair', '维修保养', '修车 换轮胎 保养 4S店 车检'],
  ['car_insurance', '汽车保险', '车险 交强险 商业险 年检'],
  ['highway_toll', '过路费', '高速 ETC 路桥费'],
  ['fine_ticket', '罚款', '违章 扣分 交警 罚单'],
  ['car_loan', '车贷', '购车 分期 按揭 养车'],
  ['board_game', '桌游剧本', '剧本杀 密室 狼人杀 棋牌 扑克'],

  // 娱乐社交（16）
  ['game_recharge', '游戏', '氪金 充值 皮肤 steam switch 网游'],
  ['ktv', 'KTV', '唱歌 麦霸 练歌房 音乐'],
  ['fitness', '运动', '健身 羽毛球 游泳 瑜伽 跑步 球馆'],
  ['entertainment', '电影', '看电影 影院 IMAX 追剧'],
  ['mahjong', '麻将', '打牌 棋牌室 搓麻'],
  ['amusement', '游乐场', '迪士尼 环球影城 乐园 摩天轮 动物园'],
  ['party', '聚会', '团建 派对 蹦迪 酒吧 轰趴'],
  ['subscription', '付费会员', 'VIP 会员 爱奇艺 腾讯 网易云 订阅 苹果'],
  ['toy', '玩具', '毛绒 乐高 娃娃机 积木'],
  ['social', '亲友', '朋友 请客 闺蜜 聚会 拜访'],
  ['pet', '宠物', '猫 狗 小动物 铲屎官'],
  ['baby', '宝宝', '孩子 育儿 小孩 亲子 儿童'],
  ['family_care', '父母', '孝敬 爸妈 家人 长辈 家用'],
  ['dating', '恋爱', '情侣 约会 纪念日 对象 浪漫'],
  ['red_packet_out', '红包', '发红包 随礼 份子钱 压岁钱'],
  ['gift', '礼物', '送礼 生日 伴手礼 节日 惊喜'],

  // 宠物育儿医疗学习（16）
  ['pet_food', '猫粮狗粮', '宠物零食 罐头 猫砂 喂养'],
  ['pet_groom', '宠物洗护', '宠物洗澡 美容 驱虫 寄养'],
  ['pet_vet', '宠物医疗', '宠物医院 疫苗 体检 绝育'],
  ['milk_powder', '奶粉', '母婴 辅食 奶瓶 喂养'],
  ['diaper', '纸尿裤', '尿不湿 湿巾 婴儿用品'],
  ['stroller', '童车母婴', '婴儿车 安全座椅 童装 育儿'],
  ['medical', '门诊', '看病 挂号 医院 诊所 牙科'],
  ['hospital', '住院', '手术 治疗 急诊 康复'],
  ['pharmacy', '药品', '买药 药店 感冒药 创可贴'],
  ['checkup', '体检', '化验 核酸 疫苗 口腔检查'],
  ['supplement', '保健', '保健品 维生素 益生菌 营养品'],
  ['medical_insurance', '医保', '医疗保险 社保 惠民保'],
  ['training', '培训', '兴趣班 补习 辅导 网课 驾校'],
  ['tuition', '学费', '校园 住宿费 报名费 助学'],
  ['education', '书籍', '买书 阅读 教材 杂志 电子书'],
  ['stationery', '文具', '笔 本子 办公 打印 资料'],

  // 考试收入金融其他（16）
  ['exam', '考试', '考证 报名 雅思 考研 公考'],
  ['salary', '工资', '薪水 月薪 薪资 发工资'],
  ['bonus', '奖金', '年终奖 绩效 提成 分红 全勤'],
  ['allowance', '生活费', '零花钱 补贴 补助 家用'],
  ['side_income', '外快兼职', '副业 兼职 稿费 接单 劳务'],
  ['reimburse', '报销', '差旅报销 垫付 退费 公费'],
  ['investment', '理财', '基金 存款 收益 余额宝 债券'],
  ['interest', '投资收益', '利息 分红 股息 返利'],
  ['secondhand', '闲置变现', '二手 闲鱼 转卖 回收 出售'],
  ['red_packet', '礼金', '收红包 压岁钱 礼金 贺礼'],
  ['refund', '退款', '退货 返现 赔付 抵扣 退税'],
  ['loan_repay', '房贷车贷', '还款 分期 信用卡 花呗 借出 借入'],
  ['insurance', '商业保险', '重疾险 意外险 寿险 保障'],
  ['wedding', '婚嫁份子', '结婚 婚礼 随礼 彩礼 喜糖'],
  ['stock', '股票', 'A股 美股 炒股 证券 期权'],
  ['gold', '黄金', '金条 积存金 贵金属 理财'],
]

export const DEFAULT_CATEGORY_LIBRARY_ITEMS = RAW_LIBRARY_ITEMS.map(([id, label, keywords]) => ({
  id,
  label,
  keywords,
  url: defaultLibraryIconUrl(id),
}))

export const DEFAULT_CATEGORY_LIBRARY_MAP = Object.fromEntries(
  DEFAULT_CATEGORY_LIBRARY_ITEMS.map((item) => [item.id, item])
)

const DEFAULT_CATEGORY_LIBRARY_LABEL_MAP = Object.fromEntries(
  DEFAULT_CATEGORY_LIBRARY_ITEMS.map((item) => [item.label.toLowerCase(), item.id])
)

const GENERIC_FALLBACK_ICON_NAMES = new Set(['tag', 'grid', 'layers', 'trending-down'])

/**
 * 左侧类目库分组（参考主流记账本类目库体验，按日常使用场景清晰分 tab）
 */
export const CATEGORY_LIBRARY_SECTIONS = [
  {
    key: 'default',
    label: '默认',
    ids: [
      'cat_food', 'breakfast', 'dining', 'drink', 'coffee',
      'cat_beauty', 'lipstick', 'beauty', 'cat_life', 'daily_goods',
      'electricity', 'water_fee', 'housing', 'cat_shopping', 'shopping',
      'express_service', 'digital', 'cat_travel', 'subway', 'transport',
      'flight', 'fuel_parking', 'cat_leisure', 'entertainment', 'game_recharge',
      'cat_social', 'pet', 'baby', 'cat_trip', 'hotel',
      'cat_medical', 'pharmacy', 'cat_education', 'education', 'salary',
      'bonus', 'investment', 'red_packet', 'piggy_bank', 'cat_other_expense',
    ],
  },
  {
    key: 'food',
    label: '餐饮',
    ids: [
      'cat_food', 'breakfast', 'lunch', 'dinner', 'supper',
      'dining', 'fruit', 'snack', 'beverage', 'drink',
      'coffee', 'dessert', 'fresh_produce', 'hotpot', 'bbq',
      'alcohol', 'takeout',
    ],
  },
  {
    key: 'beauty',
    label: '美妆',
    ids: [
      'cat_beauty', 'face_cream', 'lipstick', 'cleanser', 'foundation',
      'hair_acc', 'eyeshadow', 'beauty', 'face_mask', 'perfume',
      'spa', 'nail_art', 'hair_salon',
    ],
  },
  {
    key: 'life',
    label: '日常',
    ids: [
      'cat_life', 'daily_goods', 'home_furnish', 'communication', 'electricity',
      'water_fee', 'broadband', 'gas_fee', 'haircut', 'property_fee',
      'housing', 'utilities', 'cleaning',
    ],
  },
  {
    key: 'home',
    label: '居家装修',
    ids: [
      'home_furnish', 'appliance', 'furniture', 'renovation', 'flower_plant',
      'cleaning', 'property_fee', 'housing',
    ],
  },
  {
    key: 'shopping',
    label: '服饰购物',
    ids: [
      'cat_shopping', 'shopping', 'shoes', 'handbag', 'jewelry',
      'glasses', 'online_shopping', 'supermarket', 'express_service', 'lottery',
    ],
  },
  {
    key: 'digital',
    label: '数码',
    ids: [
      'digital', 'phone', 'laptop', 'headphones', 'camera',
      'appliance', 'subscription', 'broadband', 'communication',
    ],
  },
  {
    key: 'travel',
    label: '交通',
    ids: [
      'cat_travel', 'flight', 'train_flight', 'subway', 'bus',
      'transport', 'bike_commute', 'parking', 'fuel_parking', 'ev_charge',
    ],
  },
  {
    key: 'car',
    label: '汽车',
    ids: [
      'parking', 'fuel_parking', 'ev_charge', 'car_wash', 'car_repair',
      'car_insurance', 'highway_toll', 'fine_ticket', 'car_loan',
    ],
  },
  {
    key: 'leisure',
    label: '娱乐',
    ids: [
      'cat_leisure', 'game_recharge', 'ktv', 'fitness', 'entertainment',
      'mahjong', 'amusement', 'party', 'subscription', 'toy',
      'concert', 'blind_box', 'board_game', 'photography',
    ],
  },
  {
    key: 'trip',
    label: '旅游出差',
    ids: [
      'cat_trip', 'hotel', 'ticket', 'trip_gear', 'flight',
      'train_flight', 'camera', 'photography', 'reimburse',
    ],
  },
  {
    key: 'social',
    label: '社交家人',
    ids: [
      'cat_social', 'social', 'family_care', 'dating', 'red_packet_out',
      'gift', 'wedding', 'party', 'baby',
    ],
  },
  {
    key: 'pet',
    label: '宠物',
    ids: ['pet', 'pet_food', 'pet_groom', 'pet_vet'],
  },
  {
    key: 'baby',
    label: '育儿',
    ids: ['baby', 'milk_powder', 'diaper', 'stroller', 'toy'],
  },
  {
    key: 'medical',
    label: '医疗',
    ids: [
      'cat_medical', 'medical', 'hospital', 'pharmacy', 'checkup',
      'supplement', 'medical_insurance',
    ],
  },
  {
    key: 'education',
    label: '学习校园',
    ids: [
      'cat_education', 'training', 'tuition', 'education', 'stationery',
      'exam', 'allowance',
    ],
  },
  {
    key: 'income',
    label: '收入理财',
    ids: [
      'cat_work_income', 'salary', 'bonus', 'allowance', 'side_income',
      'reimburse', 'cat_asset_income', 'investment', 'interest', 'secondhand',
      'cat_social_income', 'red_packet', 'refund', 'stock', 'gold',
      'piggy_bank', 'loan_repay', 'insurance', 'cat_other_income',
    ],
  },
  {
    key: 'other',
    label: '其他',
    ids: [
      'cat_other_expense', 'cat_other_income', 'piggy_bank', 'loan_repay', 'insurance',
      'lottery', 'gift', 'flower_plant',
    ],
  },
]

/**
 * 旧版类目 key 与旧版矢量 iconName -> 默认彩绘类目图片库 ID 映射，
 * 确保全量历史账单与用户历史自建类目零迁移自动升级为精美彩绘图标。
 */
export const CATEGORY_ICON_ID_ALIASES = {
  // 兜底 & 旧一级大类
  other_expense: 'cat_other_expense',
  other_income: 'cat_other_income',
  cat_housing: 'housing',
  cat_pet: 'pet',
  cat_finance: 'loan_repay',
  // 旧矢量 iconName 语义映射
  utensils: 'dining',
  bowl: 'breakfast',
  cake: 'dessert',
  wine: 'alcohol',
  flame: 'hotpot',
  apple: 'fruit',
  car: 'transport',
  bike: 'bike_commute',
  train: 'train_flight',
  plane: 'flight',
  travel: 'flight',
  fuel: 'fuel_parking',
  grocery: 'supermarket',
  'shopping-cart': 'online_shopping',
  'shopping-bag': 'cat_shopping',
  sofa: 'home_furnish',
  package: 'express_service',
  home: 'housing',
  droplet: 'water_fee',
  zap: 'electricity',
  wifi: 'broadband',
  smartphone: 'phone',
  wrench: 'car_repair',
  shirt: 'shopping',
  sparkles: 'cat_beauty',
  film: 'entertainment',
  gamepad: 'game_recharge',
  music: 'ktv',
  dumbbell: 'fitness',
  trophy: 'fitness',
  crown: 'subscription',
  bed: 'hotel',
  compass: 'cat_trip',
  'heart-pulse': 'checkup',
  pill: 'pharmacy',
  'book-open': 'education',
  'graduation-cap': 'tuition',
  'pen-tool': 'stationery',
  'paw-print': 'pet',
  heart: 'family_care',
  landmark: 'loan_repay',
  shield: 'insurance',
  percent: 'interest',
  briefcase: 'side_income',
  coins: 'allowance',
  'piggy-bank': 'piggy_bank',
  wallet: 'allowance',
  'credit-card': 'loan_repay',
  users: 'social',
  user: 'family_care',
  tag: 'cat_other_expense',
  book: 'education',
  'trending-up': 'investment',
  'trending-down': 'cat_other_expense',
  grid: 'cat_other_expense',
  layers: 'cat_other_expense',
}

export function normalizeLibraryIconId(rawId) {
  const k = String(rawId || '').trim().toLowerCase()
  if (!k) return ''
  if (DEFAULT_CATEGORY_LIBRARY_MAP[k]) return k
  if (CATEGORY_ICON_ID_ALIASES[k] && DEFAULT_CATEGORY_LIBRARY_MAP[CATEGORY_ICON_ID_ALIASES[k]]) {
    return CATEGORY_ICON_ID_ALIASES[k]
  }
  return ''
}

export function isDefaultLibraryIconUrl(url) {
  const s = String(url || '').trim()
  return Boolean(s && s.startsWith(DEFAULT_CATEGORY_LIBRARY_BASE_URL + '/'))
}

export function extractDefaultLibraryIconId(url) {
  if (!isDefaultLibraryIconUrl(url)) return ''
  const tail = String(url).slice(DEFAULT_CATEGORY_LIBRARY_BASE_URL.length + 1).split('?')[0]
  const id = tail.replace(/\.(png|webp|jpg|jpeg)$/i, '').toLowerCase()
  return normalizeLibraryIconId(id)
}

/**
 * 解析任意类目对应的默认彩绘类目库 ID（永不返回空，兜底 cat_other_expense / cat_other_income）
 */
export function resolveDefaultLibraryIconId({ key = '', iconName = '', parentKey = '', type = '', name = '' } = {}) {
  const fromKey = normalizeLibraryIconId(key)
  if (fromKey) return fromKey

  const cleanIconName = String(iconName || '').trim().toLowerCase()
  const isGenericIconName = GENERIC_FALLBACK_ICON_NAMES.has(cleanIconName)
  if (!isGenericIconName) {
    const fromIcon = normalizeLibraryIconId(cleanIconName)
    if (fromIcon) return fromIcon
  }

  const cleanName = String(name || '').trim().toLowerCase()
  if (cleanName && DEFAULT_CATEGORY_LIBRARY_LABEL_MAP[cleanName]) {
    return DEFAULT_CATEGORY_LIBRARY_LABEL_MAP[cleanName]
  }

  const fromParent = normalizeLibraryIconId(parentKey)
  if (fromParent) return fromParent

  if (String(type || '').toUpperCase() === 'INCOME' || String(parentKey || '').includes('income')) {
    return 'cat_other_income'
  }
  return 'cat_other_expense'
}

export function resolveDefaultLibraryIconUrl(opts = {}) {
  const id = resolveDefaultLibraryIconId(opts)
  return defaultLibraryIconUrl(id)
}

export function getLibraryItemsForSection(sectionKey) {
  const sec = CATEGORY_LIBRARY_SECTIONS.find((s) => s.key === sectionKey) || CATEGORY_LIBRARY_SECTIONS[0]
  const seen = new Set()
  const list = []
  for (const id of sec.ids) {
    if (seen.has(id)) continue
    const item = DEFAULT_CATEGORY_LIBRARY_MAP[id]
    if (!item) continue
    seen.add(id)
    list.push(item)
  }
  return list
}

export function searchDefaultLibraryIcons(keyword) {
  const q = String(keyword || '').trim().toLowerCase()
  if (!q) return DEFAULT_CATEGORY_LIBRARY_ITEMS
  return DEFAULT_CATEGORY_LIBRARY_ITEMS.filter(
    (item) =>
      item.label.toLowerCase().includes(q) ||
      item.id.includes(q) ||
      item.keywords.toLowerCase().includes(q)
  )
}

// 当主题已配置完整二级 itemIcons 时，以下一级大类图与对应二级图视觉高度重合，在「当前主题」选图网格中自动折叠去重
const REDUNDANT_GROUP_IF_SUB_EXISTS = {
  cat_food: ['dining'],
  cat_housing: ['housing'],
  cat_leisure: ['game_recharge'],
  cat_education: ['stationery', 'education'],
  cat_social: ['social'],
  cat_finance: ['interest', 'loan_repay'],
  cat_other_expense: ['other_expense'],
  cat_work_income: ['salary'],
  cat_social_income: ['red_packet_out', 'red_packet'],
  cat_other_income: ['other_income'],
}

/**
 * 从当前激活的官方主题包或类目皮肤中提取「主题专属个性图片类目库」供类目选择器展示
 */
export function buildThemeLibraryItems(skinOrPack, sourceLabel = '') {
  if (!skinOrPack || typeof skinOrPack !== 'object') return []
  const skin =
    skinOrPack.categorySkin && typeof skinOrPack.categorySkin === 'object'
      ? skinOrPack.categorySkin
      : skinOrPack
  const out = []
  const seenUrls = new Set()
  const seenIds = new Set()
  const seenLabels = new Set()

  const itemIconsObj = skin.itemIcons && typeof skin.itemIcons === 'object' ? skin.itemIcons : {}
  const groupIconsObj = skin.groupIcons && typeof skin.groupIcons === 'object' ? skin.groupIcons : {}
  const hasItemIcons = Object.keys(itemIconsObj).length > 0

  const normalizeUrlKey = (u) => String(u || '').trim().split('?')[0].toLowerCase()

  const pushEntry = (rawKey, rawUrl, fallbackLabel = '') => {
    const url = typeof rawUrl === 'string' ? rawUrl.trim() : ''
    const urlKey = normalizeUrlKey(url)
    if (!url || !urlKey || seenUrls.has(urlKey)) return

    const rawClean = String(rawKey || '').trim().toLowerCase()
    const normalizedId = normalizeLibraryIconId(rawClean === 'sem_parking' ? 'parking' : rawClean)
    const id = normalizedId || rawClean || `theme_${out.length + 1}`
    const meta = normalizedId ? DEFAULT_CATEGORY_LIBRARY_MAP[normalizedId] : null
    const label = String(meta?.label || fallbackLabel || rawKey || `主题${out.length + 1}`).trim()

    // 同一图库网格内禁止出现重复 ID 或重复中文名称（避免「其他支出」「其他收入」「红包」等重复出现）
    if (seenIds.has(id) || (label && seenLabels.has(label))) return

    seenUrls.add(urlKey)
    seenIds.add(id)
    if (label) seenLabels.add(label)

    out.push({
      id,
      label,
      keywords: `${meta?.keywords || ''} ${sourceLabel || skin.name || ''}`.trim(),
      url,
      isThemeIcon: true,
      sourceName: sourceLabel || skin.name || '主题专属',
    })
  }

  // 1. 优先展示不重复的精细二级场景图标（并跳过 red_packet / red_packet_out 同款红包双生项）
  for (const [k, url] of Object.entries(itemIconsObj)) {
    const lk = String(k || '').trim().toLowerCase()
    if (lk === 'red_packet' && itemIconsObj.red_packet_out) continue
    pushEntry(lk, url)
  }

  // 2. 补充与二级画面风格不同的一级大类图（若该主题仅有大类图无二级图，则全部展示）
  for (const [k, url] of Object.entries(groupIconsObj)) {
    const lk = String(k || '').trim().toLowerCase()
    if (hasItemIcons && REDUNDANT_GROUP_IF_SUB_EXISTS[lk]) {
      const covered = REDUNDANT_GROUP_IF_SUB_EXISTS[lk].some((subKey) => Boolean(itemIconsObj[subKey]))
      if (covered) continue
    }
    pushEntry(lk, url)
  }

  // 3. 补充 palette 中的独立扩展贴纸（如 sem_parking 停车费等）
  if (Array.isArray(skin.palette)) {
    for (const p of skin.palette) {
      if (!p?.url) continue
      const pk = String(p.id || '').trim().toLowerCase()
      if (hasItemIcons && REDUNDANT_GROUP_IF_SUB_EXISTS[pk]) {
        const covered = REDUNDANT_GROUP_IF_SUB_EXISTS[pk].some((subKey) => Boolean(itemIconsObj[subKey]))
        if (covered) continue
      }
      pushEntry(pk, p.url, p.label || '主题贴纸')
    }
  }

  // 4. 补充主题特色装饰贴纸
  if (skinOrPack.stickers && typeof skinOrPack.stickers === 'object') {
    let idx = 0
    for (const [k, url] of Object.entries(skinOrPack.stickers)) {
      pushEntry(`sticker_${++idx}`, url, k || `贴纸${idx}`)
    }
  }
  return out
}
