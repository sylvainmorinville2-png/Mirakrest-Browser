/* global browser */
"use strict";

let nativePort = null;
const contentPorts = new Set();

let currentConfig = {
  profile: {
    userAgent: "",
    platformOverride: "Linux armv81",
    webglVendor: "Qualcomm",
    webglRenderer: "Adreno (TM) 740",
    hardwareConcurrency: 8,
    deviceMemoryGb: 8,
    screenWidth: 412,
    screenHeight: 915,
    localeTag: "en-US",
    timezoneId: "UTC",
    canvasNoiseSeed: 71429,
    audioNoiseSeed: 39201,
    webrtcPolicy: "PROXY_ONLY",
    sensorShieldEnabled: true,
    fingerprinterTripwireEnabled: true,
    clientHintsAlignEnabled: true,
    chUa: "",
    chMobile: "?1",
    chPlatform: "\"Android\"",
    proxyProtocol: "NONE",
    proxyHost: "",
    proxyPort: 823,
    proxyUsername: "",
    proxyPassword: "",
    humanCadenceShapingEnabled: false,
    trafficShapingMood: "FAST_READER",
    trafficShapingMaxConcurrentBg: 3,
    trafficShapingMaxDelayMs: 2200,
    trafficShapingOrderPerturbEnabled: true,
    trafficShapingMu: 4.55,
    trafficShapingSigma: 0.45,
    consentApiDegradationEnabled: false,
    consentAutoEscalateThreshold: 3,
    captchaCompatibilityShieldEnabled: true,
    cppGeckoEngineHardeningEnabled: true,
    http2AkamaiCoherentModeEnabled: false,
    zeroRaceDocStartStealthEnabled: true,
    workerAndIframeRealmSyncEnabled: true,
    descriptorAndStackHygieneEnabled: true
  },
  chamera: {
    isArmed: true,
    sourceType: "SYNTH_SMPTE",
    loopbackMediaUrl: "",
    imageDataUrl: "",
    mediaMimeType: "",
    width: 1280,
    height: 720,
    targetFps: 30,
    facingMode: "user",
    emulatedDeviceLabel: "camera2 1, facing front",
    emulatedDeviceId: "8f4a2c9e71b0d356a8c4e1f29d0b73a5c6e8f1249a3b",
    emulatedGroupId: "3d9c7e2b40a1f865d2c9b4a7e1f08362a5c4d8e9f201",
    chainPlaybackEnabled: true,
    loopChainSequence: true,
    activeChainIndex: 0,
    defaultImageHoldSeconds: 5,
    chainedItems: [],
    zoom: 1.0,
    panX: 0.0,
    panY: 0.0,
    rotationDegrees: 0,
    mirrorHorizontal: false,
    fitMode: "COVER",
    isFrozen: false,
    isVideoPlaying: true,
    videoSeekPercent: -1,
    brightness: 1.0,
    contrast: 1.0,
    syntheticQrPayload: "https://mirakest.dev/verify?token=QA-9941",
    sensorGrainIntensity: 0.06,
    autoExposureBreathing: true,
    microJitterStabilization: false,
    muteVirtualAudio: false,
    autoMatchDeviceMetadataAndAspect: true,
    autoResolutionAndLightingBoost: true,
    textLegibilitySharpenStrength: 0.65,
    sensorType: "OMNIVISION_PURECEL_FRONT",
    lensDistortionK1: -0.048,
    lensDistortionK2: 0.013,
    lensChromaticMicroVignette: true,
    gpsMetadataEnabled: false,
    gpsLatitude: 0.0,
    gpsLongitude: 0.0,
    experimentalAdaptivePanEnabled: false,
    adaptivePanSpeed: 0.35,
    adaptivePanRange: 0.20,
    liveApiObserverEnabled: true,
    alwaysReturnValidApiResponses: false,
    deepPayloadManipulationEnabled: false,
    sdpPreferredCodec: "VP8",
    sdpMaxBitrateKbps: 2500,
    stripRtpOrientationExtensions: true,
    rewriteCapturedBlobExifAndMime: true,
    payloadMutationSearchKey: "",
    payloadMutationReplaceValue: ""
  },
  security: {
    interceptEnabled: false,
    mitmRulesEnabled: false,
    mitmRules: [],
    autoSecretFinderEnabled: true,
    canaryToken: "CHAMELEON_CANARY_7X",
    scopeHosts: ["127.0.0.1", "localhost", "httpbin.org", "example.com"]
  },
  autoUserscripts: [],
  domainShieldRules: [],
  siteDeceptionOverrides: [],
  siteApiPermissions: [],
  siteTrafficShapingOverrides: [],
  browserSettings: {
    httpsOnlyMode: true,
    sendDntHeader: true,
    sendGpcHeader: true,
    blockPopupsEnabled: true,
    forceDarkWebContent: false,
    textZoomPercent: 100
  }
};

const requestTracker = new Map();
const pendingIntercepts = new Map();

// --- CAPTCHA & Anti-Bot Challenge Origin Guard (reCAPTCHA, Turnstile, DataDome, Akamai, Kasada, Imperva, PX, hCaptcha, Arkose) ---
function isChallengeUrl(urlStr) {
  const lower = String(urlStr || "").toLowerCase();
  return (
    lower.includes("google.com/recaptcha") ||
    lower.includes("recaptcha.net") ||
    lower.includes("gstatic.com/recaptcha") ||
    lower.includes("challenges.cloudflare.com") ||
    lower.includes("/cdn-cgi/challenge-platform") ||
    lower.includes("hcaptcha.com") ||
    lower.includes("arkoselabs.com") ||
    lower.includes("funcaptcha.com") ||
    lower.includes("captcha-delivery.com") ||
    lower.includes("datadome.co") ||
    lower.includes("/akam/") ||
    lower.includes("_incapsula_resource") ||
    lower.includes("px-cdn.net") ||
    lower.includes("perimeterx.net")
  );
}

// --- Zero-Race Synchronous document_start Profile Pre-Bake Registration ---
let registeredZeroRaceScript = null;
let lastZeroRaceJson = "";

async function refreshZeroRaceDocumentStartBootstrap() {
  if (!browser.contentScripts || !browser.contentScripts.register) return;
  const prof = currentConfig.profile || {};
  if (prof.zeroRaceDocStartStealthEnabled === false) {
    if (registeredZeroRaceScript) {
      try { await registeredZeroRaceScript.unregister(); } catch (_) {}
      registeredZeroRaceScript = null;
      lastZeroRaceJson = "";
    }
    return;
  }
  // Strip large base64 imageDataUrl from synchronous pre-boot script to keep byte-0 injection sub-millisecond
  const slimChamera = Object.assign({}, currentConfig.chamera || {}, { imageDataUrl: "", chainedItems: [] });
  const prebootSnapshot = {
    profile: currentConfig.profile,
    chamera: slimChamera,
    security: { canaryToken: (currentConfig.security && currentConfig.security.canaryToken) || "CHAMELEON_CANARY_7X" },
    domainShieldRules: currentConfig.domainShieldRules || [],
    siteDeceptionOverrides: currentConfig.siteDeceptionOverrides || [],
    siteApiPermissions: currentConfig.siteApiPermissions || [],
    siteTrafficShapingOverrides: currentConfig.siteTrafficShapingOverrides || [],
    browserSettings: currentConfig.browserSettings || {}
  };
  const serialized = JSON.stringify(prebootSnapshot);
  if (serialized === lastZeroRaceJson && registeredZeroRaceScript) return;
  lastZeroRaceJson = serialized;

  const bootstrapCode =
    "(function(){try{const t=window.wrappedJSObject||window;Object.defineProperty(t,'__mk_preboot_cfg__',{value:" +
    JSON.stringify(serialized) +
    ",writable:true,enumerable:false,configurable:true});}catch(_){}})();";

  try {
    const nextReg = await browser.contentScripts.register({
      matches: ["<all_urls>"],
      allFrames: true,
      matchAboutBlank: true,
      runAt: "document_start",
      js: [{ code: bootstrapCode }]
    });
    if (registeredZeroRaceScript) {
      try { await registeredZeroRaceScript.unregister(); } catch (_) {}
    }
    registeredZeroRaceScript = nextReg;
  } catch (_) {}
}

// --- #6 Human-Cadence Traffic Shaping Engine (Experimental — OFF by default) ---
const shapingQueue = [];
let shapingInFlight = 0;
let shapingStats = {
  shapedBackgroundCount: 0,
  unshapedCriticalCount: 0,
  flushedOnHideCount: 0,
  reorderedCount: 0,
  totalDelayMs: 0
};
let lastShapingStatsEmit = 0;

function emitTrafficShapingStats(force) {
  const now = Date.now();
  if (!force && now - lastShapingStatsEmit < 1200) return;
  lastShapingStatsEmit = now;
  const avgDelay = shapingStats.shapedBackgroundCount > 0
    ? Math.round(shapingStats.totalDelayMs / shapingStats.shapedBackgroundCount)
    : 0;
  sendNative({
    type: "TRAFFIC_SHAPING_STATS",
    shapedBackgroundCount: shapingStats.shapedBackgroundCount,
    unshapedCriticalCount: shapingStats.unshapedCriticalCount,
    flushedOnHideCount: shapingStats.flushedOnHideCount,
    reorderedCount: shapingStats.reorderedCount,
    activeBackgroundInFlight: shapingInFlight,
    avgAppliedDelayMs: avgDelay,
    estimatedTtiDeltaPercent: shapingStats.shapedBackgroundCount > 0 ? 0.6 : 0.0
  });
}

function getSiteTrafficShapingOverride(urlStr) {
  try {
    const host = (new URL(urlStr).hostname || "").toLowerCase();
    const list = currentConfig.siteTrafficShapingOverrides || [];
    for (let i = 0; i < list.length; i++) {
      const pat = String(list[i].domainPattern || "").trim().toLowerCase();
      if (!pat) continue;
      if (pat.startsWith("*.")) {
        const suf = pat.slice(2);
        if (host === suf || host.endsWith("." + suf)) return list[i];
      } else if (host === pat || host.endsWith("." + pat)) {
        return list[i];
      }
    }
  } catch (_) {}
  return null;
}

function classifyTrafficPlane(details) {
  const url = String(details.url || "");
  const lower = url.toLowerCase();
  const type = String(details.type || "other").toLowerCase();

  if (
    lower.includes("127.0.0.1") ||
    lower.includes("localhost") ||
    lower.includes("::1") ||
    isChallengeUrl(lower)
  ) {
    return "USER_BLOCKING";
  }

  // Never delay DOMContentLoaded-critical, media streaming, or WebSockets
  if (
    type === "main_frame" ||
    type === "sub_frame" ||
    type === "stylesheet" ||
    type === "script" ||
    type === "font" ||
    type === "websocket" ||
    type === "media"
  ) {
    return "USER_BLOCKING";
  }

  if (
    type === "beacon" ||
    type === "ping" ||
    type === "speculative" ||
    type === "csp_report"
  ) {
    return "BACKGROUND_SHAPED";
  }

  if (
    lower.includes("analytics") ||
    lower.includes("telemetry") ||
    lower.includes("beacon") ||
    lower.includes("metrics") ||
    lower.includes("collect") ||
    lower.includes("pixel") ||
    lower.includes("prefetch") ||
    lower.includes("track") ||
    (type === "image" && (lower.includes("lazy") || lower.includes("thumb") || lower.includes("below")))
  ) {
    return "BACKGROUND_SHAPED";
  }

  // Conservative default: unknown resources bypass unshaped so page TTI stays <5%
  return "USER_BLOCKING";
}

function sampleLogNormalDelayMs(mu, sigma, multiplier, maxDelayMs) {
  const u1 = Math.max(1e-6, Math.random());
  const u2 = Math.random();
  const z = Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2);
  const raw = Math.exp(mu + sigma * z) * (multiplier || 1.0);
  return Math.max(40, Math.min(maxDelayMs || 2200, Math.round(raw)));
}

function pumpTrafficShapingQueue() {
  const prof = currentConfig.profile || {};
  const maxConc = Math.max(1, Math.min(4, Number(prof.trafficShapingMaxConcurrentBg || 3)));

  if (prof.trafficShapingOrderPerturbEnabled && shapingQueue.length >= 2) {
    // Perturb non-dependent background peer dispatch order
    const swapIdx = Math.floor(Math.random() * shapingQueue.length);
    if (swapIdx > 0) {
      const tmp = shapingQueue[0];
      shapingQueue[0] = shapingQueue[swapIdx];
      shapingQueue[swapIdx] = tmp;
      shapingStats.reorderedCount++;
    }
  }

  while (shapingInFlight < maxConc && shapingQueue.length > 0) {
    const item = shapingQueue.shift();
    shapingInFlight++;
    item.timer = setTimeout(() => {
      shapingInFlight = Math.max(0, shapingInFlight - 1);
      shapingStats.shapedBackgroundCount++;
      shapingStats.totalDelayMs += item.delayMs;
      emitTrafficShapingStats(false);
      item.resolve({});
      pumpTrafficShapingQueue();
    }, item.delayMs);
  }
}

function flushTrafficShapingQueue() {
  let flushed = 0;
  while (shapingQueue.length > 0) {
    const item = shapingQueue.shift();
    if (item.timer) clearTimeout(item.timer);
    item.resolve({});
    flushed++;
  }
  if (flushed > 0) {
    shapingStats.flushedOnHideCount += flushed;
    emitTrafficShapingStats(true);
  }
}

function connectToNative() {
  try {
    nativePort = browser.runtime.connectNative("chameleon_bridge");
    nativePort.onMessage.addListener(handleNativeMessage);
    nativePort.onDisconnect.addListener(() => {
      nativePort = null;
      setTimeout(connectToNative, 1500);
    });
    sendNative({ type: "BRIDGE_READY" });
  } catch (e) {
    setTimeout(connectToNative, 2000);
  }
}

function sendNative(payload) {
  if (nativePort) {
    try {
      nativePort.postMessage(payload);
    } catch (_) {}
  }
}

function broadcastToContent(msg) {
  contentPorts.forEach((p) => {
    try {
      p.postMessage(msg);
    } catch (_) {
      contentPorts.delete(p);
    }
  });
}

function handleNativeMessage(msg) {
  if (!msg || !msg.type) return;

  switch (msg.type) {
    case "SYNC_STATE":
      if (msg.profile) currentConfig.profile = Object.assign({}, currentConfig.profile, msg.profile);
      if (msg.chamera) currentConfig.chamera = Object.assign({}, currentConfig.chamera, msg.chamera);
      if (msg.security) currentConfig.security = Object.assign({}, currentConfig.security, msg.security);
      if (Array.isArray(msg.autoUserscripts)) currentConfig.autoUserscripts = msg.autoUserscripts;
      if (Array.isArray(msg.domainShieldRules)) currentConfig.domainShieldRules = msg.domainShieldRules;
      if (Array.isArray(msg.siteDeceptionOverrides)) currentConfig.siteDeceptionOverrides = msg.siteDeceptionOverrides;
      if (Array.isArray(msg.siteApiPermissions)) currentConfig.siteApiPermissions = msg.siteApiPermissions;
      if (Array.isArray(msg.siteTrafficShapingOverrides)) currentConfig.siteTrafficShapingOverrides = msg.siteTrafficShapingOverrides;
      if (msg.browserSettings) currentConfig.browserSettings = Object.assign({}, currentConfig.browserSettings, msg.browserSettings);
      refreshZeroRaceDocumentStartBootstrap();
      broadcastToContent({ type: "CONFIG_UPDATED", config: currentConfig });
      break;

    case "INTERCEPT_DECISION": {
      const pending = pendingIntercepts.get(msg.requestId);
      if (pending) {
        pendingIntercepts.delete(msg.requestId);
        clearTimeout(pending.timer);
        pending.resolve(msg);
      }
      break;
    }

    case "IMPORT_LAB_COOKIES": {
      const items = Array.isArray(msg.cookies) ? msg.cookies : [];
      (async () => {
        let applied = 0;
        for (let i = 0; i < items.length; i++) {
          const c = items[i];
          if (!c || !c.name) continue;
          const rawDom = String(c.domain || "example.com").trim();
          const cleanHost = rawDom.replace(/^\.+/, "") || "example.com";
          const scheme = c.secure !== false ? "https://" : "http://";
          const path = String(c.path || "/");
          const url = scheme + cleanHost + (path.startsWith("/") ? path : "/" + path);
          try {
            if (browser.cookies && browser.cookies.set) {
              const details = {
                url: url,
                name: String(c.name),
                value: String(c.value || ""),
                path: path,
                secure: Boolean(c.secure !== false),
                httpOnly: Boolean(c.httpOnly)
              };
              if (cleanHost !== "localhost" && cleanHost !== "127.0.0.1" && c.includeSubdomains !== false) {
                details.domain = rawDom.startsWith(".") ? rawDom : "." + cleanHost;
              }
              if (c.expiryEpochSec && Number(c.expiryEpochSec) > 0) {
                details.expirationDate = Number(c.expiryEpochSec);
              }
              await browser.cookies.set(details);
            }
            applied++;
          } catch (_) {}
        }
        broadcastToContent({ type: "APPLY_DOCUMENT_COOKIES", cookies: items });
        sendNative({ type: "COOKIE_LAB_IMPORT_COMPLETE", count: applied });
      })();
      break;
    }

    case "EXPORT_LAB_COOKIES": {
      (async () => {
        const collected = [];
        try {
          if (browser.cookies && browser.cookies.getAll) {
            const query = msg.domainFilter ? { domain: String(msg.domainFilter).replace(/^\.+/, "") } : {};
            const all = await browser.cookies.getAll(query);
            all.forEach((ck) => {
              collected.push({
                domain: ck.domain || ".example.com",
                includeSubdomains: !ck.hostOnly,
                path: ck.path || "/",
                secure: Boolean(ck.secure),
                httpOnly: Boolean(ck.httpOnly),
                expiryEpochSec: ck.expirationDate ? Math.round(ck.expirationDate) : 0,
                name: ck.name || "",
                value: ck.value || ""
              });
            });
          }
        } catch (_) {}
        sendNative({ type: "COOKIE_LAB_EXPORT_RESULT", cookies: collected });
      })();
      break;
    }

    case "EVAL_JS":
    case "TOGGLE_PICKER":
    case "UPDATE_ELEMENT_STYLE":
    case "REQUEST_STORAGE_SNAPSHOT":
    case "MUTATE_STORAGE":
    case "REQUEST_RECON_AND_SOURCES":
    case "SEED_COOKIEBOT_FOOTPRINT":
    case "STAGE_ACCOUNT_AUTOFILL":
    case "API_CONSENT_DECISION":
    case "RUN_WEBRTC_LEAK_TEST":
    case "RUN_LIVE_FINGERPRINT_PROBE":
    case "INSPECT_REACT_AND_REDUX":
    case "REDUX_TIME_TRAVEL_JUMP":
    case "REDUX_DISPATCH_ACTION":
    case "HIGHLIGHT_DOM_SELECTOR":
    case "RUN_WAPPALYZER_SCAN":
    case "RUN_WEB_DEVELOPER_TOOL":
    case "EXTRACT_PAGE_JSON":
      broadcastToContent(msg);
      break;
  }
}

browser.runtime.onConnect.addListener((port) => {
  if (port.name !== "chameleon_content") return;
  contentPorts.add(port);
  port.postMessage({ type: "CONFIG_UPDATED", config: currentConfig });

  port.onMessage.addListener(async (msg) => {
    if (!msg || !msg.type) return;
    if (msg.type === "FETCH_MEDIA_BINARY" && msg.url) {
      try {
        const res = await fetch(msg.url, { cache: "no-store" });
        const buf = await res.arrayBuffer();
        const mime = res.headers.get("content-type") || msg.mime || "application/octet-stream";
        port.postMessage({
          type: "MEDIA_BINARY_READY",
          requestUrl: msg.url,
          mime: mime,
          buffer: buf
        });
      } catch (err) {
        port.postMessage({ type: "MEDIA_BLOB_ERROR", error: String(err) });
      }
      return;
    }
    if (msg.type === "FETCH_MEDIA_BLOB_B64" && msg.url) {
      try {
        const res = await fetch(msg.url, { cache: "no-store" });
        const buf = await res.arrayBuffer();
        const bytes = new Uint8Array(buf);
        let binary = "";
        const chunk = 0x8000;
        for (let i = 0; i < bytes.length; i += chunk) {
          binary += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
        }
        const mime = res.headers.get("content-type") || msg.mime || "application/octet-stream";
        const dataUrl = "data:" + mime + ";base64," + btoa(binary);
        port.postMessage({ type: "MEDIA_BLOB_READY", requestUrl: msg.url, dataUrl: dataUrl });
      } catch (err) {
        port.postMessage({ type: "MEDIA_BLOB_ERROR", error: String(err) });
      }
      return;
    }
    if (msg.type === "FETCH_SOURCEMAP_JSON" && msg.url) {
      try {
        const res = await fetch(msg.url);
        const txt = await res.text();
        sendNative({ type: "SOURCEMAP_FETCHED", url: msg.url, rawJson: txt });
      } catch (err) {
        sendNative({ type: "SOURCEMAP_ERROR", url: msg.url, error: String(err) });
      }
      return;
    }
    if (msg.type === "PAGE_VISIBILITY_HIDDEN") {
      flushTrafficShapingQueue();
      return;
    }
    if (msg.type === "CHAMERA_LENS_SWITCHED" && currentConfig.chamera) {
      if (msg.facingMode) currentConfig.chamera.facingMode = msg.facingMode;
      if (msg.hardwareLabel) currentConfig.chamera.emulatedDeviceLabel = msg.hardwareLabel;
      if (msg.deviceId) currentConfig.chamera.emulatedDeviceId = msg.deviceId;
      if (msg.groupId) currentConfig.chamera.emulatedGroupId = msg.groupId;
    }
    if (msg.type === "CHAMERA_CHAIN_INDEX_CHANGED" && currentConfig.chamera && Array.isArray(currentConfig.chamera.chainedItems)) {
      const idx = Number(msg.index);
      if (idx >= 0 && idx < currentConfig.chamera.chainedItems.length) {
        const it = currentConfig.chamera.chainedItems[idx];
        currentConfig.chamera.activeChainIndex = idx;
        currentConfig.chamera.sourceType = it.mimeType === "video/mp4" ? "VIDEO_LOOP" : "STATIC_IMAGE";
        currentConfig.chamera.loopbackMediaUrl = it.loopbackUrl || "";
        currentConfig.chamera.imageDataUrl = it.imageDataUrl || "";
        currentConfig.chamera.mediaMimeType = it.mimeType || "";
      }
    }
    sendNative(msg);
  });

  port.onDisconnect.addListener(() => {
    contentPorts.delete(port);
  });
});

function isHostInScope(urlStr) {
  try {
    const u = new URL(urlStr);
    const host = (u.hostname || "").toLowerCase();
    const list = currentConfig.security.scopeHosts || [];
    return list.some((pat) => {
      const clean = String(pat).trim().toLowerCase();
      if (!clean) return false;
      if (clean.startsWith("*.")) {
        const suf = clean.slice(2);
        return host === suf || host.endsWith("." + suf);
      }
      return host === clean || host.endsWith("." + clean);
    });
  } catch (_) {
    return false;
  }
}

function doesMitmRuleMatchUrl(rule, urlStr) {
  if (!rule || !rule.enabled) return false;
  if (!isHostInScope(urlStr)) return false;
  const hf = String(rule.hostFilter || "*").trim().toLowerCase();
  if (!hf || hf === "*") return true;
  try {
    const host = (new URL(urlStr).hostname || "").toLowerCase();
    if (hf.startsWith("*.")) {
      const suf = hf.slice(2);
      return host === suf || host.endsWith("." + suf);
    }
    return host === hf || host.endsWith("." + hf);
  } catch (_) {
    return false;
  }
}

const TRACKING_PARAMS = new Set([
  "fbclid", "gclid", "dclid", "gbraid", "wbraid", "msclkid", "yclid",
  "mc_eid", "mc_cid", "igshid", "igsh", "si", "ref_src", "ref_url",
  "_hsenc", "_hsmi", "mkt_tok", "vero_id", "twclid", "ttclid", "sclid"
]);

function stripTrackingFromUrl(rawUrl) {
  try {
    const u = new URL(rawUrl);
    let changed = false;
    for (const k of Array.from(u.searchParams.keys())) {
      const kl = k.toLowerCase();
      if (kl.startsWith("utm_") || TRACKING_PARAMS.has(kl)) {
        u.searchParams.delete(k);
        changed = true;
      }
    }
    return changed ? u.toString() : null;
  } catch (_) {
    return null;
  }
}

// 1. Capture Request Body, Strip URL Trackers & GraphQL Detection
browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (details.url.includes("/chamera/media")) return {};

    if (currentConfig.browserSettings && currentConfig.browserSettings.httpsOnlyMode && details.type === "main_frame" && details.url.startsWith("http://")) {
      try {
        const u = new URL(details.url);
        const h = (u.hostname || "").toLowerCase();
        if (h !== "127.0.0.1" && h !== "localhost" && !h.endsWith(".local")) {
          u.protocol = "https:";
          return { redirectUrl: u.toString() };
        }
      } catch (_) {}
    }

    if (currentConfig.profile.stripTrackingParamsEnabled && details.type === "main_frame" && details.method === "GET") {
      const cleaned = stripTrackingFromUrl(details.url);
      if (cleaned && cleaned !== details.url) {
        sendNative({
          type: "TRIPWIRE_ALERT",
          category: "TRACKER_URL",
          apiMethod: "Query Parameter Stripped",
          callerOrigin: details.url.slice(0, 48),
          mitigationApplied: "Stripped tracking params before navigation"
        });
        return { redirectUrl: cleaned };
      }
    }

    // In-Browser MITM URL / Query Substring Rewrite Rules (Authorized Scope)
    if (currentConfig.security && currentConfig.security.mitmRulesEnabled && Array.isArray(currentConfig.security.mitmRules)) {
      let rewrittenUrl = details.url;
      for (let i = 0; i < currentConfig.security.mitmRules.length; i++) {
        const r = currentConfig.security.mitmRules[i];
        if (r && r.stage === "URL_PARAM_REWRITE" && r.matchKeyOrPattern && doesMitmRuleMatchUrl(r, rewrittenUrl)) {
          if (rewrittenUrl.includes(r.matchKeyOrPattern)) {
            const nextUrl = rewrittenUrl.split(r.matchKeyOrPattern).join(r.replacementValue || "");
            if (nextUrl !== rewrittenUrl) {
              sendNative({
                type: "MITM_FLOW_EVENT",
                direction: "REQ",
                method: details.method || "GET",
                url: details.url,
                ruleOrAction: r.name || "URL Rewrite",
                detail: "Rewrote '" + r.matchKeyOrPattern + "' -> '" + (r.replacementValue || "") + "'"
              });
              rewrittenUrl = nextUrl;
            }
          }
        }
      }
      if (rewrittenUrl !== details.url) {
        return { redirectUrl: rewrittenUrl };
      }
    }

    let bodyStr = "";
    let isGql = false;
    let gqlOp = "";
    let gqlVars = "";

    if (details.requestBody) {
      if (details.requestBody.raw && details.requestBody.raw.length > 0) {
        try {
          const dec = new TextDecoder("utf-8");
          bodyStr = details.requestBody.raw
            .map((part) => (part.bytes ? dec.decode(part.bytes) : ""))
            .join("")
            .slice(0, 8192);
        } catch (_) {}
      } else if (details.requestBody.formData) {
        bodyStr = JSON.stringify(details.requestBody.formData).slice(0, 8192);
      }
    }

    if (bodyStr && (details.url.toLowerCase().includes("graphql") || bodyStr.includes("\"query\""))) {
      try {
        const parsed = JSON.parse(bodyStr);
        if (parsed && typeof parsed.query === "string") {
          isGql = true;
          gqlOp = parsed.operationName || parsed.query.trim().slice(0, 60);
          gqlVars = JSON.stringify(parsed.variables || {});
          sendNative({
            type: "WS_OR_GQL_FRAME",
            protocol: "GRAPHQL",
            endpoint: details.url,
            payload: (gqlOp ? "[" + gqlOp + "] " : "") + parsed.query + "\nVariables: " + gqlVars
          });
        }
      } catch (_) {}
    }

    if (requestTracker.size >= 500) {
      const oldestKey = requestTracker.keys().next().value;
      if (oldestKey !== undefined) requestTracker.delete(oldestKey);
    }
    requestTracker.set(details.requestId, {
      requestId: details.requestId,
      method: details.method,
      url: details.url,
      resourceType: details.type || "other",
      startTime: Date.now(),
      requestBody: bodyStr,
      isGraphQl: isGql,
      graphQlOperation: gqlOp,
      graphQlVariables: gqlVars,
      requestHeaders: {},
      wasIntercepted: false
    });

    // Experimental #6: Human-Cadence Traffic Shaping (Two-Plane Split)
    const prof = currentConfig.profile || {};
    if (prof.humanCadenceShapingEnabled) {
      const siteOv = getSiteTrafficShapingOverride(details.url);
      if (siteOv && siteOv.mode === "BYPASS") {
        shapingStats.unshapedCriticalCount++;
        emitTrafficShapingStats(false);
        return {};
      }
      const plane = classifyTrafficPlane(details);
      if (plane === "USER_BLOCKING") {
        shapingStats.unshapedCriticalCount++;
        emitTrafficShapingStats(false);
        return {};
      }
      const mu = Number(prof.trafficShapingMu || 4.55);
      const sigma = Number(prof.trafficShapingSigma || 0.45);
      const maxDelay = Number(prof.trafficShapingMaxDelayMs || 2200);
      const mult = siteOv ? Number(siteOv.multiplier || 1.0) : 1.0;
      const delayMs = sampleLogNormalDelayMs(mu, sigma, mult, maxDelay);

      return new Promise((resolve) => {
        shapingQueue.push({ resolve, delayMs, timer: null });
        pumpTrafficShapingQueue();
      });
    }

    return {};
  },
  { urls: ["<all_urls>"] },
  ["blocking", "requestBody"]
);

// 2. Align UA / Client Hints + Live HTTP Blocking Intercept
browser.webRequest.onBeforeSendHeaders.addListener(
  (details) => {
    if (details.url.includes("/chamera/media")) return {};
    const headers = details.requestHeaders || [];
    const prof = currentConfig.profile;

    if (prof.userAgent) {
      let foundUa = false;
      for (let i = 0; i < headers.length; i++) {
        if (headers[i].name.toLowerCase() === "user-agent") {
          headers[i].value = prof.userAgent;
          foundUa = true;
        }
      }
      if (!foundUa) headers.push({ name: "User-Agent", value: prof.userAgent });
    }

    if (prof.clientHintsAlignEnabled || prof.http2AkamaiCoherentModeEnabled) {
      const filtered = headers.filter((h) => !h.name.toLowerCase().startsWith("sec-ch-ua"));
      const uaLower = String(prof.userAgent || "").toLowerCase();
      const isGeckoUa = uaLower.includes("gecko/") && !uaLower.includes("like gecko");
      if (prof.chUa && !isGeckoUa && !prof.http2AkamaiCoherentModeEnabled) {
        filtered.push({ name: "Sec-CH-UA", value: prof.chUa });
        filtered.push({ name: "Sec-CH-UA-Mobile", value: prof.chMobile || "?1" });
        filtered.push({ name: "Sec-CH-UA-Platform", value: prof.chPlatform || "\"Android\"" });
      }
      headers.length = 0;
      filtered.forEach((h) => headers.push(h));
    }

    // HTTP/2 Akamai & Gecko Necko Canonical Header Ordering when Wire-Coherent Mode is active
    if (prof.http2AkamaiCoherentModeEnabled) {
      const canonicalOrder = [
        "host",
        "user-agent",
        "accept",
        "accept-language",
        "accept-encoding",
        "referer",
        "content-type",
        "origin",
        "dnt",
        "sec-gpc",
        "connection",
        "cookie",
        "upgrade-insecure-requests",
        "sec-fetch-dest",
        "sec-fetch-mode",
        "sec-fetch-site",
        "sec-fetch-user",
        "priority"
      ];
      headers.sort((a, b) => {
        const ia = canonicalOrder.indexOf(String(a.name || "").toLowerCase());
        const ib = canonicalOrder.indexOf(String(b.name || "").toLowerCase());
        const ra = ia === -1 ? 999 : ia;
        const rb = ib === -1 ? 999 : ib;
        return ra - rb;
      });
    }

    // Align Accept-Language with active persona locale
    if (prof.localeTag) {
      let foundLang = false;
      const langVal = prof.localeTag + ",en;q=0.8";
      for (let i = 0; i < headers.length; i++) {
        if (headers[i].name.toLowerCase() === "accept-language") {
          headers[i].value = langVal;
          foundLang = true;
        }
      }
      if (!foundLang) headers.push({ name: "Accept-Language", value: langVal });
    }

    // Trim cross-site Referer to origin-only to eliminate cross-domain path/query leakage
    // Preserve intact Referer on verified CAPTCHA / challenge widgets so sitekey validation succeeds
    const bypassCaptchaShield = prof.captchaCompatibilityShieldEnabled !== false && isChallengeUrl(details.url);
    if (prof.trimCrossSiteRefererEnabled && !bypassCaptchaShield) {
      try {
        const targetOrigin = new URL(details.url).origin;
        for (let i = 0; i < headers.length; i++) {
          if (headers[i].name.toLowerCase() === "referer" && headers[i].value) {
            const refUrl = new URL(headers[i].value);
            if (refUrl.origin !== targetOrigin) {
              headers[i].value = refUrl.origin + "/";
            }
          }
        }
      } catch (_) {}
    }

    // Global Privacy Control (Sec-GPC) & Do Not Track (DNT) from Main Settings
    const bSettings = currentConfig.browserSettings || {};
    if (bSettings.sendGpcHeader) {
      if (!headers.some((h) => h.name.toLowerCase() === "sec-gpc")) {
        headers.push({ name: "Sec-GPC", value: "1" });
      }
    }
    if (bSettings.sendDntHeader) {
      if (!headers.some((h) => h.name.toLowerCase() === "dnt")) {
        headers.push({ name: "DNT", value: "1" });
      }
    }

    // In-Browser MITM Request Header Injection & Stripping Rules (Authorized Scope)
    if (currentConfig.security && currentConfig.security.mitmRulesEnabled && Array.isArray(currentConfig.security.mitmRules)) {
      for (let i = 0; i < currentConfig.security.mitmRules.length; i++) {
        const r = currentConfig.security.mitmRules[i];
        if (!doesMitmRuleMatchUrl(r, details.url)) continue;
        const targetHdr = String(r.matchKeyOrPattern || "").trim();
        if (!targetHdr) continue;
        if (r.stage === "REQUEST_HEADER") {
          let replaced = false;
          for (let h = 0; h < headers.length; h++) {
            if (headers[h].name.toLowerCase() === targetHdr.toLowerCase()) {
              headers[h].value = String(r.replacementValue || "");
              replaced = true;
            }
          }
          if (!replaced) {
            headers.push({ name: targetHdr, value: String(r.replacementValue || "") });
          }
          sendNative({
            type: "MITM_FLOW_EVENT",
            direction: "REQ",
            method: details.method || "GET",
            url: details.url,
            ruleOrAction: r.name || "Set Request Header",
            detail: targetHdr + ": " + String(r.replacementValue || "")
          });
        } else if (r.stage === "REMOVE_REQUEST_HEADER") {
          const beforeLen = headers.length;
          const kept = headers.filter((hdr) => hdr.name.toLowerCase() !== targetHdr.toLowerCase());
          if (kept.length !== beforeLen) {
            headers.length = 0;
            kept.forEach((hdr) => headers.push(hdr));
            sendNative({
              type: "MITM_FLOW_EVENT",
              direction: "REQ",
              method: details.method || "GET",
              url: details.url,
              ruleOrAction: r.name || "Strip Request Header",
              detail: "Removed request header '" + targetHdr + "'"
            });
          }
        }
      }
    }

    const headerMap = {};
    headers.forEach((h) => {
      headerMap[h.name] = h.value;
    });
    const tracked = requestTracker.get(details.requestId);
    if (tracked) {
      tracked.requestHeaders = headerMap;
    }

    const shouldIntercept =
      currentConfig.security.interceptEnabled &&
      isHostInScope(details.url) &&
      ["main_frame", "xmlhttprequest", "sub_frame"].includes(details.type);

    if (!shouldIntercept) {
      return { requestHeaders: headers };
    }

    if (tracked) tracked.wasIntercepted = true;

    return new Promise((resolve) => {
      const timer = setTimeout(() => {
        pendingIntercepts.delete(details.requestId);
        resolve({ requestHeaders: headers });
      }, 45000);

      pendingIntercepts.set(details.requestId, { resolve: (decision) => {
        if (decision.action === "DROP") {
          sendNative({
            type: "MITM_FLOW_EVENT",
            direction: "BREAKPOINT",
            method: details.method || "GET",
            url: details.url,
            ruleOrAction: "Dropped at Breakpoint",
            detail: "Request cancelled by user"
          });
          resolve({ cancel: true });
          return;
        }
        if (decision.redirectUrl && typeof decision.redirectUrl === "string" && decision.redirectUrl !== details.url) {
          sendNative({
            type: "MITM_FLOW_EVENT",
            direction: "BREAKPOINT",
            method: details.method || "GET",
            url: details.url,
            ruleOrAction: "Redirected at Breakpoint",
            detail: "-> " + decision.redirectUrl
          });
          resolve({ redirectUrl: decision.redirectUrl });
          return;
        }
        if (decision.editedHeaders && typeof decision.editedHeaders === "object") {
          const updated = Object.entries(decision.editedHeaders).map(([k, v]) => ({
            name: String(k),
            value: String(v)
          }));
          if (tracked) tracked.requestHeaders = decision.editedHeaders;
          sendNative({
            type: "MITM_FLOW_EVENT",
            direction: "BREAKPOINT",
            method: details.method || "GET",
            url: details.url,
            ruleOrAction: "Forwarded Tampered Request",
            detail: Object.keys(decision.editedHeaders).length + " request headers forwarded"
          });
          resolve({ requestHeaders: updated });
        } else {
          resolve({ requestHeaders: headers });
        }
      }, timer });

      sendNative({
        type: "INTERCEPT_PAUSED",
        requestId: details.requestId,
        method: details.method,
        url: details.url,
        resourceType: details.type || "xhr",
        headers: headerMap,
        bodyPreview: tracked ? tracked.requestBody : ""
      });
    });
  },
  { urls: ["<all_urls>"] },
  ["blocking", "requestHeaders"]
);

// 3. Capture & Tamper Response Headers + Main-Frame Passive Security Audit
browser.webRequest.onHeadersReceived.addListener(
  (details) => {
    if (details.url.includes("/chamera/media")) return {};
    const tracked = requestTracker.get(details.requestId);
    const respHeaders = (details.responseHeaders || []).slice();
    let respTampered = false;

    if (currentConfig.security && currentConfig.security.mitmRulesEnabled && Array.isArray(currentConfig.security.mitmRules)) {
      for (let i = 0; i < currentConfig.security.mitmRules.length; i++) {
        const r = currentConfig.security.mitmRules[i];
        if (!doesMitmRuleMatchUrl(r, details.url)) continue;
        const targetHdr = String(r.matchKeyOrPattern || "").trim();
        if (!targetHdr) continue;
        if (r.stage === "RESPONSE_HEADER") {
          let replaced = false;
          for (let h = 0; h < respHeaders.length; h++) {
            if (respHeaders[h].name.toLowerCase() === targetHdr.toLowerCase()) {
              respHeaders[h].value = String(r.replacementValue || "");
              replaced = true;
            }
          }
          if (!replaced) {
            respHeaders.push({ name: targetHdr, value: String(r.replacementValue || "") });
          }
          respTampered = true;
          sendNative({
            type: "MITM_FLOW_EVENT",
            direction: "RESP",
            method: details.method || "GET",
            url: details.url,
            statusCode: details.statusCode || 200,
            ruleOrAction: r.name || "Set Response Header",
            detail: targetHdr + ": " + String(r.replacementValue || "")
          });
        } else if (r.stage === "REMOVE_RESPONSE_HEADER") {
          const beforeLen = respHeaders.length;
          const kept = respHeaders.filter((hdr) => hdr.name.toLowerCase() !== targetHdr.toLowerCase());
          if (kept.length !== beforeLen) {
            respHeaders.length = 0;
            kept.forEach((hdr) => respHeaders.push(hdr));
            respTampered = true;
            sendNative({
              type: "MITM_FLOW_EVENT",
              direction: "RESP",
              method: details.method || "GET",
              url: details.url,
              statusCode: details.statusCode || 200,
              ruleOrAction: r.name || "Strip Response Header",
              detail: "Stripped response header '" + targetHdr + "' (HTTP " + (details.statusCode || 200) + ")"
            });
          }
        }
      }
    }

    const respMap = {};
    respHeaders.forEach((h) => {
      respMap[h.name] = respMap[h.name] ? respMap[h.name] + "; " + h.value : h.value;
    });
    if (tracked) {
      tracked.statusCode = details.statusCode;
      tracked.responseHeaders = respMap;
      tracked.mimeType = respMap["content-type"] || respMap["Content-Type"] || "";
    }
    if (details.type === "main_frame") {
      sendNative({
        type: "MAIN_FRAME_HEADERS",
        url: details.url,
        statusCode: details.statusCode,
        responseHeaders: respMap
      });
    }
    return respTampered ? { responseHeaders: respHeaders } : {};
  },
  { urls: ["<all_urls>"] },
  ["blocking", "responseHeaders"]
);

browser.webRequest.onCompleted.addListener(
  (details) => {
    if (details.url.includes("/chamera/media")) return;
    const tracked = requestTracker.get(details.requestId);
    requestTracker.delete(details.requestId);
    const elapsed = tracked ? Math.max(1, Date.now() - tracked.startTime) : 1;
    sendNative({
      type: "NETWORK_LOG",
      requestId: details.requestId,
      method: details.method,
      url: details.url,
      statusCode: details.statusCode || (tracked && tracked.statusCode) || 200,
      resourceType: details.type || "xhr",
      mimeType: (tracked && tracked.mimeType) || "",
      durationMs: elapsed,
      requestHeaders: (tracked && tracked.requestHeaders) || {},
      responseHeaders: (tracked && tracked.responseHeaders) || {},
      requestBody: (tracked && tracked.requestBody) || "",
      isGraphQl: Boolean(tracked && tracked.isGraphQl),
      graphQlOperation: (tracked && tracked.graphQlOperation) || "",
      graphQlVariables: (tracked && tracked.graphQlVariables) || "",
      wasIntercepted: Boolean(tracked && tracked.wasIntercepted)
    });
  },
  { urls: ["<all_urls>"] }
);

browser.webRequest.onErrorOccurred.addListener(
  (details) => {
    const tracked = requestTracker.get(details.requestId);
    requestTracker.delete(details.requestId);
    if (!tracked || details.url.includes("/chamera/media")) return;
    sendNative({
      type: "NETWORK_LOG",
      requestId: details.requestId,
      method: details.method,
      url: details.url,
      statusCode: 0,
      resourceType: details.type || "xhr",
      mimeType: "blocked/error",
      durationMs: Math.max(1, Date.now() - tracked.startTime),
      requestHeaders: tracked.requestHeaders || {},
      responseHeaders: { "X-Error": details.error || "aborted" },
      requestBody: tracked.requestBody || "",
      wasIntercepted: Boolean(tracked.wasIntercepted)
    });
  },
  { urls: ["<all_urls>"] }
);

// 4. Bounce-Tracker Cross-Origin Redirect Defense
if (browser.webRequest && browser.webRequest.onBeforeRedirect) {
  browser.webRequest.onBeforeRedirect.addListener(
    (details) => {
      if (!currentConfig.profile.bounceTrackerDefenseEnabled || details.type !== "main_frame") return;
      try {
        const fromOrigin = new URL(details.url).origin;
        const toOrigin = new URL(details.redirectUrl).origin;
        if (fromOrigin !== toOrigin) {
          sendNative({
            type: "TRIPWIRE_ALERT",
            category: "BOUNCE_TRACKER",
            apiMethod: "3xx Cross-Origin Bounce",
            callerOrigin: fromOrigin,
            mitigationApplied: "Flagged transient bounce redirect -> " + toOrigin
          });
        }
      } catch (_) {}
    },
    { urls: ["<all_urls>"] }
  );
}

// 5. Live Per-Container Proxy Routing (ProxMint Residential HTTP / SOCKS5 + Custom Proxy)
if (browser.proxy && browser.proxy.onRequest) {
  browser.proxy.onRequest.addListener(
    (details) => {
      try {
        const u = new URL(details.url);
        const h = (u.hostname || "").toLowerCase();
        // Never proxy loopback Chamera media or local Test Lab endpoints
        if (h === "127.0.0.1" || h === "localhost" || h === "::1" || h.endsWith(".local")) {
          return { type: "direct" };
        }
      } catch (_) {}

      const prof = currentConfig.profile || {};
      const proto = String(prof.proxyProtocol || "NONE").toUpperCase();
      const host = String(prof.proxyHost || "").trim();
      const port = Number(prof.proxyPort || 0);
      if (proto === "NONE" || !host || port <= 0) {
        return { type: "direct" };
      }
      if (proto === "SOCKS5") {
        const socksInfo = {
          type: "socks",
          host: host,
          port: port,
          proxyDNS: true
        };
        if (prof.proxyUsername) {
          socksInfo.username = String(prof.proxyUsername);
          socksInfo.password = String(prof.proxyPassword || "");
        }
        return socksInfo;
      }
      return {
        type: "http",
        host: host,
        port: port
      };
    },
    { urls: ["<all_urls>"] }
  );
}

// 6. Automatic Proxy Authentication for HTTP/HTTPS Residential Gateways (e.g. gw.proxmint.com)
if (browser.webRequest && browser.webRequest.onAuthRequired) {
  browser.webRequest.onAuthRequired.addListener(
    (details) => {
      if (!details.isProxy) return {};
      const prof = currentConfig.profile || {};
      if (!prof.proxyUsername) return {};
      return {
        authCredentials: {
          username: String(prof.proxyUsername),
          password: String(prof.proxyPassword || "")
        }
      };
    },
    { urls: ["<all_urls>"] },
    ["blocking"]
  );
}

connectToNative();
