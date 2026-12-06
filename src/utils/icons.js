/**
 * 统一线性 SVG 图标库（Lucide 风格 24x24）。
 * 动态注入颜色后编码为纯 ASCII Base64 Data URI，兼容微信小程序 iOS/Android/开发者工具。
 */

const ICON_PATHS = {
  // 导航与操作
  list: '<line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><circle cx="3.5" cy="6" r="1" fill="{color}" stroke="none"/><circle cx="3.5" cy="12" r="1" fill="{color}" stroke="none"/><circle cx="3.5" cy="18" r="1" fill="{color}" stroke="none"/>',
  calendar: '<rect x="3" y="4" width="18" height="18" rx="2.5"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>',
  mic: '<rect x="9" y="2" width="6" height="11" rx="3"/><path d="M5 10a7 7 0 0 0 14 0"/><line x1="12" y1="17" x2="12" y2="21"/><line x1="8.5" y1="21" x2="15.5" y2="21"/>',
  keyboard: '<rect x="2" y="5" width="20" height="14" rx="2.5"/><line x1="6" y1="9" x2="6.01" y2="9"/><line x1="10" y1="9" x2="10.01" y2="9"/><line x1="14" y1="9" x2="14.01" y2="9"/><line x1="18" y1="9" x2="18.01" y2="9"/><line x1="6" y1="12.5" x2="6.01" y2="12.5"/><line x1="18" y1="12.5" x2="18.01" y2="12.5"/><line x1="8.5" y1="15.5" x2="15.5" y2="15.5"/>',
  sparkles: '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3z"/><path d="M19 3l.7 1.8L21.5 5.5l-1.8.7L19 8l-.7-1.8-1.8-.7 1.8-.7L19 3z"/>',
  calculator: '<rect x="4" y="2" width="16" height="20" rx="2.5"/><rect x="8" y="6" width="8" height="3.5" rx="1"/><line x1="8" y1="13.5" x2="8.01" y2="13.5"/><line x1="12" y1="13.5" x2="12.01" y2="13.5"/><line x1="16" y1="13.5" x2="16.01" y2="13.5"/><line x1="8" y1="17.5" x2="8.01" y2="17.5"/><line x1="12" y1="17.5" x2="12.01" y2="17.5"/><line x1="16" y1="17.5" x2="16.01" y2="17.5"/>',
  "chart-bar": '<line x1="4" y1="20" x2="20" y2="20"/><rect x="5.5" y="12" width="3" height="8" rx="1"/><rect x="10.5" y="6" width="3" height="14" rx="1"/><rect x="15.5" y="9.5" width="3" height="10.5" rx="1"/>',
  "pie-chart": '<path d="M21.21 15.89A10 10 0 1 1 8 2.83"/><path d="M22 12A10 10 0 0 0 12 2v10z"/>',
  flame: '<path d="M12 3c.5 3.5-2 5.5-2 8.5a3.5 3.5 0 0 0 7 0c0-2-1-3.5-2-5 2.5 1.5 4 4.2 4 7.2a7 7 0 1 1-14 0c0-4 2.8-7.5 7-10.7z"/>',
  lightbulb: '<path d="M9 18h6"/><path d="M10 21h4"/><path d="M12 2a7 7 0 0 0-4 12.7c.6.5 1 1.2 1 2v.3h6v-.3c0-.8.4-1.5 1-2A7 7 0 0 0 12 2z"/>',
  wallet: '<path d="M19 7V5a2 2 0 0 0-2-2H5a2 2 0 0 0 0 4h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5"/><circle cx="16.5" cy="13.5" r="1.2" fill="{color}" stroke="none"/>',
  "credit-card": '<rect x="2" y="5" width="20" height="14" rx="2.5"/><line x1="2" y1="10" x2="22" y2="10"/><line x1="6" y1="15" x2="10" y2="15"/>',
  users: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
  plus: '<line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/>',
  book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>',
  edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 1 1 3 3L7 19l-4 1 1-4Z"/>',
  image: '<rect x="3" y="3" width="18" height="18" rx="2.5"/><circle cx="8.5" cy="8.5" r="1.5"/><path d="M21 15l-5-5L5 21"/>',
  palette: '<circle cx="13.5" cy="6.5" r=".7" fill="{color}" stroke="none"/><circle cx="17.5" cy="10.5" r=".7" fill="{color}" stroke="none"/><circle cx="8.5" cy="7.5" r=".7" fill="{color}" stroke="none"/><circle cx="6.5" cy="12.5" r=".7" fill="{color}" stroke="none"/><path d="M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.93 0 1.5-.75 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c3.31 0 6-2.69 6-6 0-4.96-4.49-9-10-9z"/>',
  scale: '<line x1="12" y1="3" x2="12" y2="21"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="4" y1="7" x2="20" y2="7"/><path d="M5 7l-2.5 6a3 3 0 0 0 5 0L5 7z"/><path d="M19 7l-2.5 6a3 3 0 0 0 5 0L19 7z"/>',
  sliders: '<line x1="4" y1="6" x2="20" y2="6"/><circle cx="9" cy="6" r="2" fill="#ffffff"/><line x1="4" y1="12" x2="20" y2="12"/><circle cx="15" cy="12" r="2" fill="#ffffff"/><line x1="4" y1="18" x2="20" y2="18"/><circle cx="10" cy="18" r="2" fill="#ffffff"/>',
  "trending-up": '<polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/>',
  "trending-down": '<polyline points="22 17 13.5 8.5 8.5 13.5 2 7"/><polyline points="16 17 22 17 22 11"/>',
  clock: '<circle cx="12" cy="12" r="9"/><polyline points="12 7 12 12 15.5 14"/>',
  coins: '<circle cx="9" cy="9" r="6"/><path d="M18.09 10.37A6 6 0 1 1 10.34 18"/><path d="M7 6h1v4"/>',
  "file-text": '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/>',
  lock: '<rect x="5" y="11" width="14" height="10" rx="2"/><path d="M8 11V7a4 4 0 0 1 8 0v4"/>',
  share: '<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><line x1="8.59" y1="13.51" x2="15.42" y2="17.49"/><line x1="15.41" y1="6.51" x2="8.59" y2="10.49"/>',
  search: '<circle cx="11" cy="11" r="7.5"/><line x1="20" y1="20" x2="16.4" y2="16.4"/>',
  target: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1.5" fill="{color}" stroke="none"/>',
  repeat: '<polyline points="17 2 21 6 17 10"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 22 3 18 7 14"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/>',
  download: '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="15" x2="12" y2="3"/>',
  tag: '<path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82z"/><circle cx="7" cy="7" r="1.3" fill="{color}" stroke="none"/>',
  "check-circle": '<path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"/><polyline points="22 4 12 14.01 9 11.01"/>',
  "rotate-ccw": '<polyline points="1 4 1 10 7 10"/><path d="M3.51 15a9 9 0 1 0 2.13-9.36L1 10"/>',
  "arrow-right": '<line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/>',
  heart: '<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>',
  car: '<path d="M5 17h14v-5l-2-5H7l-2 5v5z"/><circle cx="7.5" cy="14.5" r="1" fill="{color}" stroke="none"/><circle cx="16.5" cy="14.5" r="1" fill="{color}" stroke="none"/><line x1="5.5" y1="12" x2="18.5" y2="12"/>',
  music: '<path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/>',
  gift: '<rect x="3" y="8" width="18" height="4" rx="1"/><path d="M12 8v13"/><path d="M19 12v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7"/><path d="M7.5 8a2.5 2.5 0 0 1 0-5C10 3 12 8 12 8s2-5 4.5-5a2.5 2.5 0 0 1 0 5"/>',
  trash: '<polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/>',
  x: '<line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/>',

  // 支出分类
  dining: '<path d="M3 2v7c0 1.66 1.34 3 3 3h1v10"/><line x1="6" y1="2" x2="6" y2="9"/><line x1="9" y1="2" x2="9" y2="9"/><path d="M18 2v20"/><path d="M18 2c-2.2 0-4 2.2-4 5.5S15.8 13 18 13"/>',
  drink: '<path d="M17 8h1a4 4 0 0 1 0 8h-1"/><path d="M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V8z"/><line x1="6" y1="2" x2="6" y2="4"/><line x1="10" y1="2" x2="10" y2="4"/><line x1="14" y1="2" x2="14" y2="4"/>',
  fresh_produce: '<path d="M12 6.5C12 4 14 2.5 16.5 2.5c0 2.5-1.5 4-4.5 4z"/><path d="M12 6.5c-4.5 0-7.5 3.2-7.5 7.5 0 4 2.8 7.5 5.5 7.5 1 0 1.4-.5 2-.5s1 .5 2 .5c2.7 0 5.5-3.5 5.5-7.5 0-4.3-3-7.5-7.5-7.5z"/>',
  daily_goods: '<path d="M9 3h6"/><path d="M12 3v3"/><rect x="6.5" y="8" width="11" height="13" rx="2.5"/><path d="M10 6h4v2h-4z"/><line x1="9.5" y1="13" x2="14.5" y2="13"/>',
  grocery: '<circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M2 3h3l2.4 11.2a2 2 0 0 0 2 1.6h8.7a2 2 0 0 0 1.9-1.5L21.5 7H6"/>',
  transport: '<path d="M5 17h14v-5l-2-5H7l-2 5v5z"/><path d="M5 17v2"/><path d="M19 17v2"/><circle cx="7.5" cy="14.5" r="1" fill="{color}" stroke="none"/><circle cx="16.5" cy="14.5" r="1" fill="{color}" stroke="none"/><line x1="5.5" y1="12" x2="18.5" y2="12"/>',
  housing: '<path d="M3 10.5L12 3l9 7.5"/><path d="M5 9.5V20a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9.5"/><path d="M9.5 21v-6h5v6"/>',
  shopping: '<path d="M6 7h12l1 13a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 20L6 7z"/><path d="M9 7V6a3 3 0 0 1 6 0v1"/>',
  digital: '<rect x="3" y="4" width="18" height="12" rx="2"/><line x1="2" y1="20" x2="22" y2="20"/><line x1="9" y1="16" x2="9" y2="20"/><line x1="15" y1="16" x2="15" y2="20"/>',
  entertainment: '<rect x="2" y="7" width="20" height="11" rx="5"/><line x1="6.5" y1="12.5" x2="10.5" y2="12.5"/><line x1="8.5" y1="10.5" x2="8.5" y2="14.5"/><circle cx="15.5" cy="11.5" r="1" fill="{color}" stroke="none"/><circle cx="17.5" cy="13.5" r="1" fill="{color}" stroke="none"/>',
  communication: '<rect x="6" y="2" width="12" height="20" rx="2.5"/><line x1="11" y1="18" x2="13" y2="18"/>',
  medical: '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/><line x1="12" y1="8.5" x2="12" y2="14.5"/><line x1="9" y1="11.5" x2="15" y2="11.5"/>',
  travel: '<path d="M17.8 19.2L16 11l3.5-3.5C21 6 21.5 4 21 3c-1-.5-3 0-4.5 1.5L13 8 4.8 6.2c-.5-.1-.9.1-1.1.5l-.3.5c-.2.5-.1 1 .3 1.3L9 12l-2 3H4l-1 1 3 2 2 3 1-1v-3l3-2 3.5 5.3c.3.4.8.5 1.3.3l.5-.2c.4-.3.6-.7.5-1.2z"/>',
  social: '<rect x="3" y="8" width="18" height="4" rx="1"/><path d="M12 8v13"/><path d="M19 12v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7"/><path d="M7.5 8a2.5 2.5 0 0 1 0-5C10 3 12 8 12 8s2-5 4.5-5a2.5 2.5 0 0 1 0 5"/>',
  education: '<path d="M2 4h7a3 3 0 0 1 3 3v13a2 2 0 0 0-2-2H2V4z"/><path d="M22 4h-7a3 3 0 0 0-3 3v13a2 2 0 0 1 2-2h8V4z"/>',
  pet: '<circle cx="6.5" cy="9.5" r="2"/><circle cx="17.5" cy="9.5" r="2"/><circle cx="10" cy="5.5" r="2"/><circle cx="14" cy="5.5" r="2"/><path d="M12 11c-3 0-5.5 2.2-5.5 5 0 1.8 1.4 3 3.2 3 1 0 1.8-.4 2.3-.4s1.3.4 2.3.4c1.8 0 3.2-1.2 3.2-3 0-2.8-2.5-5-5.5-5z"/>',
  other_expense: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/>',

  // 收入分类
  salary: '<rect x="2" y="7" width="20" height="14" rx="2.5"/><path d="M16 7V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v2"/><line x1="2" y1="13" x2="22" y2="13"/>',
  bonus: '<circle cx="12" cy="8.5" r="5.5"/><path d="M8.5 13.5L7 22l5-3 5 3-1.5-8.5"/>',
  reimburse: '<polyline points="17 1 21 5 17 9"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 23 3 19 7 15"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/>',
  side_income: '<polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>',
  investment: '<polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/>',
  red_packet: '<rect x="3" y="4" width="18" height="16" rx="2.5"/><path d="M3 8l9 5 9-5"/><circle cx="12" cy="13" r="1.5"/>',
  other_income: '<circle cx="12" cy="12" r="9"/><path d="M9.5 8.5L12 12l2.5-3.5"/><line x1="9" y1="13" x2="15" y2="13"/><line x1="9" y1="16" x2="15" y2="16"/><line x1="12" y1="12" x2="12" y2="18"/>',

  // 一级大类别名映射
  utensils: '<path d="M3 2v7c0 1.66 1.34 3 3 3h1v10"/><line x1="6" y1="2" x2="6" y2="9"/><line x1="9" y1="2" x2="9" y2="9"/><path d="M18 2v20"/><path d="M18 2c-2.2 0-4 2.2-4 5.5S15.8 13 18 13"/>',
  home: '<path d="M3 10.5L12 3l9 7.5"/><path d="M5 9.5V20a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9.5"/><path d="M9.5 21v-6h5v6"/>',
  "shopping-bag": '<path d="M6 7h12l1 13a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 20L6 7z"/><path d="M9 7V6a3 3 0 0 1 6 0v1"/>',
  gamepad: '<rect x="2" y="7" width="20" height="11" rx="5"/><line x1="6.5" y1="12.5" x2="10.5" y2="12.5"/><line x1="8.5" y1="10.5" x2="8.5" y2="14.5"/><circle cx="15.5" cy="11.5" r="1" fill="{color}" stroke="none"/><circle cx="17.5" cy="13.5" r="1" fill="{color}" stroke="none"/>',
  "heart-pulse": '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/><line x1="12" y1="8.5" x2="12" y2="14.5"/><line x1="9" y1="11.5" x2="15" y2="11.5"/>',
  "book-open": '<path d="M2 4h7a3 3 0 0 1 3 3v13a2 2 0 0 0-2-2H2V4z"/><path d="M22 4h-7a3 3 0 0 0-3 3v13a2 2 0 0 1 2-2h8V4z"/>',
  "paw-print": '<circle cx="6.5" cy="9.5" r="2"/><circle cx="17.5" cy="9.5" r="2"/><circle cx="10" cy="5.5" r="2"/><circle cx="14" cy="5.5" r="2"/><path d="M12 11c-3 0-5.5 2.2-5.5 5 0 1.8 1.4 3 3.2 3 1 0 1.8-.4 2.3-.4s1.3.4 2.3.4c1.8 0 3.2-1.2 3.2-3 0-2.8-2.5-5-5.5-5z"/>',
  briefcase: '<rect x="2" y="7" width="20" height="14" rx="2.5"/><path d="M16 7V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v2"/><line x1="2" y1="13" x2="22" y2="13"/>',
};

const CATEGORY_THEME = {
  // 一级大类视觉主题
  cat_food: { icon: "dining", color: "#ea580c", bg: "#fff3eb" },
  cat_life: { icon: "housing", color: "#0d9488", bg: "#e8faf7" },
  cat_travel: { icon: "transport", color: "#2563eb", bg: "#edf4ff" },
  cat_shopping: { icon: "shopping", color: "#db2777", bg: "#fdf0f7" },
  cat_leisure: { icon: "entertainment", color: "#7c3aed", bg: "#f4f0ff" },
  cat_medical: { icon: "medical", color: "#dc2626", bg: "#fef0f0" },
  cat_education: { icon: "education", color: "#4f46e5", bg: "#f0f1ff" },
  cat_pet: { icon: "pet", color: "#9333ea", bg: "#f8f0ff" },
  cat_other_expense: { icon: "other_expense", color: "#64748b", bg: "#f2f5f9" },
  cat_work_income: { icon: "salary", color: "#059669", bg: "#ebfbf4" },
  cat_asset_income: { icon: "investment", color: "#0284c7", bg: "#ecf7fe" },
  cat_other_income: { icon: "other_income", color: "#d97706", bg: "#fff9e8" },

  // 二级细分类目视觉主题
  dining: { icon: "dining", color: "#ea580c", bg: "#fff3eb" },
  drink: { icon: "drink", color: "#d97706", bg: "#fef6e6" },
  fresh_produce: { icon: "fresh_produce", color: "#16a34a", bg: "#edf9f1" },
  daily_goods: { icon: "daily_goods", color: "#0d9488", bg: "#e8faf7" },
  grocery: { icon: "grocery", color: "#16a34a", bg: "#edf9f1" },
  transport: { icon: "transport", color: "#2563eb", bg: "#edf4ff" },
  housing: { icon: "housing", color: "#0891b2", bg: "#eaf9fb" },
  shopping: { icon: "shopping", color: "#db2777", bg: "#fdf0f7" },
  digital: { icon: "digital", color: "#2563eb", bg: "#eef5ff" },
  entertainment: { icon: "entertainment", color: "#7c3aed", bg: "#f4f0ff" },
  communication: { icon: "communication", color: "#0284c7", bg: "#ecf7fe" },
  medical: { icon: "medical", color: "#dc2626", bg: "#fef0f0" },
  travel: { icon: "travel", color: "#0ea5e9", bg: "#eef8ff" },
  social: { icon: "social", color: "#e11d48", bg: "#fff0f4" },
  education: { icon: "education", color: "#4f46e5", bg: "#f0f1ff" },
  pet: { icon: "pet", color: "#9333ea", bg: "#f8f0ff" },
  other_expense: { icon: "other_expense", color: "#64748b", bg: "#f2f5f9" },
  salary: { icon: "salary", color: "#059669", bg: "#ebfbf4" },
  bonus: { icon: "bonus", color: "#d97706", bg: "#fff9e8" },
  reimburse: { icon: "reimburse", color: "#0891b2", bg: "#eaf9fb" },
  side_income: { icon: "side_income", color: "#7c3aed", bg: "#f5f1ff" },
  investment: { icon: "investment", color: "#16a34a", bg: "#eefaf2" },
  red_packet: { icon: "red_packet", color: "#dc2626", bg: "#fef1f1" },
  other_income: { icon: "other_income", color: "#0d9488", bg: "#ecfbf8" },
};

const B64_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
const uriCache = new Map();

function encodeAsciiBase64(str) {
  let out = "";
  let i = 0;
  while (i < str.length) {
    const c1 = str.charCodeAt(i++) & 0xff;
    const has2 = i < str.length;
    const c2 = has2 ? str.charCodeAt(i++) & 0xff : 0;
    const has3 = i < str.length;
    const c3 = has3 ? str.charCodeAt(i++) & 0xff : 0;
    const triple = (c1 << 16) | (c2 << 8) | c3;
    out += B64_CHARS[(triple >> 18) & 63];
    out += B64_CHARS[(triple >> 12) & 63];
    out += has2 ? B64_CHARS[(triple >> 6) & 63] : "=";
    out += has3 ? B64_CHARS[triple & 63] : "=";
  }
  return out;
}

export const CUSTOM_CATEGORY_ICON_OPTIONS = [
  "tag", "heart", "car", "pet", "dining", "drink", "shopping",
  "housing", "travel", "music", "gift", "medical", "education", "coins",
];

export const CUSTOM_CATEGORY_COLOR_OPTIONS = [
  { color: "#ff6b9d", bg: "#fff0f6" },
  { color: "#ea580c", bg: "#fff3eb" },
  { color: "#16a34a", bg: "#edf9f1" },
  { color: "#2563eb", bg: "#edf4ff" },
  { color: "#7c3aed", bg: "#f4f0ff" },
  { color: "#0891b2", bg: "#eaf9fb" },
  { color: "#d97706", bg: "#fef6e6" },
  { color: "#e11d48", bg: "#fff0f4" },
];

const BOOK_ICON_VISUALS = {
  "📒": { icon: "book", color: "#ff6b9d", bg: "#fff0f6" },
  "💑": { icon: "heart", color: "#e11d48", bg: "#fff0f4" },
  "🏠": { icon: "housing", color: "#0891b2", bg: "#eaf9fb" },
  "✈️": { icon: "travel", color: "#0ea5e9", bg: "#eef8ff" },
  "🍲": { icon: "dining", color: "#ea580c", bg: "#fff3eb" },
  "👨‍👩‍👧": { icon: "users", color: "#7c3aed", bg: "#f4f0ff" },
  "🎉": { icon: "gift", color: "#d97706", bg: "#fef6e6" },
  "💼": { icon: "salary", color: "#059669", bg: "#ebfbf4" },
};

export function getBookVisual(rawIcon, isPersonal = false) {
  if (rawIcon && BOOK_ICON_VISUALS[rawIcon]) {
    return BOOK_ICON_VISUALS[rawIcon];
  }
  return isPersonal
    ? { icon: "book", color: "#ff6b9d", bg: "#fff0f6" }
    : { icon: "users", color: "#4e8587", bg: "#ebf7f7" };
}

export function getCategoryVisual(categoryKey, customCategories = []) {
  if (CATEGORY_THEME[categoryKey]) {
    return CATEGORY_THEME[categoryKey];
  }
  if (Array.isArray(customCategories) && customCategories.length) {
    const hit = customCategories.find((c) => c && c.key === categoryKey);
    if (hit) {
      return {
        icon: ICON_PATHS[hit.iconName] ? hit.iconName : "tag",
        color: hit.color || "#ff6b9d",
        bg: hit.bgColor || "#fff0f6",
      };
    }
  }
  if (String(categoryKey || "").startsWith("custom_") || String(categoryKey || "").startsWith("cat_custom_")) {
    return { icon: "tag", color: "#ff6b9d", bg: "#fff0f6" };
  }
  return CATEGORY_THEME.other_expense;
}

export function getSvgIconDataUri(name, color = "#5a7c9a", strokeWidth = 2) {
  const safeName = ICON_PATHS[name] ? name : "other_expense";
  const safeColor = /^#[0-9a-fA-F]{6}$/.test(String(color || "")) ? color : "#5a7c9a";
  const key = `${safeName}|${safeColor}|${strokeWidth}`;
  if (uriCache.has(key)) return uriCache.get(key);

  const inner = ICON_PATHS[safeName].replace(/\{color\}/g, safeColor);
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="${safeColor}" stroke-width="${strokeWidth}" stroke-linecap="round" stroke-linejoin="round">${inner}</svg>`;
  const uri = `data:image/svg+xml;base64,${encodeAsciiBase64(svg)}`;
  uriCache.set(key, uri);
  return uri;
}
