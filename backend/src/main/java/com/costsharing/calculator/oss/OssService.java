package com.costsharing.calculator.oss;

import com.costsharing.calculator.auth.AccessException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * 阿里云 OSS 直传签名与文件清理服务（纯 JDK 实现，零第三方 SDK 内存开销）。
 * 目录严格隔离在 {@code aliyun.oss.prefix}（默认 {@code cost-sharing/}）下，
 * 与 high-eq 项目的 {@code chat-images/} 互不干扰。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OssService {

    private static final Set<String> ALLOWED_FOLDERS = Set.of(
            "home-cards",
            "home-card-backgrounds",
            "card-backgrounds",
            "user-avatars",
            "book-avatars",
            "book-backgrounds",
            "wallet-backgrounds",
            "theme-backgrounds",
            "calc-backgrounds",
            "category-icons"
    );

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final long MAX_UPLOAD_BYTES = 10L * 1024 * 1024;
    private static final DateTimeFormatter ISO_UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
            .withZone(ZoneOffset.UTC);
    private static final DateTimeFormatter RFC_1123_GMT = DateTimeFormatter.RFC_1123_DATE_TIME
            .withZone(ZoneOffset.UTC);

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${aliyun.oss.endpoint:}")
    private String endpoint;

    @Value("${aliyun.oss.bucket-name:}")
    private String bucketName;

    @Value("${aliyun.oss.public-url-base:}")
    private String publicUrlBase;

    @Value("${aliyun.oss.prefix:cost-sharing/}")
    private String prefix;

    @Value("${aliyun.oss.access-key-id:}")
    private String accessKeyId;

    @Value("${aliyun.oss.access-key-secret:}")
    private String accessKeySecret;

    @Value("${aliyun.oss.presign-expire-seconds:300}")
    private long presignExpireSeconds;

    public record PostPolicyResponse(
            String host,
            String objectKey,
            String publicUrl,
            String accessKeyId,
            String policy,
            String signature,
            String successActionStatus,
            long expireAt
    ) {}

    public record OssObjectInfo(
            String key,
            long size,
            Instant lastModified,
            String publicUrl
    ) {}

    public PostPolicyResponse generatePostPolicy(Long accountId, String folder, String fileName, String contentType) {
        validateConfig();
        if (accountId == null || accountId <= 0) {
            throw new AccessException(401, "请先登录");
        }
        String safeFolder = sanitizeFolder(folder);
        String ext = resolveExtension(fileName, contentType);
        String objectKey = normalizedPrefix() + safeFolder + "/" + accountId + "/"
                + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12)
                + "." + ext;

        long expireSec = Math.max(60L, Math.min(3600L, presignExpireSeconds));
        Instant expireInstant = Instant.now().plusSeconds(expireSec);

        Map<String, Object> policyDoc = new LinkedHashMap<>();
        policyDoc.put("expiration", ISO_UTC.format(expireInstant));
        policyDoc.put("conditions", List.of(
                Map.of("bucket", bucketName.trim()),
                List.of("eq", "$key", objectKey),
                List.of("content-length-range", 1, MAX_UPLOAD_BYTES),
                Map.of("success_action_status", "200")
        ));

        try {
            String policyJson = objectMapper.writeValueAsString(policyDoc);
            String policyBase64 = Base64.getEncoder().encodeToString(policyJson.getBytes(StandardCharsets.UTF_8));
            String signature = signHmacSha1Base64(policyBase64, accessKeySecret.trim());
            return new PostPolicyResponse(
                    resolveUploadHost(),
                    objectKey,
                    resolvePublicUrl(objectKey),
                    accessKeyId.trim(),
                    policyBase64,
                    signature,
                    "200",
                    expireInstant.toEpochMilli()
            );
        } catch (Exception e) {
            log.error("生成阿里云 OSS 直传签名失败", e);
            throw new AccessException(500, "生成图片上传签名失败，请稍后重试");
        }
    }

    /**
     * 仅允许删除当前账号在 cost-sharing/<folder>/<accountId>/ 目录下自己上传的图片。
     */
    public boolean deleteOwnedObject(Long accountId, String urlOrKey) {
        if (accountId == null || accountId <= 0 || isBlank(urlOrKey)) return false;
        if (!isConfigured()) return false;
        String objectKey = extractOwnedObjectKey(accountId, urlOrKey);
        if (objectKey == null) return false;

        try {
            String gmtDate = RFC_1123_GMT.format(Instant.now());
            String canonicalResource = "/" + bucketName.trim() + "/" + objectKey;
            String stringToSign = "DELETE\n\n\n" + gmtDate + "\n" + canonicalResource;
            String signature = signHmacSha1Base64(stringToSign, accessKeySecret.trim());
            String targetUrl = resolveUploadHost() + "/" + objectKey;

            HttpRequest req = HttpRequest.newBuilder(URI.create(targetUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Date", gmtDate)
                    .header("Authorization", "OSS " + accessKeyId.trim() + ":" + signature)
                    .DELETE()
                    .build();

            HttpResponse<Void> resp = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            int code = resp.statusCode();
            if (code == 204 || code == 200 || code == 404) {
                return true;
            }
            log.warn("删除 OSS 图片返回非预期状态码: status={}, key={}", code, objectKey);
            return false;
        } catch (Exception e) {
            log.warn("删除 OSS 图片失败: key={}, err={}", objectKey, e.getMessage());
            return false;
        }
    }

    public String extractOwnedObjectKey(Long accountId, String urlOrKey) {
        if (accountId == null || isBlank(urlOrKey)) return null;
        String trimmed = urlOrKey.trim();
        int qIdx = trimmed.indexOf('?');
        if (qIdx >= 0) trimmed = trimmed.substring(0, qIdx);
        int hIdx = trimmed.indexOf('#');
        if (hIdx >= 0) trimmed = trimmed.substring(0, hIdx);

        String key = null;
        String uploadBase = resolveUploadHost() + "/";
        String pubBase = isBlank(publicUrlBase) ? null : trimTrailingSlash(publicUrlBase.trim()) + "/";
        if (pubBase != null && trimmed.startsWith(pubBase)) {
            key = trimmed.substring(pubBase.length());
        } else if (trimmed.startsWith(uploadBase)) {
            key = trimmed.substring(uploadBase.length());
        } else if (!trimmed.contains("://")) {
            key = trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
        }
        if (isBlank(key) || key.contains("..")) return null;

        String pfx = normalizedPrefix();
        if (!key.startsWith(pfx)) return null;
        String rest = key.substring(pfx.length());
        String[] parts = rest.split("/");
        if (parts.length != 3) return null;
        if (!ALLOWED_FOLDERS.contains(parts[0])) return null;
        if (!String.valueOf(accountId).equals(parts[1])) return null;
        if (!parts[2].matches("^[0-9]+-[a-fA-F0-9]{8,36}\\.(jpg|jpeg|png|webp|gif)$")) return null;
        return key;
    }

    /**
     * 管理员列出 cost-sharing/ 前缀下的 OSS 对象（基于阿里云 OSS ListObjectsV2，零第三方 SDK）。
     */
    public List<OssObjectInfo> listObjects(String subPrefix, int maxObjects) {
        validateConfig();
        String basePrefix = normalizedPrefix();
        String cleanSub = sanitizeSubPrefix(subPrefix);
        String fullPrefix = basePrefix + cleanSub;
        int cap = Math.max(1, Math.min(10000, maxObjects));

        List<OssObjectInfo> result = new ArrayList<>();
        String continuationToken = null;
        int pageGuard = 0;

        while (result.size() < cap && pageGuard++ < 30) {
            try {
                String gmtDate = RFC_1123_GMT.format(Instant.now());
                String canonicalResource = "/" + bucketName.trim() + "/";
                String stringToSign = "GET\n\n\n" + gmtDate + "\n" + canonicalResource;
                String signature = signHmacSha1Base64(stringToSign, accessKeySecret.trim());

                StringBuilder query = new StringBuilder();
                query.append("list-type=2");
                query.append("&max-keys=").append(Math.min(1000, cap - result.size()));
                query.append("&prefix=").append(urlEncodeQuery(fullPrefix));
                if (continuationToken != null && !continuationToken.isBlank()) {
                    query.append("&continuation-token=").append(urlEncodeQuery(continuationToken));
                }

                String url = resolveUploadHost() + "/?" + query;
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header("Date", gmtDate)
                        .header("Authorization", "OSS " + accessKeyId.trim() + ":" + signature)
                        .GET()
                        .build();

                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    log.warn("列出 OSS 对象失败: status={}, prefix={}", resp.statusCode(), fullPrefix);
                    throw new AccessException(502, "列出阿里云 OSS 文件失败（HTTP " + resp.statusCode() + "）");
                }

                ListPage page = parseListObjectsXml(resp.body(), basePrefix);
                result.addAll(page.items());
                if (!page.truncated() || page.nextToken() == null || page.nextToken().isBlank()) {
                    break;
                }
                continuationToken = page.nextToken();
            } catch (AccessException e) {
                throw e;
            } catch (Exception e) {
                log.error("列出 OSS 对象异常: prefix={}", fullPrefix, e);
                throw new AccessException(502, "连接阿里云 OSS 列举文件失败: " + e.getMessage());
            }
        }
        return result;
    }

    /**
     * 管理员安全删除指定 objectKey（强制锁定在 cost-sharing/ 前缀且仅允许图片后缀）。
     */
    public boolean deleteObjectByAdmin(String objectKey) {
        if (!isConfigured() || !isManagedImageObjectKey(objectKey)) {
            return false;
        }
        String cleanKey = objectKey.trim();
        try {
            String gmtDate = RFC_1123_GMT.format(Instant.now());
            String canonicalResource = "/" + bucketName.trim() + "/" + cleanKey;
            String stringToSign = "DELETE\n\n\n" + gmtDate + "\n" + canonicalResource;
            String signature = signHmacSha1Base64(stringToSign, accessKeySecret.trim());
            String encodedPath = encodeObjectKeyPath(cleanKey);
            String targetUrl = resolveUploadHost() + "/" + encodedPath;

            HttpRequest req = HttpRequest.newBuilder(URI.create(targetUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Date", gmtDate)
                    .header("Authorization", "OSS " + accessKeyId.trim() + ":" + signature)
                    .DELETE()
                    .build();

            HttpResponse<Void> resp = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
            int code = resp.statusCode();
            if (code == 204 || code == 200 || code == 404) {
                return true;
            }
            log.warn("管理员删除 OSS 图片返回非预期状态码: status={}, key={}", code, cleanKey);
            return false;
        } catch (Exception e) {
            log.warn("管理员删除 OSS 图片失败: key={}, err={}", cleanKey, e.getMessage());
            return false;
        }
    }

    public boolean isManagedImageObjectKey(String objectKey) {
        if (isBlank(objectKey)) return false;
        String clean = objectKey.trim();
        if (clean.contains("..") || clean.contains("\\") || clean.endsWith("/")) return false;
        String basePrefix = normalizedPrefix();
        if (!clean.startsWith(basePrefix)) return false;
        int dot = clean.lastIndexOf('.');
        if (dot < 0 || dot >= clean.length() - 1) return false;
        String ext = clean.substring(dot + 1).toLowerCase(Locale.ROOT);
        return ALLOWED_EXTENSIONS.contains(ext);
    }

    public String getNormalizedPrefix() {
        return normalizedPrefix();
    }

    private record ListPage(List<OssObjectInfo> items, boolean truncated, String nextToken) {}

    ListPage parseListObjectsXml(String xml, String requiredPrefix) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);

        Document doc = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));

        boolean truncated = "true".equalsIgnoreCase(firstTagText(doc.getDocumentElement(), "IsTruncated"));
        String nextToken = firstTagText(doc.getDocumentElement(), "NextContinuationToken");

        List<OssObjectInfo> items = new ArrayList<>();
        NodeList nodes = doc.getElementsByTagName("Contents");
        for (int i = 0; i < nodes.getLength(); i++) {
            if (!(nodes.item(i) instanceof Element el)) continue;
            String key = firstTagText(el, "Key");
            if (isBlank(key) || !key.startsWith(requiredPrefix) || key.endsWith("/")) continue;
            long size = 0L;
            String sizeStr = firstTagText(el, "Size");
            if (!isBlank(sizeStr)) {
                try { size = Long.parseLong(sizeStr.trim()); } catch (NumberFormatException ignored) {}
            }
            Instant lastModified = Instant.EPOCH;
            String lmStr = firstTagText(el, "LastModified");
            if (!isBlank(lmStr)) {
                try { lastModified = Instant.parse(lmStr.trim()); } catch (Exception ignored) {}
            }
            items.add(new OssObjectInfo(key, size, lastModified, resolvePublicUrl(key)));
        }
        return new ListPage(items, truncated, nextToken);
    }

    private static String firstTagText(Element parent, String tagName) {
        NodeList list = parent.getElementsByTagName(tagName);
        if (list.getLength() == 0 || list.item(0) == null) return "";
        String txt = list.item(0).getTextContent();
        return txt == null ? "" : txt.trim();
    }

    private static String sanitizeSubPrefix(String subPrefix) {
        if (isBlank(subPrefix)) return "";
        String s = subPrefix.trim();
        while (s.startsWith("/")) s = s.substring(1);
        if (s.contains("..")) return "";
        return s;
    }

    private static String urlEncodeQuery(String raw) {
        return URLEncoder.encode(raw, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String encodeObjectKeyPath(String key) {
        String[] parts = key.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append('/');
            sb.append(URLEncoder.encode(parts[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        return sb.toString();
    }

    public boolean isConfigured() {
        return !isBlank(endpoint) && !isBlank(bucketName) && !isBlank(accessKeyId) && !isBlank(accessKeySecret);
    }

    private void validateConfig() {
        if (!isConfigured()) {
            throw new AccessException(503, "阿里云 OSS 未配置完整，请检查 ALIYUN_OSS_ENDPOINT / BUCKET / KEY 环境变量");
        }
    }

    private String sanitizeFolder(String folder) {
        String clean = folder == null ? "" : folder.trim().toLowerCase(Locale.ROOT);
        return ALLOWED_FOLDERS.contains(clean) ? clean : "card-backgrounds";
    }

    private String resolveExtension(String fileName, String contentType) {
        if (!isBlank(fileName)) {
            String clean = fileName.trim().split("\\?")[0];
            int dot = clean.lastIndexOf('.');
            if (dot >= 0 && dot < clean.length() - 1) {
                String ext = clean.substring(dot + 1).toLowerCase(Locale.ROOT);
                if (ALLOWED_EXTENSIONS.contains(ext)) return ext.equals("jpeg") ? "jpg" : ext;
            }
        }
        String ct = contentType == null ? "" : contentType.trim().toLowerCase(Locale.ROOT);
        return switch (ct) {
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            case "image/gif" -> "gif";
            default -> "jpg";
        };
    }

    private String normalizedPrefix() {
        String p = isBlank(prefix) ? "cost-sharing/" : prefix.trim();
        while (p.startsWith("/")) p = p.substring(1);
        if (!p.endsWith("/")) p += "/";
        return p;
    }

    public String resolveUploadHost() {
        return "https://" + bucketName.trim() + "." + trimProtocol(endpoint.trim());
    }

    public String resolvePublicUrl(String objectKey) {
        if (!isBlank(publicUrlBase)) {
            return trimTrailingSlash(publicUrlBase.trim()) + "/" + objectKey;
        }
        return resolveUploadHost() + "/" + objectKey;
    }

    static String signHmacSha1Base64(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(raw);
    }

    private static String trimProtocol(String value) {
        if (value.startsWith("https://")) return trimTrailingSlash(value.substring("https://".length()));
        if (value.startsWith("http://")) return trimTrailingSlash(value.substring("http://".length()));
        return trimTrailingSlash(value);
    }

    private static String trimTrailingSlash(String value) {
        String s = value;
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
