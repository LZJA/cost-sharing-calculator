package com.costsharing.calculator.auth;

import com.costsharing.calculator.analytics.AnalyticsExcludedAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * 真实微信客户端与反机器人/反沙箱校验守卫。
 * 用于保护新建共享账本、生成同伴邀请等会写入共享关系数据的敏感操作。
 * 兼容未携带客户端环境请求头的线上旧版真实微信客户端。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealWeChatClientGuard {

    private static final Set<String> REAL_WECHAT_PLATFORMS = Set.of("ios", "android", "ohos", "mac", "windows");
    private static final Set<Integer> BLOCKED_WECHAT_SCENES = Set.of(1129, 1154);

    private final AccountRepository accountRepository;
    private final AnalyticsExcludedAccountRepository excludedAccountRepository;

    public void assertAllowed(
            Long accountId,
            String actionLabel,
            String envVersion,
            String platform,
            String scene,
            String host) {
        String action = (actionLabel == null || actionLabel.isBlank()) ? "该操作" : actionLabel;

        // 后台明确开启 theme_unlimited 的白名单账号允许在体验版/开发版自测全部共享与邀请功能
        if (accountId != null && accountRepository.findById(accountId)
                .map(a -> Boolean.TRUE.equals(a.getThemeUnlimited()))
                .orElse(false)) {
            log.debug("白名单账号放行{}: accountId={}, envVersion={}, platform={}", action, accountId, envVersion, platform);
            return;
        }

        if (accountId != null && excludedAccountRepository.existsById(accountId)) {
            log.warn("拦截已标记机器/排除账号{}: accountId={}", action, accountId);
            throw new AccessException(403, "当前账号暂不支持" + action);
        }
        String normEnv = envVersion == null ? "" : envVersion.trim().toLowerCase(Locale.ROOT);
        if (!normEnv.isEmpty() && !"release".equals(normEnv)) {
            log.warn("拦截非正式版环境{}: accountId={}, envVersion={}, platform={}, scene={}",
                    action, accountId, normEnv, platform, scene);
            throw new AccessException(403, "当前环境不支持" + action);
        }
        String normPlatform = platform == null ? "" : platform.trim().toLowerCase(Locale.ROOT);
        if (!normPlatform.isEmpty() && !REAL_WECHAT_PLATFORMS.contains(normPlatform)) {
            log.warn("拦截非真实微信设备平台{}: accountId={}, platform={}, envVersion={}",
                    action, accountId, normPlatform, normEnv);
            throw new AccessException(403, "当前环境不支持" + action);
        }
        String normHost = host == null ? "" : host.trim().toLowerCase(Locale.ROOT);
        if (!normHost.isEmpty() && !"wechat".equals(normHost)) {
            log.warn("拦截非微信宿主{}: accountId={}, host={}", action, accountId, normHost);
            throw new AccessException(403, "当前环境不支持" + action);
        }
        String normScene = scene == null ? "" : scene.trim();
        if (!normScene.isEmpty()) {
            try {
                int sceneCode = Integer.parseInt(normScene);
                if (sceneCode <= 0 || BLOCKED_WECHAT_SCENES.contains(sceneCode)) {
                    log.warn("拦截受限/爬虫场景{}: accountId={}, scene={}", action, accountId, sceneCode);
                    throw new AccessException(403, "当前环境不支持" + action);
                }
            } catch (NumberFormatException e) {
                log.warn("拦截异常场景值{}: accountId={}, scene={}", action, accountId, normScene);
                throw new AccessException(403, "当前环境不支持" + action);
            }
        }
    }
}
