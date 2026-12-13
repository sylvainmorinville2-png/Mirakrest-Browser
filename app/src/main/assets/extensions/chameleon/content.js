/* global browser */
"use strict";

(function () {
  const bgPort = browser.runtime.connect({ name: "chameleon_content" });
  const isTopFrame = window === window.top;

  let pickerActive = false;
  let selectedEl = null;
  let highlightBox = null;

  // Bridge events emitted from the injected page-world script back to background -> Kotlin
  window.addEventListener("__chameleon_to_ext__", (ev) => {
    try {
      const detail = typeof ev.detail === "string" ? JSON.parse(ev.detail) : ev.detail;
      if (!detail || !detail.type) return;
      bgPort.postMessage(detail);
    } catch (_) {}
  });

  function dispatchToPageWorld(payload) {
    window.dispatchEvent(
      new CustomEvent("__chameleon_to_page__", {
        detail: JSON.stringify(payload)
      })
    );
  }

  // Consume zero-race synchronous document_start preboot config if registered by background.js
  let prebootSerialized = null;
  try {
    const rawTarget = window.wrappedJSObject || window;
    if (rawTarget && typeof rawTarget.__mk_preboot_cfg__ === "string") {
      prebootSerialized = rawTarget.__mk_preboot_cfg__;
      try { delete rawTarget.__mk_preboot_cfg__; } catch (_) {}
    }
  } catch (_) {}

  // Inject Main-World Instrumentation (Antidetect, Tripwires, Chamera Compositor, Console, WS/SSE, postMessage, DOM Sinks)
  function buildMainWorldScript() {
    const bakedPrebootLiteral = prebootSerialized ? JSON.stringify(prebootSerialized) : "null";
    return `
(function() {
  const MK_INIT_SYM = Symbol.for("mk_engine_boot_v2");
  if (window[MK_INIT_SYM]) return;
  try {
    Object.defineProperty(window, MK_INIT_SYM, { value: true, enumerable: false, configurable: false });
  } catch (_) {}

  const __bakedPrebootStr = ` + bakedPrebootLiteral + `;
  let __bakedPrebootObj = null;
  if (__bakedPrebootStr) {
    try { __bakedPrebootObj = JSON.parse(__bakedPrebootStr); } catch (_) {}
  }

  // Native-code Function.prototype.toString() + Non-Constructible Descriptor & Error.stack Hygiene
  const nativeMaskMap = new WeakMap();
  const origFnToString = Function.prototype.toString;
  function maskAsNative(fn, displayName, isGetterOrMethod) {
    if (typeof fn === "function") {
      const cleanName = displayName || fn.name || "";
      try {
        Object.defineProperty(fn, "name", { value: cleanName, configurable: true });
      } catch (_) {}
      if (isGetterOrMethod !== false) {
        try {
          if (Object.prototype.hasOwnProperty.call(fn, "prototype")) {
            delete fn.prototype;
          }
        } catch (_) {}
      }
      const fnLabel = cleanName.startsWith("get ") ? cleanName.slice(4) : cleanName;
      nativeMaskMap.set(fn, "function " + (cleanName.startsWith("get ") ? cleanName : fnLabel) + "() {\\n    [native code]\\n}");
    }
    return fn;
  }
  const maskedToString = function toString() {
    if (typeof this === "function" && nativeMaskMap.has(this)) return nativeMaskMap.get(this);
    return origFnToString.call(this);
  };
  try { delete maskedToString.prototype; } catch (_) {}
  nativeMaskMap.set(maskedToString, "function toString() {\\n    [native code]\\n}");
  try {
    Object.defineProperty(Function.prototype, "toString", {
      value: maskedToString,
      writable: true,
      enumerable: false,
      configurable: true
    });
  } catch (_) {}

  // Scrub moz-extension:// and internal bridge identifiers from Error.prototype.stack against stack-probe anti-bots
  try {
    const errStackDesc = Object.getOwnPropertyDescriptor(Error.prototype, "stack");
    if (errStackDesc && typeof errStackDesc.get === "function") {
      const origStackGetter = errStackDesc.get;
      const cleanStackGetter = maskAsNative(function() {
        const raw = origStackGetter.call(this);
        if (typeof raw !== "string") return raw;
        if (state && state.profile && state.profile.descriptorAndStackHygieneEnabled === false) return raw;
        return raw
          .split("\\n")
          .filter((line) => !line.includes("moz-extension://") && !line.includes("__chameleon"))
          .join("\\n");
      }, "get stack", true);
      Object.defineProperty(Error.prototype, "stack", {
        get: cleanStackGetter,
        set: errStackDesc.set,
        enumerable: false,
        configurable: true
      });
    }
  } catch (_) {}

  let state = {
    profile: {
      platformOverride: "Linux armv81",
      webglVendor: "Qualcomm",
      webglRenderer: "Adreno (TM) 740",
      hardwareConcurrency: 8,
      deviceMemoryGb: 8,
      localeTag: "en-US",
      canvasNoiseSeed: 71429,
      audioNoiseSeed: 39201,
      webrtcPolicy: "PROXY_ONLY",
      sensorShieldEnabled: true,
      fingerprinterTripwireEnabled: true,
      captchaCompatibilityShieldEnabled: true,
      cppGeckoEngineHardeningEnabled: true,
      http2AkamaiCoherentModeEnabled: false,
      zeroRaceDocStartStealthEnabled: true,
      workerAndIframeRealmSyncEnabled: true,
      descriptorAndStackHygieneEnabled: true,
      consentApiDegradationEnabled: false,
      consentAutoEscalateThreshold: 3,
      humanCadenceShapingEnabled: false
    },
    chamera: {
      isArmed: true,
      sourceType: "SYNTH_SMPTE",
      loopbackMediaUrl: "",
      imageDataUrl: "",
      width: 1280,
      height: 720,
      targetFps: 30,
      facingMode: "user",
      emulatedDeviceLabel: "Camera2 0, facing front",
      emulatedDeviceId: "chamera_vcam_01f9a8c2",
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
      syntheticQrPayload: "https://chameleon.dev/verify?token=QA-9941",
      sensorGrainIntensity: 0.06,
      autoExposureBreathing: true,
      microJitterStabilization: false,
      muteVirtualAudio: false,
      autoMatchDeviceMetadataAndAspect: true,
      autoResolutionAndLightingBoost: true,
      textLegibilitySharpenStrength: 0.65,
      sensorType: "OMNIVISION_PURECEL_FRONT",
      sensorBadge: "OmniVision Front",
      lensDistortionK1: -0.048,
      lensDistortionK2: 0.013,
      lensChromaticMicroVignette: true,
      deviceMake: "Google",
      deviceModel: "Pixel 8 Pro",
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
      canaryToken: "CHAMELEON_CANARY_7X"
    },
    domainShieldRules: [],
    siteDeceptionOverrides: [],
    siteApiPermissions: [],
    siteTrafficShapingOverrides: []
  };

  // Apply zero-race synchronous document_start preboot snapshot immediately at byte 0
  if (__bakedPrebootObj) {
    if (__bakedPrebootObj.profile) state.profile = Object.assign({}, state.profile, __bakedPrebootObj.profile);
    if (__bakedPrebootObj.chamera) state.chamera = Object.assign({}, state.chamera, __bakedPrebootObj.chamera);
    if (__bakedPrebootObj.security) state.security = Object.assign({}, state.security, __bakedPrebootObj.security);
    if (Array.isArray(__bakedPrebootObj.domainShieldRules)) state.domainShieldRules = __bakedPrebootObj.domainShieldRules;
    if (Array.isArray(__bakedPrebootObj.siteDeceptionOverrides)) state.siteDeceptionOverrides = __bakedPrebootObj.siteDeceptionOverrides;
    if (Array.isArray(__bakedPrebootObj.siteApiPermissions)) state.siteApiPermissions = __bakedPrebootObj.siteApiPermissions;
    if (Array.isArray(__bakedPrebootObj.siteTrafficShapingOverrides)) state.siteTrafficShapingOverrides = __bakedPrebootObj.siteTrafficShapingOverrides;
    if (__bakedPrebootObj.browserSettings) state.browserSettings = __bakedPrebootObj.browserSettings;
  }

  function isChallengeFrame() {
    if (state.profile && state.profile.captchaCompatibilityShieldEnabled === false) return false;
    const href = String(location.href || "").toLowerCase();
    return (
      href.includes("google.com/recaptcha") ||
      href.includes("recaptcha.net") ||
      href.includes("gstatic.com/recaptcha") ||
      href.includes("challenges.cloudflare.com") ||
      href.includes("/cdn-cgi/challenge-platform") ||
      href.includes("hcaptcha.com") ||
      href.includes("arkoselabs.com") ||
      href.includes("funcaptcha.com") ||
      href.includes("captcha-delivery.com") ||
      href.includes("datadome.co") ||
      href.includes("/akam/") ||
      href.includes("_incapsula_resource") ||
      href.includes("px-cdn.net") ||
      href.includes("perimeterx.net")
    );
  }

  // --- #12 Consent-Aware API Degradation Runtime Gate (Experimental — OFF by default) ---
  const apiProbeCounts = {};
  const pendingApiConsentResolvers = new Map();
  let consentReqCounter = 0;

  function getSiteApiDecision(capName) {
    const host = (location.hostname || "local").toLowerCase();
    const list = state.siteApiPermissions || [];
    for (let i = 0; i < list.length; i++) {
      const p = list[i];
      if (!p) continue;
      if (String(p.domain || "").toLowerCase() === host && String(p.capability || "") === capName) {
        return String(p.decision || "STUBBED");
      }
    }
    return null;
  }

  function isGatedApiAllowed(capName, usedInRenderPath, stubDesc) {
    if (!state.profile || !state.profile.consentApiDegradationEnabled || isChallengeFrame()) {
      return true;
    }
    const decision = getSiteApiDecision(capName);
    if (decision === "ALLOW_ONCE" || decision === "ALWAYS_ALLOW") {
      return true;
    }
    const nextCount = (apiProbeCounts[capName] || 0) + 1;
    apiProbeCounts[capName] = nextCount;
    const threshold = Math.max(1, Number(state.profile.consentAutoEscalateThreshold || 3));
    const autoEscalated = Boolean(usedInRenderPath) || nextCount >= threshold;
    if (nextCount === 1 || autoEscalated) {
      emitExt({
        type: "API_CONSENT_PROBE",
        requestId: "gated_" + (++consentReqCounter) + "_" + Date.now(),
        domain: (location.hostname || "local").toLowerCase(),
        capability: capName,
        tier: "GATED",
        probeCount: nextCount,
        autoEscalated: autoEscalated,
        isHardPrompt: false,
        usedInRenderPath: Boolean(usedInRenderPath),
        stubDescription: stubDesc || "Persona-coherent synthetic stub"
      });
    }
    return false;
  }

  function requestHighRiskApiConsent(capName, stubDesc) {
    if (!state.profile || !state.profile.consentApiDegradationEnabled || isChallengeFrame()) {
      return Promise.resolve("ALLOW_ONCE");
    }
    const existing = getSiteApiDecision(capName);
    if (existing === "ALLOW_ONCE" || existing === "ALWAYS_ALLOW") {
      return Promise.resolve(existing);
    }
    if (existing === "BLOCKED") {
      return Promise.resolve("BLOCKED");
    }
    const reqId = "hr_" + (++consentReqCounter) + "_" + Date.now();
    const nextCount = (apiProbeCounts[capName] || 0) + 1;
    apiProbeCounts[capName] = nextCount;
    return new Promise((resolve) => {
      const timer = setTimeout(() => {
        pendingApiConsentResolvers.delete(reqId);
        resolve("BLOCKED");
      }, 25000);
      pendingApiConsentResolvers.set(reqId, (decision) => {
        clearTimeout(timer);
        resolve(decision || "BLOCKED");
      });
      emitExt({
        type: "API_CONSENT_PROBE",
        requestId: reqId,
        domain: (location.hostname || "local").toLowerCase(),
        capability: capName,
        tier: "HIGH_RISK",
        probeCount: nextCount,
        autoEscalated: true,
        isHardPrompt: true,
        usedInRenderPath: false,
        stubDescription: stubDesc || "Hard prompt required — no silent stub"
      });
    });
  }

  function getDomainOverride() {
    const host = (location.hostname || "").toLowerCase();
    const rules = state.domainShieldRules || [];
    for (let i = 0; i < rules.length; i++) {
      const pat = String(rules[i].domainPattern || "").trim().toLowerCase();
      if (!pat) continue;
      if (pat.startsWith("*.")) {
        const suf = pat.slice(2);
        if (host === suf || host.endsWith("." + suf)) return rules[i];
      } else if (host === pat || host.endsWith("." + pat)) {
        return rules[i];
      }
    }
    return null;
  }

  // --- Layered Polymorphic Deception Engine (Tier 0-3 + Per-Site Override + Auto-Freeze) ---
  function fnv1a32(str) {
    let h = 0x811c9dc5;
    for (let i = 0; i < str.length; i++) {
      h ^= str.charCodeAt(i);
      h = Math.imul(h, 0x01000193);
    }
    return (h >>> 0);
  }

  function classifyTrackerUrl(urlStr) {
    const lower = String(urlStr || "").toLowerCase();
    if (/fpjs|fingerprint|creep|datadome|perimeterx|akamai|kasada|arkose|iovation|threatmetrix/.test(lower)) return "FINGERPRINTER";
    if (/hotjar|fullstory|logrocket|clarity\.ms|mouseflow|smartlook|rrweb|inspectlet/.test(lower)) return "SESSION_REPLAY";
    if (/doubleclick|googlesyndication|adnxs|rubicon|pubmatic|criteo|taboola|outbrain|adsrvr|openx|amazon-adsystem/.test(lower)) return "AD_EXCHANGE";
    if (/google-analytics|googletagmanager|segment|mixpanel|amplitude|heap|snowplow|matomo|plausible|beacon|telemetry|collect/.test(lower)) return "ANALYTICS";
    return "FIRST_PARTY";
  }

  function getSiteDeceptionOverride() {
    const host = (location.hostname || "").toLowerCase();
    const rules = state.siteDeceptionOverrides || [];
    for (let i = 0; i < rules.length; i++) {
      const pat = String(rules[i].domainPattern || "").trim().toLowerCase();
      if (!pat) continue;
      if (pat.startsWith("*.")) {
        const suf = pat.slice(2);
        if (host === suf || host.endsWith("." + suf)) return rules[i];
      } else if (host === pat || host.endsWith("." + pat)) {
        return rules[i];
      }
    }
    return null;
  }

  function resolveEffectiveDeceptionContext(surfaceName) {
    const host = (location.hostname || "local").toLowerCase();
    const experimentalEnabled = Boolean(state.profile && state.profile.polymorphicDeceptionEnabled);
    if (!experimentalEnabled) {
      return {
        host: host,
        experimentalEnabled: false,
        effectiveLevel: "OFF",
        override: null,
        hashInt: 0,
        seedTag: "baseline",
        canvasSeed: Number((state.profile && state.profile.canvasNoiseSeed) || 71429),
        audioSeed: Number((state.profile && state.profile.audioNoiseSeed) || 39201)
      };
    }
    const override = getSiteDeceptionOverride();
    let effectiveLevel = (state.profile && state.profile.deceptionLevel) || "STANDARD";
    if (override) {
      if (override.policy === "PIN_FROZEN") effectiveLevel = "OFF";
      else if (override.policy === "FORCE_STANDARD") effectiveLevel = "STANDARD";
      else if (override.policy === "FORCE_AGGRESSIVE") effectiveLevel = "AGGRESSIVE";
    }
    const baseVault = String((state.profile && state.profile.vaultSeedFingerprint) || "zk_default");
    const isSubFrame = window !== window.top;
    const frameTag = (effectiveLevel === "AGGRESSIVE" && state.profile.aggressiveIdentityFissionEnabled && isSubFrame)
      ? ("fission_" + host)
      : "top";
    const driftMins = Math.max(1, Number((state.profile && state.profile.aggressiveTimeDriftMinutes) || 15));
    const timeBucket = effectiveLevel === "AGGRESSIVE" ? Math.floor(Date.now() / (driftMins * 60000)) : 0;

    let material = baseVault + "|FROZEN|" + (surfaceName || "chimera");
    if (effectiveLevel === "STANDARD") {
      material = baseVault + "|SITE:" + host + "|S:" + (surfaceName || "chimera");
    } else if (effectiveLevel === "AGGRESSIVE") {
      material = baseVault + "|AGG:" + host + "|T:" + timeBucket + "|F:" + frameTag + "|S:" + (surfaceName || "chimera");
    }
    if (state.profile && state.profile.labExperimentalUnlocked) {
      if (state.profile.labP2pSeedPoolEnabled) material += "|P2P_POOL_V4";
      if (state.profile.labGradientAdversarialMorphEnabled) material += "|GRAD_EPS";
    }
    const hashInt = fnv1a32(material);
    const seedTag = hashInt.toString(16).padStart(8, "0");
    return {
      host: host,
      experimentalEnabled: true,
      effectiveLevel: effectiveLevel,
      override: override,
      hashInt: hashInt,
      seedTag: seedTag,
      canvasSeed: effectiveLevel === "OFF" ? (Number(state.profile.canvasNoiseSeed) || 71429) : (10000 + (hashInt % 89999)),
      audioSeed: effectiveLevel === "OFF" ? (Number(state.profile.audioNoiseSeed) || 39201) : (10000 + ((hashInt >>> 5) % 89999))
    };
  }

  const deceptionAuditThrottle = {};
  function emitDeceptionAudit(tier, action, explanation, seedTag, trackerClass, isHoneypotHit) {
    const key = tier + ":" + action + ":" + (trackerClass || "FIRST_PARTY");
    const now = Date.now();
    if (deceptionAuditThrottle[key] && now - deceptionAuditThrottle[key] < 6000) return;
    deceptionAuditThrottle[key] = now;
    emitExt({
      type: "DECEPTION_AUDIT",
      domain: (location.hostname || location.origin || "local"),
      tier: tier,
      trackerClass: trackerClass || "FIRST_PARTY",
      isHoneypotHit: Boolean(isHoneypotHit),
      action: action,
      explanation: explanation,
      personaSeedTag: seedTag || ""
    });
  }

  const tripwireThrottle = {};
  function emitExt(obj) {
    try {
      window.dispatchEvent(new CustomEvent("__chameleon_to_ext__", { detail: JSON.stringify(obj) }));
    } catch (_) {}
  }

  function fireTripwire(category, apiMethod, mitigation) {
    if (!state.profile.fingerprinterTripwireEnabled) return;
    const key = category + ":" + apiMethod;
    const now = Date.now();
    if (tripwireThrottle[key] && now - tripwireThrottle[key] < 2500) return;
    tripwireThrottle[key] = now;
    emitExt({
      type: "TRIPWIRE_ALERT",
      category: category,
      apiMethod: apiMethod,
      callerOrigin: location.origin || location.href,
      mitigationApplied: mitigation
    });
  }

  // --- 1. Silicon-Coherent Clade, Kinematics, Living Profile & Radio Overrides ---
  function defineGetter(target, prop, getter) {
    try {
      const existing = Object.getOwnPropertyDescriptor(target, prop);
      const enumFlag = existing ? Boolean(existing.enumerable) : true;
      maskAsNative(getter, "get " + prop, true);
      Object.defineProperty(target, prop, {
        get: getter,
        enumerable: enumFlag,
        configurable: true
      });
    } catch (_) {}
  }

  defineGetter(Navigator.prototype, "webdriver", function webdriver() { return false; });
  if (state.profile.userAgent) {
    defineGetter(Navigator.prototype, "userAgent", function userAgent() { return state.profile.userAgent || navigator.userAgent; });
  }
  defineGetter(Navigator.prototype, "platform", function platform() { return state.profile.platformOverride || "Linux armv81"; });
  defineGetter(Navigator.prototype, "hardwareConcurrency", function hardwareConcurrency() { return Number(state.profile.hardwareConcurrency) || 8; });
  defineGetter(Navigator.prototype, "deviceMemory", function deviceMemory() { return Number(state.profile.deviceMemoryGb) || 12; });
  defineGetter(Navigator.prototype, "language", function language() { return state.profile.localeTag || "en-US"; });
  defineGetter(Navigator.prototype, "languages", function languages() { return [state.profile.localeTag || "en-US", "en"]; });
  defineGetter(window, "devicePixelRatio", function devicePixelRatio() { return Number(state.profile.devicePixelRatio) || 3.0; });

  // --- Worker / SharedWorker & Cross-Realm iframe Anti-Bot Synchronization Layer ---
  function patchSameOriginChildRealm(childWin) {
    if (!childWin || (state.profile && state.profile.workerAndIframeRealmSyncEnabled === false)) return;
    try {
      if (childWin[MK_INIT_SYM]) return;
      Object.defineProperty(childWin, MK_INIT_SYM, { value: true, enumerable: false, configurable: false });
    } catch (_) {
      return;
    }
    try {
      const cNavProto = childWin.Navigator && childWin.Navigator.prototype;
      if (cNavProto) {
        defineGetter(cNavProto, "webdriver", function webdriver() { return false; });
        if (state.profile.userAgent) {
          defineGetter(cNavProto, "userAgent", function userAgent() { return state.profile.userAgent; });
        }
        defineGetter(cNavProto, "platform", function platform() { return state.profile.platformOverride || "Linux armv81"; });
        defineGetter(cNavProto, "hardwareConcurrency", function hardwareConcurrency() { return Number(state.profile.hardwareConcurrency) || 8; });
        defineGetter(cNavProto, "deviceMemory", function deviceMemory() { return Number(state.profile.deviceMemoryGb) || 12; });
        defineGetter(cNavProto, "language", function language() { return state.profile.localeTag || "en-US"; });
        defineGetter(cNavProto, "languages", function languages() { return [state.profile.localeTag || "en-US", "en"]; });
      }
      const cScrProto = childWin.Screen && childWin.Screen.prototype;
      if (cScrProto) {
        defineGetter(cScrProto, "width", function width() { return Number(state.profile.screenWidth) || 412; });
        defineGetter(cScrProto, "height", function height() { return Number(state.profile.screenHeight) || 915; });
        defineGetter(cScrProto, "availWidth", function availWidth() { return Number(state.profile.screenWidth) || 412; });
        defineGetter(cScrProto, "availHeight", function availHeight() { return Math.max(320, (Number(state.profile.screenHeight) || 915) - 24); });
      }
      defineGetter(childWin, "devicePixelRatio", function devicePixelRatio() { return Number(state.profile.devicePixelRatio) || 3.0; });
      if (childWin.Function && childWin.Function.prototype) {
        Object.defineProperty(childWin.Function.prototype, "toString", {
          value: maskedToString,
          writable: true,
          enumerable: false,
          configurable: true
        });
      }
      if (childWin.WebGLRenderingContext && typeof patchWebGL === "function") {
        patchWebGL(childWin.WebGLRenderingContext.prototype);
      }
      if (childWin.WebGL2RenderingContext && typeof patchWebGL === "function") {
        patchWebGL(childWin.WebGL2RenderingContext.prototype);
      }
      if (childWin.HTMLCanvasElement && childWin.HTMLCanvasElement.prototype) {
        childWin.HTMLCanvasElement.prototype.toDataURL = HTMLCanvasElement.prototype.toDataURL;
      }
      if (childWin.CanvasRenderingContext2D && childWin.CanvasRenderingContext2D.prototype) {
        childWin.CanvasRenderingContext2D.prototype.getImageData = CanvasRenderingContext2D.prototype.getImageData;
      }
    } catch (_) {}
  }

  try {
    if (window.HTMLIFrameElement && HTMLIFrameElement.prototype) {
      const cwDesc = Object.getOwnPropertyDescriptor(HTMLIFrameElement.prototype, "contentWindow");
      if (cwDesc && typeof cwDesc.get === "function") {
        const origCwGet = cwDesc.get;
        defineGetter(HTMLIFrameElement.prototype, "contentWindow", function contentWindow() {
          const w = origCwGet.call(this);
          if (w) patchSameOriginChildRealm(w);
          return w;
        });
      }
      const cdDesc = Object.getOwnPropertyDescriptor(HTMLIFrameElement.prototype, "contentDocument");
      if (cdDesc && typeof cdDesc.get === "function") {
        const origCdGet = cdDesc.get;
        defineGetter(HTMLIFrameElement.prototype, "contentDocument", function contentDocument() {
          const d = origCdGet.call(this);
          if (d && d.defaultView) patchSameOriginChildRealm(d.defaultView);
          return d;
        });
      }
    }
  } catch (_) {}

  // Worker & SharedWorker Blob / Script Bootstrap Injection (eliminates main-thread vs worker-thread mismatch)
  try {
    const workerBlobMap = new Map();
    const OrigCreateObjectURL = URL.createObjectURL.bind(URL);
    URL.createObjectURL = maskAsNative(function createObjectURL(obj) {
      const url = OrigCreateObjectURL(obj);
      if (obj instanceof Blob && (!obj.type || obj.type.includes("javascript") || obj.type.includes("ecmascript") || obj.type === "text/plain")) {
        workerBlobMap.set(url, obj);
        if (workerBlobMap.size > 64) {
          const firstKey = workerBlobMap.keys().next().value;
          if (firstKey) workerBlobMap.delete(firstKey);
        }
      }
      return url;
    }, "createObjectURL", true);

    function buildWorkerBootstrapHeader() {
      const p = state.profile || {};
      const cfgJson = JSON.stringify({
        ua: p.userAgent || "",
        plat: p.platformOverride || "Linux armv81",
        hc: Number(p.hardwareConcurrency) || 8,
        mem: Number(p.deviceMemoryGb) || 12,
        lang: p.localeTag || "en-US",
        tz: p.timezoneId || "UTC",
        glV: p.webglVendor || "Qualcomm",
        glR: p.webglRenderer || "Adreno (TM) 750"
      });
      return "(function(){try{const c=" + cfgJson + ";const np=typeof WorkerNavigator!=='undefined'?WorkerNavigator.prototype:Object.getPrototypeOf(self.navigator);" +
        "const dg=(o,k,fn)=>{try{delete fn.prototype;Object.defineProperty(o,k,{get:fn,enumerable:true,configurable:true});}catch(_){}};" +
        "if(np){if(c.ua)dg(np,'userAgent',()=>c.ua);dg(np,'platform',()=>c.plat);dg(np,'hardwareConcurrency',()=>c.hc);dg(np,'deviceMemory',()=>c.mem);dg(np,'language',()=>c.lang);dg(np,'languages',()=>[c.lang,'en']);dg(np,'webdriver',()=>false);}" +
        "if(typeof Intl!=='undefined'&&Intl.DateTimeFormat){const ro=Intl.DateTimeFormat.prototype.resolvedOptions;Intl.DateTimeFormat.prototype.resolvedOptions=function(){const r=ro.call(this);return Object.assign({},r,{timeZone:c.tz});};}" +
        "const pgl=(P)=>{if(!P||!P.getParameter)return;const og=P.getParameter;P.getParameter=function(q){if(q===37445)return c.glV;if(q===37446)return c.glR;return og.apply(this,arguments);};};" +
        "if(typeof WebGLRenderingContext!=='undefined')pgl(WebGLRenderingContext.prototype);" +
        "if(typeof WebGL2RenderingContext!=='undefined')pgl(WebGL2RenderingContext.prototype);}catch(_){}})();\\n";
    }

    function wrapWorkerScriptUrl(scriptURL) {
      if (state.profile && state.profile.workerAndIframeRealmSyncEnabled === false) return scriptURL;
      if (isChallengeFrame()) return scriptURL;
      const rawUrl = String(scriptURL || "");
      const hdr = buildWorkerBootstrapHeader();
      if (rawUrl.startsWith("blob:") && workerBlobMap.has(rawUrl)) {
        const origBlob = workerBlobMap.get(rawUrl);
        return OrigCreateObjectURL(new Blob([hdr, origBlob], { type: "application/javascript" }));
      }
      if (rawUrl.startsWith("data:text/javascript") || rawUrl.startsWith("data:application/javascript")) {
        return OrigCreateObjectURL(new Blob([hdr + "importScripts(" + JSON.stringify(rawUrl) + ");"], { type: "application/javascript" }));
      }
      try {
        const resolved = new URL(rawUrl, location.href);
        if (resolved.origin === location.origin && (resolved.protocol === "http:" || resolved.protocol === "https:")) {
          return OrigCreateObjectURL(new Blob([hdr + "importScripts(" + JSON.stringify(resolved.href) + ");"], { type: "application/javascript" }));
        }
      } catch (_) {}
      return scriptURL;
    }

    if (window.Worker) {
      const OrigWorker = window.Worker;
      const PatchedWorker = function Worker(scriptURL, options) {
        const isModule = options && options.type === "module";
        const effectiveUrl = isModule ? scriptURL : wrapWorkerScriptUrl(scriptURL);
        return options !== undefined ? new OrigWorker(effectiveUrl, options) : new OrigWorker(effectiveUrl);
      };
      maskAsNative(PatchedWorker, "Worker", false);
      PatchedWorker.prototype = OrigWorker.prototype;
      window.Worker = PatchedWorker;
    }
    if (window.SharedWorker) {
      const OrigSharedWorker = window.SharedWorker;
      const PatchedSharedWorker = function SharedWorker(scriptURL, options) {
        const isModule = options && typeof options === "object" && options.type === "module";
        const effectiveUrl = isModule ? scriptURL : wrapWorkerScriptUrl(scriptURL);
        return options !== undefined ? new OrigSharedWorker(effectiveUrl, options) : new OrigSharedWorker(effectiveUrl);
      };
      maskAsNative(PatchedSharedWorker, "SharedWorker", false);
      PatchedSharedWorker.prototype = OrigSharedWorker.prototype;
      window.SharedWorker = PatchedSharedWorker;
    }
  } catch (_) {}

  // Screen & Viewport Metric Alignment
  try {
    const getScreenW = () => Number(state.profile.screenWidth) || 412;
    const getScreenH = () => Number(state.profile.screenHeight) || 915;
    defineGetter(Screen.prototype, "width", function width() { return getScreenW(); });
    defineGetter(Screen.prototype, "height", function height() { return getScreenH(); });
    defineGetter(Screen.prototype, "availWidth", function availWidth() { return getScreenW(); });
    defineGetter(Screen.prototype, "availHeight", function availHeight() { return Math.max(320, getScreenH() - 24); });
    defineGetter(Screen.prototype, "colorDepth", function colorDepth() { return 24; });
    defineGetter(Screen.prototype, "pixelDepth", function pixelDepth() { return 24; });
  } catch (_) {}

  // Timezone Alignment (Intl.DateTimeFormat & Date.prototype.getTimezoneOffset)
  try {
    const OrigDTF = Intl.DateTimeFormat;
    const origResolvedOptions = OrigDTF.prototype.resolvedOptions;
    const origGetTzOffset = Date.prototype.getTimezoneOffset;

    function computeOffsetMinutesForIana(tzId, dateObj) {
      try {
        const fmt = new OrigDTF("en-US", { timeZone: tzId, timeZoneName: "shortOffset" });
        const parts = fmt.formatToParts(dateObj || new Date());
        const tzPart = parts.find((p) => p.type === "timeZoneName");
        const val = (tzPart && tzPart.value) || "";
        if (val === "GMT" || val === "UTC") return 0;
        const m = val.match(/GMT([+-])(\d{1,2})(?::?(\d{2}))?/);
        if (m) {
          const sign = m[1] === "+" ? -1 : 1; // JS getTimezoneOffset is inverted relative to UTC+X
          const hrs = parseInt(m[2], 10) || 0;
          const mins = parseInt(m[3] || "0", 10) || 0;
          return sign * (hrs * 60 + mins);
        }
      } catch (_) {}
      return null;
    }

    OrigDTF.prototype.resolvedOptions = maskAsNative(function resolvedOptions() {
      const opts = origResolvedOptions.call(this);
      if (!isChallengeFrame() && state.profile && state.profile.timezoneId) {
        try {
          return Object.assign({}, opts, { timeZone: state.profile.timezoneId });
        } catch (_) {}
      }
      return opts;
    }, "resolvedOptions");

    Date.prototype.getTimezoneOffset = maskAsNative(function getTimezoneOffset() {
      if (!isChallengeFrame() && state.profile && state.profile.timezoneId) {
        const off = computeOffsetMinutesForIana(state.profile.timezoneId, this);
        if (typeof off === "number") return off;
      }
      return origGetTzOffset.call(this);
    }, "getTimezoneOffset");
  } catch (_) {}

  // Split-Stack NetworkInformation Radio Alignment (5G/LTE/Wi-Fi)
  try {
    const connShim = {
      get effectiveType() { return state.profile.netEffectiveType || "4g"; },
      get type() { return state.profile.netConnectionType || "cellular"; },
      get rtt() { return Number(state.profile.netRttMs) || 38; },
      get downlink() { return Number(state.profile.netDownlinkMbps) || 42.5; },
      get saveData() { return false; },
      addEventListener: function() {},
      removeEventListener: function() {}
    };
    defineGetter(Navigator.prototype, "connection", () => {
      fireTripwire("NETWORK", "navigator.connection", "Aligned -> " + connShim.type + " / " + connShim.rtt + "ms");
      return connShim;
    });
  } catch (_) {}

  // Silicon-Coherent WebGPU Adapter & Limits Shim (with #12 Gated Consent Stub)
  try {
    if (!navigator.gpu) {
      const gpuShim = {
        requestAdapter: maskAsNative(async function requestAdapter() {
          const allowed = isGatedApiAllowed("WEBGPU", false, "Coherent " + (state.profile.webgpuArch || "adreno-7xx") + " adapter stub");
          if (!allowed) {
            return {
              info: {
                vendor: (state.profile.webglVendor || "Qualcomm").toLowerCase(),
                architecture: state.profile.webgpuArch || "adreno-7xx",
                device: state.profile.webglRenderer || "Adreno (TM) 750",
                description: "generic-mobile-gpu"
              },
              limits: { maxTextureDimension2D: 8192, maxComputeInvocationsPerWorkgroup: 256 },
              features: new Set(["texture-compression-etc2"])
            };
          }
          fireTripwire("WEBGPU", "navigator.gpu.requestAdapter()", "Clade -> " + (state.profile.webgpuArch || "adreno-7xx"));
          return {
            info: {
              vendor: (state.profile.webglVendor || "Qualcomm").toLowerCase(),
              architecture: state.profile.webgpuArch || "adreno-7xx",
              device: state.profile.webglRenderer || "Adreno (TM) 750",
              description: state.profile.hardwareClade || "SNAPDRAGON_8_GEN3"
            },
            limits: {
              maxTextureDimension2D: Number(state.profile.webgpuMaxTex2d) || 16384,
              maxComputeInvocationsPerWorkgroup: 1024
            },
            features: new Set(["depth-clip-control", "texture-compression-etc2"])
          };
        }, "requestAdapter")
      };
      defineGetter(Navigator.prototype, "gpu", function gpu() { return gpuShim; });
    }
  } catch (_) {}

  // Clade-Aligned MediaCapabilities Hardware Decoder & Encoder Matrix (with Chamera Always-Valid support)
  if (navigator.mediaCapabilities) {
    if (navigator.mediaCapabilities.decodingInfo) {
      const origDecodingInfo = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
      navigator.mediaCapabilities.decodingInfo = maskAsNative(async function decodingInfo(cfg) {
        if (state.chamera && state.chamera.isArmed && state.chamera.alwaysReturnValidApiResponses) {
          if (typeof emitChameraApiCall === "function") {
            emitChameraApiCall("MEDIA_API", "mediaCapabilities.decodingInfo()", (cfg && cfg.video && cfg.video.contentType) || "video", "Always-Valid capability override", true, "Forced {supported:true, smooth:true, powerEfficient:true}");
          }
          return { supported: true, smooth: true, powerEfficient: true };
        }
        fireTripwire("MEDIA_CAPS", "mediaCapabilities.decodingInfo()", "Aligned to clade HW decoder matrix");
        const base = await origDecodingInfo(cfg).catch(() => ({ supported: true, smooth: true, powerEfficient: true }));
        const ct = (cfg && cfg.video && cfg.video.contentType || "").toLowerCase();
        if (ct.includes("av01")) {
          return { supported: true, smooth: !!state.profile.supportsAv1Hw, powerEfficient: !!state.profile.supportsAv1Hw };
        }
        if (ct.includes("hvc1") || ct.includes("hev1")) {
          return { supported: true, smooth: !!state.profile.supportsHevcHw, powerEfficient: !!state.profile.supportsHevcHw };
        }
        return base;
      }, "decodingInfo");
    }
    if (navigator.mediaCapabilities.encodingInfo) {
      const origEncodingInfo = navigator.mediaCapabilities.encodingInfo.bind(navigator.mediaCapabilities);
      navigator.mediaCapabilities.encodingInfo = maskAsNative(async function encodingInfo(cfg) {
        if (state.chamera && state.chamera.isArmed && state.chamera.alwaysReturnValidApiResponses) {
          if (typeof emitChameraApiCall === "function") {
            emitChameraApiCall("MEDIA_API", "mediaCapabilities.encodingInfo()", (cfg && cfg.video && cfg.video.contentType) || "webrtc", "Always-Valid encoder capability", true, "Forced {supported:true, smooth:true, powerEfficient:true}");
          }
          return { supported: true, smooth: true, powerEfficient: true };
        }
        return origEncodingInfo(cfg).catch(() => ({ supported: true, smooth: true, powerEfficient: true }));
      }, "encodingInfo");
    }
  }

  // Living Profile: Stateful Continuous Battery Discharge Curve & Aged Storage Quota
  const sessionStartEpoch = Date.now();
  if (Navigator.prototype.getBattery) {
    Navigator.prototype.getBattery = maskAsNative(function getBattery() {
      const allowed = isGatedApiAllowed("BATTERY", false, "Stable persona battery stub (0.80, discharging)");
      if (!allowed) {
        return Promise.resolve({
          charging: false,
          chargingTime: Infinity,
          dischargingTime: 23040,
          level: 0.80,
          addEventListener: function() {},
          removeEventListener: function() {}
        });
      }
      const basePct = Number(state.profile.batteryLevelPercent ?? 78);
      const charging = !!state.profile.batteryCharging;
      const elapsedMin = (Date.now() - sessionStartEpoch) / 60000;
      const driftedPct = state.profile.livingProfileEnabled
        ? Math.max(12, Math.min(99, charging ? basePct + elapsedMin * 0.4 : basePct - elapsedMin * 0.15))
        : basePct;
      const level = Math.round(driftedPct) / 100;
      fireTripwire("BATTERY", "navigator.getBattery()", "Living curve: " + Math.round(level * 100) + "% (" + (charging ? "charging" : "discharging") + ")");
      return Promise.resolve({
        charging: charging,
        chargingTime: charging ? 2400 : Infinity,
        dischargingTime: charging ? Infinity : Math.round(level * 28800),
        level: level,
        addEventListener: function() {},
        removeEventListener: function() {}
      });
    }, "getBattery");
  }

  if (navigator.storage && navigator.storage.estimate) {
    const origEstimate = navigator.storage.estimate.bind(navigator.storage);
    navigator.storage.estimate = maskAsNative(async function estimate() {
      const res = await origEstimate().catch(() => ({ usage: 0, quota: 2147483648 }));
      if (state.profile.livingProfileEnabled) {
        const ageDays = Number(state.profile.profileAgeDays) || 24;
        const syntheticUsage = (ageDays * 1850000) + ((Number(state.profile.canvasNoiseSeed) || 48192) % 900000);
        return { usage: Math.max(res.usage || 0, syntheticUsage), quota: res.quota || 4294967296 };
      }
      return res;
    }, "estimate");
  }

  // Clade Color Gamut, Circadian Theme & CSS Media Query Hardening
  // Preserves genuine MediaQueryList prototype and event listeners so responsive UI & CAPTCHA widgets work cleanly
  const origMatchMedia = window.matchMedia.bind(window);
  window.matchMedia = maskAsNative(function matchMedia(query) {
    const q = String(query || "").toLowerCase();
    const res = origMatchMedia(query);
    if (isChallengeFrame()) return res;
    const makeRes = (matched) => {
      try {
        const wrapped = Object.create(res);
        Object.defineProperty(wrapped, "matches", { value: Boolean(matched), enumerable: true, configurable: true });
        Object.defineProperty(wrapped, "media", { value: res.media || query, enumerable: true, configurable: true });
        wrapped.addEventListener = res.addEventListener ? res.addEventListener.bind(res) : function() {};
        wrapped.removeEventListener = res.removeEventListener ? res.removeEventListener.bind(res) : function() {};
        wrapped.addListener = res.addListener ? res.addListener.bind(res) : function() {};
        wrapped.removeListener = res.removeListener ? res.removeListener.bind(res) : function() {};
        return wrapped;
      } catch (_) {
        return res;
      }
    };
    if (q.includes("color-gamut")) {
      const gamut = (state.profile.colorGamut || "p3").toLowerCase();
      const matched = (q.includes("p3") && (gamut === "p3" || gamut === "rec2020")) || (q.includes("srgb")) || (q.includes("rec2020") && gamut === "rec2020");
      return makeRes(matched);
    }
    if (state.profile.circadianColorSchemeEnabled && q.includes("prefers-color-scheme")) {
      const hour = new Date().getHours();
      const isDarkCircadian = hour < 7 || hour >= 19;
      return makeRes(q.includes("dark") ? isDarkCircadian : !isDarkCircadian);
    }
    if (state.profile.cssMediaHardenEnabled) {
      const isDesktop = String(state.profile.hardwareClade || "").startsWith("DESKTOP_");
      if (q.includes("pointer: coarse") || q.includes("any-pointer: coarse")) return makeRes(!isDesktop);
      if (q.includes("pointer: fine") || q.includes("any-pointer: fine")) return makeRes(isDesktop);
      if (q.includes("hover: none") || q.includes("any-hover: none")) return makeRes(!isDesktop);
      if (q.includes("hover: hover") || q.includes("any-hover: hover")) return makeRes(isDesktop);
      if (q.includes("prefers-reduced-motion: reduce")) return makeRes(false);
      if (q.includes("forced-colors: active")) return makeRes(false);
      if (q.includes("dynamic-range: high")) return makeRes((state.profile.colorGamut || "p3").toLowerCase() !== "srgb");
    }
    return res;
  }, "matchMedia");

  // Virtual Geolocation Spoofer with Realistic Movement Jitter
  if (navigator.geolocation) {
    let geoStep = 0;
    function buildVirtualPosition() {
      geoStep++;
      const baseLat = Number(state.profile.geoLatitude ?? 40.7128);
      const baseLon = Number(state.profile.geoLongitude ?? -74.0060);
      const drift = state.profile.geoDriftEnabled ? 0.00018 : 0;
      const lat = Number((baseLat + Math.sin(geoStep * 0.7) * drift).toFixed(6));
      const lon = Number((baseLon + Math.cos(geoStep * 0.5) * drift).toFixed(6));
      const acc = Math.max(8, Number(state.profile.geoAccuracyMeters ?? 22) + (state.profile.geoDriftEnabled ? (geoStep % 5) * 1.4 : 0));
      return {
        coords: {
          latitude: lat,
          longitude: lon,
          altitude: 14.2,
          accuracy: Number(acc.toFixed(1)),
          altitudeAccuracy: 6.5,
          heading: state.profile.geoDriftEnabled ? (geoStep * 17) % 360 : null,
          speed: state.profile.geoDriftEnabled ? 0.4 : 0
        },
        timestamp: Date.now()
      };
    }
    const origGetPos = navigator.geolocation.getCurrentPosition.bind(navigator.geolocation);
    const origWatchPos = navigator.geolocation.watchPosition.bind(navigator.geolocation);
    navigator.geolocation.getCurrentPosition = maskAsNative(function getCurrentPosition(ok, err, opts) {
      if (state.profile.consentApiDegradationEnabled && !isChallengeFrame()) {
        requestHighRiskApiConsent("GEOLOCATION", "High-risk GPS access (hard prompt, no silent stub)").then((dec) => {
          if (dec !== "ALLOW_ONCE" && dec !== "ALWAYS_ALLOW") {
            if (typeof err === "function") err({ code: 1, message: "Geolocation access denied by site consent policy" });
            return;
          }
          if (!state.profile.geoSpoofEnabled) { origGetPos(ok, err, opts); return; }
          fireTripwire("GEOLOCATION", "geolocation.getCurrentPosition()", "Persona-bounded GPS -> " + (state.profile.geoCityLabel || "Spoofed"));
          setTimeout(() => { try { ok && ok(buildVirtualPosition()); } catch (_) {} }, 45);
        });
        return;
      }
      if (!state.profile.geoSpoofEnabled) return origGetPos(ok, err, opts);
      fireTripwire("GEOLOCATION", "geolocation.getCurrentPosition()", "Virtual GPS -> " + (state.profile.geoCityLabel || "Spoofed"));
      setTimeout(() => { try { ok && ok(buildVirtualPosition()); } catch (_) {} }, 45);
    }, "getCurrentPosition");
    navigator.geolocation.watchPosition = maskAsNative(function watchPosition(ok, err, opts) {
      if (state.profile.consentApiDegradationEnabled && !isChallengeFrame()) {
        const watchToken = Math.floor(Math.random() * 100000);
        requestHighRiskApiConsent("GEOLOCATION", "High-risk continuous GPS watch (hard prompt)").then((dec) => {
          if (dec !== "ALLOW_ONCE" && dec !== "ALWAYS_ALLOW") {
            if (typeof err === "function") err({ code: 1, message: "Geolocation watch denied by site consent policy" });
            return;
          }
          if (!state.profile.geoSpoofEnabled) { origWatchPos(ok, err, opts); return; }
          setTimeout(() => { try { ok && ok(buildVirtualPosition()); } catch (_) {} }, 45);
        });
        return watchToken;
      }
      if (!state.profile.geoSpoofEnabled) return origWatchPos(ok, err, opts);
      fireTripwire("GEOLOCATION", "geolocation.watchPosition()", "Virtual GPS drift -> " + (state.profile.geoCityLabel || "Spoofed"));
      const id = setInterval(() => { try { ok && ok(buildVirtualPosition()); } catch (_) {} }, 4000);
      setTimeout(() => { try { ok && ok(buildVirtualPosition()); } catch (_) {} }, 45);
      return id;
    }, "watchPosition");
  }

  // OS-Matched speechSynthesis.getVoices() Alignment
  if (window.speechSynthesis && window.speechSynthesis.getVoices) {
    const origGetVoices = window.speechSynthesis.getVoices.bind(window.speechSynthesis);
    window.speechSynthesis.getVoices = maskAsNative(function getVoices() {
      if (!state.profile.speechVoicesAlignEnabled) return origGetVoices();
      const loc = state.profile.localeTag || "en-US";
      const plat = String(state.profile.platformOverride || "").toLowerCase();
      fireTripwire("SPEECH_VOICES", "speechSynthesis.getVoices()", "OS-aligned TTS voices (" + loc + ")");
      if (plat.includes("iphone")) {
        return [
          { name: "Samantha", lang: loc, default: true, localService: true, voiceURI: "com.apple.voice.compact.en-US.Samantha" },
          { name: "Daniel", lang: "en-GB", default: false, localService: true, voiceURI: "com.apple.voice.compact.en-GB.Daniel" }
        ];
      }
      if (plat.includes("win")) {
        return [
          { name: "Microsoft David - English (United States)", lang: loc, default: true, localService: true, voiceURI: "Microsoft David" },
          { name: "Microsoft Zira - English (United States)", lang: loc, default: false, localService: true, voiceURI: "Microsoft Zira" }
        ];
      }
      return [
        { name: "Android Speech Recognition and Synthesis from Google", lang: loc, default: true, localService: true, voiceURI: "google-tts-" + loc },
        { name: "English (" + loc + ")", lang: loc, default: false, localService: true, voiceURI: "android-local-" + loc }
      ];
    }, "getVoices");
  }

  // Clipboard Silent-Read Guard (+ #12 High-Risk Consent Hard Prompt)
  if (navigator.clipboard) {
    const origReadText = navigator.clipboard.readText && navigator.clipboard.readText.bind(navigator.clipboard);
    if (origReadText) {
      navigator.clipboard.readText = maskAsNative(async function readText() {
        if (state.profile.consentApiDegradationEnabled && !isChallengeFrame()) {
          const dec = await requestHighRiskApiConsent("CLIPBOARD_READ", "High-risk clipboard read (hard prompt)");
          if (dec !== "ALLOW_ONCE" && dec !== "ALWAYS_ALLOW") {
            throw new DOMException("Clipboard read denied by site consent policy", "NotAllowedError");
          }
          return origReadText();
        }
        const ov = getDomainOverride();
        if (state.profile.clipboardGuardEnabled && !(ov && ov.relaxClipboard)) {
          fireTripwire("CLIPBOARD", "navigator.clipboard.readText()", "Blocked silent clipboard read attempt");
          throw new DOMException("Clipboard read blocked by Privacy Shield", "NotAllowedError");
        }
        return origReadText();
      }, "readText");
    }
  }

  // #12 High-Risk Hardware Peripheral & Notification Hard Prompts (BT / USB / HID / Serial / Notifications)
  ["bluetooth", "usb", "hid", "serial"].forEach((iface) => {
    try {
      const api = navigator[iface];
      if (!api) return;
      const methodName = api.requestDevice ? "requestDevice" : (api.requestPort ? "requestPort" : null);
      if (!methodName) return;
      const origMethod = api[methodName].bind(api);
      api[methodName] = maskAsNative(async function() {
        if (state.profile.consentApiDegradationEnabled && !isChallengeFrame()) {
          const dec = await requestHighRiskApiConsent("BLUETOOTH_USB_HID", "High-risk peripheral bus (" + iface + "." + methodName + ")");
          if (dec !== "ALLOW_ONCE" && dec !== "ALWAYS_ALLOW") {
            throw new DOMException("Peripheral access denied by site consent policy", "NotAllowedError");
          }
        }
        return origMethod.apply(api, arguments);
      }, methodName);
    } catch (_) {}
  });

  if (window.Notification && Notification.requestPermission) {
    const origNotifPerm = Notification.requestPermission.bind(Notification);
    Notification.requestPermission = maskAsNative(async function requestPermission(cb) {
      if (state.profile.consentApiDegradationEnabled && !isChallengeFrame()) {
        const dec = await requestHighRiskApiConsent("NOTIFICATIONS", "High-risk Notification permission prompt");
        if (dec !== "ALLOW_ONCE" && dec !== "ALWAYS_ALLOW") {
          if (typeof cb === "function") cb("denied");
          return "denied";
        }
      }
      return origNotifPerm(cb);
    }, "requestPermission");
  }

  // Hidden Off-Screen Autofill Harvesting Trap Detector
  function scanHiddenAutofillTraps() {
    if (!state.profile.autofillGuardEnabled) return;
    try {
      const inputs = document.querySelectorAll('input[type="password"], input[type="email"], input[autocomplete*="cc-"], input[autocomplete="username"]');
      let hiddenCount = 0;
      inputs.forEach((inp) => {
        const st = getComputedStyle(inp);
        const rect = inp.getBoundingClientRect();
        const isTrap = st.opacity === "0" || rect.width <= 2 || rect.height <= 2 || rect.left < -200 || rect.top < -200;
        if (isTrap) {
          hiddenCount++;
          inp.setAttribute("autocomplete", "off");
        }
      });
      if (hiddenCount > 0) {
        fireTripwire("AUTOFILL_TRAP", "Hidden off-screen credential inputs (" + hiddenCount + ")", "Neutralized hidden autofill harvesting form");
      }
    } catch (_) {}
  }
  window.addEventListener("DOMContentLoaded", () => setTimeout(scanHiddenAutofillTraps, 500));

  // Biomechanical Touch-Ellipse Resampling (Human Motor-Control Distribution)
  if (window.Touch && Touch.prototype) {
    function patchTouchMetric(prop, scale, minVal, maxVal) {
      const desc = Object.getOwnPropertyDescriptor(Touch.prototype, prop);
      if (!desc || !desc.get) return;
      Object.defineProperty(Touch.prototype, prop, {
        get: function() {
          const raw = desc.get.call(this);
          if (!state.profile.touchKinematicsEnabled) return raw;
          const s = (Number(state.profile.canvasNoiseSeed) || 71429) + Math.round((this.clientX || 1) * 7);
          const jitter = Math.sin(s * 0.017) * scale;
          return Math.max(minVal, Math.min(maxVal, Number((raw + jitter).toFixed(2))));
        },
        configurable: true
      });
    }
    patchTouchMetric("radiusX", 1.8, 8.0, 26.0);
    patchTouchMetric("radiusY", 1.8, 8.0, 26.0);
    patchTouchMetric("force", 0.06, 0.15, 0.95);
  }

  // Coupled IMU Sensor Physics (Handheld Coupled / Desk Rest / Walking Gait / Strict Block)
  const origAddEvent = window.addEventListener;
  const imuMotionListeners = new Set();
  const imuOrientListeners = new Set();
  let imuBurstPhase = 0;

  function synthesizeImuDeflection(impulse) {
    const mode = state.profile.imuPhysicsMode || "HANDHELD_COUPLED";
    if (mode === "SUPPRESSED") return;
    imuBurstPhase += 0.45;
    const amp = mode === "WALKING_GAIT" ? 0.85 : (mode === "DESK_REST" ? 0.03 : (0.14 + impulse * 0.25));
    const ax = Number((Math.sin(imuBurstPhase) * amp).toFixed(4));
    const ay = Number((Math.cos(imuBurstPhase * 1.3) * amp).toFixed(4));
    const az = Number((9.81 + Math.sin(imuBurstPhase * 0.7) * (amp * 0.4)).toFixed(4));
    imuMotionListeners.forEach((fn) => {
      try {
        fn({
          type: "devicemotion",
          acceleration: { x: ax, y: ay, z: Number((az - 9.81).toFixed(4)) },
          accelerationIncludingGravity: { x: ax, y: ay, z: az },
          rotationRate: { alpha: ax * 4, beta: ay * 4, gamma: ax * 2 },
          interval: 16
        });
      } catch (_) {}
    });
    imuOrientListeners.forEach((fn) => {
      try {
        fn({
          type: "deviceorientation",
          alpha: Number(((180 + Math.sin(imuBurstPhase) * amp * 12) % 360).toFixed(2)),
          beta: Number((mode === "DESK_REST" ? 0.4 : 46 + ay * 6).toFixed(2)),
          gamma: Number((ax * 5).toFixed(2)),
          absolute: false
        });
      } catch (_) {}
    });
  }

  origAddEvent.call(window, "touchstart", () => {
    if (state.profile.imuPhysicsMode === "HANDHELD_COUPLED") synthesizeImuDeflection(1.0);
  }, true);

  window.addEventListener = maskAsNative(function addEventListener(type, listener, opts) {
    if ((type === "devicemotion" || type === "deviceorientation" || type === "deviceorientationabsolute") && !isChallengeFrame()) {
      const sensorAllowed = isGatedApiAllowed("SENSORS", false, "Static flat-rest IMU stub (0, 0, 9.81 m/s²)");
      if (!sensorAllowed) {
        setTimeout(() => {
          try {
            if (typeof listener === "function") {
              if (type === "devicemotion") {
                listener({ type: "devicemotion", acceleration: { x: 0, y: 0, z: 0 }, accelerationIncludingGravity: { x: 0, y: 0, z: 9.81 }, rotationRate: { alpha: 0, beta: 0, gamma: 0 }, interval: 16 });
              } else {
                listener({ type: type, alpha: 0, beta: 0, gamma: 0, absolute: false });
              }
            }
          } catch (_) {}
        }, 60);
        return;
      }
      if (state.profile.sensorShieldEnabled) {
        const mode = state.profile.imuPhysicsMode || "HANDHELD_COUPLED";
        if (mode === "SUPPRESSED") {
          fireTripwire("SENSOR", "window.addEventListener('" + type + "')", "Strict IMU block applied");
          return;
        }
        fireTripwire("SENSOR", "window.addEventListener('" + type + "')", "Coupled IMU Physics: " + mode);
        if (type === "devicemotion") imuMotionListeners.add(listener);
        else imuOrientListeners.add(listener);
        setTimeout(() => synthesizeImuDeflection(0.3), 120);
        return;
      }
    }
    return origAddEvent.call(this, type, listener, opts);
  }, "addEventListener");

  // Microarchitectural Side-Channel & Big.LITTLE Timing Governor
  // Bypassed inside verified CAPTCHA frames so behavioral proof-of-work & pointer timing remain authentic
  if (window.performance && performance.now) {
    const origPerfNow = performance.now.bind(performance);
    let perfReads = 0;
    performance.now = maskAsNative(function now() {
      const raw = origPerfNow();
      if (isChallengeFrame()) return raw;
      perfReads++;
      const ov = getDomainOverride();
      if (ov && ov.relaxTiming) return raw;
      if (perfReads === 25) {
        fireTripwire("TIMING", "performance.now() high-freq loop", "Timing governor quantized precision (" + (state.profile.timingJitterUs || 120) + "µs)");
      }
      if (!state.profile.timingGovernorEnabled) return raw;
      const stepMs = Math.max(0.05, (Number(state.profile.timingJitterUs) || 120) / 1000);
      return Math.floor(raw / stepMs) * stepMs;
    }, "now");
  }

  // Hermetic Font Metrics Virtualization
  // Preserves TextMetrics prototype & all bounding-box getters via Object.create(m)
  const origMeasureText = CanvasRenderingContext2D.prototype.measureText;
  let fontProbeCounter = 0;
  CanvasRenderingContext2D.prototype.measureText = maskAsNative(function measureText(text) {
    const m = origMeasureText.call(this, text);
    if (isChallengeFrame()) return m;
    const ov = getDomainOverride();
    if (!state.profile.hermeticFontMetricsEnabled || (ov && ov.relaxFonts)) return m;
    fontProbeCounter++;
    if (fontProbeCounter === 12) {
      fireTripwire("FONT", "Canvas2D.measureText() font sweep", "Virtualized OS font metrics for " + (state.profile.hardwareClade || "clade"));
    }
    if (fontProbeCounter >= 6) {
      isGatedApiAllowed("FONT_ENUM", false, "Standard OS font metric envelope");
    }
    const seed = Number(state.profile.canvasNoiseSeed) || 48192;
    const normalizedWidth = Number((Math.round(m.width * 10) / 10 + ((seed % 5) * 0.01)).toFixed(3));
    try {
      const wrapped = Object.create(m);
      Object.defineProperty(wrapped, "width", { value: normalizedWidth, enumerable: true, configurable: true });
      return wrapped;
    } catch (_) {
      return m;
    }
  }, "measureText");

  // --- 2. Silicon-Seeded Canvas, WebGL & Audio Protection + Differential Trap Audit ---
  function seededOffset(seed, idx) {
    const x = Math.sin((seed + idx) * 12.9898) * 43758.5453;
    return ((x - Math.floor(x)) < 0.5) ? -1 : 1;
  }

  const recentCanvasReads = new Map();
  function auditCanvasDifferentialTrap(w, h) {
    if (!state.profile.canvasDifferentialAuditEnabled) return;
    const key = w + "x" + h;
    const now = Date.now();
    const prev = recentCanvasReads.get(key) || 0;
    recentCanvasReads.set(key, now);
    if (prev && (now - prev) < 3000) {
      fireTripwire("CANVAS_TRAP", "Repeat hidden canvas read (" + key + ")", "Confirmed deterministic clade output (anti-random-noise trap defeated)");
    }
  }

  const origGetImageData = CanvasRenderingContext2D.prototype.getImageData;
  CanvasRenderingContext2D.prototype.getImageData = maskAsNative(function getImageData(sx, sy, sw, sh) {
    const img = origGetImageData.call(this, sx, sy, sw, sh);
    if (isChallengeFrame()) return img;
    const ov = getDomainOverride();
    if ((!this.canvas || !this.canvas.__chameraInternal) && !(ov && ov.relaxCanvasWebgl)) {
      const dec = resolveEffectiveDeceptionContext("canvas");
      auditCanvasDifferentialTrap(sw, sh);
      fireTripwire("CANVAS", "Canvas2D.getImageData", "Chimeric " + dec.effectiveLevel + " seed #" + dec.canvasSeed);
      if (dec.effectiveLevel !== "OFF") {
        emitDeceptionAudit(
          dec.effectiveLevel === "AGGRESSIVE" ? "TIER_2" : "TIER_1",
          "Chimeric Canvas Morph",
          "Applied " + dec.effectiveLevel.toLowerCase() + " per-site seed #" + dec.seedTag + " to Canvas2D readback",
          dec.seedTag,
          "FINGERPRINTER",
          false
        );
      }
      const d = img.data;
      const seed = dec.canvasSeed;
      for (let i = 0; i < Math.min(d.length, 256); i += 16) {
        d[i] = Math.max(0, Math.min(255, d[i] + seededOffset(seed, i)));
      }
    }
    return img;
  }, "getImageData");

  // Non-destructive HTMLCanvasElement.prototype.toDataURL: clones onto offscreen canvas before applying noise
  const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
  HTMLCanvasElement.prototype.toDataURL = maskAsNative(function toDataURL() {
    if (isChallengeFrame()) return origToDataURL.apply(this, arguments);
    const ov = getDomainOverride();
    if (!this.__chameraInternal && !(ov && ov.relaxCanvasWebgl) && this.width > 0 && this.height > 0) {
      const dec = resolveEffectiveDeceptionContext("canvas");
      auditCanvasDifferentialTrap(this.width, this.height);
      fireTripwire("CANVAS", "HTMLCanvasElement.toDataURL", "Chimeric " + dec.effectiveLevel + " seed #" + dec.canvasSeed);
      try {
        const clone = document.createElement("canvas");
        clone.__chameraInternal = true;
        clone.width = this.width;
        clone.height = this.height;
        const cctx = clone.getContext("2d");
        if (cctx) {
          cctx.drawImage(this, 0, 0);
          const p = origGetImageData.call(cctx, 0, 0, 1, 1);
          p.data[0] = (p.data[0] + (dec.canvasSeed % 3)) % 256;
          cctx.putImageData(p, 0, 0);
          return origToDataURL.apply(clone, arguments);
        }
      } catch (_) {}
    }
    return origToDataURL.apply(this, arguments);
  }, "toDataURL");

  function patchWebGL(proto) {
    if (!proto) return;
    const origGetParam = proto.getParameter;
    proto.getParameter = maskAsNative(function getParameter(param) {
      if (isChallengeFrame()) return origGetParam.apply(this, arguments);
      const ov = getDomainOverride();
      if (ov && ov.relaxCanvasWebgl) return origGetParam.apply(this, arguments);
      if (param === 37445 || param === 37446) {
        const allowed = isGatedApiAllowed("WEBGL", false, "Persona GPU stub: " + (state.profile.webglVendor || "Qualcomm") + " / " + (state.profile.webglRenderer || "Adreno"));
        if (!allowed) {
          return param === 37445 ? (state.profile.webglVendor || "Qualcomm") : (state.profile.webglRenderer || "Adreno (TM) 740");
        }
      }
      if (param === 37445) {
        fireTripwire("WEBGL", "UNMASKED_VENDOR_WEBGL", "Clade -> " + state.profile.webglVendor);
        return state.profile.webglVendor;
      }
      if (param === 37446) {
        fireTripwire("WEBGL", "UNMASKED_RENDERER_WEBGL", "Clade -> " + state.profile.webglRenderer);
        return state.profile.webglRenderer;
      }
      return origGetParam.apply(this, arguments);
    }, "getParameter");

    if (proto.drawArrays) {
      const origDrawArrays = proto.drawArrays;
      proto.drawArrays = maskAsNative(function drawArrays() {
        if (!isChallengeFrame()) {
          isGatedApiAllowed("WEBGL", true, "WebGL render-path detected — prompt escalated");
        }
        return origDrawArrays.apply(this, arguments);
      }, "drawArrays");
    }
  }
  patchWebGL(window.WebGLRenderingContext && WebGLRenderingContext.prototype);
  patchWebGL(window.WebGL2RenderingContext && WebGL2RenderingContext.prototype);

  if (window.AudioBuffer) {
    const origGetChannelData = AudioBuffer.prototype.getChannelData;
    AudioBuffer.prototype.getChannelData = maskAsNative(function getChannelData(channel) {
      const arr = origGetChannelData.call(this, channel);
      if (isChallengeFrame()) return arr;
      const ov = getDomainOverride();
      if (ov && ov.relaxCanvasWebgl) return arr;
      isGatedApiAllowed("AUDIO_CONTEXT", false, "Persona-coherent audio rounding stub");
      const dec = resolveEffectiveDeceptionContext("audio");
      fireTripwire("AUDIO", "AudioBuffer.getChannelData", "Chimeric " + dec.effectiveLevel + " rounding #" + dec.audioSeed);
      const eps = (dec.audioSeed % 97) * 1e-7;
      for (let i = 0; i < Math.min(arr.length, 64); i += 8) {
        arr[i] = arr[i] + eps;
      }
      return arr;
    }, "getChannelData");
  }

  // WebRTC Leak Policy
  const OrigRTC = window.RTCPeerConnection;
  if (OrigRTC) {
    window.RTCPeerConnection = function(cfg) {
      const ov = getDomainOverride();
      if (ov && ov.relaxWebRtc) return new OrigRTC(cfg);
      if (state.profile.webrtcPolicy === "DISABLED") {
        fireTripwire("WEBRTC", "new RTCPeerConnection()", "Blocked by Strict WebRTC Policy");
        throw new DOMException("RTCPeerConnection disabled by container security policy", "NotAllowedError");
      }
      const nextCfg = Object.assign({}, cfg || {});
      if (state.profile.webrtcPolicy === "PROXY_ONLY") {
        nextCfg.iceTransportPolicy = "relay";
        fireTripwire("WEBRTC", "RTCPeerConnection ICE", "Forced iceTransportPolicy='relay' (leak lock)");
      }
      return new OrigRTC(nextCfg);
    };
    maskAsNative(window.RTCPeerConnection, "RTCPeerConnection");
    window.RTCPeerConnection.prototype = OrigRTC.prototype;
  }

  // --- 3. Chamera (ChameleonCam) Virtual MediaStream Compositor ---
  let chameraCanvas = null;
  let chameraCtx = null;
  let chameraImg = new Image();
  chameraImg.crossOrigin = "anonymous";
  let chameraVideo = document.createElement("video");
  chameraVideo.muted = true;
  chameraVideo.defaultMuted = true;
  chameraVideo.loop = true;
  chameraVideo.autoplay = true;
  chameraVideo.playsInline = true;
  chameraVideo.preload = "auto";
  chameraVideo.crossOrigin = "anonymous";
  chameraVideo.setAttribute("playsinline", "");
  chameraVideo.setAttribute("webkit-playsinline", "");
  chameraVideo.setAttribute("muted", "");
  chameraVideo.style.cssText = "position:fixed;left:-9999px;top:-9999px;width:2px;height:2px;opacity:0.001;pointer-events:none;z-index:-1;";

  let loadedMediaKey = "";
  let lastStopEpoch = -1;
  let activeObjectUrl = null;
  let lastBlobAppliedForUrl = "";
  let activeVirtualStreams = 0;
  let animTimer = null;
  let freezeCanvas = null;
  let videoFallbackRequestedForSrc = "";
  let activeOutputWidth = 0;
  let activeOutputHeight = 0;
  let activeOutputFps = 0;
  let lastSyncedConfigWidth = 0;
  let lastSyncedConfigHeight = 0;
  let lastSyncedConfigFps = 0;
  let chainImageTimer = null;
  let chainImageScheduledKey = "";
  let upscaleStageCanvas = null;
  let upscaleStageCtx = null;

  function clearChameraChainImageTimer() {
    if (chainImageTimer) {
      clearTimeout(chainImageTimer);
      chainImageTimer = null;
    }
    chainImageScheduledKey = "";
  }

  function isChameraMultiChainActive() {
    const c = state.chamera;
    return Boolean(
      c &&
      c.chainPlaybackEnabled !== false &&
      Array.isArray(c.chainedItems) &&
      c.chainedItems.length > 1
    );
  }

  function advanceChameraChainInPage(reason) {
    const c = state.chamera;
    if (!isChameraMultiChainActive()) return false;
    const pState = c.playbackState || "PLAYING";
    if (pState !== "PLAYING" || c.isFrozen) return false;
    const items = c.chainedItems;
    const curIdx = Math.max(0, Math.min(items.length - 1, Number(c.activeChainIndex) || 0));
    let nextIdx = curIdx + 1;
    if (nextIdx >= items.length) {
      if (c.loopChainSequence !== false) {
        nextIdx = 0;
      } else {
        clearChameraChainImageTimer();
        return false;
      }
    }
    const nextItem = items[nextIdx];
    if (!nextItem) return false;
    clearChameraChainImageTimer();
    c.activeChainIndex = nextIdx;
    c.sourceType = nextItem.isVideo ? "VIDEO_LOOP" : "STATIC_IMAGE";
    c.mediaMimeType = nextItem.mimeType || (nextItem.isVideo ? "video/mp4" : "image/jpeg");
    c.loopbackMediaUrl = nextItem.loopbackUrl || "";
    c.imageDataUrl = nextItem.imageDataUrl || "";
    c.selectedMediaName = nextItem.displayName || ("Chain #" + (nextIdx + 1));
    c.isVideoPlaying = true;
    syncChameraAssets();
    renderChameraFrame();
    emitExt({
      type: "CHAMERA_CHAIN_INDEX_CHANGED",
      index: nextIdx,
      itemId: nextItem.id || "",
      reason: reason || "auto"
    });
    return true;
  }

  function ensureChameraVideoMounted() {
    try {
      if (!chameraVideo.isConnected) {
        const host = document.body || document.documentElement;
        if (host) host.appendChild(chameraVideo);
      }
    } catch (_) {}
  }

  function kickChameraVideoPlay() {
    const c = state.chamera;
    const pState = c.playbackState || "PLAYING";
    if (c.sourceType !== "VIDEO_LOOP") return;
    if (pState !== "PLAYING" || c.isFrozen || !c.isVideoPlaying) return;
    ensureChameraVideoMounted();
    if (chameraVideo.paused && (chameraVideo.currentSrc || chameraVideo.src)) {
      chameraVideo.play().catch(() => {});
    }
  }

  chameraImg.onload = () => {
    renderChameraFrame();
  };
  chameraImg.onerror = () => {
    const c = state.chamera;
    if (c.sourceType === "STATIC_IMAGE" && c.loopbackMediaUrl && loadedMediaKey !== "IMG_FALLBACK:" + c.loopbackMediaUrl) {
      loadedMediaKey = "IMG_FALLBACK:" + c.loopbackMediaUrl;
      emitExt({ type: "FETCH_MEDIA_BINARY", url: c.loopbackMediaUrl, mime: c.mediaMimeType || "image/jpeg" });
    }
  };

  chameraVideo.addEventListener("loadeddata", () => {
    kickChameraVideoPlay();
    renderChameraFrame();
  });
  chameraVideo.addEventListener("canplay", () => {
    kickChameraVideoPlay();
    renderChameraFrame();
  });
  chameraVideo.addEventListener("ended", () => {
    if ((state.chamera.playbackState || "PLAYING") === "PLAYING" && !state.chamera.isFrozen) {
      if (isChameraMultiChainActive() && advanceChameraChainInPage("video_ended")) {
        return;
      }
      if (!isChameraMultiChainActive() || state.chamera.loopChainSequence !== false) {
        try { chameraVideo.currentTime = 0; } catch (_) {}
        chameraVideo.play().catch(() => {});
      }
    }
  });
  chameraVideo.addEventListener("error", () => {
    const src = state.chamera.loopbackMediaUrl;
    if (src && videoFallbackRequestedForSrc !== src) {
      videoFallbackRequestedForSrc = src;
      emitExt({ type: "FETCH_MEDIA_BINARY", url: src, mime: state.chamera.mediaMimeType || "video/mp4" });
    }
  });

  function isChameraExclusiveActive() {
    return Boolean(state.chamera && state.chamera.isArmed && state.chamera.sourceType !== "PHYSICAL_PASS");
  }

  function normalizeFacingToken(raw) {
    if (typeof raw !== "string") return null;
    const t = raw.trim().toLowerCase();
    if (t === "environment" || t === "back" || t === "rear") return "environment";
    if (t === "user" || t === "front" || t === "selfie") return "user";
    return null;
  }

  function extractConstraintString(val) {
    if (typeof val === "string") return val;
    if (Array.isArray(val) && val.length > 0) return extractConstraintString(val[0]);
    if (val && typeof val === "object") {
      if (typeof val.exact === "string") return val.exact;
      if (Array.isArray(val.exact) && val.exact.length > 0) return String(val.exact[0]);
      if (typeof val.ideal === "string") return val.ideal;
      if (Array.isArray(val.ideal) && val.ideal.length > 0) return String(val.ideal[0]);
    }
    return null;
  }

  function extractFacingModeFromConstraint(fm) {
    if (!fm) return null;
    const direct = normalizeFacingToken(extractConstraintString(fm));
    if (direct) return direct;
    if (Array.isArray(fm)) {
      for (let i = 0; i < fm.length; i++) {
        const hit = normalizeFacingToken(extractConstraintString(fm[i]));
        if (hit) return hit;
      }
    }
    return null;
  }

  function resolveHostCameraMeta(overrideFacingMode) {
    const c = state.chamera || {};
    const facing = normalizeFacingToken(overrideFacingMode) || normalizeFacingToken(c.facingMode) || "user";
    const hostProfile = facing === "environment" ? c.hostBack : c.hostFront;
    const camId = (hostProfile && hostProfile.cameraId) || c.hostCameraId || (facing === "environment" ? "0" : "1");
    const defaultLabel = "camera2 " + camId + ", facing " + (facing === "environment" ? "back" : "front");
    const profileLabel = hostProfile && hostProfile.hardwareLabel ? hostProfile.hardwareLabel : null;
    const rawLabel = (c.matchHostCamera !== false && profileLabel)
      ? profileLabel
      : (c.emulatedDeviceLabel || defaultLabel);
    const fallbackDevId = facing === "environment"
      ? "4b7e1a0c92f5d836b1e4c7a90f3d2856e9a1c4b7f023"
      : "8f4a2c9e71b0d356a8c4e1f29d0b73a5c6e8f1249a3b";
    const fallbackGrpId = facing === "environment"
      ? "9e2a6f4c18b3d705a4c8e1f92b6d3074c8e2a5f1d960"
      : "3d9c7e2b40a1f865d2c9b4a7e1f08362a5c4d8e9f201";
    const rawDevId = (c.matchHostCamera !== false && hostProfile && hostProfile.opaqueDeviceId)
      ? hostProfile.opaqueDeviceId
      : c.emulatedDeviceId;
    const rawGrpId = (c.matchHostCamera !== false && hostProfile && hostProfile.opaqueGroupId)
      ? hostProfile.opaqueGroupId
      : c.emulatedGroupId;
    const deviceId = (rawDevId && !String(rawDevId).toLowerCase().includes("chamera"))
      ? rawDevId
      : fallbackDevId;
    const groupId = (rawGrpId && !String(rawGrpId).toLowerCase().includes("chamera"))
      ? rawGrpId
      : fallbackGrpId;
    const audioId = (c.emulatedAudioId && !String(c.emulatedAudioId).toLowerCase().includes("chamera"))
      ? c.emulatedAudioId
      : "a1c8e4f902d7b631e5a9c0f384b2d6e7f109a3c5b8d2";
    return {
      cameraId: String(camId),
      label: rawLabel,
      deviceId: deviceId,
      groupId: groupId,
      audioId: audioId,
      facingMode: facing,
      minWidth: Number((hostProfile && hostProfile.minWidth) || c.hostMinWidth) || 176,
      maxWidth: Number((hostProfile && hostProfile.maxWidth) || c.hostMaxWidth) || 1920,
      minHeight: Number((hostProfile && hostProfile.minHeight) || c.hostMinHeight) || 144,
      maxHeight: Number((hostProfile && hostProfile.maxHeight) || c.hostMaxHeight) || 1080,
      minFps: Number((hostProfile && hostProfile.minFps) || c.hostMinFps) || 15,
      maxFps: Number((hostProfile && hostProfile.maxFps) || c.hostMaxFps) || 30,
      sensorOrientation: Number((hostProfile && hostProfile.sensorOrientation) || c.hostSensorOrientation) || (facing === "environment" ? 90 : 270)
    };
  }

  function inferRequestedFacingMode(videoConstraints) {
    const c = state.chamera || {};
    // 1. Explicit facingMode constraint (string, { exact }, { ideal }, or array)
    if (videoConstraints && typeof videoConstraints === "object") {
      const explicit = extractFacingModeFromConstraint(videoConstraints.facingMode);
      if (explicit) {
        return {
          facingMode: explicit,
          reason: "Site constraint facingMode=" + explicit
        };
      }
      // 2. Explicit deviceId matching hostFront or hostBack opaque ID
      const reqDevId = extractConstraintString(videoConstraints.deviceId);
      if (reqDevId) {
        if (c.hostBack && c.hostBack.opaqueDeviceId && reqDevId === c.hostBack.opaqueDeviceId) {
          return { facingMode: "environment", reason: "Site requested Rear host deviceId" };
        }
        if (c.hostFront && c.hostFront.opaqueDeviceId && reqDevId === c.hostFront.opaqueDeviceId) {
          return { facingMode: "user", reason: "Site requested Front host deviceId" };
        }
      }
      // 3. Advanced constraint blocks
      if (Array.isArray(videoConstraints.advanced)) {
        for (let i = 0; i < videoConstraints.advanced.length; i++) {
          const adv = videoConstraints.advanced[i];
          if (adv && typeof adv === "object") {
            const advFacing = extractFacingModeFromConstraint(adv.facingMode);
            if (advFacing) {
              return { facingMode: advFacing, reason: "Site advanced facingMode=" + advFacing };
            }
          }
        }
      }
    }

    // 4. Intelligent page-context heuristic when website omits facingMode (e.g. { video: true })
    try {
      let corpus = (String(document.title || "") + " " + String(location.pathname || "")).toLowerCase();
      const nodes = document.querySelectorAll("h1, h2, h3, [role='heading'], button, label, [aria-label], [data-camera], [data-facing]");
      const limit = Math.min(nodes.length, 40);
      for (let i = 0; i < limit; i++) {
        const el = nodes[i];
        const txt = (el.textContent || "") + " " + (el.getAttribute("aria-label") || "") + " " + (el.getAttribute("data-camera") || "") + " " + (el.getAttribute("data-facing") || "");
        corpus += " " + txt.slice(0, 80).toLowerCase();
      }
      const rearCues = [
        "qr code", "scan qr", "barcode", "scan document", "scan id", "id card",
        "passport", "driver license", "driver's license", "rear camera", "back camera",
        "environment camera", "check deposit", "scan receipt", "scan card", "document capture",
        "back of id", "front of id", "scanner"
      ];
      const frontCues = [
        "selfie", "liveness", "face verification", "verify your face", "face match",
        "facial recognition", "front camera", "user camera", "video call", "take a selfie",
        "look into the camera", "center your face", "biometric face", "portrait"
      ];
      let rearScore = 0;
      let frontScore = 0;
      for (let i = 0; i < rearCues.length; i++) {
        if (corpus.includes(rearCues[i])) rearScore++;
      }
      for (let i = 0; i < frontCues.length; i++) {
        if (corpus.includes(frontCues[i])) frontScore++;
      }
      if (rearScore > frontScore && rearScore > 0) {
        return { facingMode: "environment", reason: "Smart page context: Rear scan/document flow" };
      }
      if (frontScore > rearScore && frontScore > 0) {
        return { facingMode: "user", reason: "Smart page context: Front selfie/liveness flow" };
      }
    } catch (_) {}

    return null;
  }

  function autoSwitchChameraLensIfNeeded(videoConstraints, triggerSource) {
    const c = state.chamera || {};
    if (c.autoSwitchLensOnSiteRequest === false) return null;
    const inferred = inferRequestedFacingMode(videoConstraints);
    if (!inferred || !inferred.facingMode) return null;

    const prevFacing = normalizeFacingToken(c.facingMode) || "user";
    const nextFacing = inferred.facingMode;
    const hm = resolveHostCameraMeta(nextFacing);

    // Update live state in-place without disturbing the active Chamera viewer or loaded media
    c.facingMode = nextFacing;
    c.emulatedDeviceLabel = hm.label;
    c.emulatedDeviceId = hm.deviceId;
    c.emulatedGroupId = hm.groupId;
    c.hostCameraId = hm.cameraId;
    c.hostMinWidth = hm.minWidth;
    c.hostMaxWidth = hm.maxWidth;
    c.hostMinHeight = hm.minHeight;
    c.hostMaxHeight = hm.maxHeight;
    c.hostMinFps = hm.minFps;
    c.hostMaxFps = hm.maxFps;
    c.hostSensorOrientation = hm.sensorOrientation;

    if (prevFacing !== nextFacing || triggerSource === "applyConstraints") {
      emitExt({
        type: "CHAMERA_LENS_SWITCHED",
        facingMode: nextFacing,
        previousFacingMode: prevFacing,
        reason: inferred.reason,
        triggerSource: triggerSource || "getUserMedia",
        hardwareLabel: hm.label,
        deviceId: hm.deviceId,
        groupId: hm.groupId
      });
    }
    return nextFacing;
  }

  function extractConstraintNumber(val) {
    if (typeof val === "number" && isFinite(val)) return val;
    if (val && typeof val === "object") {
      if (typeof val.exact === "number" && isFinite(val.exact)) return val.exact;
      if (typeof val.ideal === "number" && isFinite(val.ideal)) return val.ideal;
      if (typeof val.max === "number" && isFinite(val.max)) return val.max;
      if (typeof val.min === "number" && isFinite(val.min)) return val.min;
    }
    return null;
  }

  function resolveDimensionsFromConstraints(videoConstraints) {
    const c = state.chamera || {};
    const host = resolveHostCameraMeta();
    let w = Number(c.width) || 1280;
    let h = Number(c.height) || 720;
    let fps = Number(c.targetFps) || 30;
    let facing = host.facingMode;

    if (videoConstraints && typeof videoConstraints === "object") {
      const reqW = extractConstraintNumber(videoConstraints.width);
      const reqH = extractConstraintNumber(videoConstraints.height);
      const reqFps = extractConstraintNumber(videoConstraints.frameRate);
      const reqAr = extractConstraintNumber(videoConstraints.aspectRatio);
      if (reqW) w = Math.max(host.minWidth, Math.min(host.maxWidth, Math.round(reqW)));
      if (reqH) h = Math.max(host.minHeight, Math.min(host.maxHeight, Math.round(reqH)));
      if (reqAr && !reqW && reqH) w = Math.max(host.minWidth, Math.min(host.maxWidth, Math.round(h * reqAr)));
      if (reqAr && reqW && !reqH) h = Math.max(host.minHeight, Math.min(host.maxHeight, Math.round(w / reqAr)));
      if (reqFps) fps = Math.max(host.minFps, Math.min(host.maxFps, Math.round(reqFps)));
      const reqFacing = extractFacingModeFromConstraint(videoConstraints.facingMode);
      if (reqFacing) {
        facing = reqFacing;
      }
    }
    return { width: w, height: h, frameRate: fps, facingMode: facing };
  }

  function syncChameraAssets() {
    const c = state.chamera;
    const pState = c.playbackState || "PLAYING";
    const multiChain = isChameraMultiChainActive();

    if (typeof c.stopEpoch === "number" && c.stopEpoch !== lastStopEpoch) {
      lastStopEpoch = c.stopEpoch;
      if (pState === "STOPPED") {
        clearChameraChainImageTimer();
        try {
          chameraVideo.pause();
          chameraVideo.currentTime = 0;
        } catch (_) {}
      }
    }

    if (c.sourceType === "STATIC_IMAGE") {
      if (!chameraVideo.paused) {
        try { chameraVideo.pause(); } catch (_) {}
      }
      if (c.imageDataUrl) {
        const imgKey = "IMG_DATA:" + c.imageDataUrl.length + ":" + c.imageDataUrl.slice(0, 24) + ":" + c.imageDataUrl.slice(-32);
        if (loadedMediaKey !== imgKey) {
          loadedMediaKey = imgKey;
          chameraImg.src = c.imageDataUrl;
        }
      } else if (c.loopbackMediaUrl && loadedMediaKey !== "IMG_URL:" + c.loopbackMediaUrl) {
        loadedMediaKey = "IMG_URL:" + c.loopbackMediaUrl;
        emitExt({ type: "FETCH_MEDIA_BINARY", url: c.loopbackMediaUrl, mime: c.mediaMimeType || "image/jpeg" });
      }

      if (multiChain && pState === "PLAYING" && !c.isFrozen) {
        const idx = Math.max(0, Math.min(c.chainedItems.length - 1, Number(c.activeChainIndex) || 0));
        const curItem = c.chainedItems[idx];
        const holdSec = Math.max(1, Math.min(120, Number((curItem && curItem.imageDurationSec) || c.defaultImageHoldSeconds || 5)));
        const schedKey = idx + ":" + (curItem && curItem.id ? curItem.id : loadedMediaKey) + ":" + holdSec;
        if (chainImageScheduledKey !== schedKey) {
          clearChameraChainImageTimer();
          chainImageScheduledKey = schedKey;
          chainImageTimer = setTimeout(() => {
            chainImageTimer = null;
            chainImageScheduledKey = "";
            advanceChameraChainInPage("image_hold_elapsed");
          }, holdSec * 1000);
        }
      } else {
        clearChameraChainImageTimer();
      }
    } else if (c.sourceType === "VIDEO_LOOP") {
      clearChameraChainImageTimer();
      ensureChameraVideoMounted();
      chameraVideo.loop = !multiChain;
      const src = c.loopbackMediaUrl;
      if (src && loadedMediaKey !== "VID:" + src) {
        loadedMediaKey = "VID:" + src;
        videoFallbackRequestedForSrc = "";
        // Request extension-bridged Blob first for universal CSP/mixed-content compatibility,
        // while also priming direct loopback playback if same-scheme/localhost allows it.
        try {
          chameraVideo.src = src;
          chameraVideo.load();
          kickChameraVideoPlay();
        } catch (_) {}
        emitExt({ type: "FETCH_MEDIA_BINARY", url: src, mime: c.mediaMimeType || "video/mp4" });
      }
      if (pState === "STOPPED") {
        if (!chameraVideo.paused) chameraVideo.pause();
        try { chameraVideo.currentTime = 0; } catch (_) {}
      } else if (pState === "PAUSED" || !c.isVideoPlaying || c.isFrozen) {
        if (!chameraVideo.paused) chameraVideo.pause();
      } else if (pState === "PLAYING" && chameraVideo.paused && (chameraVideo.currentSrc || chameraVideo.src)) {
        chameraVideo.play().catch(() => {});
      }
      if (c.videoSeekPercent >= 0 && chameraVideo.duration > 0) {
        try {
          chameraVideo.currentTime = (c.videoSeekPercent / 100) * chameraVideo.duration;
        } catch (_) {}
        state.chamera.videoSeekPercent = -1;
      }
    } else {
      clearChameraChainImageTimer();
    }
  }

  function drawQrFinder(ctx, x, y, size) {
    ctx.fillStyle = "#0b1320";
    ctx.fillRect(x, y, size, size);
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(x + 6, y + 6, size - 12, size - 12);
    ctx.fillStyle = "#0b1320";
    ctx.fillRect(x + 12, y + 12, size - 24, size - 24);
  }

  // Real-time Video & Image Low-Light Luminance Sampler + Two-Stage Super-Upscaler + SVG Unsharp-Mask Text Enhancer
  let videoLumaProbeCanvas = null;
  let videoLumaProbeCtx = null;
  let videoAutoBrightGain = 1.0;
  let videoAutoContrastGain = 1.0;
  let videoLumaFrameCounter = 0;
  let lastSharpKernelStrength = -1;

  function ensureChameraLegibilitySvgFilter(strength) {
    const amt = Math.max(0, Math.min(1.25, Number(strength) || 0.65));
    if (amt < 0.06) return "";
    try {
      let matrixEl = document.getElementById("__chamera_sharp_matrix");
      if (!matrixEl && (document.body || document.documentElement)) {
        const svgNS = "http://www.w3.org/2000/svg";
        const svg = document.createElementNS(svgNS, "svg");
        svg.setAttribute("id", "__chamera_legibility_svg");
        svg.setAttribute("width", "0");
        svg.setAttribute("height", "0");
        svg.setAttribute("aria-hidden", "true");
        svg.style.cssText = "position:fixed;left:-9999px;top:-9999px;width:0;height:0;pointer-events:none;opacity:0;";
        const defs = document.createElementNS(svgNS, "defs");
        const filter = document.createElementNS(svgNS, "filter");
        filter.setAttribute("id", "__chamera_legibility_sharp");
        filter.setAttribute("color-interpolation-filters", "sRGB");
        matrixEl = document.createElementNS(svgNS, "feConvolveMatrix");
        matrixEl.setAttribute("id", "__chamera_sharp_matrix");
        matrixEl.setAttribute("order", "3 3");
        matrixEl.setAttribute("preserveAlpha", "true");
        filter.appendChild(matrixEl);
        defs.appendChild(filter);
        svg.appendChild(defs);
        (document.body || document.documentElement).appendChild(svg);
      }
      if (matrixEl && Math.abs(amt - lastSharpKernelStrength) > 0.02) {
        lastSharpKernelStrength = amt;
        const n = (-amt * 0.5).toFixed(3);
        const ctr = (1 + amt * 2.0).toFixed(3);
        matrixEl.setAttribute("kernelMatrix", "0 " + n + " 0 " + n + " " + ctr + " " + n + " 0 " + n + " 0");
      }
      return matrixEl ? " url(#__chamera_legibility_sharp)" : "";
    } catch (_) {
      return "";
    }
  }

  function updateVideoLowLightAdaptation() {
    if (!state.chamera || !state.chamera.autoResolutionAndLightingBoost) {
      videoAutoBrightGain = 1.0;
      videoAutoContrastGain = 1.0;
      return;
    }
    const srcEl = (state.chamera.sourceType === "VIDEO_LOOP" && chameraVideo.readyState >= 2)
      ? chameraVideo
      : ((state.chamera.sourceType === "STATIC_IMAGE" && chameraImg.complete && chameraImg.naturalWidth > 0) ? chameraImg : null);
    if (!srcEl) {
      videoAutoBrightGain = 1.0;
      videoAutoContrastGain = 1.0;
      return;
    }
    videoLumaFrameCounter++;
    if (videoLumaFrameCounter % 12 !== 1) return;
    try {
      if (!videoLumaProbeCanvas) {
        videoLumaProbeCanvas = document.createElement("canvas");
        videoLumaProbeCanvas.__chameraInternal = true;
        videoLumaProbeCanvas.width = 32;
        videoLumaProbeCanvas.height = 18;
        videoLumaProbeCtx = videoLumaProbeCanvas.getContext("2d", { willReadFrequently: true });
      }
      if (!videoLumaProbeCtx) return;
      videoLumaProbeCtx.drawImage(srcEl, 0, 0, 32, 18);
      const imgData = origGetImageData ? origGetImageData.call(videoLumaProbeCtx, 0, 0, 32, 18) : videoLumaProbeCtx.getImageData(0, 0, 32, 18);
      const data = imgData.data;
      let sum = 0;
      let minL = 255;
      let maxL = 0;
      const count = data.length / 4;
      for (let i = 0; i < data.length; i += 4) {
        const l = (data[i] * 77 + data[i + 1] * 150 + data[i + 2] * 29) >> 8;
        sum += l;
        if (l < minL) minL = l;
        if (l > maxL) maxL = l;
      }
      const mean = sum / Math.max(1, count);
      const span = maxL - minL;
      // Smoothly lift dim/under-exposed feeds and recover flat contrast so small text/QR/data stay crisp and legible
      if (mean < 52) {
        videoAutoBrightGain = 1.44;
      } else if (mean < 82) {
        videoAutoBrightGain = 1.25;
      } else if (mean < 104) {
        videoAutoBrightGain = 1.13;
      } else {
        videoAutoBrightGain = 1.0;
      }
      videoAutoContrastGain = span < 118 ? 1.18 : (mean < 92 ? 1.09 : 1.02);
    } catch (_) {}
  }

  // Experimental Adaptive Pan (Live Conference / Media Salience Observer & Gradual Pan-In / Pan-Out)
  let adaptiveCurZoomMul = 1.0;
  let adaptiveCurPanX = 0.0;
  let adaptiveCurPanY = 0.0;
  let adaptiveGoalZoomMul = 1.0;
  let adaptiveGoalPanX = 0.0;
  let adaptiveGoalPanY = 0.0;
  let adaptiveFrameTick = 0;

  function updateExperimentalAdaptivePan(nowMs) {
    const c = state.chamera || {};
    if (!c.experimentalAdaptivePanEnabled) {
      adaptiveCurZoomMul += (1.0 - adaptiveCurZoomMul) * 0.12;
      adaptiveCurPanX += (0.0 - adaptiveCurPanX) * 0.12;
      adaptiveCurPanY += (0.0 - adaptiveCurPanY) * 0.12;
      return;
    }
    adaptiveFrameTick++;
    const range = Math.max(0.05, Math.min(0.45, Number(c.adaptivePanRange) || 0.20));
    const speed = Math.max(0.10, Math.min(1.0, Number(c.adaptivePanSpeed) || 0.35));

    // Re-evaluate injected media / conference video salience every ~18 frames (~0.6s at 30fps)
    if (adaptiveFrameTick % 18 === 1) {
      try {
        const srcEl = (c.sourceType === "VIDEO_LOOP" && chameraVideo.readyState >= 2)
          ? chameraVideo
          : ((c.sourceType === "STATIC_IMAGE" && chameraImg.complete && chameraImg.naturalWidth > 0) ? chameraImg : null);
        if (srcEl) {
          if (!videoLumaProbeCanvas) {
            videoLumaProbeCanvas = document.createElement("canvas");
            videoLumaProbeCanvas.__chameraInternal = true;
            videoLumaProbeCanvas.width = 32;
            videoLumaProbeCanvas.height = 18;
            videoLumaProbeCtx = videoLumaProbeCanvas.getContext("2d", { willReadFrequently: true });
          }
          if (videoLumaProbeCtx) {
            videoLumaProbeCtx.drawImage(srcEl, 0, 0, 32, 18);
            const imgData = origGetImageData ? origGetImageData.call(videoLumaProbeCtx, 0, 0, 32, 18) : videoLumaProbeCtx.getImageData(0, 0, 32, 18);
            const d = imgData.data;
            let wX = 0;
            let wY = 0;
            let wSum = 0;
            let salient = 0;
            let cells = 0;
            for (let y = 1; y < 17; y++) {
              for (let x = 1; x < 31; x++) {
                const idx = (y * 32 + x) * 4;
                const idxR = (y * 32 + (x + 1)) * 4;
                const idxD = ((y + 1) * 32 + x) * 4;
                const l0 = (d[idx] * 77 + d[idx + 1] * 150 + d[idx + 2] * 29) >> 8;
                const lx = (d[idxR] * 77 + d[idxR + 1] * 150 + d[idxR + 2] * 29) >> 8;
                const ly = (d[idxD] * 77 + d[idxD + 1] * 150 + d[idxD + 2] * 29) >> 8;
                const grad = Math.abs(l0 - lx) + Math.abs(l0 - ly);
                cells++;
                if (grad >= 16) salient++;
                const midW = (l0 >= 35 && l0 <= 225) ? 1.15 : 0.75;
                const wt = grad * midW;
                const nx = (x / 31.0) * 2.0 - 1.0;
                const ny = (y / 17.0) * 2.0 - 1.0;
                wX += nx * wt;
                wY += ny * wt;
                wSum += wt;
              }
            }
            const occ = salient / Math.max(1, cells);
            const cx = wSum > 1 ? Math.max(-0.45, Math.min(0.45, wX / wSum)) : 0;
            const cy = wSum > 1 ? Math.max(-0.45, Math.min(0.45, wY / wSum)) : 0;
            // Subtle slow conference cadence breathing (+/- 2.5%) layered onto salience target
            const slowBreath = Math.sin(nowMs / 6800) * (range * 0.16);
            if (occ < 0.26) {
              // Compact/distant speaker or small detail -> gradual pan-in toward subject
              adaptiveGoalZoomMul = 1.0 + range + slowBreath;
              adaptiveGoalPanX = -cx * 0.40;
              adaptiveGoalPanY = -cy * 0.40;
            } else if (occ > 0.56) {
              // Wide/close-up scene filling edges -> gradual pan-out to preserve full framing
              adaptiveGoalZoomMul = Math.max(0.90, 1.0 - range * 0.25 + slowBreath * 0.5);
              adaptiveGoalPanX = -cx * 0.16;
              adaptiveGoalPanY = -cy * 0.16;
            } else {
              // Balanced framing -> gentle natural conference pan-in/out drift around subject
              adaptiveGoalZoomMul = 1.0 + range * 0.42 + slowBreath;
              adaptiveGoalPanX = -cx * 0.26 + Math.sin(nowMs / 9200) * 0.03;
              adaptiveGoalPanY = -cy * 0.26 + Math.cos(nowMs / 11400) * 0.02;
            }
          }
        } else {
          // Synthetic feed gentle gradual pan-in / pan-out wave
          adaptiveGoalZoomMul = 1.0 + (Math.sin(nowMs / 5500) * 0.5 + 0.5) * (range * 0.75);
          adaptiveGoalPanX = Math.sin(nowMs / 8200) * 0.04;
          adaptiveGoalPanY = Math.cos(nowMs / 9700) * 0.03;
        }
      } catch (_) {}
    }

    // Critically damped slow exponential interpolation so pan-in / pan-out is always gradual
    const alpha = 0.008 + speed * 0.032;
    adaptiveCurZoomMul += (adaptiveGoalZoomMul - adaptiveCurZoomMul) * alpha;
    adaptiveCurPanX += (adaptiveGoalPanX - adaptiveCurPanX) * alpha;
    adaptiveCurPanY += (adaptiveGoalPanY - adaptiveCurPanY) * alpha;
  }

  function renderChameraFrame() {
    if (!chameraCanvas || !chameraCtx) return;
    const c = state.chamera;
    const pState = c.playbackState || "PLAYING";
    let W = activeOutputWidth || Number(c.width) || 1280;
    let H = activeOutputHeight || Number(c.height) || 720;
    // Automatic Resolution / Video Resolution Boost: promote sub-HD output canvas to crisp HD
    // while preserving aspect orientation so low-quality videos/images & small text render sharply
    if (c.autoResolutionAndLightingBoost && (c.sourceType === "VIDEO_LOOP" || c.sourceType === "STATIC_IMAGE")) {
      const longSide = Math.max(W, H);
      if (longSide > 0 && longSide < 1280) {
        const boostFactor = 1280 / longSide;
        W = Math.round((W * boostFactor) / 2) * 2;
        H = Math.round((H * boostFactor) / 2) * 2;
      }
    }
    if (chameraCanvas.width !== W || chameraCanvas.height !== H) {
      chameraCanvas.width = W;
      chameraCanvas.height = H;
    }

    if (pState === "STOPPED") {
      const ctx = chameraCtx;
      ctx.save();
      ctx.fillStyle = "#060b13";
      ctx.fillRect(0, 0, W, H);
      ctx.fillStyle = "#ef4444";
      ctx.font = "bold " + Math.round(H * 0.05) + "px sans-serif";
      ctx.textAlign = "center";
      ctx.fillText("CHAMERA FEED STOPPED", W / 2, H * 0.48);
      ctx.fillStyle = "#94a3b8";
      ctx.font = Math.round(H * 0.032) + "px monospace";
      ctx.fillText("Press Play in Chamera Viewer to resume transmission", W / 2, H * 0.56);
      ctx.textAlign = "start";
      ctx.restore();
      return;
    }

    if ((c.isFrozen || pState === "PAUSED") && freezeCanvas && freezeCanvas.width > 0) {
      chameraCtx.drawImage(freezeCanvas, 0, 0, W, H);
      return;
    }

    updateVideoLowLightAdaptation();
    const now = performance.now();
    updateExperimentalAdaptivePan(now);

    const ctx = chameraCtx;
    ctx.save();
    ctx.imageSmoothingEnabled = true;
    try { ctx.imageSmoothingQuality = "high"; } catch (_) {}

    // Auto-exposure breathing + adaptive low-light boost + text/detail SVG unsharp mask
    let bright = (Number(c.brightness) || 1.0) * videoAutoBrightGain;
    if (c.autoExposureBreathing) {
      bright *= (1.0 + 0.032 * Math.sin(now / 1100));
    }
    const contr = (Number(c.contrast) || 1.0) * videoAutoContrastGain;
    const sharpFilterSuffix = (c.autoResolutionAndLightingBoost && (c.sourceType === "VIDEO_LOOP" || c.sourceType === "STATIC_IMAGE"))
      ? ensureChameraLegibilitySvgFilter(c.textLegibilitySharpenStrength)
      : "";
    ctx.filter = "brightness(" + bright.toFixed(3) + ") contrast(" + contr.toFixed(3) + ")" + sharpFilterSuffix;

    ctx.fillStyle = "#080e18";
    ctx.fillRect(0, 0, W, H);

    // Micro-jitter stabilization drift + Experimental Adaptive Pan + optical radial distortion compensation + user pan/zoom/rotate/mirror
    const jitterX = c.microJitterStabilization ? Math.sin(now / 270) * 3.2 : 0;
    const jitterY = c.microJitterStabilization ? Math.cos(now / 340) * 2.4 : 0;
    const k1Comp = (c.sourceType === "VIDEO_LOOP" && c.autoMatchDeviceMetadataAndAspect)
      ? Math.max(0.96, Math.min(1.06, 1.0 - (Number(c.lensDistortionK1) || 0) * 0.25))
      : 1.0;
    const effPanX = (Number(c.panX) || 0) + adaptiveCurPanX;
    const effPanY = (Number(c.panY) || 0) + adaptiveCurPanY;

    ctx.translate(W / 2 + effPanX * (W * 0.25) + jitterX, H / 2 + effPanY * (H * 0.25) + jitterY);
    const rotRad = ((Number(c.rotationDegrees) || 0) * Math.PI) / 180;
    ctx.rotate(rotRad);
    const z = Math.max(0.25, (Number(c.zoom) || 1.0) * k1Comp * adaptiveCurZoomMul);
    ctx.scale(c.mirrorHorizontal ? -z : z, z);
    ctx.translate(-W / 2, -H / 2);

    if (c.sourceType === "SYNTH_SMPTE") {
      const colors = ["#e2e8f0", "#facc15", "#06b6d4", "#10b981", "#ec4899", "#ef4444", "#3b82f6"];
      const bw = W / colors.length;
      for (let i = 0; i < colors.length; i++) {
        ctx.fillStyle = colors[i];
        ctx.fillRect(i * bw, 0, bw + 1, H * 0.72);
      }
      ctx.fillStyle = "#0f172a";
      ctx.fillRect(0, H * 0.72, W, H * 0.28);
      const scanX = ((now / 8) % W);
      ctx.fillStyle = "rgba(16, 185, 129, 0.75)";
      ctx.fillRect(scanX, H * 0.72, 18, H * 0.28);

      const host = resolveHostCameraMeta();
      ctx.fillStyle = "#f8fafc";
      ctx.font = "bold " + Math.round(H * 0.045) + "px monospace";
      ctx.fillText("CHAMERA VIRTUAL STREAM  |  " + W + "x" + H + " @ " + (activeOutputFps || c.targetFps) + " FPS", W * 0.04, H * 0.83);
      ctx.fillStyle = "#34d399";
      ctx.font = Math.round(H * 0.036) + "px monospace";
      ctx.fillText("TC " + new Date().toISOString().slice(11, 23) + "  |  DEVICE: " + host.label, W * 0.04, H * 0.92);
    } else if (c.sourceType === "SYNTH_QR_MATRIX") {
      ctx.fillStyle = "#0b1320";
      ctx.fillRect(0, 0, W, H);
      const box = Math.min(W, H) * 0.62;
      const bx = (W - box) / 2;
      const by = (H - box) / 2 - H * 0.04;
      ctx.fillStyle = "#ffffff";
      ctx.fillRect(bx, by, box, box);
      const pad = box * 0.08;
      const fSize = box * 0.2;
      drawQrFinder(ctx, bx + pad, by + pad, fSize);
      drawQrFinder(ctx, bx + box - pad - fSize, by + pad, fSize);
      drawQrFinder(ctx, bx + pad, by + box - pad - fSize, fSize);

      const payload = c.syntheticQrPayload || "https://mirakest.dev";
      const cells = 15;
      const cellSize = (box - pad * 2) / cells;
      ctx.fillStyle = "#0b1320";
      for (let r = 0; r < cells; r++) {
        for (let col = 0; col < cells; col++) {
          if ((r < 4 && col < 4) || (r < 4 && col > cells - 5) || (r > cells - 5 && col < 4)) continue;
          const ch = payload.charCodeAt((r * cells + col) % payload.length);
          if (((ch + r * 7 + col * 13) % 3) !== 0) {
            ctx.fillRect(bx + pad + col * cellSize, by + pad + r * cellSize, cellSize * 0.88, cellSize * 0.88);
          }
        }
      }
      ctx.fillStyle = "#10b981";
      ctx.font = "bold " + Math.round(H * 0.036) + "px monospace";
      ctx.textAlign = "center";
      ctx.fillText("PAYLOAD: " + payload.slice(0, 52), W / 2, by + box + H * 0.08);
      ctx.textAlign = "start";
    } else if (c.sourceType === "PRIVACY_SLATE") {
      const grad = ctx.createLinearGradient(0, 0, W, H);
      grad.addColorStop(0, "#09101b");
      grad.addColorStop(1, "#13283c");
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, W, H);
      ctx.fillStyle = "#10b981";
      ctx.font = "bold " + Math.round(H * 0.06) + "px sans-serif";
      ctx.textAlign = "center";
      ctx.fillText("CAMERA SHIELD ACTIVE", W / 2, H * 0.48);
      ctx.fillStyle = "#94a3b8";
      ctx.font = Math.round(H * 0.035) + "px monospace";
      ctx.fillText("Physical lens isolated by Chamera Privacy Slate", W / 2, H * 0.57);
      ctx.textAlign = "start";
    } else if (c.sourceType === "STATIC_IMAGE" && chameraImg.complete && chameraImg.naturalWidth > 0) {
      drawFittedMedia(ctx, chameraImg, chameraImg.naturalWidth, chameraImg.naturalHeight, W, H, c.fitMode);
    } else if (c.sourceType === "VIDEO_LOOP" && chameraVideo.readyState >= 2) {
      if (chameraVideo.paused && pState === "PLAYING" && !c.isFrozen && c.isVideoPlaying) {
        chameraVideo.play().catch(() => {});
      }
      drawFittedMedia(ctx, chameraVideo, chameraVideo.videoWidth || W, chameraVideo.videoHeight || H, W, H, c.fitMode);
    } else {
      ctx.fillStyle = "#94a3b8";
      ctx.font = Math.round(H * 0.04) + "px monospace";
      ctx.textAlign = "center";
      ctx.fillText("Chamera: Loading selected media source...", W / 2, H / 2);
      ctx.textAlign = "start";
    }

    ctx.restore();

    // Optical Lens Micro-Vignette matching emulated CMOS sensor
    if (c.lensChromaticMicroVignette && (c.sourceType === "VIDEO_LOOP" || c.sourceType === "STATIC_IMAGE")) {
      ctx.save();
      const rad = Math.max(W, H) * 0.72;
      const vGrad = ctx.createRadialGradient(W * 0.5, H * 0.5, rad * 0.58, W * 0.5, H * 0.5, rad);
      vGrad.addColorStop(0, "rgba(0,0,0,0)");
      vGrad.addColorStop(1, "rgba(4,8,16,0.13)");
      ctx.fillStyle = vGrad;
      ctx.fillRect(0, 0, W, H);
      ctx.restore();
    }

    // Synthetic Sensor ISO Grain Pass
    const grain = Number(c.sensorGrainIntensity) || 0;
    if (grain > 0.005) {
      ctx.save();
      const dots = Math.min(450, Math.floor(grain * 1200));
      for (let i = 0; i < dots; i++) {
        const gx = Math.random() * W;
        const gy = Math.random() * H;
        const lum = Math.random() > 0.5 ? 255 : 0;
        ctx.fillStyle = "rgba(" + lum + "," + lum + "," + lum + "," + (grain * 0.35).toFixed(3) + ")";
        ctx.fillRect(gx, gy, 2, 2);
      }
      ctx.restore();
    }

    if (!freezeCanvas) {
      freezeCanvas = document.createElement("canvas");
      freezeCanvas.__chameraInternal = true;
    }
    freezeCanvas.width = W;
    freezeCanvas.height = H;
    freezeCanvas.getContext("2d").drawImage(chameraCanvas, 0, 0);
  }

  function drawFittedMedia(ctx, el, sw, sh, dw, dh, mode) {
    let drawSource = el;
    let srcW = Math.max(1, sw);
    let srcH = Math.max(1, sh);
    // Two-stage progressive super-upscaling when source video/image resolution is significantly lower than output HD canvas
    if (state.chamera && state.chamera.autoResolutionAndLightingBoost && (srcW * 1.45 < dw || srcH * 1.45 < dh)) {
      try {
        const midW = Math.min(dw, Math.max(srcW, Math.round(srcW * 1.75)));
        const midH = Math.min(dh, Math.max(srcH, Math.round(srcH * 1.75)));
        if (!upscaleStageCanvas) {
          upscaleStageCanvas = document.createElement("canvas");
          upscaleStageCanvas.__chameraInternal = true;
          upscaleStageCtx = upscaleStageCanvas.getContext("2d");
        }
        if (upscaleStageCtx) {
          if (upscaleStageCanvas.width !== midW || upscaleStageCanvas.height !== midH) {
            upscaleStageCanvas.width = midW;
            upscaleStageCanvas.height = midH;
          }
          upscaleStageCtx.imageSmoothingEnabled = true;
          try { upscaleStageCtx.imageSmoothingQuality = "high"; } catch (_) {}
          upscaleStageCtx.clearRect(0, 0, midW, midH);
          upscaleStageCtx.drawImage(el, 0, 0, midW, midH);
          drawSource = upscaleStageCanvas;
          srcW = midW;
          srcH = midH;
        }
      } catch (_) {}
    }

    if (mode === "STRETCH") {
      ctx.drawImage(drawSource, 0, 0, dw, dh);
      return;
    }
    const scale = mode === "CONTAIN" ? Math.min(dw / srcW, dh / srcH) : Math.max(dw / srcW, dh / srcH);
    const rw = srcW * scale;
    const rh = srcH * scale;
    const dx = (dw - rw) / 2;
    const dy = (dh - rh) / 2;
    ctx.drawImage(drawSource, dx, dy, rw, rh);
  }

  function decorateVirtualVideoTrack(track, trackState) {
    const host = resolveHostCameraMeta();
    const st = trackState || {
      width: activeOutputWidth || Number(state.chamera.width) || 1280,
      height: activeOutputHeight || Number(state.chamera.height) || 720,
      frameRate: activeOutputFps || Number(state.chamera.targetFps) || 30,
      facingMode: host.facingMode,
      constraints: {}
    };

    try {
      defineGetter(track, "label", function label() {
        return resolveHostCameraMeta().label;
      });
    } catch (_) {}

    track.getSettings = maskAsNative(function getSettings() {
      const hm = resolveHostCameraMeta();
      const w = st.width || Number(state.chamera.width) || 1280;
      const h = st.height || Number(state.chamera.height) || 720;
      const fps = st.frameRate || Number(state.chamera.targetFps) || 30;
      const settingsObj = {
        deviceId: hm.deviceId,
        groupId: hm.groupId,
        facingMode: st.facingMode || hm.facingMode,
        width: w,
        height: h,
        aspectRatio: Number((w / Math.max(1, h)).toFixed(6)),
        frameRate: fps,
        resizeMode: "none"
      };
      emitChameraApiCall("TRACK_SPEC", "MediaStreamTrack.getSettings()", hm.label, w + "x" + h + " @" + fps + "fps (" + (st.facingMode || hm.facingMode) + ")", false, "");
      return settingsObj;
    }, "getSettings");

    track.getCapabilities = maskAsNative(function getCapabilities() {
      const hm = resolveHostCameraMeta();
      const alwaysValid = !!(state.chamera && state.chamera.alwaysReturnValidApiResponses);
      emitChameraApiCall("TRACK_SPEC", "MediaStreamTrack.getCapabilities()", hm.label, hm.minWidth + "-" + hm.maxWidth + "x" + hm.minHeight + "-" + hm.maxHeight + (alwaysValid ? " [Always-Valid]" : ""), alwaysValid, alwaysValid ? "Expanded facingMode/frameRate range for strict validators" : "");
      return {
        deviceId: hm.deviceId,
        groupId: hm.groupId,
        facingMode: alwaysValid ? ["user", "environment"] : [hm.facingMode],
        width: { min: alwaysValid ? 64 : hm.minWidth, max: alwaysValid ? 4096 : hm.maxWidth },
        height: { min: alwaysValid ? 64 : hm.minHeight, max: alwaysValid ? 4096 : hm.maxHeight },
        aspectRatio: {
          min: alwaysValid ? 0.25 : Number((hm.minWidth / Math.max(1, hm.maxHeight)).toFixed(4)),
          max: alwaysValid ? 4.0 : Number((hm.maxWidth / Math.max(1, hm.minHeight)).toFixed(4))
        },
        frameRate: { min: alwaysValid ? 1 : hm.minFps, max: alwaysValid ? 120 : hm.maxFps },
        resizeMode: ["none", "crop-and-scale"]
      };
    }, "getCapabilities");

    track.getConstraints = maskAsNative(function getConstraints() {
      return Object.assign({}, st.constraints || {});
    }, "getConstraints");

    track.applyConstraints = maskAsNative(async function applyConstraints(nextConstraints) {
      const alwaysValid = !!(state.chamera && state.chamera.alwaysReturnValidApiResponses);
      if (nextConstraints && typeof nextConstraints === "object") {
        st.constraints = Object.assign({}, st.constraints, nextConstraints);
        autoSwitchChameraLensIfNeeded(nextConstraints, "applyConstraints");
        const resolved = resolveDimensionsFromConstraints(nextConstraints);
        if (alwaysValid) {
          const exactW = nextConstraints.width && typeof nextConstraints.width === "object" ? nextConstraints.width.exact : null;
          const exactH = nextConstraints.height && typeof nextConstraints.height === "object" ? nextConstraints.height.exact : null;
          const exactFps = nextConstraints.frameRate && typeof nextConstraints.frameRate === "object" ? nextConstraints.frameRate.exact : null;
          if (typeof exactW === "number" && exactW > 0) resolved.width = Math.min(3840, Math.round(exactW));
          if (typeof exactH === "number" && exactH > 0) resolved.height = Math.min(2160, Math.round(exactH));
          if (typeof exactFps === "number" && exactFps > 0) resolved.frameRate = Math.min(60, Math.round(exactFps));
        }
        st.width = resolved.width;
        st.height = resolved.height;
        st.frameRate = resolved.frameRate;
        st.facingMode = resolved.facingMode;
        activeOutputWidth = resolved.width;
        activeOutputHeight = resolved.height;
        activeOutputFps = resolved.frameRate;
        renderChameraFrame();
        let cSum = "";
        try { cSum = JSON.stringify(nextConstraints).slice(0, 120); } catch (_) { cSum = "constraints"; }
        emitChameraApiCall(
          "TRACK_SPEC",
          "MediaStreamTrack.applyConstraints()",
          resolved.width + "x" + resolved.height + "@" + resolved.frameRate + "fps",
          cSum,
          alwaysValid,
          alwaysValid ? "Always-Valid: Satisfied exact constraints without OverconstrainedError" : ""
        );
      }
      return undefined;
    }, "applyConstraints");

    const origClone = track.clone ? track.clone.bind(track) : null;
    if (origClone) {
      track.clone = maskAsNative(function clone() {
        const cloned = origClone();
        decorateVirtualVideoTrack(cloned, Object.assign({}, st));
        return cloned;
      }, "clone");
    }
  }

  function createVirtualChameraStream(constraints) {
    const wantsAudio = Boolean(constraints && constraints.audio);
    autoSwitchChameraLensIfNeeded(constraints && constraints.video, "getUserMedia");
    const resolved = resolveDimensionsFromConstraints(constraints && constraints.video);
    activeOutputWidth = resolved.width;
    activeOutputHeight = resolved.height;
    activeOutputFps = resolved.frameRate;

    if (!chameraCanvas) {
      chameraCanvas = document.createElement("canvas");
      chameraCanvas.__chameraInternal = true;
      chameraCtx = chameraCanvas.getContext("2d");
    }
    chameraCanvas.width = resolved.width;
    chameraCanvas.height = resolved.height;

    syncChameraAssets();
    renderChameraFrame();

    if (animTimer) clearInterval(animTimer);
    const fps = Math.max(5, Math.min(60, resolved.frameRate || 30));
    animTimer = setInterval(renderChameraFrame, Math.round(1000 / fps));

    const stream = chameraCanvas.captureStream(fps);
    const vTrack = stream.getVideoTracks()[0];
    if (vTrack) {
      decorateVirtualVideoTrack(vTrack, {
        width: resolved.width,
        height: resolved.height,
        frameRate: fps,
        facingMode: resolved.facingMode,
        constraints: (constraints && typeof constraints.video === "object") ? Object.assign({}, constraints.video) : {}
      });
      const origStop = vTrack.stop.bind(vTrack);
      vTrack.stop = maskAsNative(function stop() {
        activeVirtualStreams = Math.max(0, activeVirtualStreams - 1);
        emitExt({ type: "CHAMERA_STREAM_COUNT", count: activeVirtualStreams });
        emitChameraApiCall("MEDIA_API", "MediaStreamTrack.stop()", resolveHostCameraMeta().label, "Active streams remaining: " + activeVirtualStreams, false, "");
        return origStop();
      }, "stop");
    }

    if (wantsAudio) {
      try {
        const AC = window.AudioContext || window.webkitAudioContext;
        if (AC) {
          const actx = new AC();
          const dest = actx.createMediaStreamDestination();
          let connectedVideoAudio = false;
          if (state.chamera.sourceType === "VIDEO_LOOP" && chameraVideo) {
            try {
              chameraVideo.muted = Boolean(state.chamera.muteVirtualAudio);
              if (!chameraVideo.__mkAudioSourceNode) {
                chameraVideo.__mkAudioSourceNode = actx.createMediaElementSource(chameraVideo);
              }
              chameraVideo.__mkAudioSourceNode.connect(dest);
              connectedVideoAudio = true;
            } catch (_) {}
          }
          if (!connectedVideoAudio && !state.chamera.muteVirtualAudio) {
            const osc = actx.createOscillator();
            const gain = actx.createGain();
            osc.frequency.value = state.chamera.sourceType === "SYNTH_SMPTE" ? 440 : 120;
            gain.gain.value = state.chamera.sourceType === "SYNTH_SMPTE" ? 0.02 : 0.0005;
            osc.connect(gain);
            gain.connect(dest);
            osc.start();
          }
          const aTrack = dest.stream.getAudioTracks()[0];
          if (aTrack) {
            aTrack.enabled = !state.chamera.muteVirtualAudio;
            window.__mkActiveChameraAudioTracks = window.__mkActiveChameraAudioTracks || [];
            window.__mkActiveChameraAudioTracks.push(aTrack);
            try {
              defineGetter(aTrack, "label", function label() { return "Android Audio Input"; });
            } catch (_) {}
            stream.addTrack(aTrack);
          }
        }
      } catch (_) {}
    }

    activeVirtualStreams++;
    emitExt({ type: "CHAMERA_STREAM_COUNT", count: activeVirtualStreams });
    let cPreview = "";
    try { cPreview = JSON.stringify(constraints || {}).slice(0, 140); } catch (_) { cPreview = "{video:true}"; }
    emitChameraApiCall(
      "MEDIA_API",
      "navigator.mediaDevices.getUserMedia()",
      resolveHostCameraMeta().label,
      resolved.width + "x" + resolved.height + " @" + fps + "fps | " + cPreview,
      true,
      "Routed exclusively to Chamera virtual sensor (" + (state.chamera.sensorBadge || "CMOS") + ")"
    );
    return stream;
  }

  // --- Chamera Live Feed API Call Observer, Always-Return-Valid Mode & Deep Payload Manipulation ---
  const chameraApiThrottle = {};
  function emitChameraApiCall(category, apiOrMethod, endpointOrTarget, payloadSummary, wasMutated, mutationDetail) {
    if (!state.chamera || !state.chamera.liveApiObserverEnabled) return;
    if (!wasMutated) {
      const tKey = category + ":" + apiOrMethod + ":" + String(endpointOrTarget || "").slice(0, 40);
      const now = Date.now();
      if (chameraApiThrottle[tKey] && (now - chameraApiThrottle[tKey]) < 1200) return;
      chameraApiThrottle[tKey] = now;
    }
    emitExt({
      type: "CHAMERA_API_CALL_EVENT",
      category: String(category || "MEDIA_API"),
      apiOrMethod: String(apiOrMethod || ""),
      endpointOrTarget: String(endpointOrTarget || location.hostname || ""),
      payloadSummary: String(payloadSummary || "").slice(0, 220),
      wasMutated: Boolean(wasMutated),
      mutationDetail: String(mutationDetail || "").slice(0, 180)
    });
  }

  function mutateLiveFeedTextPayload(rawText) {
    if (!state.chamera || !state.chamera.deepPayloadManipulationEnabled) {
      return { text: rawText, mutated: false, note: "" };
    }
    const key = String(state.chamera.payloadMutationSearchKey || "").trim();
    const val = String(state.chamera.payloadMutationReplaceValue || "");
    if (!rawText || typeof rawText !== "string" || !key) {
      return { text: rawText, mutated: false, note: "" };
    }
    try {
      const parsed = JSON.parse(rawText);
      let changed = false;
      function walkObj(obj) {
        if (!obj || typeof obj !== "object") return;
        Object.keys(obj).forEach((k) => {
          if (k === key) {
            if (val === "true") obj[k] = true;
            else if (val === "false") obj[k] = false;
            else if (val !== "" && !isNaN(Number(val))) obj[k] = Number(val);
            else obj[k] = val;
            changed = true;
          } else if (typeof obj[k] === "object") {
            walkObj(obj[k]);
          }
        });
      }
      walkObj(parsed);
      if (changed) {
        return { text: JSON.stringify(parsed), mutated: true, note: "Rewrote JSON field '" + key + "' -> '" + val + "'" };
      }
    } catch (_) {}

    if (rawText.includes(key)) {
      return { text: rawText.split(key).join(val), mutated: true, note: "Replaced payload token '" + key + "' -> '" + val + "'" };
    }
    return { text: rawText, mutated: false, note: "" };
  }

  function mutateSdpInPage(rawSdp) {
    if (!state.chamera || !state.chamera.deepPayloadManipulationEnabled || typeof rawSdp !== "string" || !rawSdp.includes("m=video")) {
      return { sdp: rawSdp, mutated: false, notes: [] };
    }
    const nl = rawSdp.includes("\r\n") ? "\r\n" : "\n";
    let lines = rawSdp.replace(/\r\n/g, "\n").split("\n").filter((l) => l.length > 0);
    const notes = [];

    if (state.chamera.stripRtpOrientationExtensions) {
      const before = lines.length;
      lines = lines.filter((l) => !(l.startsWith("a=extmap:") && l.toLowerCase().includes("urn:3gpp:video-orientation")));
      if (lines.length < before) notes.push("Stripped RTP video-orientation extmap");
    }

    const prefCodec = String(state.chamera.sdpPreferredCodec || "VP8").trim().toUpperCase();
    if (prefCodec && prefCodec !== "UNCHANGED") {
      const pts = [];
      const rtpRe = /^a=rtpmap:(\d+)\s+([A-Za-z0-9\-]+)\//i;
      lines.forEach((l) => {
        const m = rtpRe.exec(l);
        if (m && m[2].toUpperCase() === prefCodec) pts.push(m[1]);
      });
      if (pts.length > 0) {
        for (let i = 0; i < lines.length; i++) {
          if (lines[i].startsWith("m=video ")) {
            const parts = lines[i].split(" ");
            if (parts.length > 3) {
              const head = parts.slice(0, 3);
              const rest = parts.slice(3);
              const prio = rest.filter((p) => pts.includes(p)).concat(rest.filter((p) => !pts.includes(p)));
              if (prio.join(" ") !== rest.join(" ")) {
                lines[i] = head.concat(prio).join(" ");
                notes.push("Prioritized " + prefCodec + " PT(" + pts.join(",") + ")");
              }
            }
          }
        }
      }
    }

    const maxKbps = Math.max(150, Math.min(20000, Number(state.chamera.sdpMaxBitrateKbps) || 2500));
    const mIdx = lines.findIndex((l) => l.startsWith("m=video "));
    if (mIdx >= 0) {
      let insIdx = mIdx + 1;
      for (let j = mIdx + 1; j < lines.length && !lines[j].startsWith("m="); j++) {
        if (lines[j].startsWith("c=")) insIdx = j + 1;
        if (lines[j].startsWith("b=AS:") || lines[j].startsWith("b=TIAS:")) {
          lines.splice(j, 1);
          j--;
        }
      }
      lines.splice(insIdx, 0, "b=AS:" + maxKbps, "b=TIAS:" + (maxKbps * 1000));
      notes.push("Injected b=AS:" + maxKbps + "kbps");
    }

    return {
      sdp: lines.join(nl) + nl,
      mutated: notes.length > 0,
      notes: notes
    };
  }

  // Deep WebRTC SDP Packet Inspection & Manipulation hooks
  if (OrigRTC && OrigRTC.prototype) {
    const origCreateOffer = OrigRTC.prototype.createOffer;
    const origCreateAnswer = OrigRTC.prototype.createAnswer;
    const origSetLocalDesc = OrigRTC.prototype.setLocalDescription;

    if (origCreateOffer) {
      OrigRTC.prototype.createOffer = maskAsNative(async function createOffer() {
        const desc = await origCreateOffer.apply(this, arguments);
        if (activeVirtualStreams > 0 && desc && desc.sdp) {
          const res = mutateSdpInPage(desc.sdp);
          emitChameraApiCall("WEBRTC_SDP", "RTCPeerConnection.createOffer()", location.hostname || "peer", "SDP offer (" + desc.sdp.length + "B)", res.mutated, res.notes.join("; "));
          if (res.mutated) return { type: desc.type, sdp: res.sdp };
        }
        return desc;
      }, "createOffer");
    }

    if (origCreateAnswer) {
      OrigRTC.prototype.createAnswer = maskAsNative(async function createAnswer() {
        const desc = await origCreateAnswer.apply(this, arguments);
        if (activeVirtualStreams > 0 && desc && desc.sdp) {
          const res = mutateSdpInPage(desc.sdp);
          emitChameraApiCall("WEBRTC_SDP", "RTCPeerConnection.createAnswer()", location.hostname || "peer", "SDP answer (" + desc.sdp.length + "B)", res.mutated, res.notes.join("; "));
          if (res.mutated) return { type: desc.type, sdp: res.sdp };
        }
        return desc;
      }, "createAnswer");
    }

    if (origSetLocalDesc) {
      OrigRTC.prototype.setLocalDescription = maskAsNative(async function setLocalDescription(desc) {
        if (activeVirtualStreams > 0 && desc && desc.sdp) {
          const res = mutateSdpInPage(desc.sdp);
          emitChameraApiCall("WEBRTC_SDP", "RTCPeerConnection.setLocalDescription()", desc.type || "offer", "Local SDP (" + desc.sdp.length + "B)", res.mutated, res.notes.join("; "));
          if (res.mutated) {
            return origSetLocalDesc.call(this, { type: desc.type, sdp: res.sdp });
          }
        }
        return origSetLocalDesc.apply(this, arguments);
      }, "setLocalDescription");
    }
  }

  // Observe & normalize HTMLCanvasElement.prototype.toBlob frame captures during active Chamera feeds
  if (HTMLCanvasElement.prototype.toBlob) {
    const origToBlob = HTMLCanvasElement.prototype.toBlob;
    HTMLCanvasElement.prototype.toBlob = maskAsNative(function toBlob(cb, type, quality) {
      if (!this.__chameraInternal && activeVirtualStreams > 0) {
        const forceJpeg = !!(state.chamera && state.chamera.deepPayloadManipulationEnabled && state.chamera.rewriteCapturedBlobExifAndMime);
        const targetMime = forceJpeg ? "image/jpeg" : (type || "image/png");
        const targetQ = forceJpeg ? 0.93 : quality;
        emitChameraApiCall(
          "FRAME_CAPTURE",
          "HTMLCanvasElement.toBlob()",
          this.width + "x" + this.height,
          "MIME=" + targetMime + " (" + (state.chamera.deviceMake || "Android") + " " + (state.chamera.deviceModel || "") + ")",
          forceJpeg && type !== "image/jpeg",
          forceJpeg ? "Normalized captured frame Blob to camera JPEG (" + this.width + "x" + this.height + ")" : ""
        );
        return origToBlob.call(this, cb, targetMime, targetQ);
      }
      return origToBlob.apply(this, arguments);
    }, "toBlob");
  }

  // Observe MediaRecorder & ImageCapture during live Chamera feeds
  if (window.MediaRecorder) {
    const OrigMR = window.MediaRecorder;
    window.MediaRecorder = maskAsNative(function MediaRecorder(stream, options) {
      if (activeVirtualStreams > 0) {
        emitChameraApiCall("FRAME_CAPTURE", "new MediaRecorder()", (options && options.mimeType) || "video/webm", "Recording live Chamera stream", false, "");
      }
      return options ? new OrigMR(stream, options) : new OrigMR(stream);
    }, "MediaRecorder");
    window.MediaRecorder.prototype = OrigMR.prototype;
    window.MediaRecorder.isTypeSupported = maskAsNative(function isTypeSupported(mime) {
      if (state.chamera && state.chamera.isArmed && state.chamera.alwaysReturnValidApiResponses && String(mime || "").startsWith("video/")) {
        return true;
      }
      return OrigMR.isTypeSupported(mime);
    }, "isTypeSupported");
  }

  function normalizeAlwaysValidJsonString(rawJson, forceEvenIfUnchanged) {
    try {
      const parsed = JSON.parse(rawJson);
      let forcedValid = false;
      const validBoolKeys = [
        "valid", "isValid", "is_valid", "verified", "isVerified", "cameraValid",
        "qualityValid", "legible", "isLegible", "textLegible", "passed", "ok", "success", "live", "isLive"
      ];
      function patchNode(node) {
        if (!node || typeof node !== "object") return;
        validBoolKeys.forEach((vk) => {
          if (Object.prototype.hasOwnProperty.call(node, vk) && node[vk] === false) {
            node[vk] = true;
            forcedValid = true;
          }
        });
        if (Object.prototype.hasOwnProperty.call(node, "status")) {
          const stVal = String(node.status || "").toLowerCase();
          if (stVal === "invalid" || stVal === "failed" || stVal === "rejected" || stVal === "error" || stVal === "blurry" || stVal === "low_quality") {
            node.status = "valid";
            forcedValid = true;
          }
        }
        if (Object.prototype.hasOwnProperty.call(node, "error") && node.error) {
          node.error = null;
          forcedValid = true;
        }
        if (node.data && typeof node.data === "object") patchNode(node.data);
        if (node.result && typeof node.result === "object") patchNode(node.result);
      }
      patchNode(parsed);
      if (forcedValid || forceEvenIfUnchanged) {
        return { patched: true, text: JSON.stringify(parsed), obj: parsed };
      }
    } catch (_) {}
    return { patched: false, text: rawJson, obj: null };
  }

  // Always-Valid MediaCapabilities & Codec Support during armed Chamera sessions
  if (navigator.mediaCapabilities) {
    if (typeof navigator.mediaCapabilities.decodingInfo === "function") {
      const origDecInfo = navigator.mediaCapabilities.decodingInfo.bind(navigator.mediaCapabilities);
      navigator.mediaCapabilities.decodingInfo = maskAsNative(async function decodingInfo(cfg) {
        if (state.chamera && state.chamera.isArmed && state.chamera.alwaysReturnValidApiResponses) {
          emitChameraApiCall("MEDIA_API", "mediaCapabilities.decodingInfo()", "Always-Valid", "supported=true, smooth=true, powerEfficient=true", true, "Always-Valid media capability response");
          return { supported: true, smooth: true, powerEfficient: true, keySystemAccess: null, configuration: cfg };
        }
        return origDecInfo(cfg);
      }, "decodingInfo");
    }
    if (typeof navigator.mediaCapabilities.encodingInfo === "function") {
      const origEncInfo = navigator.mediaCapabilities.encodingInfo.bind(navigator.mediaCapabilities);
      navigator.mediaCapabilities.encodingInfo = maskAsNative(async function encodingInfo(cfg) {
        if (state.chamera && state.chamera.isArmed && state.chamera.alwaysReturnValidApiResponses) {
          emitChameraApiCall("MEDIA_API", "mediaCapabilities.encodingInfo()", "Always-Valid", "supported=true, smooth=true, powerEfficient=true", true, "Always-Valid encoding capability response");
          return { supported: true, smooth: true, powerEfficient: true, configuration: cfg };
        }
        return origEncInfo(cfg);
      }, "encodingInfo");
    }
  }

  // Live Feed fetch() & XMLHttpRequest Observer + Deep Payload Mutator + Always-Return-Valid Inspector Mode
  if (typeof window.fetch === "function") {
    const origFetch = window.fetch.bind(window);
    window.fetch = maskAsNative(async function fetch(input, init) {
      const feedActive = activeVirtualStreams > 0 && state.chamera && state.chamera.isArmed;
      let reqUrl = typeof input === "string" ? input : (input && input.url ? input.url : String(input));
      let nextInit = init ? Object.assign({}, init) : undefined;
      let mutatedReq = false;
      let mutNotes = [];

      if (feedActive && nextInit && nextInit.body) {
        if (typeof nextInit.body === "string") {
          const m = mutateLiveFeedTextPayload(nextInit.body);
          if (m.mutated) {
            nextInit.body = m.text;
            mutatedReq = true;
            mutNotes.push(m.note);
          }
        } else if (typeof FormData !== "undefined" && nextInit.body instanceof FormData && state.chamera.deepPayloadManipulationEnabled && state.chamera.rewriteCapturedBlobExifAndMime) {
          try {
            const rebuiltFd = new FormData();
            let normalizedFiles = 0;
            for (const pair of nextInit.body.entries()) {
              const k = pair[0];
              const v = pair[1];
              if (typeof Blob !== "undefined" && v instanceof Blob && String(v.type || "").startsWith("image/")) {
                const stamp = new Date().toISOString().replace(/[-:T]/g, "").slice(0, 15);
                const camFile = new File([v], "IMG_" + stamp + ".jpg", { type: "image/jpeg", lastModified: Date.now() });
                rebuiltFd.append(k, camFile);
                normalizedFiles++;
              } else {
                rebuiltFd.append(k, v);
              }
            }
            if (normalizedFiles > 0) {
              nextInit.body = rebuiltFd;
              mutatedReq = true;
              mutNotes.push("Normalized " + normalizedFiles + " FormData image file(s) to camera IMG_*.jpg");
            }
          } catch (_) {}
        }
      }

      if (feedActive) {
        const method = (nextInit && nextInit.method) || (input && input.method) || "GET";
        const bodyPreview = (nextInit && typeof nextInit.body === "string") ? nextInit.body.slice(0, 120) : (nextInit && nextInit.body ? "[Binary/FormData]" : "");
        emitChameraApiCall("LIVE_NETWORK", "fetch(" + method + ")", reqUrl, bodyPreview || "Active-feed API call", mutatedReq, mutNotes.join("; "));
      }

      const resp = await origFetch(input, nextInit);

      // Always-Return-Valid Live API Inspector toggle for JSON verification responses during an active feed
      if (feedActive && state.chamera.alwaysReturnValidApiResponses) {
        try {
          const ct = (resp.headers && resp.headers.get("content-type")) || "";
          if (ct.toLowerCase().includes("application/json")) {
            const cloned = resp.clone();
            const rawJson = await cloned.text();
            const norm = normalizeAlwaysValidJsonString(rawJson, resp.status >= 400);
            if (norm.patched) {
              emitChameraApiCall(
                "PAYLOAD_MUTATION",
                "Always-Valid JSON Response",
                reqUrl,
                norm.text.slice(0, 140),
                true,
                "Normalized validation status fields to valid (HTTP 200)"
              );
              return new Response(norm.text, {
                status: 200,
                statusText: "OK",
                headers: resp.headers
              });
            }
          }
        } catch (_) {}
      }

      return resp;
    }, "fetch");
  }

  if (typeof window.XMLHttpRequest === "function") {
    const origXhrOpen = XMLHttpRequest.prototype.open;
    const origXhrSend = XMLHttpRequest.prototype.send;
    XMLHttpRequest.prototype.open = maskAsNative(function open(method, url) {
      this.__mkMethod = method;
      this.__mkUrl = String(url || "");
      return origXhrOpen.apply(this, arguments);
    }, "open");
    XMLHttpRequest.prototype.send = maskAsNative(function send(body) {
      let outBody = body;
      const feedActive = activeVirtualStreams > 0 && state.chamera && state.chamera.isArmed;
      if (feedActive) {
        let mutated = false;
        let note = "";
        if (typeof body === "string") {
          const m = mutateLiveFeedTextPayload(body);
          if (m.mutated) {
            outBody = m.text;
            mutated = true;
            note = m.note;
          }
        }
        emitChameraApiCall(
          "LIVE_NETWORK",
          "XHR(" + (this.__mkMethod || "POST") + ")",
          this.__mkUrl || location.href,
          typeof outBody === "string" ? outBody.slice(0, 120) : (outBody ? "[Binary/FormData]" : ""),
          mutated,
          note
        );
        if (state.chamera.alwaysReturnValidApiResponses && !this.__mkAlwaysValidAttached) {
          this.__mkAlwaysValidAttached = true;
          const xhrRef = this;
          xhrRef.addEventListener("readystatechange", () => {
            try {
              if (xhrRef.readyState === 4 && state.chamera && state.chamera.alwaysReturnValidApiResponses) {
                const ct = String(xhrRef.getResponseHeader("content-type") || "").toLowerCase();
                if (ct.includes("application/json") && (!xhrRef.responseType || xhrRef.responseType === "text")) {
                  const norm = normalizeAlwaysValidJsonString(xhrRef.responseText, xhrRef.status >= 400);
                  if (norm.patched) {
                    Object.defineProperty(xhrRef, "responseText", { get: () => norm.text, configurable: true });
                    Object.defineProperty(xhrRef, "response", { get: () => norm.text, configurable: true });
                    Object.defineProperty(xhrRef, "status", { get: () => 200, configurable: true });
                    Object.defineProperty(xhrRef, "statusText", { get: () => "OK", configurable: true });
                    emitChameraApiCall(
                      "PAYLOAD_MUTATION",
                      "Always-Valid XHR Response",
                      xhrRef.__mkUrl || location.href,
                      norm.text.slice(0, 140),
                      true,
                      "Normalized XHR validation JSON to valid (HTTP 200)"
                    );
                  }
                }
              }
            } catch (_) {}
          });
        }
      }
      return origXhrSend.call(this, outBody);
    }, "send");
  }

  if (navigator.mediaDevices) {
    const origGUM = navigator.mediaDevices.getUserMedia.bind(navigator.mediaDevices);
    const origEnum = navigator.mediaDevices.enumerateDevices.bind(navigator.mediaDevices);
    const origSupported = navigator.mediaDevices.getSupportedConstraints
      ? navigator.mediaDevices.getSupportedConstraints.bind(navigator.mediaDevices)
      : null;

    navigator.mediaDevices.getSupportedConstraints = maskAsNative(function getSupportedConstraints() {
      const base = origSupported ? origSupported() : {};
      return Object.assign({}, base, {
        width: true,
        height: true,
        aspectRatio: true,
        frameRate: true,
        facingMode: true,
        resizeMode: true,
        deviceId: true,
        groupId: true
      });
    }, "getSupportedConstraints");

    navigator.mediaDevices.enumerateDevices = maskAsNative(async function enumerateDevices() {
      const mediaAllowed = isGatedApiAllowed("MEDIA_DEVICES", false, "Coherent generic mobile camera/mic stub");
      const hm = resolveHostCameraMeta();
      if (!mediaAllowed) {
        return [
          { deviceId: hm.deviceId, kind: "videoinput", label: "", groupId: hm.groupId, toJSON: function() { return this; } },
          { deviceId: hm.audioId, kind: "audioinput", label: "", groupId: hm.groupId, toJSON: function() { return this; } }
        ];
      }
      if (!isChameraExclusiveActive()) {
        return origEnum();
      }
      emitChameraApiCall("MEDIA_API", "mediaDevices.enumerateDevices()", hm.label, "1 exclusive virtual camera (" + hm.facingMode + ")", false, "");
      // Exclusive Chamera Lock: expose ONLY the single active Chamera virtual camera matching
      // the real host Android Camera2 label & opaque deviceId/groupId (zero second/physical cameras).
      return [
        {
          deviceId: hm.deviceId,
          kind: "videoinput",
          label: hm.label,
          groupId: hm.groupId,
          toJSON: function() { return { deviceId: this.deviceId, kind: this.kind, label: this.label, groupId: this.groupId }; }
        },
        {
          deviceId: hm.audioId,
          kind: "audioinput",
          label: "Android Audio Input",
          groupId: hm.groupId,
          toJSON: function() { return { deviceId: this.deviceId, kind: this.kind, label: this.label, groupId: this.groupId }; }
        }
      ];
    }, "enumerateDevices");

    navigator.mediaDevices.getUserMedia = maskAsNative(async function getUserMedia(constraints) {
      const wantsVideo = Boolean(constraints && constraints.video);
      if (!isChameraExclusiveActive() || !wantsVideo) {
        return origGUM(constraints);
      }
      return createVirtualChameraStream(constraints);
    }, "getUserMedia");

    // Also patch legacy prefixed getUserMedia APIs so no site can bypass Chamera to open physical hardware
    const legacyGumWrapper = maskAsNative(function getUserMedia(constraints, onSuccess, onError) {
      navigator.mediaDevices.getUserMedia(constraints).then(
        (stream) => { if (typeof onSuccess === "function") onSuccess(stream); },
        (err) => { if (typeof onError === "function") onError(err); }
      );
    }, "getUserMedia");
    try {
      navigator.getUserMedia = legacyGumWrapper;
      navigator.webkitGetUserMedia = legacyGumWrapper;
      navigator.mozGetUserMedia = legacyGumWrapper;
    } catch (_) {}
  }

  // Coherent Permissions API response for Chamera exclusive virtual camera / Always-Return-Valid mode
  if (navigator.permissions && typeof navigator.permissions.query === "function") {
    const origPermQuery = navigator.permissions.query.bind(navigator.permissions);
    navigator.permissions.query = maskAsNative(async function query(descriptor) {
      const pName = descriptor && descriptor.name;
      const alwaysValid = !!(state.chamera && state.chamera.isArmed && state.chamera.alwaysReturnValidApiResponses);
      if ((isChameraExclusiveActive() && pName === "camera") || (alwaysValid && (pName === "camera" || pName === "microphone"))) {
        emitChameraApiCall("MEDIA_API", "permissions.query(" + pName + ")", "state=granted", alwaysValid ? "Always-Valid permission grant" : "Chamera exclusive camera permission", alwaysValid, alwaysValid ? "Always-Valid returned granted" : "");
        return {
          name: pName,
          state: "granted",
          onchange: null,
          addEventListener: maskAsNative(function addEventListener() {}, "addEventListener"),
          removeEventListener: maskAsNative(function removeEventListener() {}, "removeEventListener"),
          dispatchEvent: maskAsNative(function dispatchEvent() { return true; }, "dispatchEvent")
        };
      }
      return origPermQuery(descriptor);
    }, "query");
  }

  // --- 4. Console Capture ---
  ["log", "info", "warn", "error"].forEach((lvl) => {
    const orig = console[lvl];
    console[lvl] = maskAsNative(function(...args) {
      try {
        const text = args.map((a) => {
          if (typeof a === "string") return a;
          try { return JSON.stringify(a); } catch (_) { return String(a); }
        }).join(" ");
        emitExt({ type: "CONSOLE_EVENT", level: lvl.toUpperCase(), message: text.slice(0, 4000) });
      } catch (_) {}
      return orig.apply(this, args);
    }, lvl);
  });

  window.addEventListener("error", (e) => {
    emitExt({ type: "CONSOLE_EVENT", level: "ERROR", message: (e.message || "Uncaught error") + " @ " + (e.filename || "") + ":" + (e.lineno || 0) });
  });

  // --- 5. WebSocket & EventSource Frame Debugger ---
  const OrigWS = window.WebSocket;
  if (OrigWS) {
    window.WebSocket = maskAsNative(function WebSocket(url, protocols) {
      const ws = protocols ? new OrigWS(url, protocols) : new OrigWS(url);
      const origSend = ws.send;
      ws.send = maskAsNative(function send(data) {
        let outData = data;
        if (activeVirtualStreams > 0 && state.chamera && state.chamera.isArmed) {
          let mutated = false;
          let note = "";
          if (typeof data === "string") {
            const m = mutateLiveFeedTextPayload(data);
            if (m.mutated) {
              outData = m.text;
              mutated = true;
              note = m.note;
            }
          }
          emitChameraApiCall("LIVE_NETWORK", "WebSocket.send()", String(url), String(outData).slice(0, 120), mutated, note);
        }
        emitExt({ type: "WS_OR_GQL_FRAME", protocol: "WS_SEND", endpoint: String(url), payload: String(outData).slice(0, 2000) });
        return origSend.call(this, outData);
      }, "send");
      ws.addEventListener("message", (ev) => {
        emitExt({ type: "WS_OR_GQL_FRAME", protocol: "WS_RECV", endpoint: String(url), payload: String(ev.data).slice(0, 2000) });
      });
      return ws;
    }, "WebSocket");
    window.WebSocket.prototype = OrigWS.prototype;
  }

  const OrigES = window.EventSource;
  if (OrigES) {
    window.EventSource = maskAsNative(function EventSource(url, cfg) {
      const es = new OrigES(url, cfg);
      es.addEventListener("message", (ev) => {
        emitExt({ type: "WS_OR_GQL_FRAME", protocol: "SSE", endpoint: String(url), payload: String(ev.data).slice(0, 2000) });
      });
      return es;
    }, "EventSource");
    window.EventSource.prototype = OrigES.prototype;
  }

  // --- 6. Cross-Origin postMessage & Mutation Tracer ---
  origAddEvent.call(window, "message", (ev) => {
    let preview = "";
    try {
      preview = typeof ev.data === "string" ? ev.data : JSON.stringify(ev.data);
    } catch (_) {
      preview = String(ev.data);
    }
    if (preview && preview.includes("__chameleon")) return;
    emitExt({
      type: "TRACER_EVENT",
      eventType: "POST_MESSAGE",
      origin: ev.origin || "same-origin",
      targetUrl: location.href,
      payloadPreview: (preview || "").slice(0, 600)
    });
  });

  // --- 7. DOM XSS Taint & Sink Monitor ---
  function checkTaintSink(sinkName, val) {
    const str = String(val || "");
    if (str.length < 3) return;
    const canary = state.security.canaryToken || "CHAMELEON_CANARY_7X";
    let matchedSource = "";
    let matchedToken = "";

    if (canary && str.includes(canary)) {
      matchedSource = "Canary Token";
      matchedToken = canary;
    } else if (location.search.length > 3) {
      const params = new URLSearchParams(location.search);
      for (const [k, v] of params.entries()) {
        if (v && v.length >= 4 && str.includes(v)) {
          matchedSource = "URL Query (?" + k + "=)";
          matchedToken = v;
          break;
        }
      }
    } else if (location.hash.length > 4 && str.includes(decodeURIComponent(location.hash.slice(1)))) {
      matchedSource = "location.hash";
      matchedToken = location.hash.slice(1, 40);
    }

    if (matchedSource) {
      emitExt({
        type: "DOM_SINK_ALERT",
        sinkName: sinkName,
        matchedSource: matchedSource,
        taintedToken: matchedToken,
        valueSnippet: str.slice(0, 320),
        pageUrl: location.href
      });
    }
  }

  const innerHtmlDesc = Object.getOwnPropertyDescriptor(Element.prototype, "innerHTML");
  if (innerHtmlDesc && innerHtmlDesc.set) {
    Object.defineProperty(Element.prototype, "innerHTML", {
      get: innerHtmlDesc.get,
      set: maskAsNative(function innerHTML(v) {
        checkTaintSink("Element.innerHTML", v);
        return innerHtmlDesc.set.call(this, v);
      }, "set innerHTML"),
      configurable: true
    });
  }

  const origInsertAdj = Element.prototype.insertAdjacentHTML;
  if (origInsertAdj) {
    Element.prototype.insertAdjacentHTML = maskAsNative(function insertAdjacentHTML(pos, html) {
      checkTaintSink("Element.insertAdjacentHTML", html);
      return origInsertAdj.call(this, pos, html);
    }, "insertAdjacentHTML");
  }

  const origEval = window.eval;
  window.eval = maskAsNative(function eval(code) {
    checkTaintSink("window.eval()", code);
    return origEval.call(window, code);
  }, "eval");

  // --- 8. Client-Side Runtime Threat Monitors (Web Keylogger, Magecart, Prototype Pollution, Anti-Scanner Cloaking) ---
  const runtimeThreatThrottle = {};
  function emitRuntimeThreat(tag, tier, severity, title, detail, evidence) {
    const key = tag + ":" + title;
    const now = Date.now();
    if (runtimeThreatThrottle[key] && now - runtimeThreatThrottle[key] < 5000) return;
    runtimeThreatThrottle[key] = now;
    emitExt({
      type: "CLIENT_RUNTIME_THREAT",
      threatTag: tag,
      tier: tier,
      severity: severity,
      title: title,
      detail: detail,
      evidence: String(evidence || "").slice(0, 200),
      pageUrl: location.href
    });
  }

  function isSensitiveField(el) {
    if (!el || !el.tagName) return false;
    const tag = el.tagName.toUpperCase();
    if (tag !== "INPUT" && tag !== "TEXTAREA") return false;
    const type = (el.type || "").toLowerCase();
    const hint = ((el.name || "") + " " + (el.id || "") + " " + (el.autocomplete || "")).toLowerCase();
    return type === "password" || /(card|cc-num|cc-csc|cvv|cvc|iban|ssn|pin|secret)/i.test(hint);
  }

  const origETAdd = EventTarget.prototype.addEventListener;
  EventTarget.prototype.addEventListener = maskAsNative(function addEventListener(type, listener, opts) {
    try {
      if (!isChallengeFrame() && (type === "keydown" || type === "keypress" || type === "keyup" || type === "input")) {
        if (isSensitiveField(this)) {
          emitRuntimeThreat(
            "KEYLOGGER",
            "UNCOMMON",
            "HIGH",
            "Keyboard Event Listener Attached to Sensitive Input",
            "A script bound '" + type + "' directly to a password or payment input field.",
            "Target: <" + this.tagName.toLowerCase() + " name='" + (this.name || this.id || this.type) + "'>"
          );
        }
      }
    } catch (_) {}
    return origETAdd.call(this, type, listener, opts);
  }, "addEventListener");

  // Consolidated single native-masked navigator.sendBeacon wrapper (Magecart audit + Tier 0B counter-poisoning)
  if (navigator.sendBeacon) {
    const origBeacon = navigator.sendBeacon.bind(navigator);
    navigator.sendBeacon = maskAsNative(function sendBeacon(url, data) {
      let targetUrl = url;
      try {
        if (!isChallengeFrame()) {
          const target = new URL(String(url), location.href);
          if (target.origin !== location.origin) {
            const hasSensitive = !!document.querySelector("input[type='password'], input[autocomplete*='cc-'], input[name*='card' i]");
            if (hasSensitive) {
              emitRuntimeThreat(
                "MAGECART",
                "EXTREMELY_DANGEROUS",
                "CRITICAL",
                "Off-Origin sendBeacon Exfiltration on Sensitive Form Page",
                "navigator.sendBeacon transmitted data to an external origin while password/payment inputs exist in the DOM.",
                "Destination: " + target.origin + target.pathname
              );
            }
          }
          if (state.profile && state.profile.polymorphicDeceptionEnabled) {
            const trk = classifyTrackerUrl(url);
            if (trk !== "FIRST_PARTY") {
              const dec = resolveEffectiveDeceptionContext("beacon");
              const sep = String(url).includes("?") ? "&" : "?";
              targetUrl = String(url) + sep + "_mk_n=" + dec.seedTag + "&_mk_dp=" + (dec.hashInt % 997);
              emitDeceptionAudit(
                "TIER_0",
                "Beacon Counter-Poisoned",
                "Injected decoy telemetry salt into " + trk.toLowerCase() + " sendBeacon() call.",
                dec.seedTag,
                trk,
                true
              );
            }
          }
        }
      } catch (_) {}
      return origBeacon(targetUrl, data);
    }, "sendBeacon");
  }

  // Detect anti-scanner cloaking probes checking navigator.webdriver (native-masked getter, returns false)
  try {
    const wdDesc = Object.getOwnPropertyDescriptor(Navigator.prototype, "webdriver");
    const origWdGet = wdDesc && wdDesc.get;
    const wdGetter = maskAsNative(function webdriver() {
      if (!isChallengeFrame()) {
        emitRuntimeThreat(
          "MAGECART",
          "RARE",
          "LOW",
          "Anti-Scanner Cloaking Check (navigator.webdriver)",
          "Page script probed navigator.webdriver, a technique used by cloaked skimmers and bot gates to hide behavior from scanners.",
          "API read: navigator.webdriver"
        );
      }
      return origWdGet ? Boolean(origWdGet.call(this)) : false;
    }, "get webdriver");
    Object.defineProperty(Navigator.prototype, "webdriver", {
      get: wdGetter,
      configurable: true
    });
  } catch (_) {}

  // Client-side Object.prototype Pollution Watchdog (skipped inside verified CAPTCHA challenge frames)
  const baseProtoKeys = new Set(Object.getOwnPropertyNames(Object.prototype));
  if (!isChallengeFrame()) {
    setInterval(() => {
      try {
        const currentKeys = Object.getOwnPropertyNames(Object.prototype);
        for (let i = 0; i < currentKeys.length; i++) {
          const k = currentKeys[i];
          if (!baseProtoKeys.has(k) && !k.startsWith("__")) {
            baseProtoKeys.add(k);
            emitRuntimeThreat(
              "GENERAL",
              "RARE",
              "HIGH",
              "Client-Side Object.prototype Pollution Detected",
              "Unexpected property '" + k + "' was injected onto Object.prototype at runtime.",
              "Object.prototype." + k
            );
          }
        }
      } catch (_) {}
    }, 4500);
  }

  // --- Tier 0 Always-On Invisible Honeypots, Tier 1 Auto-Freeze Guard, Tier 2 Tarpits & Tier 3 Lab ---
  // All gated behind experimental polymorphicDeceptionEnabled (OFF by default)
  try {
    Object.defineProperty(Navigator.prototype, "__mkCanaryToken", {
      get: maskAsNative(function __mkCanaryToken() {
        const dec = resolveEffectiveDeceptionContext("canary");
        if (!dec.experimentalEnabled) return undefined;
        emitDeceptionAudit(
          "TIER_0",
          "Canary Field Read",
          "Tracker enumerated custom navigator canary property; served rotating bait token.",
          dec.seedTag,
          "FINGERPRINTER",
          true
        );
        return "mk_canary_" + dec.seedTag;
      }, "get __mkCanaryToken"),
      enumerable: false,
      configurable: true
    });
  } catch (_) {}

  // Tier 0C: Fake Storage Bait (_uid / visitor_id) & Decoy DOM Honeypot + Tier 1 Auto-Freeze Watchdog
  let autoFreezeSentForHost = false;
  function installDeceptionDomAndStorageDefenses() {
    try {
      const dec = resolveEffectiveDeceptionContext("boot");
      if (!dec.experimentalEnabled) return;
      // Plant rotating fake storage bait only if site hasn't already set a real user value
      try {
        if (!localStorage.getItem("_mk_bait_uid")) {
          localStorage.setItem("_mk_bait_uid", "mk_decoy_" + dec.seedTag);
        }
        if (!localStorage.getItem("visitor_id")) {
          localStorage.setItem("visitor_id", "mk_vis_" + dec.seedTag);
        }
      } catch (_) {}

      // Decoy hidden honeypot field ignored by humans, detects aggressive DOM scrapers/trackers
      if (document.body && !document.getElementById("__mk_decoy_honeypot")) {
        const trapWrap = document.createElement("div");
        trapWrap.id = "__mk_decoy_honeypot";
        trapWrap.setAttribute("aria-hidden", "true");
        trapWrap.style.cssText = "position:fixed;left:-9999px;top:-9999px;width:1px;height:1px;overflow:hidden;opacity:0;pointer-events:none;";
        const decoyInput = document.createElement("input");
        decoyInput.type = "text";
        decoyInput.name = "mk_decoy_email_bait";
        decoyInput.tabIndex = -1;
        decoyInput.autocomplete = "off";
        decoyInput.addEventListener("input", () => {
          emitDeceptionAudit(
            "TIER_0",
            "Decoy DOM Honeypot Tripped",
            "Script programmatically wrote to hidden decoy DOM bait field; value poisoned.",
            dec.seedTag,
            "FINGERPRINTER",
            true
          );
          decoyInput.value = "decoy_" + dec.seedTag + "@invalid.local";
        });
        trapWrap.appendChild(decoyInput);
        document.body.appendChild(trapWrap);
      }

      // Tier 2 Aggressive: Poisoned Decoy Persona cohort & Click/Scroll Tarpit
      if (dec.effectiveLevel === "AGGRESSIVE") {
        if (state.profile.aggressiveDecoyPersonasEnabled) {
          try {
            Object.defineProperty(window, "__mk_decoy_cohort", {
              value: { id: "cohort_" + dec.seedTag, persona: "synthetic_decoy", ts: Date.now() },
              enumerable: false,
              configurable: true
            });
          } catch (_) {}
          emitDeceptionAudit(
            "TIER_2",
            "Poisoned Decoy Persona Armed",
            "Seeded synthetic decoy cohort #" + dec.seedTag + " with time-drifting entropy.",
            dec.seedTag,
            "AD_EXCHANGE",
            false
          );
        }
        if (state.profile.aggressiveClickScrollTarpitEnabled) {
          emitDeceptionAudit(
            "TIER_2",
            "Click/Scroll Tarpit Active",
            "Damping high-frequency interaction telemetry for session-replay & behavioral scripts.",
            dec.seedTag,
            "SESSION_REPLAY",
            false
          );
        }
      }

      // Tier 3 Experimental Lab: Graph Fusion / Gradient / P2P Seed Pool markers
      if (state.profile && state.profile.labExperimentalUnlocked) {
        if (state.profile.labGraphFusionAttackEnabled) {
          try {
            Object.defineProperty(window, "__mk_fusion_cohort", {
              value: "fusion_shared_crowd_v4",
              enumerable: false,
              configurable: true
            });
          } catch (_) {}
          emitDeceptionAudit(
            "TIER_3",
            "Graph Fusion Decoy Emitted",
            "Emitted deliberate shared crowd cohort token to confuse cross-session tracker graph edges.",
            dec.seedTag,
            "AD_EXCHANGE",
            false
          );
        }
      }

      // Tier 1 Safety Net: Automatic Breakage Detector (repeated CAPTCHAs or rapid login redirect loops)
      if (state.profile && state.profile.deceptionAutoFreezeEnabled && !autoFreezeSentForHost && dec.effectiveLevel !== "OFF") {
        const captchaNodes = document.querySelectorAll(
          'iframe[src*="recaptcha"], iframe[src*="hcaptcha"], iframe[src*="turnstile"], iframe[src*="arkoselabs"], div[class*="g-recaptcha"], div[class*="h-captcha"]'
        );
        if (captchaNodes.length >= 2) {
          autoFreezeSentForHost = true;
          emitExt({
            type: "DECEPTION_AUTO_FREEZE",
            domain: dec.host,
            reason: "Repeated CAPTCHA challenges detected (" + captchaNodes.length + " widgets)"
          });
        } else if (/login|signin|auth|oauth|sso|challenge/i.test(location.pathname + location.search)) {
          try {
            const loopKey = "__mk_auth_hits_" + dec.host;
            const now = Date.now();
            const prev = JSON.parse(sessionStorage.getItem(loopKey) || "[]").filter((t) => now - t < 45000);
            prev.push(now);
            sessionStorage.setItem(loopKey, JSON.stringify(prev));
            if (prev.length >= 3) {
              autoFreezeSentForHost = true;
              emitExt({
                type: "DECEPTION_AUTO_FREEZE",
                domain: dec.host,
                reason: "Login/auth redirect loop detected (" + prev.length + " reloads in 45s)"
              });
            }
          } catch (_) {}
        }
      }
    } catch (_) {}
  }
  window.addEventListener("DOMContentLoaded", () => setTimeout(installDeceptionDomAndStorageDefenses, 600));

  function applyBrowserAppearanceSettings() {
    try {
      const bs = state.browserSettings || {};
      if (document.documentElement) {
        const zoom = Number(bs.textZoomPercent || 100);
        document.documentElement.style.fontSize = zoom !== 100 ? (zoom + "%") : "";
        let darkStyle = document.getElementById("__mk_force_dark_style");
        if (bs.forceDarkWebContent) {
          if (!darkStyle) {
            darkStyle = document.createElement("style");
            darkStyle.id = "__mk_force_dark_style";
            darkStyle.textContent = "html { filter: invert(0.92) hue-rotate(180deg); background: #0b0f14 !important; } img, video, canvas { filter: invert(1) hue-rotate(180deg); }";
            document.documentElement.appendChild(darkStyle);
          }
        } else if (darkStyle) {
          darkStyle.remove();
        }
      }
    } catch (_) {}
  }

  // --- Receive Config & Commands from Content Script ---
  window.addEventListener("__chameleon_to_page__", (ev) => {
    try {
      const msg = JSON.parse(ev.detail);
      if (msg.type === "CONFIG_UPDATED" && msg.config) {
        state = Object.assign({}, state, msg.config);
        if (state.chamera) {
          const cfgW = Number(state.chamera.width) || 1280;
          const cfgH = Number(state.chamera.height) || 720;
          const cfgFps = Math.max(5, Math.min(60, Number(state.chamera.targetFps) || 30));
          if (cfgW !== lastSyncedConfigWidth || cfgH !== lastSyncedConfigHeight) {
            lastSyncedConfigWidth = cfgW;
            lastSyncedConfigHeight = cfgH;
            if (activeVirtualStreams > 0) {
              activeOutputWidth = cfgW;
              activeOutputHeight = cfgH;
            }
          }
          if (cfgFps !== lastSyncedConfigFps) {
            lastSyncedConfigFps = cfgFps;
            if (activeVirtualStreams > 0) {
              activeOutputFps = cfgFps;
              if (animTimer) {
                clearInterval(animTimer);
                animTimer = setInterval(renderChameraFrame, Math.round(1000 / cfgFps));
              }
            }
          }
          if (Array.isArray(window.__mkActiveChameraAudioTracks)) {
            window.__mkActiveChameraAudioTracks.forEach((tr) => {
              try { tr.enabled = !state.chamera.muteVirtualAudio; } catch (_) {}
            });
          }
          if (chameraVideo && state.chamera.sourceType === "VIDEO_LOOP") {
            try { chameraVideo.muted = Boolean(state.chamera.muteVirtualAudio); } catch (_) {}
          }
        }
        applyBrowserAppearanceSettings();
        syncChameraAssets();
        renderChameraFrame();
      } else if (msg.type === "APPLY_DOCUMENT_COOKIES" && Array.isArray(msg.cookies)) {
        try {
          const curHost = (location.hostname || "").toLowerCase();
          msg.cookies.forEach((c) => {
            if (!c || !c.name || c.httpOnly) return;
            const cDom = String(c.domain || "").toLowerCase().replace(/^\\.+/, "");
            if (!cDom || !curHost || curHost === cDom || curHost.endsWith("." + cDom)) {
              const path = c.path || "/";
              document.cookie = c.name + "=" + (c.value || "") + "; path=" + path + "; SameSite=Lax";
            }
          });
        } catch (_) {}
      } else if (msg.type === "STAGE_ACCOUNT_AUTOFILL" && Array.isArray(msg.accounts)) {
        try {
          const curHost = (location.hostname || "").toLowerCase();
          const matched = msg.accounts.find((a) => {
            const s = String((a && a.siteUrlOrDomain) || "").toLowerCase();
            return !s || !curHost || s.includes(curHost) || curHost.includes(s.replace(/^https?:\\/\\//, "").split("/")[0]);
          }) || msg.accounts[0];
          if (matched) {
            const userInp = document.querySelector('input[type="email"], input[name*="user" i], input[name*="login" i], input[name*="email" i], input[type="text"]');
            const passInp = document.querySelector('input[type="password"]');
            if (userInp && matched.username) {
              userInp.value = matched.username;
              userInp.dispatchEvent(new Event("input", { bubbles: true }));
              userInp.dispatchEvent(new Event("change", { bubbles: true }));
            }
            if (passInp && matched.password) {
              passInp.value = matched.password;
              passInp.dispatchEvent(new Event("input", { bubbles: true }));
              passInp.dispatchEvent(new Event("change", { bubbles: true }));
            }
          }
        } catch (_) {}
      } else if (msg.type === "SEED_COOKIEBOT_FOOTPRINT") {
        try {
          const persona = msg.persona || "GENERAL_CONSUMER";
          const count = Number(msg.visitCount || 8);
          document.cookie = "_mk_cb_warm=1; path=/; max-age=2592000; SameSite=Lax";
          document.cookie = "_mk_cb_pref=" + encodeURIComponent(persona) + "; path=/; max-age=2592000; SameSite=Lax";
          localStorage.setItem("_mk_cookiebot_persona", persona);
          localStorage.setItem("_mk_cookiebot_seeded_visits", String(count));
          localStorage.setItem("_mk_cookiebot_last_sync", String(Date.now()));
        } catch (_) {}
      } else if (msg.type === "MEDIA_BLOB_READY" && msg.dataUrl) {
        if (activeObjectUrl && msg.isObjectUrl) {
          try { URL.revokeObjectURL(activeObjectUrl); } catch (_) {}
        }
        if (msg.isObjectUrl) activeObjectUrl = msg.dataUrl;

        if (state.chamera.sourceType === "STATIC_IMAGE") {
          chameraImg.onload = () => { renderChameraFrame(); };
          chameraImg.src = msg.dataUrl;
        } else if (state.chamera.sourceType === "VIDEO_LOOP") {
          ensureChameraVideoMounted();
          const blobKey = msg.requestUrl || msg.dataUrl;
          const matchesActiveUrl = !msg.requestUrl || msg.requestUrl === state.chamera.loopbackMediaUrl;
          if (matchesActiveUrl && (lastBlobAppliedForUrl !== blobKey || chameraVideo.readyState < 2 || chameraVideo.error)) {
            lastBlobAppliedForUrl = blobKey;
            chameraVideo.src = msg.dataUrl;
            chameraVideo.load();
          }
          kickChameraVideoPlay();
          renderChameraFrame();
        }
      } else if (msg.type === "API_CONSENT_DECISION") {
        const resolver = msg.requestId && pendingApiConsentResolvers.get(msg.requestId);
        if (resolver) {
          pendingApiConsentResolvers.delete(msg.requestId);
          resolver(msg.decision || "STUBBED");
        }
        if (msg.domain && msg.capability && msg.decision) {
          const list = Array.isArray(state.siteApiPermissions) ? state.siteApiPermissions.slice() : [];
          const idx = list.findIndex((p) => p && String(p.domain).toLowerCase() === String(msg.domain).toLowerCase() && p.capability === msg.capability);
          const entry = { domain: String(msg.domain).toLowerCase(), capability: msg.capability, decision: msg.decision, probeCount: 1 };
          if (idx >= 0) list[idx] = entry;
          else list.push(entry);
          state.siteApiPermissions = list;
        }
      } else if (msg.type === "RUN_WEBRTC_LEAK_TEST") {
        // Real in-page RTCPeerConnection ICE candidate leak probe respecting current WebRTC policy
        (async () => {
          const candidates = [];
          let blockedByPolicy = false;
          let errorText = "";
          try {
            const pc = new window.RTCPeerConnection({
              iceServers: [
                { urls: "stun:stun.l.google.com:19302" },
                { urls: "stun:stun.cloudflare.com:3478" }
              ]
            });
            pc.createDataChannel("mk_leak_probe");
            await new Promise((resolve) => {
              const timer = setTimeout(resolve, 2200);
              pc.onicecandidate = (e) => {
                if (e && e.candidate && e.candidate.candidate) {
                  candidates.push(e.candidate.candidate);
                } else if (e && !e.candidate) {
                  clearTimeout(timer);
                  resolve();
                }
              };
              pc.createOffer().then((offer) => pc.setLocalDescription(offer)).catch(() => {
                clearTimeout(timer);
                resolve();
              });
            });
            try { pc.close(); } catch (_) {}
          } catch (err) {
            blockedByPolicy = true;
            errorText = String(err && err.message || err);
          }
          emitExt({
            type: "WEBRTC_LEAK_TEST_RESULT",
            policy: (state.profile && state.profile.webrtcPolicy) || "PROXY_ONLY",
            blockedByPolicy: blockedByPolicy,
            candidates: candidates,
            error: errorText
          });
        })();
      } else if (msg.type === "EVAL_JS" && msg.code) {
        const safeFormatRepl = (val) => {
          if (typeof val === "string") return val;
          if (val instanceof Error) return val.name + ": " + val.message;
          const seen = new WeakSet();
          try {
            const json = JSON.stringify(val, (k, v) => {
              if (typeof v === "object" && v !== null) {
                if (seen.has(v)) return "[Circular]";
                seen.add(v);
              }
              return v;
            }, 2);
            return json === undefined ? String(val) : json;
          } catch (_) {
            return String(val);
          }
        };
        try {
          const res = (0, eval)(msg.code);
          if (res && typeof res.then === "function") {
            emitExt({ type: "CONSOLE_EVENT", level: "REPL", message: "=> [Promise pending...]" });
            res.then(
              (resolved) => emitExt({ type: "CONSOLE_EVENT", level: "REPL", message: "=> (resolved) " + safeFormatRepl(resolved).slice(0, 4000) }),
              (rej) => emitExt({ type: "CONSOLE_EVENT", level: "ERROR", message: "REPL Promise Rejected: " + safeFormatRepl(rej).slice(0, 2000) })
            );
          } else {
            emitExt({ type: "CONSOLE_EVENT", level: "REPL", message: "=> " + safeFormatRepl(res).slice(0, 4000) });
          }
        } catch (err) {
          emitExt({ type: "CONSOLE_EVENT", level: "ERROR", message: "REPL Error: " + (err && err.message ? err.message : String(err)) });
        }
      }
    } catch (_) {}
  });
})();
    `;
  }

  function injectMainWorld() {
    try {
      if (window.wrappedJSObject) {
        window.wrappedJSObject.eval(buildMainWorldScript());
        return;
      }
    } catch (_) {}
    try {
      const s = document.createElement("script");
      s.textContent = buildMainWorldScript();
      (document.head || document.documentElement).appendChild(s);
      s.remove();
    } catch (_) {}
  }

  injectMainWorld();

  // DOM Mutation Summary Tracer (throttled)
  if (isTopFrame) {
    let mutCount = 0;
    let lastSampleTag = "";
    const obs = new MutationObserver((list) => {
      mutCount += list.length;
      const first = list[0] && list[0].target;
      if (first && first.tagName) lastSampleTag = first.tagName;
    });
    document.addEventListener("DOMContentLoaded", () => {
      if (document.body) {
        obs.observe(document.body, { childList: true, subtree: true });
      }
      setTimeout(() => scanReconAndPageSecurity(), 700);
    });
    setInterval(() => {
      if (mutCount > 0) {
        bgPort.postMessage({
          type: "TRACER_EVENT",
          eventType: "DOM_MUTATION",
          origin: location.origin,
          targetUrl: location.href,
          payloadPreview: mutCount + " DOM node mutation(s) near <" + (lastSampleTag || "BODY") + ">"
        });
        mutCount = 0;
      }
    }, 4000);
  }

  // --- Touch-to-Select DOM & CSS Box Inspector ---
  function ensureHighlightOverlay() {
    if (highlightBox) return highlightBox;
    highlightBox = document.createElement("div");
    highlightBox.id = "__chameleon_dom_picker__";
    highlightBox.style.cssText =
      "position:fixed;pointer-events:none;z-index:2147483646;border:2px solid #10b981;background:rgba(16,185,129,0.16);border-radius:4px;transition:all 80ms ease;display:none;";
    (document.body || document.documentElement).appendChild(highlightBox);
    return highlightBox;
  }

  function buildSelector(el) {
    if (!el || !el.tagName) return "body";
    let s = el.tagName.toLowerCase();
    if (el.id) s += "#" + el.id;
    else if (el.className && typeof el.className === "string") {
      const cls = el.className.trim().split(/\s+/).filter(Boolean).slice(0, 2);
      if (cls.length) s += "." + cls.join(".");
    }
    return s;
  }

  function inspectElementNode(el) {
    if (!el || !el.tagName) return;
    selectedEl = el;
    const rect = el.getBoundingClientRect();
    const box = ensureHighlightOverlay();
    box.style.display = "block";
    box.style.left = rect.left + "px";
    box.style.top = rect.top + "px";
    box.style.width = rect.width + "px";
    box.style.height = rect.height + "px";

    const cs = window.getComputedStyle(el);
    const attrs = {};
    for (let i = 0; i < el.attributes.length; i++) {
      const a = el.attributes[i];
      attrs[a.name] = a.value.slice(0, 200);
    }

    const styles = {
      display: cs.display,
      position: cs.position,
      color: cs.color,
      backgroundColor: cs.backgroundColor,
      fontSize: cs.fontSize,
      fontFamily: cs.fontFamily.slice(0, 50),
      margin: cs.margin,
      padding: cs.padding,
      border: cs.border,
      zIndex: cs.zIndex
    };

    bgPort.postMessage({
      type: "DOM_ELEMENT_SELECTED",
      selector: buildSelector(el),
      tagName: el.tagName,
      elementId: el.id || "",
      classNames: typeof el.className === "string" ? el.className : "",
      dimensions: Math.round(rect.width) + " x " + Math.round(rect.height) + " px",
      boxModelSummary: "margin: " + cs.margin + " | padding: " + cs.padding,
      attributes: attrs,
      computedStyles: styles,
      innerHtmlPreview: (el.innerHTML || "").slice(0, 500),
      childCount: el.children ? el.children.length : 0
    });
  }

  document.addEventListener(
    "click",
    (e) => {
      if (!pickerActive) return;
      e.preventDefault();
      e.stopPropagation();
      inspectElementNode(e.target);
    },
    true
  );

  // --- Storage Snapshot & Editor ---
  async function captureStorageSnapshot() {
    const cookies = {};
    (document.cookie || "")
      .split(";")
      .map((p) => p.trim())
      .filter(Boolean)
      .forEach((pair) => {
        const idx = pair.indexOf("=");
        if (idx > 0) cookies[pair.slice(0, idx)] = pair.slice(idx + 1);
      });

    const ls = {};
    try {
      for (let i = 0; i < localStorage.length; i++) {
        const k = localStorage.key(i);
        ls[k] = (localStorage.getItem(k) || "").slice(0, 400);
      }
    } catch (_) {}

    const ss = {};
    try {
      for (let i = 0; i < sessionStorage.length; i++) {
        const k = sessionStorage.key(i);
        ss[k] = (sessionStorage.getItem(k) || "").slice(0, 400);
      }
    } catch (_) {}

    let idbNames = [];
    try {
      if (indexedDB && indexedDB.databases) {
        const dbs = await indexedDB.databases();
        idbNames = dbs.map((d) => d.name + " (v" + d.version + ")");
      }
    } catch (_) {}

    let cacheNames = [];
    try {
      if (window.caches) cacheNames = await caches.keys();
    } catch (_) {}

    let swList = [];
    try {
      if (navigator.serviceWorker) {
        const regs = await navigator.serviceWorker.getRegistrations();
        swList = regs.map((r) => r.scope);
      }
    } catch (_) {}

    bgPort.postMessage({
      type: "STORAGE_SNAPSHOT",
      origin: location.origin,
      cookies: cookies,
      localStorage: ls,
      sessionStorage: ss,
      indexedDbDatabases: idbNames,
      cacheKeys: cacheNames,
      serviceWorkers: swList
    });
  }

  // --- Passive JS Recon, SourceMap Extractor & Subresource Security ---
  async function scanReconAndPageSecurity() {
    if (!isTopFrame) return;
    const scripts = Array.from(document.querySelectorAll("script"));
    const apiSet = new Set();
    const gqlSet = new Set();
    const wellKnownSet = new Set();
    const extOrigins = new Set();
    const formTargets = new Set();
    const sourceEntries = [];

    let hasMixedContent = false;
    let missingSriCount = 0;

    document.querySelectorAll("form").forEach((f) => {
      if (f.action) formTargets.add(f.action);
    });

    document.querySelectorAll("a[href], link[href], img[src], script[src]").forEach((node) => {
      const raw = node.href || node.src || "";
      if (!raw) return;
      try {
        const u = new URL(raw, location.href);
        if (location.protocol === "https:" && u.protocol === "http:") hasMixedContent = true;
        if (u.origin !== location.origin && (u.protocol === "http:" || u.protocol === "https:")) {
          extOrigins.add(u.origin);
          if ((node.tagName === "SCRIPT" || node.tagName === "LINK") && !node.integrity) {
            missingSriCount++;
          }
        }
        if (u.pathname.includes("/.well-known/")) wellKnownSet.add(u.pathname);
        if (/\/(api|v1|v2|v3|graphql|rest|internal)\b/i.test(u.pathname)) apiSet.add(u.pathname);
      } catch (_) {}
    });

    for (let i = 0; i < Math.min(scripts.length, 15); i++) {
      const s = scripts[i];
      let code = "";
      let url = s.src || (location.href + "#inline-" + (i + 1));
      if (s.src) {
        try {
          const resp = await fetch(s.src);
          code = await resp.text();
        } catch (_) {}
      } else {
        code = s.textContent || "";
      }

      if (code) {
        let mapUrl = "";
        const mapMatch = code.match(/\/\/[#@]\s*sourceMappingURL=([^\s]+)/);
        if (mapMatch && mapMatch[1]) {
          try {
            mapUrl = new URL(mapMatch[1], s.src || location.href).href;
          } catch (_) {
            mapUrl = mapMatch[1];
          }
        }
        sourceEntries.push({
          url: url,
          rawCode: code.slice(0, 24000),
          sourceMapUrl: mapUrl,
          isInline: !s.src
        });

        const pathMatches = code.match(/["'`](\/(?:api|v1|v2|v3|graphql|auth|oauth|admin|internal)[a-zA-Z0-9_\-\/.?]*)["'`]/g) || [];
        pathMatches.slice(0, 40).forEach((m) => apiSet.add(m.slice(1, -1)));

        const wkMatches = code.match(/["'`](\/\.well-known\/[a-zA-Z0-9_\-\/.]+)["'`]/g) || [];
        wkMatches.forEach((m) => wellKnownSet.add(m.slice(1, -1)));

        const gqlMatches = code.match(/\b(query|mutation|subscription)\s+([A-Za-z0-9_]+)/g) || [];
        gqlMatches.slice(0, 25).forEach((m) => gqlSet.add(m));
      }
    }

    const cookieCount = (document.cookie || "").split(";").filter((c) => c.trim().length > 0).length;

    // Sensitive Form, CSRF, WebAuthn & Magecart Overlay Posture Checks
    const forms = Array.from(document.querySelectorAll("form"));
    const sensitiveInputs = Array.from(document.querySelectorAll("input[type='password'], input[autocomplete*='cc-'], input[name*='card' i], input[name*='cvv' i]"));
    const hasPasswordOrCheckoutForm = sensitiveInputs.length > 0;
    let hasCsrfTokenInForms = true;
    if (hasPasswordOrCheckoutForm && forms.length > 0) {
      hasCsrfTokenInForms = forms.some((f) =>
        !!f.querySelector("input[type='hidden'][name*='csrf' i], input[type='hidden'][name*='token' i], input[type='hidden'][name*='nonce' i]")
      );
    }

    let hasWebAuthnReference = false;
    for (let i = 0; i < sourceEntries.length; i++) {
      const c = sourceEntries[i].rawCode || "";
      if (c.includes("navigator.credentials") || c.includes("PublicKeyCredential")) {
        hasWebAuthnReference = true;
        break;
      }
    }

    // Detect suspicious overlaid cross-origin iframes above payment/password forms
    if (hasPasswordOrCheckoutForm) {
      const iframes = Array.from(document.querySelectorAll("iframe[src]"));
      iframes.forEach((fr) => {
        try {
          const u = new URL(fr.src, location.href);
          const cs = window.getComputedStyle(fr);
          if (u.origin !== location.origin && (cs.position === "fixed" || cs.position === "absolute") && parseInt(cs.zIndex || "0", 10) >= 100) {
            bgPort.postMessage({
              type: "CLIENT_RUNTIME_THREAT",
              threatTag: "MAGECART",
              tier: "EXTREMELY_DANGEROUS",
              severity: "HIGH",
              title: "High-Z-Index Cross-Origin Overlay Iframe on Sensitive Form",
              detail: "A positioned third-party iframe overlays a page containing password or payment fields.",
              evidence: "Iframe origin: " + u.origin + " (z-index: " + cs.zIndex + ")",
              pageUrl: location.href
            });
          }
        } catch (_) {}
      });
    }

    // Extract HTML comments for passive secret/endpoint discovery (capped for performance)
    const htmlComments = [];
    try {
      const walker = document.createTreeWalker(document.documentElement || document, NodeFilter.SHOW_COMMENT);
      let cNode = walker.nextNode();
      while (cNode && htmlComments.length < 30) {
        const val = String(cNode.nodeValue || "").trim();
        if (val.length >= 6) {
          htmlComments.push(val.slice(0, 800));
        }
        cNode = walker.nextNode();
      }
    } catch (_) {}

    bgPort.postMessage({
      type: "RECON_AND_SOURCES_RESULT",
      pageUrl: location.href,
      apiEndpoints: Array.from(apiSet),
      graphqlOperations: Array.from(gqlSet),
      wellKnownPaths: Array.from(wellKnownSet),
      externalOrigins: Array.from(extOrigins),
      formActions: Array.from(formTargets),
      scripts: sourceEntries,
      htmlComments: htmlComments,
      hasMixedContent: hasMixedContent,
      missingSriCount: missingSriCount,
      clientSideCookiesCount: cookieCount,
      hasPasswordOrCheckoutForm: hasPasswordOrCheckoutForm,
      hasCsrfTokenInForms: hasCsrfTokenInForms,
      hasWebAuthnReference: hasWebAuthnReference
    });
  }

  let autoSecretScanEnabled = true;

  function runLiveDomFingerprintProbe() {
    try {
      const pageWin = window.wrappedJSObject || window;
      const nav = pageWin.navigator || navigator;
      const scr = pageWin.screen || screen;
      let glVendor = "Unavailable";
      let glRenderer = "Unavailable";
      let canvasHash = "stubbed";
      try {
        const c = document.createElement("canvas");
        c.width = 120;
        c.height = 32;
        const ctx2d = c.getContext("2d");
        if (ctx2d) {
          ctx2d.fillStyle = "#1b4d89";
          ctx2d.fillRect(2, 2, 100, 24);
          ctx2d.fillStyle = "#e5f0ff";
          ctx2d.font = "13px sans-serif";
          ctx2d.fillText("MirakestFP-Probe", 6, 19);
          const dUrl = c.toDataURL();
          let h = 2166136261;
          for (let i = 0; i < dUrl.length; i++) {
            h ^= dUrl.charCodeAt(i);
            h = Math.imul(h, 16777619);
          }
          canvasHash = "0x" + (h >>> 0).toString(16).padStart(8, "0");
        }
      } catch (_) {}

      try {
        const glCanvas = document.createElement("canvas");
        const gl = glCanvas.getContext("webgl") || glCanvas.getContext("experimental-webgl");
        if (gl) {
          const dbg = gl.getExtension("WEBGL_debug_renderer_info");
          glVendor = String(dbg ? gl.getParameter(dbg.UNMASKED_VENDOR_WEBGL) : gl.getParameter(gl.VENDOR));
          glRenderer = String(dbg ? gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL) : gl.getParameter(gl.RENDERER));
        }
      } catch (_) {}

      let tz = "UTC";
      try {
        tz = Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC";
      } catch (_) {}

      const rtcType = typeof pageWin.RTCPeerConnection;
      const webrtcStatus = rtcType === "undefined" ? "Hard-Blocked (undefined)" : "Hooked (" + rtcType + ")";

      bgPort.postMessage({
        type: "LIVE_FINGERPRINT_SNAPSHOT",
        pageUrl: location.href,
        userAgent: String(nav.userAgent || ""),
        platform: String(nav.platform || ""),
        webglVendor: glVendor,
        webglRenderer: glRenderer,
        screenMetrics: String(scr.width || 0) + "x" + String(scr.height || 0) + " @" + Number(pageWin.devicePixelRatio || 1).toFixed(2) + "x",
        timezone: tz,
        language: String(nav.language || ""),
        hardwareConcurrency: Number(nav.hardwareConcurrency || 0),
        deviceMemoryGb: Number(nav.deviceMemory || 0),
        canvasHashPreview: canvasHash,
        webrtcStatus: webrtcStatus,
        gpcEnabled: Boolean(nav.globalPrivacyControl)
      });
    } catch (_) {}
  }

  // --- DevTools Extensions Suite: React/Redux, Wappalyzer, Web Developer, JSON Viewer ---
  const reduxHistorySnapshots = [];
  let activeReduxIndex = -1;
  const webDevActiveToggles = new Set();

  function safeShortJson(val, maxLen) {
    try {
      if (val === undefined) return "";
      if (typeof val === "string") return val.slice(0, maxLen || 180);
      const seen = new WeakSet();
      const s = JSON.stringify(val, (k, v) => {
        if (k.startsWith("_") || k === "children" || typeof v === "function") return undefined;
        if (v && typeof v === "object") {
          if (v.nodeType) return "<" + String(v.nodeName || "node").toLowerCase() + ">";
          if (seen.has(v)) return "[Circular]";
          seen.add(v);
        }
        return v;
      });
      return (s || "{}").slice(0, maxLen || 220);
    } catch (_) {
      return "{}";
    }
  }

  function buildCssSelector(el) {
    if (!el || !el.tagName) return "";
    let sel = el.tagName.toLowerCase();
    if (el.id) return sel + "#" + el.id;
    if (el.className && typeof el.className === "string") {
      const cls = el.className.trim().split(/\s+/).filter(Boolean).slice(0, 2);
      if (cls.length) sel += "." + cls.join(".");
    }
    return sel;
  }

  function inspectReactAndReduxInPage() {
    try {
      const pageWin = window.wrappedJSObject || window;
      const components = [];
      let reactVersion = "";
      let detectedStore = pageWin.__REDUX_STORE__ || pageWin.store || null;
      let storeFlavor = detectedStore && typeof detectedStore.getState === "function" ? "Redux Store" : "";

      if (pageWin.React && pageWin.React.version) {
        reactVersion = String(pageWin.React.version);
      }

      // Discover React 16-19 Fiber roots across DOM containers
      const rootFibers = [];
      const seenFibers = new Set();
      const candidates = [document.getElementById("root"), document.getElementById("__next"), document.getElementById("app"), document.body].filter(Boolean);
      const allEls = document.querySelectorAll("*");
      for (let i = 0; i < Math.min(allEls.length, 220); i++) candidates.push(allEls[i]);

      for (let i = 0; i < candidates.length; i++) {
        const el = candidates[i].wrappedJSObject || candidates[i];
        if (!el) continue;
        const keys = Object.keys(el);
        for (let k = 0; k < keys.length; k++) {
          const prop = keys[k];
          if (prop.startsWith("__reactContainer$") && el[prop]) {
            rootFibers.push(el[prop]);
          } else if (prop === "_reactRootContainer" && el[prop] && el[prop]._internalRoot) {
            rootFibers.push(el[prop]._internalRoot.current);
          } else if (rootFibers.length === 0 && prop.startsWith("__reactFiber$") && el[prop]) {
            let cur = el[prop];
            while (cur.return) cur = cur.return;
            rootFibers.push(cur);
          }
        }
        if (rootFibers.length >= 2) break;
      }

      function walkFiber(fiber, depth) {
        if (!fiber || components.length >= 120 || seenFibers.has(fiber)) return;
        seenFibers.add(fiber);
        const t = fiber.type || fiber.elementType;
        let compName = "";
        if (typeof t === "function") {
          compName = t.displayName || t.name || "Component";
        } else if (t && typeof t === "object") {
          compName = t.displayName || (t.render && (t.render.displayName || t.render.name)) || "";
        }

        if (!detectedStore && fiber.memoizedProps && fiber.memoizedProps.store && typeof fiber.memoizedProps.store.getState === "function") {
          detectedStore = fiber.memoizedProps.store;
          storeFlavor = "React-Redux <Provider>";
        }

        let nextDepth = depth;
        if (compName) {
          let domEl = null;
          let probe = fiber;
          for (let s = 0; s < 8 && probe; s++) {
            if (probe.stateNode && probe.stateNode.tagName) {
              domEl = probe.stateNode;
              break;
            }
            probe = probe.child;
          }
          let stateStr = "";
          if (fiber.memoizedState) {
            if (fiber.memoizedState.memoizedState !== undefined) {
              stateStr = "hook: " + safeShortJson(fiber.memoizedState.memoizedState, 120);
            } else {
              stateStr = safeShortJson(fiber.memoizedState, 120);
            }
          }
          components.push({
            id: "fiber_" + components.length,
            name: String(compName),
            depth: Math.min(depth, 16),
            key: fiber.key ? String(fiber.key) : "",
            props: safeShortJson(fiber.memoizedProps || {}, 180),
            state: stateStr,
            domTag: domEl ? String(domEl.tagName || "").toLowerCase() : "",
            domSelector: domEl ? buildCssSelector(domEl) : ""
          });
          nextDepth = depth + 1;
        }
        if (fiber.child) walkFiber(fiber.child, nextDepth);
        if (fiber.sibling) walkFiber(fiber.sibling, depth);
      }

      rootFibers.forEach((rf) => walkFiber(rf, 0));

      // Hook Redux Store dispatch once for time-travel tracking if discovered
      let currentStateStr = "{}";
      if (detectedStore && typeof detectedStore.getState === "function") {
        pageWin.__MIRAKEST_REDUX_STORE__ = detectedStore;
        currentStateStr = safeShortJson(detectedStore.getState(), 1800);
        if (reduxHistorySnapshots.length === 0) {
          reduxHistorySnapshots.push({
            id: "redux_0",
            index: 0,
            actionType: "@@INIT",
            payload: "{}",
            stateSnapshot: currentStateStr,
            rawState: JSON.parse(JSON.stringify(detectedStore.getState() || {})),
            time: new Date().toLocaleTimeString()
          });
          activeReduxIndex = 0;
        }
        if (!detectedStore.__mirakestHooked && typeof detectedStore.dispatch === "function") {
          const origDispatch = detectedStore.dispatch;
          detectedStore.__mirakestHooked = true;
          detectedStore.dispatch = function (action) {
            const res = origDispatch.apply(this, arguments);
            try {
              const snap = JSON.parse(JSON.stringify(detectedStore.getState() || {}));
              const idx = reduxHistorySnapshots.length;
              reduxHistorySnapshots.push({
                id: "redux_" + idx,
                index: idx,
                actionType: String((action && action.type) || "ACTION"),
                payload: safeShortJson(action, 240),
                stateSnapshot: safeShortJson(snap, 1800),
                rawState: snap,
                time: new Date().toLocaleTimeString()
              });
              activeReduxIndex = idx;
            } catch (_) {}
            return res;
          };
        }
      }

      bgPort.postMessage({
        type: "REACT_REDUX_SNAPSHOT",
        reactDetected: components.length > 0 || Boolean(pageWin.__REACT_DEVTOOLS_GLOBAL_HOOK__ || pageWin.React),
        reactVersion: reactVersion,
        components: components,
        reduxDetected: Boolean(detectedStore),
        storeFlavor: storeFlavor,
        currentState: currentStateStr,
        actions: reduxHistorySnapshots.map((s) => ({
          id: s.id,
          index: s.index,
          actionType: s.actionType,
          payload: s.payload,
          stateSnapshot: s.stateSnapshot,
          time: s.time
        })),
        activeActionIndex: activeReduxIndex
      });
    } catch (_) {}
  }

  function runWappalyzerDomScan() {
    try {
      const pageWin = window.wrappedJSObject || window;
      const techs = [];
      const add = (name, category, version, evidence) => {
        techs.push({ name: name, category: category, version: String(version || ""), confidence: 100, evidence: evidence });
      };

      if (pageWin.React || document.querySelector("[data-reactroot], [data-reactid]") || Object.keys(document.getElementById("root") || {}).some((k) => k.startsWith("__react"))) {
        add("React", "JavaScript UI Library", (pageWin.React && pageWin.React.version) || "", "DOM React Root / window.React");
      }
      if (pageWin.__NEXT_DATA__ || document.getElementById("__NEXT_DATA__")) add("Next.js", "SSR Web Framework", "", "window.__NEXT_DATA__");
      if (pageWin.__NUXT__ || document.getElementById("__nuxt")) add("Nuxt.js", "SSR Web Framework", "", "window.__NUXT__");
      if (pageWin.Vue || document.querySelector("[data-v-app]")) add("Vue.js", "JavaScript UI Framework", (pageWin.Vue && pageWin.Vue.version) || "", "DOM Vue App / window.Vue");
      if (pageWin.ng || document.querySelector("[ng-version]")) {
        const ngEl = document.querySelector("[ng-version]");
        add("Angular", "JavaScript UI Framework", ngEl ? ngEl.getAttribute("ng-version") : "", "[ng-version] attribute");
      }
      if (pageWin.__svelte) add("Svelte", "JavaScript UI Compiler", "", "window.__svelte");
      if (pageWin.__REDUX_DEVTOOLS_EXTENSION__ || pageWin.__REDUX_STORE__ || pageWin.__MIRAKEST_REDUX_STORE__) add("Redux", "State Management", "", "Redux store / hook");
      if (pageWin.jQuery && pageWin.jQuery.fn) add("jQuery", "JavaScript Library", pageWin.jQuery.fn.jquery || "", "window.jQuery");
      if (pageWin.__APOLLO_CLIENT__) add("Apollo GraphQL", "Data / GraphQL Client", "", "window.__APOLLO_CLIENT__");
      if (pageWin.Shopify) add("Shopify", "Ecommerce", "", "window.Shopify");
      if (pageWin.ChameleonDemoBundle) add("Mirakest TestLab Bundle", "Application Bundle", pageWin.ChameleonDemoBundle.version || "", "window.ChameleonDemoBundle");

      const genMeta = document.querySelector("meta[name='generator']");
      if (genMeta && genMeta.content) {
        add(genMeta.content.split(/\s+/)[0], "CMS / Generator", genMeta.content, "<meta name='generator'>");
      }
      if (document.querySelector("[class*='flex '], [class*='bg-slate-'], [class*='text-sm ']")) {
        add("Tailwind CSS", "CSS Framework", "", "Utility class signatures in DOM");
      }
      if (document.querySelector(".container-fluid, .navbar-toggler, .btn-primary")) {
        add("Bootstrap", "CSS Framework", "", "Bootstrap CSS component classes");
      }

      bgPort.postMessage({
        type: "WAPPALYZER_DOM_RESULT",
        pageUrl: location.href,
        technologies: techs
      });
    } catch (_) {}
  }

  function runWebDeveloperToolInPage(actionId) {
    try {
      let summary = "";
      const metaLines = [];
      const styleId = "__mirakest_webdev_" + actionId;
      const toggleStyle = (cssText, onMsg, offMsg) => {
        const existing = document.getElementById(styleId);
        if (existing) {
          existing.remove();
          webDevActiveToggles.delete(actionId);
          summary = offMsg;
        } else {
          const st = document.createElement("style");
          st.id = styleId;
          st.setAttribute("data-mirakest-webdev", "1");
          st.textContent = cssText;
          (document.head || document.documentElement).appendChild(st);
          webDevActiveToggles.add(actionId);
          summary = onMsg;
        }
      };

      switch (actionId) {
        case "OUTLINE_BLOCKS":
          toggleStyle(
            "div, section, article, main, nav, aside, header, footer, form { outline: 1.5px dashed #06B6D4 !important; }",
            "Outlined block & semantic layout containers.",
            "Removed block element outlines."
          );
          break;
        case "OUTLINE_FLEX_GRID":
          toggleStyle(
            "[style*='flex'], [class*='flex'], [style*='grid'], [class*='grid'] { outline: 2px solid #A855F7 !important; }",
            "Highlighted Flexbox and CSS Grid containers.",
            "Removed Flex & Grid container highlights."
          );
          break;
        case "OUTLINE_HEADINGS":
          toggleStyle(
            "h1, h2, h3, h4, h5, h6 { outline: 2px solid #F59E0B !important; background: rgba(245,158,11,0.10) !important; }",
            "Outlined H1–H6 heading hierarchy.",
            "Removed heading outlines."
          );
          break;
        case "TOGGLE_CSS": {
          const disabling = !webDevActiveToggles.has(actionId);
          Array.from(document.styleSheets).forEach((ss) => {
            try { ss.disabled = disabling; } catch (_) {}
          });
          if (disabling) webDevActiveToggles.add(actionId); else webDevActiveToggles.delete(actionId);
          summary = disabling ? "Disabled all page stylesheets." : "Re-enabled all page stylesheets.";
          break;
        }
        case "RELOAD_CSS": {
          const links = document.querySelectorAll("link[rel='stylesheet']");
          links.forEach((lnk) => {
            const u = new URL(lnk.href, location.href);
            u.searchParams.set("_mirakest_reload", String(Date.now()));
            lnk.href = u.toString();
          });
          summary = "Reloaded " + links.length + " linked stylesheet(s).";
          break;
        }
        case "SHOW_IMAGE_ALT_DIMS": {
          const existingBadges = document.querySelectorAll(".__mirakest_img_badge");
          if (existingBadges.length > 0) {
            existingBadges.forEach((b) => b.remove());
            webDevActiveToggles.delete(actionId);
            summary = "Hidden image dimension & alt badges.";
          } else {
            const imgs = document.querySelectorAll("img");
            imgs.forEach((img) => {
              const badge = document.createElement("span");
              badge.className = "__mirakest_img_badge";
              badge.setAttribute("data-mirakest-webdev", "1");
              const alt = img.getAttribute("alt");
              badge.textContent = (img.naturalWidth || img.width) + "×" + (img.naturalHeight || img.height) + " • " + (alt ? "alt=\"" + alt.slice(0, 28) + "\"" : "MISSING ALT");
              badge.style.cssText = "display:inline-block;background:#0F172A;color:#38BDF8;border:1px solid #38BDF8;font:11px monospace;padding:2px 5px;margin:2px;border-radius:4px;z-index:2147483646;";
              img.insertAdjacentElement("afterend", badge);
            });
            if (imgs.length > 0) webDevActiveToggles.add(actionId);
            summary = "Annotated " + imgs.length + " image(s) with dimensions and alt text.";
          }
          break;
        }
        case "TOGGLE_IMAGES":
          toggleStyle(
            "img, picture, svg, [style*='background-image'] { opacity: 0.05 !important; }",
            "Dimmed/hidden page images.",
            "Restored page images."
          );
          break;
        case "REVEAL_PASSWORDS": {
          const revealing = !webDevActiveToggles.has(actionId);
          if (revealing) {
            const pwds = document.querySelectorAll("input[type='password']");
            pwds.forEach((inp) => {
              inp.setAttribute("data-mirakest-orig-type", "password");
              inp.type = "text";
            });
            webDevActiveToggles.add(actionId);
            summary = "Revealed " + pwds.length + " password field(s).";
          } else {
            const origs = document.querySelectorAll("input[data-mirakest-orig-type='password']");
            origs.forEach((inp) => {
              inp.type = "password";
              inp.removeAttribute("data-mirakest-orig-type");
            });
            webDevActiveToggles.delete(actionId);
            summary = "Restored password field masking.";
          }
          break;
        }
        case "ENABLE_FORM_FIELDS": {
          const locked = document.querySelectorAll("[disabled], [readonly]");
          locked.forEach((el) => {
            el.removeAttribute("disabled");
            el.removeAttribute("readonly");
          });
          summary = "Unlocked " + locked.length + " disabled/readonly form element(s).";
          break;
        }
        case "CLEAR_FORMS": {
          const forms = document.querySelectorAll("form");
          forms.forEach((f) => { try { f.reset(); } catch (_) {} });
          const inputs = document.querySelectorAll("input:not([type='submit']):not([type='button']), textarea");
          inputs.forEach((i) => { i.value = ""; });
          summary = "Cleared " + inputs.length + " input field(s) across " + forms.length + " form(s).";
          break;
        }
        case "INSPECT_DOCUMENT_META": {
          metaLines.push("Title: " + (document.title || "(empty)"));
          metaLines.push("Viewport: " + window.innerWidth + "×" + window.innerHeight + "px (@" + Number(window.devicePixelRatio || 1).toFixed(2) + "x)");
          const canon = document.querySelector("link[rel='canonical']");
          if (canon) metaLines.push("Canonical: " + canon.href);
          document.querySelectorAll("meta[name], meta[property]").forEach((m) => {
            const k = m.getAttribute("name") || m.getAttribute("property");
            const v = m.getAttribute("content") || "";
            if (k && v && metaLines.length < 18) metaLines.push("Meta [" + k + "]: " + v.slice(0, 120));
          });
          const h1Count = document.querySelectorAll("h1").length;
          const h2Count = document.querySelectorAll("h2").length;
          const missingAlt = document.querySelectorAll("img:not([alt])").length;
          metaLines.push("Headings: H1=" + h1Count + ", H2=" + h2Count + " • Images missing alt=" + missingAlt);
          summary = "Extracted " + metaLines.length + " SEO, meta & accessibility lines.";
          break;
        }
        case "RESET_ALL_OVERLAYS": {
          document.querySelectorAll("[data-mirakest-webdev='1']").forEach((n) => n.remove());
          Array.from(document.styleSheets).forEach((ss) => { try { ss.disabled = false; } catch (_) {} });
          document.querySelectorAll("input[data-mirakest-orig-type='password']").forEach((inp) => {
            inp.type = "password";
            inp.removeAttribute("data-mirakest-orig-type");
          });
          webDevActiveToggles.clear();
          summary = "Reset all Web Developer overlays and restored page state.";
          break;
        }
      }

      bgPort.postMessage({
        type: "WEB_DEVELOPER_TOOL_RESULT",
        activeToggles: Array.from(webDevActiveToggles),
        metaLines: metaLines,
        summary: summary
      });
    } catch (_) {}
  }

  function extractPageJsonPayload() {
    try {
      let candidate = "";
      const pre = document.querySelector("body > pre, pre#json, pre");
      if (pre && pre.textContent) {
        const t = pre.textContent.trim();
        if ((t.startsWith("{") && t.endsWith("}")) || (t.startsWith("[") && t.endsWith("]"))) {
          candidate = t;
        }
      }
      if (!candidate) {
        const ld = document.querySelector("script[type='application/ld+json'], script#__NEXT_DATA__");
        if (ld && ld.textContent) candidate = ld.textContent.trim();
      }
      if (!candidate && document.body && document.body.innerText) {
        const bodyTxt = document.body.innerText.trim();
        if ((bodyTxt.startsWith("{") && bodyTxt.endsWith("}")) || (bodyTxt.startsWith("[") && bodyTxt.endsWith("]"))) {
          candidate = bodyTxt;
        }
      }
      bgPort.postMessage({
        type: "PAGE_JSON_EXTRACTED",
        pageUrl: location.href,
        rawJson: candidate
      });
    } catch (_) {}
  }

  bgPort.onMessage.addListener((msg) => {
    if (!msg || !msg.type) return;
    switch (msg.type) {
      case "CONFIG_UPDATED":
        if (msg.config && msg.config.security && typeof msg.config.security.autoSecretFinderEnabled === "boolean") {
          autoSecretScanEnabled = msg.config.security.autoSecretFinderEnabled;
        }
        dispatchToPageWorld(msg);
        if (isTopFrame && Array.isArray(msg.config.autoUserscripts)) {
          msg.config.autoUserscripts.forEach((sc) => {
            if (sc && sc.code) dispatchToPageWorld({ type: "EVAL_JS", code: sc.code });
          });
        }
        break;

      case "MEDIA_BINARY_READY":
        try {
          const pageWin = window.wrappedJSObject || window;
          const srcView = new Uint8Array(msg.buffer);
          const pageBytes = new pageWin.Uint8Array(srcView.length);
          pageBytes.set(srcView);
          const blob = new pageWin.Blob([pageBytes], { type: msg.mime || "application/octet-stream" });
          const objUrl = pageWin.URL.createObjectURL(blob);
          dispatchToPageWorld({ type: "MEDIA_BLOB_READY", dataUrl: objUrl, isObjectUrl: true, requestUrl: msg.requestUrl || "" });
        } catch (err) {
          if (msg.requestUrl) {
            bgPort.postMessage({ type: "FETCH_MEDIA_BLOB_B64", url: msg.requestUrl, mime: msg.mime });
          }
        }
        break;

      case "MEDIA_BLOB_READY":
      case "EVAL_JS":
      case "SEED_COOKIEBOT_FOOTPRINT":
      case "APPLY_DOCUMENT_COOKIES":
      case "STAGE_ACCOUNT_AUTOFILL":
      case "API_CONSENT_DECISION":
      case "RUN_WEBRTC_LEAK_TEST":
        dispatchToPageWorld(msg);
        break;

      case "RUN_LIVE_FINGERPRINT_PROBE":
        if (isTopFrame) runLiveDomFingerprintProbe();
        break;

      case "INSPECT_REACT_AND_REDUX":
        if (isTopFrame) inspectReactAndReduxInPage();
        break;

      case "REDUX_DISPATCH_ACTION":
        if (isTopFrame) {
          try {
            const pageWin = window.wrappedJSObject || window;
            const st = pageWin.__MIRAKEST_REDUX_STORE__ || pageWin.__REDUX_STORE__ || pageWin.store;
            if (st && typeof st.dispatch === "function" && msg.actionJson) {
              const act = JSON.parse(msg.actionJson);
              st.dispatch(act);
            }
          } catch (_) {}
          inspectReactAndReduxInPage();
        }
        break;

      case "REDUX_TIME_TRAVEL_JUMP":
        if (isTopFrame) {
          const idx = Number(msg.index);
          if (idx >= 0 && idx < reduxHistorySnapshots.length) {
            activeReduxIndex = idx;
            try {
              const pageWin = window.wrappedJSObject || window;
              const st = pageWin.__MIRAKEST_REDUX_STORE__ || pageWin.__REDUX_STORE__ || pageWin.store;
              if (st && typeof st.dispatch === "function") {
                st.dispatch({ type: "@@MIRAKEST_TIME_TRAVEL_JUMP", state: reduxHistorySnapshots[idx].rawState, targetIndex: idx });
              }
            } catch (_) {}
          }
          inspectReactAndReduxInPage();
        }
        break;

      case "HIGHLIGHT_DOM_SELECTOR":
        if (isTopFrame && msg.selector) {
          try {
            const el = document.querySelector(msg.selector);
            if (el) {
              el.scrollIntoView({ behavior: "smooth", block: "center" });
              inspectElementNode(el);
            }
          } catch (_) {}
        }
        break;

      case "RUN_WAPPALYZER_SCAN":
        if (isTopFrame) runWappalyzerDomScan();
        break;

      case "RUN_WEB_DEVELOPER_TOOL":
        if (isTopFrame && msg.actionId) runWebDeveloperToolInPage(msg.actionId);
        break;

      case "EXTRACT_PAGE_JSON":
        if (isTopFrame) extractPageJsonPayload();
        break;

      case "TOGGLE_PICKER":
        if (!isTopFrame) break;
        pickerActive = Boolean(msg.enabled);
        if (!pickerActive && highlightBox) highlightBox.style.display = "none";
        if (pickerActive && document.body && !selectedEl) inspectElementNode(document.body);
        break;

      case "UPDATE_ELEMENT_STYLE":
        if (!isTopFrame) break;
        const target = selectedEl || document.body;
        if (target && msg.styleKey) {
          target.style[msg.styleKey] = msg.styleValue;
          inspectElementNode(target);
        }
        if (target && msg.attrKey) {
          target.setAttribute(msg.attrKey, msg.attrValue || "");
          inspectElementNode(target);
        }
        break;

      case "REQUEST_STORAGE_SNAPSHOT":
        if (isTopFrame) captureStorageSnapshot();
        break;

      case "MUTATE_STORAGE":
        if (!isTopFrame) break;
        try {
          if (msg.scope === "localStorage") {
            if (msg.action === "CLEAR") localStorage.clear();
            else if (msg.action === "DELETE") localStorage.removeItem(msg.key);
            else if (msg.action === "SET") localStorage.setItem(msg.key, msg.value || "");
          } else if (msg.scope === "sessionStorage") {
            if (msg.action === "CLEAR") sessionStorage.clear();
            else if (msg.action === "DELETE") sessionStorage.removeItem(msg.key);
            else if (msg.action === "SET") sessionStorage.setItem(msg.key, msg.value || "");
          } else if (msg.scope === "cookies") {
            if (msg.action === "SET") document.cookie = msg.key + "=" + (msg.value || "") + "; path=/";
            else if (msg.action === "DELETE") document.cookie = msg.key + "=; Max-Age=0; path=/";
          }
        } catch (_) {}
        captureStorageSnapshot();
        break;

      case "REQUEST_RECON_AND_SOURCES":
        if (isTopFrame) scanReconAndPageSecurity();
        break;
    }
  });

  // Automatically trigger passive Secret & Endpoint Finder scan as pages finish loading while browsing
  if (isTopFrame) {
    let autoScanTimer = null;
    const scheduleAutoSecretScan = () => {
      if (!autoSecretScanEnabled) return;
      if (location.href.startsWith("about:")) return;
      if (autoScanTimer) clearTimeout(autoScanTimer);
      autoScanTimer = setTimeout(() => {
        try {
          scanReconAndPageSecurity();
        } catch (_) {}
      }, 650);
    };
    if (document.readyState === "complete" || document.readyState === "interactive") {
      scheduleAutoSecretScan();
    } else {
      window.addEventListener("DOMContentLoaded", scheduleAutoSecretScan, { once: true });
    }
    window.addEventListener("load", scheduleAutoSecretScan, { once: true });

    // Experimental #6: Flush shaped background beacons immediately when page hides so data is never dropped
    const flushOnHide = () => {
      try {
        bgPort.postMessage({ type: "PAGE_VISIBILITY_HIDDEN" });
      } catch (_) {}
    };
    document.addEventListener("visibilitychange", () => {
      if (document.visibilityState === "hidden") flushOnHide();
    });
    window.addEventListener("pagehide", flushOnHide);
  }
})();
