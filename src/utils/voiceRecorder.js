/**
 * 微信小程序通用录音管理器封装（兼容个人与企业主体小程序）。
 * 录制成轻量化 16kHz 单声道 MP3，随后上传至后端交由阿里云百炼（Qwen ASR）转文字。
 */

export function ensureRecordPermission() {
  return new Promise((resolve, reject) => {
    if (typeof uni === "undefined" || typeof uni.authorize !== "function") {
      resolve();
      return;
    }
    uni.getSetting({
      success: (res) => {
        if (res.authSetting && res.authSetting["scope.record"]) {
          resolve();
          return;
        }
        uni.authorize({
          scope: "scope.record",
          success: () => resolve(),
          fail: () => {
            uni.showModal({
              title: "需要麦克风权限",
              content: "语音记账与口述分账需要开启麦克风权限，请在设置中允许使用麦克风。",
              confirmText: "去开启",
              success: (modalRes) => {
                if (modalRes.confirm) {
                  uni.openSetting({
                    success: (settingRes) => {
                      if (settingRes.authSetting && settingRes.authSetting["scope.record"]) resolve();
                      else reject(new Error("未开启麦克风权限"));
                    },
                    fail: () => reject(new Error("未开启麦克风权限")),
                  });
                } else {
                  reject(new Error("已取消语音权限授权"));
                }
              },
            });
          },
        });
      },
      fail: () => resolve(),
    });
  });
}

export const VOICE_MAX_SECONDS = 60;
export const VOICE_WARNING_SECONDS = 45;

export function createVoiceRecorder({ onStart, onStop, onError, onTick } = {}) {
  let manager = null;
  let recording = false;
  let cancelled = false;
  let startedAt = 0;
  let timer = null;

  const clearTimer = () => {
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
  };

  const getManager = () => {
    if (manager) return manager;
    if (typeof uni === "undefined" || typeof uni.getRecorderManager !== "function") {
      throw new Error("当前环境不支持录音，请直接使用文字输入");
    }
    manager = uni.getRecorderManager();
    manager.onStart(() => {
      recording = true;
      startedAt = Date.now();
      onStart?.();
      clearTimer();
      timer = setInterval(() => {
        const elapsed = Math.min(VOICE_MAX_SECONDS, Math.floor((Date.now() - startedAt) / 1000));
        const remaining = Math.max(0, VOICE_MAX_SECONDS - elapsed);
        onTick?.(elapsed, remaining);
      }, 250);
    });
    manager.onStop((res) => {
      clearTimer();
      const durationMs = res?.duration || (startedAt ? Date.now() - startedAt : 0);
      const wasCancelled = cancelled;
      recording = false;
      cancelled = false;
      if (wasCancelled) return;
      if (durationMs < 600 || !res?.tempFilePath) {
        onError?.(new Error("说话时间太短，请按住说话至少 1 秒"));
        return;
      }
      onStop?.(res.tempFilePath, durationMs);
    });
    manager.onError((err) => {
      clearTimer();
      recording = false;
      cancelled = false;
      onError?.(new Error(err?.errMsg ? "录音失败，请重试" : "录音失败"));
    });
    return manager;
  };

  return {
    async start() {
      if (recording) return;
      await ensureRecordPermission();
      cancelled = false;
      const recorder = getManager();
      recorder.start({
        duration: 60000,
        sampleRate: 16000,
        numberOfChannels: 1,
        encodeBitRate: 48000,
        format: "mp3",
      });
    },
    stop() {
      if (!recording) return;
      cancelled = false;
      try { getManager().stop(); } catch (_) {}
    },
    cancel() {
      if (!recording) return;
      cancelled = true;
      clearTimer();
      try { getManager().stop(); } catch (_) {}
      recording = false;
    },
    isRecording() {
      return recording;
    },
    destroy() {
      clearTimer();
      if (recording) {
        cancelled = true;
        try { manager?.stop(); } catch (_) {}
      }
      recording = false;
    },
  };
}
