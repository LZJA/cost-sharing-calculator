/**
 * 统一线性 SVG 图标库（Lucide 风格 24x24）。
 * 动态注入颜色后编码为纯 ASCII Base64 Data URI，兼容微信小程序 iOS/Android/开发者工具。
 */

export const ICON_PATHS = {
  // 导航与操作
  list: '<line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><circle cx="3.5" cy="6" r="1" fill="{color}" stroke="none"/><circle cx="3.5" cy="12" r="1" fill="{color}" stroke="none"/><circle cx="3.5" cy="18" r="1" fill="{color}" stroke="none"/>',
  calendar: '<rect x="3" y="4" width="18" height="18" rx="2.5"/><line x1="16" y1="2" x2="16" y2="6"/><line x1="8" y1="2" x2="8" y2="6"/><line x1="3" y1="10" x2="21" y2="10"/>',
  mic: '<rect x="9" y="2" width="6" height="11" rx="3"/><path d="M5 10a7 7 0 0 0 14 0"/><line x1="12" y1="17" x2="12" y2="21"/><line x1="8.5" y1="21" x2="15.5" y2="21"/>',
  keyboard: '<rect x="2" y="5" width="20" height="14" rx="2.5"/><line x1="6" y1="9" x2="6.01" y2="9"/><line x1="10" y1="9" x2="10.01" y2="9"/><line x1="14" y1="9" x2="14.01" y2="9"/><line x1="18" y1="9" x2="18.01" y2="9"/><line x1="6" y1="12.5" x2="6.01" y2="12.5"/><line x1="18" y1="12.5" x2="18.01" y2="12.5"/><line x1="8.5" y1="15.5" x2="15.5" y2="15.5"/>',
  sparkles: '<path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9L12 3z" fill="{color}" fill-opacity="0.16"/><path d="M19 3l.7 1.8L21.5 5.5l-1.8.7L19 8l-.7-1.8-1.8-.7 1.8-.7L19 3z" fill="{color}" stroke="none"/>',
  calculator: '<rect x="4" y="2" width="16" height="20" rx="2.5"/><rect x="8" y="6" width="8" height="3.5" rx="1"/><line x1="8" y1="13.5" x2="8.01" y2="13.5"/><line x1="12" y1="13.5" x2="12.01" y2="13.5"/><line x1="16" y1="13.5" x2="16.01" y2="13.5"/><line x1="8" y1="17.5" x2="8.01" y2="17.5"/><line x1="12" y1="17.5" x2="12.01" y2="17.5"/><line x1="16" y1="17.5" x2="16.01" y2="17.5"/>',
  "chart-bar": '<line x1="4" y1="20" x2="20" y2="20"/><rect x="5.5" y="12" width="3" height="8" rx="1"/><rect x="10.5" y="6" width="3" height="14" rx="1"/><rect x="15.5" y="9.5" width="3" height="10.5" rx="1"/>',
  "pie-chart": '<path d="M21.21 15.89A10 10 0 1 1 8 2.83"/><path d="M22 12A10 10 0 0 0 12 2v10z"/>',
  "budget-pie": '<path d="M11 5.2A7.8 7.8 0 1 0 18.8 13H11V5.2Z" fill="{color}" fill-opacity="0.16"/><path d="M13.5 3A7.5 7.5 0 0 1 21 10.5H13.5V3Z" fill="{color}" fill-opacity="0.34"/>',
  "wallet-purse": '<path d="M5.5 7.5V6a2.2 2.2 0 0 1 2.2-2.2h8.6a2.2 2.2 0 0 1 2.2 2.2v1.5"/><rect x="3" y="7.5" width="18" height="12.8" rx="3.2" fill="{color}" fill-opacity="0.15"/><path d="M21 11.4h-4.6a2.5 2.5 0 0 0 0 5H21v-5Z" fill="{color}" fill-opacity="0.30"/><circle cx="16.8" cy="13.9" r="1.15" fill="{color}" stroke="none"/>',
  flame: '<path d="M12 3c.5 3.5-2 5.5-2 8.5a3.5 3.5 0 0 0 7 0c0-2-1-3.5-2-5 2.5 1.5 4 4.2 4 7.2a7 7 0 1 1-14 0c0-4 2.8-7.5 7-10.7z"/>',
  lightbulb: '<path d="M9 18h6"/><path d="M10 21h4"/><path d="M12 2a7 7 0 0 0-4 12.7c.6.5 1 1.2 1 2v.3h6v-.3c0-.8.4-1.5 1-2A7 7 0 0 0 12 2z"/>',
  wallet: '<path d="M19 7V5a2 2 0 0 0-2-2H5a2 2 0 0 0 0 4h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5"/><circle cx="16.5" cy="13.5" r="1.2" fill="{color}" stroke="none"/>',
  "credit-card": '<rect x="2" y="5" width="20" height="14" rx="2.5"/><line x1="2" y1="10" x2="22" y2="10"/><line x1="6" y1="15" x2="10" y2="15"/>',
  users: '<path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M22 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>',
  user: '<path d="M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/>',
  receipt: '<path d="M4 2v20l2-1 2 1 2-1 2 1 2-1 2 1 2-1 2 1V2l-2 1-2-1-2 1-2-1-2 1-2-1-2 1Z"/><line x1="8" y1="8" x2="16" y2="8"/><line x1="8" y1="12" x2="16" y2="12"/><line x1="8" y1="16" x2="12" y2="16"/>',
  check: '<polyline points="20 6 9 17 4 12"/>',
  plus: '<line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/>',
  book: '<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/>',
  edit: '<path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 1 1 3 3L7 19l-4 1 1-4Z"/>',
  image: '<rect x="3" y="3.5" width="18" height="17" rx="3" fill="{color}" fill-opacity="0.12"/><circle cx="8.5" cy="9" r="1.6" fill="{color}" stroke="none"/><path d="M21 15.5l-4.6-4.6a1.4 1.4 0 0 0-2 0L6.5 19"/>',
  palette: '<path d="M12 2.5C6.75 2.5 2.5 6.75 2.5 12s4.25 9.5 9.5 9.5c1.1 0 1.8-.8 1.8-1.7 0-.45-.18-.85-.45-1.15-.25-.28-.4-.65-.4-1.05 0-.9.75-1.6 1.65-1.6H16.5c2.76 0 5-2.24 5-5 0-4.7-4.25-8.5-9.5-8.5z" fill="{color}" fill-opacity="0.14"/><circle cx="7.8" cy="11.2" r="1.25" fill="{color}" stroke="none"/><circle cx="10.4" cy="7.4" r="1.25" fill="{color}" stroke="none"/><circle cx="15" cy="7.8" r="1.25" fill="{color}" stroke="none"/><circle cx="17.2" cy="11.4" r="1.25" fill="{color}" stroke="none"/>',
  scale: '<line x1="12" y1="3" x2="12" y2="21"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="4" y1="7" x2="20" y2="7"/><path d="M5 7l-2.5 6a3 3 0 0 0 5 0L5 7z"/><path d="M19 7l-2.5 6a3 3 0 0 0 5 0L19 7z"/>',
  sliders: '<line x1="4" y1="6.5" x2="20" y2="6.5"/><circle cx="9.5" cy="6.5" r="2.2" fill="{color}"/><line x1="4" y1="12" x2="20" y2="12"/><circle cx="15.5" cy="12" r="2.2" fill="{color}"/><line x1="4" y1="17.5" x2="20" y2="17.5"/><circle cx="10" cy="17.5" r="2.2" fill="{color}"/>',
  "trending-up": '<polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/>',
  "trending-down": '<polyline points="22 17 13.5 8.5 8.5 13.5 2 7"/><polyline points="16 17 22 17 22 11"/>',
  clock: '<circle cx="12" cy="12" r="9"/><polyline points="12 7 12 12 15.5 14"/>',
  bell: '<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>',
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
  "chevron-left": '<polyline points="15 18 9 12 15 6"/>',
  "chevron-right": '<polyline points="9 18 15 12 9 6"/>',
  "chevron-down": '<polyline points="6 9 12 15 18 9"/>',
  heart: '<path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z"/>',
  car: '<path d="M5 17h14v-5l-2-5H7l-2 5v5z"/><circle cx="7.5" cy="14.5" r="1" fill="{color}" stroke="none"/><circle cx="16.5" cy="14.5" r="1" fill="{color}" stroke="none"/><line x1="5.5" y1="12" x2="18.5" y2="12"/>',
  music: '<path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/>',
  gift: '<rect x="3" y="8" width="18" height="4" rx="1"/><path d="M12 8v13"/><path d="M19 12v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7"/><path d="M7.5 8a2.5 2.5 0 0 1 0-5C10 3 12 8 12 8s2-5 4.5-5a2.5 2.5 0 0 1 0 5"/>',
  trash: '<polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6"/><path d="M14 11v6"/><path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"/>',
  eye: '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7-10-7-10-7z"/><circle cx="12" cy="12" r="3"/>',
  "eye-off": '<path d="M2 7.5a10.645 10.645 0 0 0 20 0"/><line x1="5.73" y1="12.45" x2="4" y2="14.5"/><line x1="9.72" y1="14.25" x2="9" y2="17.5"/><line x1="14.28" y1="14.25" x2="15" y2="17.5"/><line x1="18.27" y1="12.45" x2="20" y2="14.5"/>',
  "piggy-bank": '<path d="M19 5c-1.5 0-2.8 1.4-3 2-3.5-1.5-11-.3-11 5 0 1.8 0 3 2 4.5V20h4v-2h3v2h4v-4c1-.5 1.7-1 2-2h2v-4h-2c0-1-.5-1.5-1-2V5z"/><path d="M2 9v1c0 1.1.9 2 2 2h1"/><circle cx="16" cy="11" r="0.8" fill="{color}" stroke="none"/>',
  x: '<line x1="17.5" y1="6.5" x2="6.5" y2="17.5"/><line x1="6.5" y1="6.5" x2="17.5" y2="17.5"/>',
  grid: '<rect x="3" y="3" width="7.5" height="7.5" rx="2.2" fill="{color}" fill-opacity="0.22"/><rect x="13.5" y="3" width="7.5" height="7.5" rx="2.2"/><rect x="3" y="13.5" width="7.5" height="7.5" rx="2.2"/><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="2.2" fill="{color}" fill-opacity="0.12"/>',
  layers: '<polygon points="12 2 2 7 12 12 22 7 12 2"/><polyline points="2 17 12 22 22 17"/><polyline points="2 12 12 17 22 12"/>',
  layout: '<rect x="3" y="3.5" width="18" height="5" rx="1.8" fill="{color}" fill-opacity="0.16"/><rect x="3" y="11" width="8" height="9.5" rx="2" fill="{color}" fill-opacity="0.24"/><rect x="13.5" y="11" width="7.5" height="4" rx="1.4"/><rect x="13.5" y="17" width="7.5" height="3.5" rx="1.4"/>',
  grip: '<circle cx="9" cy="6.5" r="1.4" fill="{color}" stroke="none"/><circle cx="15" cy="6.5" r="1.4" fill="{color}" stroke="none"/><circle cx="9" cy="12" r="1.4" fill="{color}" stroke="none"/><circle cx="15" cy="12" r="1.4" fill="{color}" stroke="none"/><circle cx="9" cy="17.5" r="1.4" fill="{color}" stroke="none"/><circle cx="15" cy="17.5" r="1.4" fill="{color}" stroke="none"/>',
  maximize: '<polyline points="14.5 4.5 19.5 4.5 19.5 9.5"/><polyline points="9.5 19.5 4.5 19.5 4.5 14.5"/><line x1="19.5" y1="4.5" x2="13.5" y2="10.5"/><line x1="4.5" y1="19.5" x2="10.5" y2="13.5"/>',
  wand: '<path d="M15 4l1 2.5L18.5 7.5 16 8.5 15 11l-1-2.5-2.5-1L14 6.5 15 4z" fill="{color}" stroke="none"/><path d="M5 19l9.5-9.5"/><path d="M12.5 7.5l4 4"/><circle cx="19.5" cy="13.5" r="1.1" fill="{color}" stroke="none"/>',
  backspace: '<path d="M21 5H9l-6 7 6 7h12a1.8 1.8 0 0 0 1.8-1.8V6.8A1.8 1.8 0 0 0 21 5z" fill="{color}" fill-opacity="0.1"/><line x1="12.5" y1="9.5" x2="17.5" y2="14.5"/><line x1="17.5" y1="9.5" x2="12.5" y2="14.5"/>',

  // 餐饮美食类图标
  dining: '<path d="M3 2v7c0 1.66 1.34 3 3 3h1v10"/><line x1="6" y1="2" x2="6" y2="9"/><line x1="9" y1="2" x2="9" y2="9"/><path d="M18 2v20"/><path d="M18 2c-2.2 0-4 2.2-4 5.5S15.8 13 18 13"/>',
  utensils: '<path d="M3 2v7c0 1.66 1.34 3 3 3h1v10"/><line x1="6" y1="2" x2="6" y2="9"/><line x1="9" y1="2" x2="9" y2="9"/><path d="M18 2v20"/><path d="M18 2c-2.2 0-4 2.2-4 5.5S15.8 13 18 13"/>',
  bowl: '<path d="M3 11h18a8.5 8.5 0 0 1-8.5 8.5h-1A8.5 8.5 0 0 1 3 11z"/><line x1="8" y1="20" x2="16" y2="20"/><path d="M9 6.5c0-1 .8-1.5.8-2.5"/><path d="M14 6.5c0-1 .8-1.5.8-2.5"/>',
  drink: '<path d="M17 8h1a4 4 0 0 1 0 8h-1"/><path d="M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V8z"/><line x1="6" y1="2" x2="6" y2="4"/><line x1="10" y1="2" x2="10" y2="4"/><line x1="14" y1="2" x2="14" y2="4"/>',
  coffee: '<path d="M17 8h1a4 4 0 0 1 0 8h-1"/><path d="M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4V8z"/><line x1="6" y1="2" x2="6" y2="4"/><line x1="10" y1="2" x2="10" y2="4"/><line x1="14" y1="2" x2="14" y2="4"/>',
  cake: '<path d="M4 13h16v6a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-6z"/><path d="M4 13a3 3 0 0 1 3-3h10a3 3 0 0 1 3 3"/><line x1="12" y1="10" x2="12" y2="6.5"/><path d="M12 4.5c.8-.8 1.2-1.5 0-2.5-1.2 1-.8 1.7 0 2.5z"/><path d="M4 16c2 1 3-1 5 0s3-1 5 0 3-1 6 0"/>',
  wine: '<path d="M8 22h8"/><path d="M12 15v7"/><path d="M7 2h10l-1 7a4 4 0 0 1-8 0L7 2z"/><line x1="7.5" y1="6.5" x2="16.5" y2="6.5"/>',
  fresh_produce: '<path d="M12 6.5C12 4 14 2.5 16.5 2.5c0 2.5-1.5 4-4.5 4z"/><path d="M12 6.5c-4.5 0-7.5 3.2-7.5 7.5 0 4 2.8 7.5 5.5 7.5 1 0 1.4-.5 2-.5s1 .5 2 .5c2.7 0 5.5-3.5 5.5-7.5 0-4.3-3-7.5-7.5-7.5z"/>',

  // 交通出行类图标（地铁、公交、高铁、单车、加油、停车、打车、飞机）
  subway: '<rect x="5" y="3" width="14" height="14" rx="3"/><line x1="5" y1="11" x2="19" y2="11"/><line x1="12" y1="3" x2="12" y2="11"/><circle cx="8.5" cy="14" r="1" fill="{color}" stroke="none"/><circle cx="15.5" cy="14" r="1" fill="{color}" stroke="none"/><line x1="7" y1="17" x2="5" y2="21"/><line x1="17" y1="17" x2="19" y2="21"/><line x1="6.5" y1="19.5" x2="17.5" y2="19.5"/>',
  bus: '<rect x="4" y="4" width="16" height="13" rx="2.5"/><line x1="4" y1="10.5" x2="20" y2="10.5"/><line x1="7" y1="17" x2="7" y2="20"/><line x1="17" y1="17" x2="17" y2="20"/><circle cx="7.5" cy="14" r="1" fill="{color}" stroke="none"/><circle cx="16.5" cy="14" r="1" fill="{color}" stroke="none"/><line x1="2" y1="8" x2="4" y2="8"/><line x1="20" y1="8" x2="22" y2="8"/>',
  train: '<rect x="6" y="2.5" width="12" height="14" rx="4"/><line x1="6" y1="10" x2="18" y2="10"/><circle cx="9.5" cy="13.5" r="1" fill="{color}" stroke="none"/><circle cx="14.5" cy="13.5" r="1" fill="{color}" stroke="none"/><line x1="8" y1="16.5" x2="5.5" y2="21.5"/><line x1="16" y1="16.5" x2="18.5" y2="21.5"/><line x1="9" y1="6.5" x2="15" y2="6.5"/>',
  bike: '<circle cx="5.5" cy="17.5" r="3.5"/><circle cx="18.5" cy="17.5" r="3.5"/><path d="M5.5 17.5L10 9.5h5l3.5 8"/><path d="M10 9.5l2.5 8h6"/><line x1="14.5" y1="6.5" x2="17" y2="6.5"/><line x1="8.5" y1="6.5" x2="11.5" y2="6.5"/>',
  fuel: '<path d="M4 21V5a2 2 0 0 1 2-2h7a2 2 0 0 1 2 2v16"/><line x1="2" y1="21" x2="17" y2="21"/><rect x="7" y="6.5" width="5" height="4" rx="0.8"/><path d="M15 9h2a2 2 0 0 1 2 2v5a1.5 1.5 0 0 0 3 0v-7l-2.5-2.5"/>',
  parking: '<rect x="3" y="3" width="18" height="18" rx="3.5"/><path d="M9.5 17V7.5h3.5a3 3 0 0 1 0 6H9.5"/>',
  transport: '<path d="M5 17h14v-5l-2-5H7l-2 5v5z"/><path d="M5 17v2"/><path d="M19 17v2"/><circle cx="7.5" cy="14.5" r="1" fill="{color}" stroke="none"/><circle cx="16.5" cy="14.5" r="1" fill="{color}" stroke="none"/><line x1="5.5" y1="12" x2="18.5" y2="12"/>',
  travel: '<path d="M17.8 19.2L16 11l3.5-3.5C21 6 21.5 4 21 3c-1-.5-3 0-4.5 1.5L13 8 4.8 6.2c-.5-.1-.9.1-1.1.5l-.3.5c-.2.5-.1 1 .3 1.3L9 12l-2 3H4l-1 1 3 2 2 3 1-1v-3l3-2 3.5 5.3c.3.4.8.5 1.3.3l.5-.2c.4-.3.6-.7.5-1.2z"/>',

  // 日用居家与缴费图标
  daily_goods: '<path d="M9 3h6"/><path d="M12 3v3"/><rect x="6.5" y="8" width="11" height="13" rx="2.5"/><path d="M10 6h4v2h-4z"/><line x1="9.5" y1="13" x2="14.5" y2="13"/>',
  grocery: '<circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M2 3h3l2.4 11.2a2 2 0 0 0 2 1.6h8.7a2 2 0 0 0 1.9-1.5L21.5 7H6"/>',
  sofa: '<path d="M4 11V7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v4"/><path d="M2 12a2 2 0 0 1 4 0v2h12v-2a2 2 0 0 1 4 0v5a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-5z"/><line x1="5" y1="19" x2="5" y2="21"/><line x1="19" y1="19" x2="19" y2="21"/>',
  package: '<path d="M12 2L3 7v10l9 5 9-5V7l-9-5z"/><polyline points="3.3 7 12 12 20.7 7"/><line x1="12" y1="22" x2="12" y2="12"/><line x1="7.5" y1="4.5" x2="16.5" y2="9.5"/>',
  housing: '<path d="M3 10.5L12 3l9 7.5"/><path d="M5 9.5V20a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9.5"/><path d="M9.5 21v-6h5v6"/>',
  home: '<path d="M3 10.5L12 3l9 7.5"/><path d="M5 9.5V20a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9.5"/><path d="M9.5 21v-6h5v6"/>',
  droplet: '<path d="M12 2.7l5.6 5.6a8 8 0 1 1-11.2 0L12 2.7z"/>',
  zap: '<polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>',
  wifi: '<path d="M5 12.55a11 11 0 0 1 14.08 0"/><path d="M1.42 9a16 16 0 0 1 21.16 0"/><path d="M8.53 16.11a6 6 0 0 1 6.95 0"/><circle cx="12" cy="19.5" r="1.1" fill="{color}" stroke="none"/>',
  communication: '<rect x="6" y="2" width="12" height="20" rx="2.5"/><line x1="11" y1="18" x2="13" y2="18"/>',
  wrench: '<path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/>',

  // 服饰美容与数码图标
  shopping: '<path d="M6 7h12l1 13a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 20L6 7z"/><path d="M9 7V6a3 3 0 0 1 6 0v1"/>',
  "shopping-bag": '<path d="M6 7h12l1 13a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 20L6 7z"/><path d="M9 7V6a3 3 0 0 1 6 0v1"/>',
  shirt: '<path d="M20.38 3.46L16 2a4 4 0 0 1-8 0L3.62 3.46a2 2 0 0 0-1.34 2.23l.58 3.47a1 1 0 0 0 .99.84H6v10c0 1.1.9 2 2 2h8a2 2 0 0 0 2-2V10h2.15a1 1 0 0 0 .99-.84l.58-3.47a2 2 0 0 0-1.34-2.23z"/>',
  beauty: '<path d="M12 3l1.6 4.4L18 9l-4.4 1.6L12 15l-1.6-4.4L6 9l4.4-1.6L12 3z"/><path d="M18.5 14l.9 2.5 2.6.9-2.6.9-.9 2.7-.9-2.7-2.6-.9 2.6-.9.9-2.5z"/><circle cx="6" cy="18" r="1.5"/>',
  digital: '<rect x="3" y="4" width="18" height="12" rx="2"/><line x1="2" y1="20" x2="22" y2="20"/><line x1="9" y1="16" x2="9" y2="20"/><line x1="15" y1="16" x2="15" y2="20"/>',
  camera: '<path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z"/><circle cx="12" cy="13" r="4"/>',

  // 休闲娱乐、运动与旅行图标
  entertainment: '<rect x="2" y="7" width="20" height="11" rx="5"/><line x1="6.5" y1="12.5" x2="10.5" y2="12.5"/><line x1="8.5" y1="10.5" x2="8.5" y2="14.5"/><circle cx="15.5" cy="11.5" r="1" fill="{color}" stroke="none"/><circle cx="17.5" cy="13.5" r="1" fill="{color}" stroke="none"/>',
  gamepad: '<rect x="2" y="7" width="20" height="11" rx="5"/><line x1="6.5" y1="12.5" x2="10.5" y2="12.5"/><line x1="8.5" y1="10.5" x2="8.5" y2="14.5"/><circle cx="15.5" cy="11.5" r="1" fill="{color}" stroke="none"/><circle cx="17.5" cy="13.5" r="1" fill="{color}" stroke="none"/>',
  film: '<rect x="2" y="4" width="20" height="16" rx="2.5"/><line x1="7" y1="4" x2="7" y2="20"/><line x1="17" y1="4" x2="17" y2="20"/><line x1="2" y1="9" x2="7" y2="9"/><line x1="2" y1="15" x2="7" y2="15"/><line x1="17" y1="9" x2="22" y2="9"/><line x1="17" y1="15" x2="22" y2="15"/>',
  dumbbell: '<path d="M6.5 6.5L17.5 17.5"/><path d="M21 21l-1-1"/><path d="M3 3l1 1"/><path d="M18 22l4-4"/><path d="M2 6l4-4"/><path d="M3 10l7-7"/><path d="M14 21l7-7"/>',
  trophy: '<path d="M6 9H4.5a2.5 2.5 0 0 1 0-5H6"/><path d="M18 9h1.5a2.5 2.5 0 0 0 0-5H18"/><path d="M4 22h16"/><path d="M10 14.66V17c0 .55-.47.98-.97 1.21C7.85 18.75 7 20.24 7 22"/><path d="M14 14.66V17c0 .55.47.98.97 1.21C16.15 18.75 17 20.24 17 22"/><path d="M18 2H6v7a6 6 0 0 0 12 0V2z"/>',
  crown: '<path d="M2 18h20L20 7l-5 4-3-6-3 6-5-4-2 11z"/><line x1="3" y1="21" x2="21" y2="21"/>',
  bed: '<path d="M2 18V7"/><path d="M2 14h20v4"/><path d="M22 14v-2a3 3 0 0 0-3-3H9v5"/><circle cx="5.5" cy="10.5" r="1.5"/>',
  compass: '<circle cx="12" cy="12" r="9.5"/><polygon points="15.8 8.2 13.8 13.8 8.2 15.8 10.2 10.2 15.8 8.2"/>',

  // 医疗、教育、社交、母婴宠物与金融图标
  medical: '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/><line x1="12" y1="8.5" x2="12" y2="14.5"/><line x1="9" y1="11.5" x2="15" y2="11.5"/>',
  "heart-pulse": '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/><line x1="12" y1="8.5" x2="12" y2="14.5"/><line x1="9" y1="11.5" x2="15" y2="11.5"/>',
  pill: '<path d="M10.5 20.5l10-10a4.95 4.95 0 1 0-7-7l-10 10a4.95 4.95 0 1 0 7 7z"/><line x1="8.5" y1="8.5" x2="15.5" y2="15.5"/>',
  education: '<path d="M2 4h7a3 3 0 0 1 3 3v13a2 2 0 0 0-2-2H2V4z"/><path d="M22 4h-7a3 3 0 0 0-3 3v13a2 2 0 0 1 2-2h8V4z"/>',
  "book-open": '<path d="M2 4h7a3 3 0 0 1 3 3v13a2 2 0 0 0-2-2H2V4z"/><path d="M22 4h-7a3 3 0 0 0-3 3v13a2 2 0 0 1 2-2h8V4z"/>',
  "graduation-cap": '<polygon points="12 3 2 8.5 12 14 22 8.5 12 3"/><path d="M6 10.8v5.2c0 1.8 2.7 3.5 6 3.5s6-1.7 6-3.5v-5.2"/><line x1="22" y1="8.5" x2="22" y2="15"/>',
  "pen-tool": '<path d="M12 19l7-7 3 3-7 7-3-3z"/><path d="M18 13l-1.5-7.5L2 2l3.5 14.5L13 18l5-5z"/><circle cx="11" cy="11" r="1.5"/>',
  social: '<rect x="3" y="8" width="18" height="4" rx="1"/><path d="M12 8v13"/><path d="M19 12v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7"/><path d="M7.5 8a2.5 2.5 0 0 1 0-5C10 3 12 8 12 8s2-5 4.5-5a2.5 2.5 0 0 1 0 5"/>',
  pet: '<circle cx="6.5" cy="9.5" r="2"/><circle cx="17.5" cy="9.5" r="2"/><circle cx="10" cy="5.5" r="2"/><circle cx="14" cy="5.5" r="2"/><path d="M12 11c-3 0-5.5 2.2-5.5 5 0 1.8 1.4 3 3.2 3 1 0 1.8-.4 2.3-.4s1.3.4 2.3.4c1.8 0 3.2-1.2 3.2-3 0-2.8-2.5-5-5.5-5z"/>',
  "paw-print": '<circle cx="6.5" cy="9.5" r="2"/><circle cx="17.5" cy="9.5" r="2"/><circle cx="10" cy="5.5" r="2"/><circle cx="14" cy="5.5" r="2"/><path d="M12 11c-3 0-5.5 2.2-5.5 5 0 1.8 1.4 3 3.2 3 1 0 1.8-.4 2.3-.4s1.3.4 2.3.4c1.8 0 3.2-1.2 3.2-3 0-2.8-2.5-5-5.5-5z"/>',
  baby: '<circle cx="12" cy="12" r="8.5"/><path d="M12 3.5c-1.2 0-2 .8-2 1.8s.8 1.7 2 1.7"/><circle cx="9.2" cy="11.5" r="1" fill="{color}" stroke="none"/><circle cx="14.8" cy="11.5" r="1" fill="{color}" stroke="none"/><path d="M9.5 15.2a3.2 3.2 0 0 0 5 0"/>',
  landmark: '<line x1="3" y1="21" x2="21" y2="21"/><line x1="6" y1="17" x2="6" y2="11"/><line x1="10" y1="17" x2="10" y2="11"/><line x1="14" y1="17" x2="14" y2="11"/><line x1="18" y1="17" x2="18" y2="11"/><polygon points="12 3 21 8 3 8 12 3"/><line x1="4" y1="17" x2="20" y2="17"/>',
  shield: '<path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><polyline points="9 12 11 14 15 10"/>',
  percent: '<line x1="19" y1="5" x2="5" y2="19"/><circle cx="6.5" cy="6.5" r="2.5"/><circle cx="17.5" cy="17.5" r="2.5"/>',
  other_expense: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/>',

  // 收入分类图标
  salary: '<rect x="2" y="7" width="20" height="14" rx="2.5"/><path d="M16 7V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v2"/><line x1="2" y1="13" x2="22" y2="13"/>',
  briefcase: '<rect x="2" y="7" width="20" height="14" rx="2.5"/><path d="M16 7V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v2"/><line x1="2" y1="13" x2="22" y2="13"/>',
  bonus: '<circle cx="12" cy="8.5" r="5.5"/><path d="M8.5 13.5L7 22l5-3 5 3-1.5-8.5"/>',
  reimburse: '<polyline points="17 1 21 5 17 9"/><path d="M3 11V9a4 4 0 0 1 4-4h14"/><polyline points="7 23 3 19 7 15"/><path d="M21 13v2a4 4 0 0 1-4 4H3"/>',
  side_income: '<polygon points="13 2 3 14 12 14 11 22 21 10 12 10 13 2"/>',
  investment: '<polyline points="22 7 13.5 15.5 8.5 10.5 2 17"/><polyline points="16 7 22 7 22 13"/>',
  red_packet: '<rect x="3" y="4" width="18" height="16" rx="2.5"/><path d="M3 8l9 5 9-5"/><circle cx="12" cy="13" r="1.5"/>',
  other_income: '<circle cx="12" cy="12" r="9"/><path d="M9.5 8.5L12 12l2.5-3.5"/><line x1="9" y1="13" x2="15" y2="13"/><line x1="9" y1="16" x2="15" y2="16"/><line x1="12" y1="12" x2="12" y2="18"/>',
};

const CATEGORY_THEME = {
  // 一级大类视觉主题（支出 11 大类 + 收入 4 大类 + 历史兼容大类）
  cat_food: { icon: "utensils", color: "#ea580c", bg: "#fff3eb" },
  cat_beauty: { icon: "beauty", color: "#ec4899", bg: "#fdf2f8" },
  cat_life: { icon: "home", color: "#0d9488", bg: "#e8faf7" },
  cat_shopping: { icon: "shopping-bag", color: "#db2777", bg: "#fdf0f7" },
  cat_travel: { icon: "subway", color: "#2563eb", bg: "#edf4ff" },
  cat_leisure: { icon: "gamepad", color: "#7c3aed", bg: "#f4f0ff" },
  cat_social: { icon: "users", color: "#e11d48", bg: "#fff0f4" },
  cat_trip: { icon: "travel", color: "#0ea5e9", bg: "#eef8ff" },
  cat_medical: { icon: "heart-pulse", color: "#dc2626", bg: "#fef0f0" },
  cat_education: { icon: "book-open", color: "#4f46e5", bg: "#f0f1ff" },
  cat_other_expense: { icon: "grid", color: "#64748b", bg: "#f2f5f9" },
  // 历史大类视觉兼容
  cat_housing: { icon: "home", color: "#0891b2", bg: "#eaf9fb" },
  cat_pet: { icon: "paw-print", color: "#9333ea", bg: "#f8f0ff" },
  cat_finance: { icon: "landmark", color: "#0284c7", bg: "#ecf7fe" },

  cat_work_income: { icon: "salary", color: "#059669", bg: "#ebfbf4" },
  cat_asset_income: { icon: "investment", color: "#0284c7", bg: "#ecf7fe" },
  cat_social_income: { icon: "red_packet", color: "#dc2626", bg: "#fef1f1" },
  cat_other_income: { icon: "grid", color: "#d97706", bg: "#fff9e8" },

  // 1. 餐饮（12）
  breakfast: { icon: "bowl", color: "#f97316", bg: "#fff5ec" },
  fruit: { icon: "fresh_produce", color: "#e11d48", bg: "#fff1f4" },
  lunch: { icon: "dining", color: "#ea580c", bg: "#fff3eb" },
  snack: { icon: "cake", color: "#ec4899", bg: "#fdf2f8" },
  dinner: { icon: "wine", color: "#d97706", bg: "#fff7e6" },
  supper: { icon: "flame", color: "#dc2626", bg: "#fff1f2" },
  dining: { icon: "dining", color: "#ea580c", bg: "#fff3eb" },
  beverage: { icon: "wine", color: "#0284c7", bg: "#ecf7fe" },
  drink: { icon: "drink", color: "#d97706", bg: "#fef6e6" },
  coffee: { icon: "coffee", color: "#92400e", bg: "#fdf4e7" },
  dessert: { icon: "cake", color: "#f43f5e", bg: "#fff1f4" },
  fresh_produce: { icon: "fresh_produce", color: "#16a34a", bg: "#edf9f1" },

  // 2. 美妆（10）
  face_cream: { icon: "droplet", color: "#0d9488", bg: "#e8faf7" },
  lipstick: { icon: "beauty", color: "#e11d48", bg: "#fff0f4" },
  cleanser: { icon: "daily_goods", color: "#0ea5e9", bg: "#eef8ff" },
  foundation: { icon: "sparkles", color: "#d97706", bg: "#fff7e6" },
  hair_acc: { icon: "gift", color: "#ec4899", bg: "#fdf2f8" },
  eyeshadow: { icon: "palette", color: "#9333ea", bg: "#faf5ff" },
  beauty: { icon: "beauty", color: "#ec4899", bg: "#fff0f7" },
  face_mask: { icon: "sparkles", color: "#0891b2", bg: "#eaf9fb" },
  perfume: { icon: "heart", color: "#db2777", bg: "#fdf0f7" },
  spa: { icon: "wand", color: "#7c3aed", bg: "#f4f0ff" },

  // 3. 日常（10）
  daily_goods: { icon: "daily_goods", color: "#0d9488", bg: "#e8faf7" },
  home_furnish: { icon: "sofa", color: "#0f766e", bg: "#eaf8f6" },
  communication: { icon: "communication", color: "#0284c7", bg: "#ecf7fe" },
  electricity: { icon: "zap", color: "#f59e0b", bg: "#fff8e6" },
  water_fee: { icon: "droplet", color: "#0284c7", bg: "#ecf7fe" },
  broadband: { icon: "wifi", color: "#2563eb", bg: "#edf4ff" },
  gas_fee: { icon: "flame", color: "#ea580c", bg: "#fff3eb" },
  haircut: { icon: "wand", color: "#9333ea", bg: "#faf5ff" },
  property_fee: { icon: "home", color: "#0e7490", bg: "#e8f7fa" },
  housing: { icon: "housing", color: "#0891b2", bg: "#eaf9fb" },
  utilities: { icon: "zap", color: "#f59e0b", bg: "#fff8e6" },

  // 4. 购物（6）
  shopping: { icon: "shirt", color: "#db2777", bg: "#fdf0f7" },
  digital: { icon: "camera", color: "#2563eb", bg: "#eef5ff" },
  express_service: { icon: "package", color: "#d97706", bg: "#fef6e6" },
  online_shopping: { icon: "shopping-bag", color: "#f97316", bg: "#fff4eb" },
  supermarket: { icon: "grocery", color: "#16a34a", bg: "#edf9f1" },
  grocery: { icon: "grocery", color: "#16a34a", bg: "#edf9f1" },
  lottery: { icon: "sparkles", color: "#eab308", bg: "#fefce8" },

  // 5. 交通（12）
  flight: { icon: "travel", color: "#0ea5e9", bg: "#eef8ff" },
  train_flight: { icon: "train", color: "#4f46e5", bg: "#eef2ff" },
  subway: { icon: "subway", color: "#2563eb", bg: "#edf4ff" },
  bus: { icon: "bus", color: "#0284c7", bg: "#ecf7fe" },
  transport: { icon: "transport", color: "#1d4ed8", bg: "#eef4ff" },
  bike_commute: { icon: "bike", color: "#0891b2", bg: "#eaf9fb" },
  parking: { icon: "parking", color: "#0369a1", bg: "#e8f5fe" },
  fuel_parking: { icon: "fuel", color: "#0369a1", bg: "#e8f5fe" },
  ev_charge: { icon: "zap", color: "#16a34a", bg: "#edf9f1" },
  car_wash: { icon: "droplet", color: "#0ea5e9", bg: "#eef8ff" },
  car_repair: { icon: "wrench", color: "#475569", bg: "#f1f5f9" },
  car_insurance: { icon: "shield", color: "#0d9488", bg: "#e8faf7" },

  // 6. 娱乐（9）
  game_recharge: { icon: "gamepad", color: "#6d28d9", bg: "#f3efff" },
  ktv: { icon: "music", color: "#ec4899", bg: "#fdf2f8" },
  fitness: { icon: "dumbbell", color: "#16a34a", bg: "#edf9f1" },
  entertainment: { icon: "film", color: "#7c3aed", bg: "#f4f0ff" },
  mahjong: { icon: "trophy", color: "#dc2626", bg: "#fef1f1" },
  amusement: { icon: "compass", color: "#f59e0b", bg: "#fff8e6" },
  party: { icon: "wine", color: "#e11d48", bg: "#fff0f4" },
  subscription: { icon: "crown", color: "#d97706", bg: "#fef6e6" },
  toy: { icon: "gift", color: "#db2777", bg: "#fdf0f7" },

  // 7. 社交（6）
  social: { icon: "users", color: "#e11d48", bg: "#fff0f4" },
  pet: { icon: "pet", color: "#9333ea", bg: "#f8f0ff" },
  baby: { icon: "baby", color: "#ec4899", bg: "#fdf2f8" },
  family_care: { icon: "heart", color: "#f43f5e", bg: "#fff1f4" },
  dating: { icon: "heart", color: "#db2777", bg: "#fdf2f8" },
  red_packet_out: { icon: "red_packet", color: "#dc2626", bg: "#fef1f1" },

  // 8. 旅游（3）
  travel: { icon: "travel", color: "#0ea5e9", bg: "#eef8ff" },
  hotel: { icon: "bed", color: "#0284c7", bg: "#ecf7fe" },
  ticket: { icon: "tag", color: "#0ea5e9", bg: "#eef8ff" },
  trip_gear: { icon: "package", color: "#0d9488", bg: "#e8faf7" },

  // 9. 医疗（6）
  medical: { icon: "medical", color: "#dc2626", bg: "#fef0f0" },
  hospital: { icon: "bed", color: "#ef4444", bg: "#fff1f2" },
  pharmacy: { icon: "pill", color: "#e11d48", bg: "#fff1f4" },
  checkup: { icon: "heart-pulse", color: "#ef4444", bg: "#fff1f2" },
  supplement: { icon: "heart", color: "#16a34a", bg: "#edf9f1" },
  medical_insurance: { icon: "shield", color: "#0284c7", bg: "#ecf7fe" },

  // 10. 学习（5）
  training: { icon: "graduation-cap", color: "#4f46e5", bg: "#f0f1ff" },
  tuition: { icon: "coins", color: "#6366f1", bg: "#eef2ff" },
  education: { icon: "book-open", color: "#4f46e5", bg: "#f0f1ff" },
  stationery: { icon: "pen-tool", color: "#6366f1", bg: "#eef2ff" },
  exam: { icon: "file-text", color: "#4338ca", bg: "#eef2ff" },

  // 历史兼容键
  loan_repay: { icon: "landmark", color: "#0284c7", bg: "#ecf7fe" },
  insurance: { icon: "shield", color: "#0d9488", bg: "#e8faf7" },
  bank_fee: { icon: "percent", color: "#64748b", bg: "#f1f5f9" },

  other_expense: { icon: "other_expense", color: "#64748b", bg: "#f2f5f9" },

  // 收入二级分类
  salary: { icon: "salary", color: "#059669", bg: "#ebfbf4" },
  bonus: { icon: "bonus", color: "#d97706", bg: "#fff9e8" },
  allowance: { icon: "piggy-bank", color: "#ec4899", bg: "#fdf2f8" },
  side_income: { icon: "side_income", color: "#7c3aed", bg: "#f5f1ff" },
  reimburse: { icon: "reimburse", color: "#0891b2", bg: "#eaf9fb" },
  investment: { icon: "investment", color: "#16a34a", bg: "#eefaf2" },
  interest: { icon: "trending-up", color: "#0284c7", bg: "#ecf7fe" },
  secondhand: { icon: "package", color: "#ea580c", bg: "#fff3eb" },
  red_packet: { icon: "red_packet", color: "#dc2626", bg: "#fef1f1" },
  refund: { icon: "rotate-ccw", color: "#0d9488", bg: "#e8faf7" },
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

export const CUSTOM_CATEGORY_ICON_GROUPS = [
  {
    key: "food",
    label: "餐饮",
    items: [
      { name: "dining", label: "正餐" },
      { name: "bowl", label: "早宵" },
      { name: "drink", label: "奶茶" },
      { name: "cake", label: "甜品" },
      { name: "fresh_produce", label: "蔬果" },
      { name: "wine", label: "酒水" },
      { name: "flame", label: "火锅" },
    ],
  },
  {
    key: "travel",
    label: "出行",
    items: [
      { name: "subway", label: "地铁" },
      { name: "bus", label: "公交" },
      { name: "car", label: "打车" },
      { name: "bike", label: "单车" },
      { name: "train", label: "高铁" },
      { name: "travel", label: "飞机" },
      { name: "fuel", label: "加油" },
      { name: "parking", label: "停车" },
    ],
  },
  {
    key: "life",
    label: "居家购物",
    items: [
      { name: "daily_goods", label: "日用" },
      { name: "grocery", label: "超市" },
      { name: "housing", label: "房租" },
      { name: "droplet", label: "水费" },
      { name: "zap", label: "电费" },
      { name: "wifi", label: "宽带" },
      { name: "sofa", label: "家居" },
      { name: "package", label: "快递" },
      { name: "shirt", label: "服饰" },
      { name: "shopping", label: "购物" },
      { name: "beauty", label: "美妆" },
      { name: "digital", label: "数码" },
      { name: "communication", label: "话费" },
      { name: "wrench", label: "维修" },
    ],
  },
  {
    key: "leisure",
    label: "娱乐社交",
    items: [
      { name: "film", label: "电影" },
      { name: "entertainment", label: "游戏" },
      { name: "music", label: "音乐" },
      { name: "dumbbell", label: "健身" },
      { name: "trophy", label: "运动" },
      { name: "crown", label: "会员" },
      { name: "bed", label: "酒店" },
      { name: "camera", label: "摄影" },
      { name: "compass", label: "出游" },
      { name: "gift", label: "礼物" },
      { name: "red_packet", label: "红包" },
      { name: "heart", label: "家人" },
    ],
  },
  {
    key: "care",
    label: "健康育学",
    items: [
      { name: "pill", label: "买药" },
      { name: "medical", label: "体检" },
      { name: "education", label: "阅读" },
      { name: "graduation-cap", label: "课程" },
      { name: "pen-tool", label: "文具" },
      { name: "pet", label: "宠物" },
      { name: "baby", label: "母婴" },
    ],
  },
  {
    key: "finance",
    label: "金融通用",
    items: [
      { name: "landmark", label: "房贷" },
      { name: "shield", label: "保险" },
      { name: "percent", label: "税费" },
      { name: "salary", label: "工资" },
      { name: "bonus", label: "奖金" },
      { name: "investment", label: "理财" },
      { name: "reimburse", label: "报销" },
      { name: "coins", label: "零钱" },
      { name: "tag", label: "标签" },
    ],
  },
];

export const CUSTOM_CATEGORY_ICON_OPTIONS = CUSTOM_CATEGORY_ICON_GROUPS.flatMap(
  (group) => group.items.map((item) => item.name)
);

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

export const WALLET_COLOR_THEMES = {
  pink: { key: "pink", label: "樱花粉", color: "#d64580", bg: "#fff0f6", border: "rgba(255, 107, 157, 0.28)", softBg: "#fff5f9" },
  teal: { key: "teal", label: "薄荷青", color: "#2f7d76", bg: "#e6f5f2", border: "rgba(47, 125, 118, 0.26)", softBg: "#eefaf8" },
  amber: { key: "amber", label: "暖阳橙", color: "#d97706", bg: "#fff7e6", border: "rgba(217, 119, 6, 0.26)", softBg: "#fffaf0" },
  blue: { key: "blue", label: "晴空蓝", color: "#2563eb", bg: "#edf4ff", border: "rgba(37, 99, 235, 0.24)", softBg: "#f2f7ff" },
  purple: { key: "purple", label: "薰衣紫", color: "#7c3aed", bg: "#f4f0ff", border: "rgba(124, 58, 237, 0.24)", softBg: "#f8f5ff" },
};

export const WALLET_ICON_OPTIONS = [
  { name: "wallet-purse", label: "荷包" },
  { name: "travel", label: "旅游" },
  { name: "home", label: "租房/家" },
  { name: "heart", label: "恋爱基金" },
  { name: "gift", label: "愿望礼" },
  { name: "shield", label: "应急金" },
  { name: "car", label: "购车" },
  { name: "coins", label: "零花钱" },
  { name: "sparkles", label: "心愿" },
  { name: "graduation-cap", label: "学习" },
];

export function getWalletVisual(rawIcon, rawColor = "pink") {
  const theme = WALLET_COLOR_THEMES[String(rawColor || "").toLowerCase()] || WALLET_COLOR_THEMES.pink;
  const cleanIcon = String(rawIcon || "").trim();
  const normalizedIcon =
    !cleanIcon || cleanIcon === "piggy-bank" || cleanIcon === "wallet"
      ? "wallet-purse"
      : cleanIcon;
  const icon = ICON_PATHS[normalizedIcon] ? normalizedIcon : "wallet-purse";
  return {
    icon,
    color: theme.color,
    bg: theme.bg,
    border: theme.border,
    softBg: theme.softBg,
  };
}

export function getCategoryVisual(categoryKey, customCategories = []) {
  if (Array.isArray(customCategories) && customCategories.length) {
    const hit = customCategories.find((c) => c && c.key === categoryKey);
    if (hit && (hit.overridden || hit.custom || hit.iconUrl || (hit.iconName && hit.iconName !== categoryKey && ICON_PATHS[hit.iconName]))) {
      const base = CATEGORY_THEME[categoryKey];
      return {
        icon: ICON_PATHS[hit.iconName] ? hit.iconName : (base?.icon || "tag"),
        color: hit.color || base?.color || "#ff6b9d",
        bg: hit.bgColor || base?.bg || "#fff0f6",
        iconUrl: hit.iconUrl || "",
      };
    }
  }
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
        iconUrl: hit.iconUrl || "",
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

/**
 * 首页顶部「装扮」专属精致多色绘板图标（奶白画板 + 四色糖果颜料点）
 */
export function getDressPaletteIconUri(accentHex = "#FF5C93") {
  const safeAccent = /^#[0-9a-fA-F]{6}$/.test(String(accentHex || "")) ? accentHex : "#FF5C93";
  const key = `dress-palette|${safeAccent}`;
  if (uriCache.has(key)) return uriCache.get(key);
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24" fill="none"><path d="M12 2.8C6.9 2.8 2.8 6.8 2.8 11.7C2.8 16.6 6.9 20.6 12 20.6C13.3 20.6 14.2 19.6 14.2 18.4C14.2 17.8 14 17.3 13.7 16.9C13.4 16.5 13.8 15.8 14.4 15.8H16.2C19.2 15.8 21.2 13.6 21.2 10.9C21.2 6.4 17.1 2.8 12 2.8Z" fill="#FFF4F8" stroke="${safeAccent}" stroke-width="1.8"/><circle cx="7.8" cy="10.2" r="1.7" fill="${safeAccent}"/><circle cx="11.2" cy="7.4" r="1.7" fill="#FFB020"/><circle cx="15.4" cy="8.2" r="1.7" fill="#38BDF8"/><circle cx="16.8" cy="11.8" r="1.6" fill="#A855F7"/></svg>`;
  const uri = `data:image/svg+xml;base64,${encodeAsciiBase64(svg)}`;
  uriCache.set(key, uri);
  return uri;
}

function normalizeRingHex(hex, fallback = "#ff5c93") {
  const clean = String(hex || "").trim();
  if (/^#[0-9a-fA-F]{6}$/.test(clean)) return clean;
  if (/^#[0-9a-fA-F]{3}$/.test(clean)) {
    return `#${clean[1]}${clean[1]}${clean[2]}${clean[2]}${clean[3]}${clean[3]}`;
  }
  return fallback;
}

function mixRingHex(hexA, hexB, ratio = 0.28) {
  const a = normalizeRingHex(hexA);
  const b = normalizeRingHex(hexB, "#ffffff");
  const t = Math.max(0, Math.min(1, Number(ratio) || 0));
  const ar = parseInt(a.slice(1, 3), 16);
  const ag = parseInt(a.slice(3, 5), 16);
  const ab = parseInt(a.slice(5, 7), 16);
  const br = parseInt(b.slice(1, 3), 16);
  const bg = parseInt(b.slice(3, 5), 16);
  const bb = parseInt(b.slice(5, 7), 16);
  const r = Math.round(ar + (br - ar) * t);
  const g = Math.round(ag + (bg - ag) * t);
  const bl = Math.round(ab + (bb - ab) * t);
  return `#${r.toString(16).padStart(2, "0")}${g.toString(16).padStart(2, "0")}${bl.toString(16).padStart(2, "0")}`;
}

function extractThemeGradientStops(accentGradient, fallbackSolid) {
  const matches = String(accentGradient || "").match(/#[0-9a-fA-F]{6}\b/g);
  const solid = normalizeRingHex(fallbackSolid, "#ff5c93");
  if (matches && matches.length >= 2) {
    return [matches[0], matches[matches.length - 1]];
  }
  return [solid, mixRingHex(solid, "#ffffff", 0.32)];
}

/**
 * 首页月度预算精致圆环 SVG（透明内孔 + 主题双色渐变弧 + 柔和光晕 + 刻度外环 + 亮色端点球）。
 * 完全纯 ASCII Base64 Data URI，适配全站 21 套主题、暗夜玻璃及自定义背景图卡片。
 */
export function getBudgetRingSvgUri({
  percent = 0,
  status = "NORMAL",
  accentSolid = "#ff5c93",
  accentGradient = "",
  isDark = false,
  hasBgImage = false,
} = {}) {
  const pct = Math.max(0, Math.min(100, Math.round(Number(percent) || 0)));
  const normStatus = String(status || "NORMAL").toUpperCase();
  const dark = Boolean(isDark);
  const photo = Boolean(hasBgImage);

  let startColor;
  let endColor;
  if (normStatus === "EXCEEDED") {
    startColor = dark ? "#f43f5e" : "#dc2626";
    endColor = dark ? "#fb7185" : "#f97316";
  } else if (normStatus === "WARNING") {
    // 偏高（80%~100%）仍以当前主题强调色为主体，仅在弧段末端轻融暖琥珀高光，避免所有主题都变成千篇一律的金黄色
    const [g1, g2] = extractThemeGradientStops(accentGradient, accentSolid);
    const baseEnd = g2.toLowerCase() === g1.toLowerCase() ? mixRingHex(g1, "#ffffff", 0.34) : g2;
    startColor = g1;
    endColor = mixRingHex(baseEnd, dark ? "#fde047" : "#f59e0b", 0.24);
  } else {
    const [g1, g2] = extractThemeGradientStops(accentGradient, accentSolid);
    startColor = g1;
    endColor = g2.toLowerCase() === g1.toLowerCase() ? mixRingHex(g1, "#ffffff", 0.34) : g2;
  }
  const midColor = mixRingHex(startColor, endColor, 0.5);

  const cacheKey = `budget-ring|${pct}|${normStatus}|${startColor}|${endColor}|${dark ? 1 : 0}|${photo ? 1 : 0}`;
  if (uriCache.has(cacheKey)) return uriCache.get(cacheKey);

  const cx = 60;
  const cy = 60;
  const r = 45.5;
  const circ = 2 * Math.PI * r;
  const dashLen = pct > 0 ? Math.max(2.5, (pct / 100) * circ) : 0;
  const isFull = pct >= 99.5;

  const haloOpacity = dark ? 0.26 : 0.22;
  const trackTintOpacity = dark ? 0.16 : 0.13;
  const trackBaseColor = dark ? "#ffffff" : "#64748b";
  const trackBaseOpacity = photo ? (dark ? 0.16 : 0.14) : (dark ? 0.08 : 0.09);
  const grooveColor = dark ? "#ffffff" : startColor;
  const grooveOpacity = dark ? 0.09 : 0.13;
  const innerTintOpacity = photo ? (dark ? 0.18 : 0.14) : (dark ? 0.11 : 0.08);
  const glowOpacity = dark ? 0.26 : 0.20;
  const sheenOpacity = dark ? 0.26 : 0.32;

  let progressSvg = "";
  if (pct <= 0) {
    progressSvg = `<circle cx="${cx}" cy="${(cy - r).toFixed(2)}" r="3.4" fill="${startColor}" fill-opacity="0.72"/>`;
  } else if (isFull) {
    progressSvg =
      `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="url(#rg)" stroke-width="15.5" stroke-opacity="${glowOpacity}"/>` +
      `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="url(#rg)" stroke-width="10.4"/>` +
      `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="#ffffff" stroke-width="2.2" stroke-opacity="${sheenOpacity}"/>`;
  } else {
    const dashAttr = `${dashLen.toFixed(2)} ${circ.toFixed(2)}`;
    const sheenDash = pct >= 6 ? `${Math.max(1.5, dashLen - 2.4).toFixed(2)} ${circ.toFixed(2)}` : "";
    const angleRad = ((-90 + (pct / 100) * 360) * Math.PI) / 180;
    const tipX = (cx + r * Math.cos(angleRad)).toFixed(2);
    const tipY = (cy + r * Math.sin(angleRad)).toFixed(2);

    progressSvg =
      `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="url(#rg)" stroke-width="15.5" stroke-linecap="round" stroke-opacity="${glowOpacity}" stroke-dasharray="${dashAttr}" transform="rotate(-90 ${cx} ${cy})"/>` +
      `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="url(#rg)" stroke-width="10.4" stroke-linecap="round" stroke-dasharray="${dashAttr}" transform="rotate(-90 ${cx} ${cy})"/>` +
      (sheenDash
        ? `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="#ffffff" stroke-width="2.2" stroke-linecap="round" stroke-opacity="${sheenOpacity}" stroke-dasharray="${sheenDash}" transform="rotate(-90 ${cx} ${cy})"/>`
        : "") +
      `<circle cx="${tipX}" cy="${tipY}" r="6.4" fill="${endColor}" fill-opacity="0.34"/>` +
      `<circle cx="${tipX}" cy="${tipY}" r="3.1" fill="#ffffff" stroke="${endColor}" stroke-width="1.2"/>`;
  }

  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" width="120" height="120" viewBox="0 0 120 120" fill="none">` +
    `<defs>` +
    `<linearGradient id="rg" x1="14" y1="14" x2="106" y2="106" gradientUnits="userSpaceOnUse">` +
    `<stop offset="0%" stop-color="${startColor}"/>` +
    `<stop offset="52%" stop-color="${midColor}"/>` +
    `<stop offset="100%" stop-color="${endColor}"/>` +
    `</linearGradient>` +
    `<radialGradient id="ig" cx="50%" cy="50%" r="50%">` +
    `<stop offset="0%" stop-color="${startColor}" stop-opacity="${innerTintOpacity}"/>` +
    `<stop offset="100%" stop-color="${endColor}" stop-opacity="0"/>` +
    `</radialGradient>` +
    `</defs>` +
    `<circle cx="${cx}" cy="${cy}" r="55.2" stroke="${startColor}" stroke-width="1.35" stroke-dasharray="2.4 5.4" stroke-linecap="round" stroke-opacity="${haloOpacity}"/>` +
    `<circle cx="${cx}" cy="${cy}" r="37.5" fill="url(#ig)"/>` +
    `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="${startColor}" stroke-width="10.4" stroke-opacity="${trackTintOpacity}"/>` +
    `<circle cx="${cx}" cy="${cy}" r="${r}" stroke="${trackBaseColor}" stroke-width="10.4" stroke-opacity="${trackBaseOpacity}"/>` +
    `<circle cx="${cx}" cy="${cy}" r="39.8" stroke="${grooveColor}" stroke-width="0.9" stroke-opacity="${grooveOpacity}"/>` +
    progressSvg +
    `</svg>`;

  const uri = `data:image/svg+xml;base64,${encodeAsciiBase64(svg)}`;
  uriCache.set(cacheKey, uri);
  return uri;
}
