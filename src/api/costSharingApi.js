/** 微信登录与统一请求。账号身份只由服务端使用登录凭证确认。 */
const API_BASE_URL = 'https://cost.higheq.top/api'
const PENDING_REFERRAL_KEY = 'cost_sharing_pending_referral_v1'
const REFERRAL_WELCOME_KEY = 'cost_sharing_referral_welcome_v1'
const CACHED_ACCOUNT_ID_KEY = 'cost_sharing_account_id_v1'
const PENDING_REFERRAL_TTL_MS = 15 * 60 * 1000

function readPendingReferral() {
  try {
    const raw = uni.getStorageSync(PENDING_REFERRAL_KEY)
    if (!raw) return null
    const parsed = typeof raw === 'string' ? JSON.parse(raw) : raw
    const inviterId = Number(parsed?.inviterId)
    const ts = Number(parsed?.ts || 0)
    if (!Number.isFinite(inviterId) || inviterId <= 0) return null
    if (ts > 0 && Date.now() - ts > PENDING_REFERRAL_TTL_MS) {
      uni.removeStorageSync?.(PENDING_REFERRAL_KEY)
      return null
    }
    return {
      inviterId: Math.floor(inviterId),
      scene: String(parsed.scene || 'share'),
      packKey: String(parsed.packKey || ''),
    }
  } catch (_) {
    return null
  }
}
const TOKEN_KEY = 'cost-sharing-session-v1'
let loginPromise = null
let loadingCount = 0
let pendingErrorMessage = ''
let accountWhitelistSync = null

export function setAccountWhitelistSync(listener) {
  accountWhitelistSync = typeof listener === 'function' ? listener : null
}

function notifyAccountWhitelist(allowed) {
  if (typeof accountWhitelistSync === 'function') {
    try {
      accountWhitelistSync(Boolean(allowed))
    } catch (_) {}
  }
}

function requestBaseUrl() {
  // 发行包固定使用公网；develop 不是“本机模拟器”的可靠标识。
  if (process.env.NODE_ENV !== 'development') return API_BASE_URL
  try {
    const device = typeof wx.getDeviceInfo === 'function' ? wx.getDeviceInfo() : wx.getSystemInfoSync()
    if (device.platform === 'devtools' && wx.getAccountInfoSync()?.miniProgram?.envVersion === 'develop') {
      return 'http://localhost:8080/api'
    }
  } catch (_) {
    /* 无法确认本机环境时使用公网接口。 */
  }
  return API_BASE_URL
}

function networkFailure(nativeError, method, url, baseUrl) {
  const nativeMessage = String(nativeError?.errMsg || 'request:fail')
    .replace(/https?:\/\/[^\s"'<>]+/gi, '[request URL omitted]')
    .replace(/Bearer\s+[^\s]+/gi, 'Bearer [omitted]')
    .slice(0, 300)
  const reason = /not in.*domain|合法域名/i.test(nativeMessage)
    ? 'domain'
    : /ssl|tls|cert|handshake/i.test(nativeMessage)
      ? 'tls'
      : /dns|resolve|NAME_NOT_RESOLVED/i.test(nativeMessage)
        ? 'dns'
        : /timeout|TIMED_OUT/i.test(nativeMessage)
          ? 'timeout'
          : 'connection'
  const error = new Error('网络连接失败，请稍后重试')
  error.networkReason = reason
  error.nativeMessage = nativeMessage
  // 不记录请求参数、完整路径、微信 code、会话令牌或邀请令牌。
  const detail = { client: 'network-20261113', reason, nativeMessage, method, baseUrl, resource: url.split('?')[0].split('/')[1] || 'unknown' }
  try {
    console.error('[api:network]', detail)
  } catch (_) {}
  try {
    wx.getRealtimeLogManager?.().error('api_network_failure', detail)
  } catch (_) {}
  return error
}

function readClientEnvHeaders() {
  const headers = {}
  if (typeof wx === 'undefined' || !wx) return headers
  try {
    const envVersion = String(wx.getAccountInfoSync?.()?.miniProgram?.envVersion || '').trim().toLowerCase()
    if (envVersion) headers['X-Client-Env-Version'] = envVersion
  } catch (_) {}
  try {
    const dev = typeof wx.getDeviceInfo === 'function' ? wx.getDeviceInfo() : wx.getSystemInfoSync?.()
    const platform = String(dev?.platform || '').trim().toLowerCase()
    if (platform) headers['X-Client-Platform'] = platform
  } catch (_) {}
  try {
    const base = typeof wx.getAppBaseInfo === 'function' ? wx.getAppBaseInfo() : wx.getSystemInfoSync?.()
    const hostEnv = String(base?.host?.env || '').trim().toLowerCase()
    if (hostEnv) headers['X-Client-Host'] = hostEnv
  } catch (_) {}
  try {
    const opts = typeof wx.getEnterOptionsSync === 'function'
      ? wx.getEnterOptionsSync()
      : (typeof wx.getLaunchOptionsSync === 'function' ? wx.getLaunchOptionsSync() : null)
    const scene = Number(opts?.scene)
    if (Number.isFinite(scene) && scene > 0) headers['X-Client-Scene'] = String(Math.floor(scene))
  } catch (_) {}
  return headers
}

function transport(url, method = 'GET', data = null, token = '') {
  if (method === 'GET' && data) {
    const params = Object.entries(data)
      .filter(([, value]) => value !== null && value !== undefined && value !== '')
      .map(([key, value]) => `${encodeURIComponent(key)}=${encodeURIComponent(value)}`)
      .join('&')
    if (params) url += `${url.includes('?') ? '&' : '?'}${params}`
    data = null
  }
  return new Promise((resolve, reject) => {
    const baseUrl = requestBaseUrl()
    const header = { 'Content-Type': 'application/json', ...readClientEnvHeaders() }
    if (token) header.Authorization = `Bearer ${token}`
    const options = {
      method,
      data,
      header,
      timeout: url.startsWith('/ai/') ? 60000 : 15000,
      success: (res) => {
        if (res.statusCode === 200 && res.data?.code === 200) resolve(res.data.data)
        else {
          const error = new Error(res.data?.message || '请求失败，请稍后重试')
          error.status = res.statusCode === 200 ? res.data?.code : res.statusCode
          reject(error)
        }
      },
      fail: (error) => reject(networkFailure(error, method, url, baseUrl))
    }
    uni.request({ ...options, url: `${baseUrl}${url}` })
  })
}

// 冷启动重新确认当前微信身份，避免开发者工具切换账号时沿用旧缓存。
async function silentPost(url, data = null) {
  try {
    const token = uni.getStorageSync(TOKEN_KEY)
    if (!token) return null
    return await transport(url, 'POST', data, token)
  } catch (_) {
    return null
  }
}

async function authedSilentWrite(url, method = 'PUT', data = null) {
  const token = await ensureLogin()
  try {
    return await transport(url, method, data, token)
  } catch (error) {
    if (error.status !== 401) throw error
    if (uni.getStorageSync(TOKEN_KEY) === token) uni.removeStorageSync(TOKEN_KEY)
    return await transport(url, method, data, await ensureLogin())
  }
}

async function authedSilentPost(url, data = null) {
  return authedSilentWrite(url, 'POST', data)
}

async function authedSilentPostGet(url) {
  try {
    const token = await ensureLogin()
    try {
      return await transport(url, 'GET', null, token)
    } catch (error) {
      if (error.status !== 401) throw error
      if (uni.getStorageSync(TOKEN_KEY) === token) uni.removeStorageSync(TOKEN_KEY)
      return await transport(url, 'GET', null, await ensureLogin())
    }
  } catch (_) {
    return null
  }
}

async function silentPublicGet(url) {
  try {
    return await transport(url, 'GET', null, '')
  } catch (_) {
    return null
  }
}

export function startAccountSession() {
  uni.removeStorageSync(TOKEN_KEY)
  notifyAccountWhitelist(false)
}

export function ensureLogin() {
  if (loginPromise) return loginPromise
  const token = uni.getStorageSync(TOKEN_KEY)
  if (token) return Promise.resolve(token)
  loginPromise = (async () => {
    const code = await new Promise((resolve, reject) => {
      wx.login({
        success: (res) => (res.code ? resolve(res.code) : reject(new Error('微信登录失败，请重试'))),
        fail: () => reject(new Error('微信登录失败，请重试'))
      })
    })
    const pendingRef = readPendingReferral()
    const loginPayload = { code }
    if (pendingRef?.inviterId) {
      loginPayload.inviterId = pendingRef.inviterId
      loginPayload.inviteScene = pendingRef.scene || 'share'
      if (pendingRef.packKey) loginPayload.invitePackKey = pendingRef.packKey
    }
    const result = await transport('/auth/login', 'POST', loginPayload)
    uni.setStorageSync(TOKEN_KEY, result.token)
    notifyAccountWhitelist(Boolean(result?.account?.themeUnlimited))
    try {
      if (result?.account?.id != null) {
        uni.setStorageSync(CACHED_ACCOUNT_ID_KEY, String(result.account.id))
      }
      if (pendingRef) {
        uni.removeStorageSync?.(PENDING_REFERRAL_KEY)
      }
      if (result?.referralRewarded) {
        uni.setStorageSync(
          REFERRAL_WELCOME_KEY,
          JSON.stringify({
            rewarded: true,
            inviterName: result.inviterName || '好友',
            ticketsGranted: result.referralTicketsGranted || 1,
            packKey: pendingRef?.packKey || '',
            scene: pendingRef?.scene || 'share',
            ts: Date.now(),
          })
        )
      }
    } catch (_) {}
    return result.token
  })().finally(() => {
    loginPromise = null
  })
  return loginPromise
}

async function request(url, method = 'GET', data = null) {
  if (loadingCount++ === 0) uni.showLoading({ title: '加载中…' })
  try {
    const token = await ensureLogin()
    try {
      return await transport(url, method, data, token)
    } catch (error) {
      if (error.status !== 401) throw error
      // 并发请求只有一次重新登录，避免旧请求清掉刚生成的新会话。
      if (uni.getStorageSync(TOKEN_KEY) === token) uni.removeStorageSync(TOKEN_KEY)
      return await transport(url, method, data, await ensureLogin())
    }
  } catch (error) {
    pendingErrorMessage = error.message || '请求失败，请重试'
    throw error
  } finally {
    if (--loadingCount === 0) {
      uni.hideLoading()
      // 微信的 toast 会关闭 loading，必须先完成 hideLoading 再显示错误。
      if (pendingErrorMessage) {
        const message = pendingErrorMessage
        pendingErrorMessage = ''
        uni.showToast({ title: message, icon: 'none', duration: 2500 })
      }
    }
  }
}

function uploadTransport(url, filePath, formData = {}, token = '') {
  return new Promise((resolve, reject) => {
    const baseUrl = requestBaseUrl()
    const header = {}
    if (token) header.Authorization = `Bearer ${token}`
    uni.uploadFile({
      url: `${baseUrl}${url}`,
      filePath,
      name: 'file',
      formData,
      header,
      success: (res) => {
        let parsed = res.data
        if (typeof parsed === 'string') {
          try {
            parsed = JSON.parse(parsed)
          } catch (_) {
            parsed = null
          }
        }
        if (res.statusCode === 200 && parsed?.code === 200) resolve(parsed.data)
        else {
          const error = new Error(parsed?.message || '上传识别失败，请稍后重试')
          error.status = res.statusCode === 200 ? parsed?.code : res.statusCode
          reject(error)
        }
      },
      fail: (error) => reject(networkFailure(error, 'UPLOAD', url, baseUrl))
    })
  })
}

async function uploadRequest(url, filePath, formData = {}, loadingTitle = '语音识别中…') {
  if (loadingCount++ === 0) uni.showLoading({ title: loadingTitle })
  try {
    const token = await ensureLogin()
    try {
      return await uploadTransport(url, filePath, formData, token)
    } catch (error) {
      if (error.status !== 401) throw error
      if (uni.getStorageSync(TOKEN_KEY) === token) uni.removeStorageSync(TOKEN_KEY)
      return await uploadTransport(url, filePath, formData, await ensureLogin())
    }
  } catch (error) {
    pendingErrorMessage = error.message || '语音识别失败，请重试'
    throw error
  } finally {
    if (--loadingCount === 0) {
      uni.hideLoading()
      if (pendingErrorMessage) {
        const message = pendingErrorMessage
        pendingErrorMessage = ''
        uni.showToast({ title: message, icon: 'none', duration: 2500 })
      }
    }
  }
}

export default {
  auth: {
    me: async () => {
      const profile = await request('/auth/me')
      if (profile && typeof profile.themeUnlimited === 'boolean') {
        notifyAccountWhitelist(profile.themeUnlimited)
      }
      return profile
    },
    rename: (displayName) => request('/auth/me', 'PUT', { displayName }),
    updateTheme: (themeKey) => authedSilentWrite('/auth/me/theme', 'PUT', { themeKey }),
    updateAvatar: (avatar) => request('/auth/me/avatar', 'PUT', { avatar }),
    updateCustomTheme: (customThemeJson, activate = true) =>
      authedSilentWrite('/auth/me/custom-theme', 'PUT', { customThemeJson, activate }),
    updateHomeLayout: (homeLayoutJson) =>
      authedSilentWrite('/auth/me/home-layout', 'PUT', { homeLayoutJson }),
    updateCategorySkin: (categorySkinJson) =>
      authedSilentWrite('/auth/me/category-skin', 'PUT', { categorySkinJson }),
    logout: async () => {
      await request('/auth/session', 'DELETE')
      uni.removeStorageSync(TOKEN_KEY)
      notifyAccountWhitelist(false)
    }
  },
  calculator: {
    getAll: () => request('/calculators'),
    getById: (id) => request(`/calculators/${id}`),
    create: (data) => request('/calculators', 'POST', data),
    update: (id, data) => request(`/calculators/${id}`, 'PUT', data),
    archive: (id, archived) => request(`/calculators/${id}/archive`, 'POST', { archived }),
    pin: (id, pinned) => request(`/calculators/${id}/pin`, 'POST', { pinned }),
    duplicate: (id) => request(`/calculators/${id}/duplicate`, 'POST'),
    delete: (id) => request(`/calculators/${id}`, 'DELETE')
  },
  companion: {
    list: (id) => request(`/calculators/${id}/companions`),
    invite: (id) => request(`/calculators/${id}/invitations`, 'POST'),
    revoke: (id, inviteId) => request(`/calculators/${id}/invitations/${inviteId}`, 'DELETE'),
    remove: (id, accountId) => request(`/calculators/${id}/companions/${accountId}`, 'DELETE'),
    preview: (token) => request(`/invitations/${encodeURIComponent(token)}`),
    accept: (token) => request(`/invitations/${encodeURIComponent(token)}/accept`, 'POST')
  },
  bill: {
    preview: (data) => request('/bills/preview', 'POST', data),
    save: (data) => request('/bills', 'POST', data),
    update: (id, data) => request(`/bills/${id}`, 'PUT', data),
    getById: (id) => request(`/bills/${id}`),
    getPage: (params = {}) => request('/bills', 'GET', params),
    updateTransferStatus: (id, data) => request(`/bills/${id}/transfers/status`, 'POST', data),
    delete: (id) => request(`/bills/${id}`, 'DELETE')
  },
  ledger: {
    overview: (params = {}) => request('/ledger/overview', 'GET', params),
    categories: (bookId = null, includeHidden = false) => {
      const params = {}
      if (bookId != null) params.bookId = bookId
      if (includeHidden) params.includeHidden = true
      return request('/ledger/categories', 'GET', Object.keys(params).length ? params : null)
    },
    createCustomCategory: (data) => request('/ledger/categories/custom', 'POST', data),
    updateCategory: (categoryKey, data) => request(`/ledger/categories/${encodeURIComponent(categoryKey)}`, 'PUT', data),
    deleteCategory: (categoryKey, params = {}) => {
      const qs = Object.entries(params)
        .filter(([, v]) => v != null && v !== '')
        .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
        .join('&')
      return request(`/ledger/categories/${encodeURIComponent(categoryKey)}${qs ? '?' + qs : ''}`, 'DELETE')
    },
    restoreCategory: (categoryKey, params = {}) => {
      const qs = Object.entries(params)
        .filter(([, v]) => v != null && v !== '')
        .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`)
        .join('&')
      return request(`/ledger/categories/${encodeURIComponent(categoryKey)}/restore${qs ? '?' + qs : ''}`, 'POST')
    },
    reorderCategories: (data) => request('/ledger/categories/reorder', 'PUT', data),
    deleteCustomCategory: (id) => request(`/ledger/categories/custom/${id}`, 'DELETE'),
    getBudgets: (params = {}) => request('/ledger/budgets', 'GET', params),
    saveBudgets: (data) => request('/ledger/budgets', 'PUT', data),
    templates: (params = {}) => request('/ledger/templates', 'GET', params),
    createTemplate: (data) => request('/ledger/templates', 'POST', data),
    updateTemplate: (id, data) => request(`/ledger/templates/${id}`, 'PUT', data),
    deleteTemplate: (id) => request(`/ledger/templates/${id}`, 'DELETE'),
    applyTemplates: (data) => request('/ledger/templates/apply', 'POST', data),
    settlement: (params = {}) => request('/ledger/settlement', 'GET', params),
    markSettlement: (data) => request('/ledger/settlement/mark', 'POST', data),
    exportCsv: (params = {}) => request('/ledger/entries/export', 'GET', params),
    exportExcel: (params = {}) => request('/ledger/entries/export-excel', 'GET', params),
    books: () => request('/ledger/books'),
    createBook: (data) => request('/ledger/books', 'POST', data),
    updateBook: (id, data) => request(`/ledger/books/${id}`, 'PUT', data),
    deleteBook: (id) => request(`/ledger/books/${id}`, 'DELETE'),
    bookMembers: (id) => request(`/ledger/books/${id}/members`),
    createBookInvite: (id) => request(`/ledger/books/${id}/invitations`, 'POST'),
    revokeBookInvite: (id, inviteId) => request(`/ledger/books/${id}/invitations/${inviteId}`, 'DELETE'),
    removeBookMember: (id, accountId) => request(`/ledger/books/${id}/members/${accountId}`, 'DELETE'),
    leaveBook: (id) => request(`/ledger/books/${id}/leave`, 'POST'),
    previewBookInvite: (token) => request(`/ledger/invitations/${encodeURIComponent(token)}`),
    acceptBookInvite: (token) => request(`/ledger/invitations/${encodeURIComponent(token)}/accept`, 'POST'),
    getMonth: (params = {}) => request('/ledger/entries', 'GET', params),
    drilldown: (params = {}) => request('/ledger/entries/drilldown', 'GET', params),
    createBatch: (entries, bookId = null) => request('/ledger/entries', 'POST', bookId != null ? { bookId, entries } : { entries }),
    update: (id, data) => request(`/ledger/entries/${id}`, 'PUT', data),
    delete: (id) => request(`/ledger/entries/${id}`, 'DELETE'),
    batchDelete: (entryIds) => request('/ledger/entries/batch-delete', 'POST', { entryIds }),
    linkBill: (data) => request('/ledger/entries/link-bill', 'POST', data),
    applySplitResult: (data) => request('/ledger/entries/apply-split-result', 'POST', data),
    previewTransfer: (data) => request('/ledger/entries/transfer/preview', 'POST', data),
    executeTransfer: (data) => request('/ledger/entries/transfer/execute', 'POST', data),
    statistics: (params = {}) => request('/ledger/statistics', 'GET', params),
    wallets: (params = {}) => request('/ledger/wallets', 'GET', params),
    walletSurplus: (params = {}) => request('/ledger/wallets/surplus', 'GET', params),
    createWallet: (data) => request('/ledger/wallets', 'POST', data),
    walletDetail: (id, params = {}) => request(`/ledger/wallets/${id}`, 'GET', params),
    updateWallet: (id, data) => request(`/ledger/wallets/${id}`, 'PUT', data),
    deleteWallet: (id) => request(`/ledger/wallets/${id}`, 'DELETE'),
    depositWallet: (id, data) => request(`/ledger/wallets/${id}/deposit`, 'POST', data),
    withdrawWallet: (id, data) => request(`/ledger/wallets/${id}/withdraw`, 'POST', data),
    deleteWalletTransaction: (walletId, txId) => request(`/ledger/wallets/${walletId}/transactions/${txId}`, 'DELETE'),
    updateWalletTxCategory: (walletId, txId, data) => request(`/ledger/wallets/${walletId}/transactions/${txId}/category`, 'PUT', data),
    createWalletCategory: (walletId, data) => request(`/ledger/wallets/${walletId}/categories`, 'POST', data),
    updateWalletCategory: (walletId, categoryId, data) => request(`/ledger/wallets/${walletId}/categories/${categoryId}`, 'PUT', data),
    deleteWalletCategory: (walletId, categoryId) => request(`/ledger/wallets/${walletId}/categories/${categoryId}`, 'DELETE'),
    createWalletWish: (walletId, data) => request(`/ledger/wallets/${walletId}/wishes`, 'POST', data),
    updateWalletWish: (walletId, wishId, data) => request(`/ledger/wallets/${walletId}/wishes/${wishId}`, 'PUT', data),
    allocateWalletWish: (walletId, wishId, data) => request(`/ledger/wallets/${walletId}/wishes/${wishId}/allocate`, 'POST', data),
    deallocateWalletWish: (walletId, wishId, data) => request(`/ledger/wallets/${walletId}/wishes/${wishId}/deallocate`, 'POST', data),
    fulfillWalletWish: (walletId, wishId, data) => request(`/ledger/wallets/${walletId}/wishes/${wishId}/fulfill`, 'POST', data),
    deleteWalletWish: (walletId, wishId) => request(`/ledger/wallets/${walletId}/wishes/${wishId}`, 'DELETE'),
    walletWishes: (params = {}) => request('/ledger/wishes', 'GET', params),
    checkinNoSpend: (data = {}) => request('/ledger/checkins/no-spend', 'POST', data),
    cancelNoSpendCheckin: (date = '', bookId = null) => {
      const params = []
      if (date) params.push(`date=${encodeURIComponent(date)}`)
      if (bookId != null && bookId !== '') params.push(`bookId=${encodeURIComponent(bookId)}`)
      const qs = params.length ? `?${params.join('&')}` : ''
      return request(`/ledger/checkins/no-spend${qs}`, 'DELETE')
    }
  },
  ai: {
    asr: (filePath) => uploadRequest('/ai/asr', filePath, {}, '正在转写语音…'),
    parseLedger: (data) => request('/ai/ledger/parse', 'POST', data),
    voiceParseLedger: (filePath, referenceDate = '', bookId = null, options = {}) => {
      const formData = {}
      if (referenceDate) formData.referenceDate = referenceDate
      if (bookId != null) formData.bookId = String(bookId)
      if (options?.year != null) formData.year = String(options.year)
      if (options?.month != null) formData.month = String(options.month)
      if (options?.targetEntryId != null) formData.targetEntryId = String(options.targetEntryId)
      return uploadRequest('/ai/ledger/voice-parse', filePath, formData, '语音识别处理中…')
    },
    generateCalculator: (data) => request('/ai/calculator/generate', 'POST', data),
    parseBill: (data) => request('/ai/bill/parse', 'POST', data),
    voiceParseBill: (filePath, calculatorId, options = {}) => {
      const formData = { calculatorId: String(calculatorId) }
      if (options?.referenceYear != null) formData.referenceYear = String(options.referenceYear)
      if (options?.referenceMonth != null) formData.referenceMonth = String(options.referenceMonth)
      return uploadRequest('/ai/bill/voice-parse', filePath, formData, '正在识别账单金额…')
    },
    voiceGenerateCalculator: (filePath, context = null) =>
      uploadRequest('/ai/calculator/voice-generate', filePath, context ? { contextJson: JSON.stringify(context) } : {}, '正在解析分账规则…'),
    ledgerInsight: (data = {}) => request('/ai/ledger/insight', 'POST', data)
  },
  analytics: {
    sendEvents: (events) => silentPost('/analytics/events', { events })
  },
  reminders: {
    getPreferences: () => request('/reminders/preferences'),
    updatePreferences: (data) => request('/reminders/preferences', 'PUT', data),
    reportSubscribe: (results) => request('/reminders/subscribe-report', 'POST', { results })
  },
  oss: {
    getPostPolicy: (data = {}) => authedSilentPost('/oss/post-policy', data),
    deleteObject: (url) => silentPost('/oss/delete', { url })
  },
  customThemes: {
    list: () => request('/themes/custom'),
    listSilent: () => authedSilentPostGet('/themes/custom'),
    upsert: (data) => request('/themes/custom', 'POST', data),
    activate: (themeUid, applyLayout = true, applyCategorySkin = true) =>
      request(`/themes/custom/${encodeURIComponent(themeUid)}/activate`, 'POST', { applyLayout, applyCategorySkin }),
    remove: (themeUid) => request(`/themes/custom/${encodeURIComponent(themeUid)}`, 'DELETE')
  },
  officialThemes: {
    catalog: () => silentPublicGet('/themes/official')
  },
  themeEntitlements: {
    get: () => request('/themes/entitlements'),
    getSilent: () => authedSilentPostGet('/themes/entitlements'),
    unlock: (themeKey) => request(`/themes/official/${encodeURIComponent(themeKey)}/unlock`, 'POST'),
    referrals: () => request('/themes/referrals')
  }
}
