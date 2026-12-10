import * as THREE from 'three';
import {
  ASSET_MAP,
  COLOR_PALETTE,
  VehicleAssetManager,
  applyVibrantAutomotivePaint,
  enhanceVehicleToyDetails
} from './assets_catalog.js';

// Strict cardinal movement vectors matching Three.js right-handed Y-up coordinates.
// Local +Z rotates via rotation.y = yaw to (sin(yaw), 0, cos(yaw)).
const DIR_VECTORS = {
  E: { dr: 0, dc: 1, vx: 1, vz: 0, yaw: Math.PI / 2 },   // Horizontal RIGHT (+X)
  W: { dr: 0, dc: -1, vx: -1, vz: 0, yaw: -Math.PI / 2 }, // Horizontal LEFT  (-X)
  S: { dr: 1, dc: 0, vx: 0, vz: 1, yaw: 0 },             // Vertical DOWN    (+Z)
  N: { dr: -1, dc: 0, vx: 0, vz: -1, yaw: Math.PI }      // Vertical UP      (-Z)
};

// Single source of truth for the 6-bay pickup tray texture and world-space slot geometry
// (Slots 0..3 = Normal parking; Slots 4 & 5 = Unlockable locked slots)
const PICKUP_TRAY_LAYOUT = {
  texW: 1024,
  texH: 256,
  padX: 32,
  gap: 15,
  slotW: (1024 - 32 * 2 - 15 * 5) / 6, // 147.5 px per slot
  slotY: 25,
  slotH: 196,
  topScreenY: 0.278,
  botScreenY: 0.367,
  midLeftScreenX: 0.128,
  midRightScreenX: 0.872
};

// Exact normalized coordinates derived directly from PICKUP_TRAY_LAYOUT
const PICKUP_SLOTS_NORM = Array.from({ length: 6 }, (_, i) => {
  const { texW, texH, padX, gap, slotW, slotY, slotH, topScreenY, botScreenY, midLeftScreenX, midRightScreenX } = PICKUP_TRAY_LAYOUT;
  const uLeft = (padX + i * (slotW + gap)) / texW;
  const uRight = (padX + i * (slotW + gap) + slotW) / texW;
  const vTop = slotY / texH;
  const vBot = (slotY + slotH) / texH;
  const spanX = midRightScreenX - midLeftScreenX;
  const spanY = botScreenY - topScreenY;
  const leftX = midLeftScreenX + uLeft * spanX;
  const rightX = midLeftScreenX + uRight * spanX;
  return {
    leftX,
    rightX,
    centerX: (leftX + rightX) * 0.5,
    topY: topScreenY + vTop * spanY,
    botY: topScreenY + vBot * spanY
  };
});

// Calibrated screen regions aligned strictly inside the concrete floor, connecting road & airport tarmac
const BG_REGIONS = {
  boardTopY: 0.424,
  boardBottomY: 0.888,
  boardLeftX: 0.085,
  boardRightX: 0.915,

  // Center of the dedicated connecting driving lane between the 6 parking slots (0.367) and main lot (0.422)
  roadLaneY: 0.395,

  // Passenger queue path: starts inside the aeroplane entrance door -> descends airplane stairs -> centered horizontal waiting row
  // Left/right bounds stay strictly clear of both airport lamp posts and flower planters
  queueFrontY: 0.246,
  queueStartX: 0.155,
  queueEndX: 0.860,
  queueStairFootX: 0.614,
  barrierStartX: 0.355,
  barrierEndX: 0.885,
  barrierY: 0.266,
  aircraftDoorX: 0.554,
  aircraftDoorY: 0.148
};

// Brisk continuous passenger walking speed multiplier (stair descent & tarmac queue flow)
const PASSENGER_SPEED_MULTIPLIER = 1.48;
// Original natural passenger boarding speed & cadence into parked vehicles (decoupled from faster walking speed)
const PASSENGER_BOARDING_COOLDOWN_SEC = 0.16;
const PASSENGER_BOARDING_DURATION_SEC = 0.44;
const MAX_CONCURRENT_BOARDING_PASSENGERS = 3;

const NOOP_RAYCAST = () => {};

function notifyAndroid(method, payload) {
  try {
    if (window.AndroidBridge && typeof window.AndroidBridge[method] === 'function') {
      const arg = typeof payload === 'string' ? payload : JSON.stringify(payload);
      window.AndroidBridge[method](arg);
    }
  } catch (e) {
    console.warn('Bridge call failed:', method, e);
  }
}

/**
 * Premium 3D beveled directional roof arrow: crisp white-to-ice gradient face,
 * subtle inner 3D bevel rim, bold obsidian outline (#080E1B), and soft drop shadow.
 */
function createCrispRoofArrowAsset() {
  const size = 256;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, size, size);

  const traceArrow = (ox = 0, oy = 0) => {
    ctx.beginPath();
    ctx.moveTo(128 + ox, 224 + oy); // Tip -> local +Z forward
    ctx.lineTo(216 + ox, 122 + oy);
    ctx.lineTo(165 + ox, 122 + oy);
    ctx.lineTo(165 + ox, 34 + oy);
    ctx.lineTo(91 + ox, 34 + oy);
    ctx.lineTo(91 + ox, 122 + oy);
    ctx.lineTo(40 + ox, 122 + oy);
    ctx.closePath();
  };

  // Soft contact shadow for elevated 3D depth
  ctx.save();
  ctx.filter = 'blur(7px)';
  traceArrow(0, 10);
  ctx.fillStyle = 'rgba(5, 10, 22, 0.52)';
  ctx.fill();
  ctx.restore();

  // Subtle 3D bottom extrusion lip
  traceArrow(0, 6);
  ctx.lineJoin = 'round';
  ctx.lineCap = 'round';
  ctx.lineWidth = 30;
  ctx.strokeStyle = '#070D18';
  ctx.stroke();

  // Bold dark obsidian outer border matching high-contrast vehicle arrows
  traceArrow(0, 0);
  ctx.lineWidth = 28;
  ctx.strokeStyle = '#0A1220';
  ctx.stroke();

  // Crisp pure top-lit white 3D gradient fill
  const faceGrad = ctx.createLinearGradient(0, 32, 0, 224);
  faceGrad.addColorStop(0.0, '#FFFFFF');
  faceGrad.addColorStop(0.68, '#F8FBFF');
  faceGrad.addColorStop(1.0, '#E3EDF9');
  ctx.fillStyle = faceGrad;
  ctx.fill();

  // Sharp inner white bevel rim highlight
  ctx.save();
  ctx.clip();
  traceArrow(0, -3);
  ctx.lineWidth = 5;
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.96)';
  ctx.stroke();
  ctx.restore();

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.generateMipmaps = true;
  tex.minFilter = THREE.LinearMipmapLinearFilter;
  tex.magFilter = THREE.LinearFilter;
  tex.anisotropy = 4;
  tex.needsUpdate = true;

  const geo = new THREE.PlaneGeometry(1, 1);
  geo.rotateX(-Math.PI / 2);

  const mat = new THREE.MeshBasicMaterial({
    map: tex,
    transparent: true,
    alphaTest: 0.08,
    depthWrite: false,
    polygonOffset: true,
    polygonOffsetFactor: -2,
    polygonOffsetUnits: -2
  });

  return { geo, mat, tex };
}

/**
 * Refined multi-layered soft automotive contact shadow & tyre ambient occlusion
 * so every 3D vehicle sits naturally grounded on the concrete deck with soft, non-harsh depth.
 */
function createContactShadowAsset() {
  const size = 256;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, size, size);

  const drawRoundedRect = (x, y, w, h, r) => {
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.lineTo(x + w - r, y);
    ctx.quadraticCurveTo(x + w, y, x + w, y + r);
    ctx.lineTo(x + w, y + h - r);
    ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
    ctx.lineTo(x + r, y + h);
    ctx.quadraticCurveTo(x, y + h, x, y + h - r);
    ctx.lineTo(x, y + r);
    ctx.quadraticCurveTo(x, y, x + r, y);
    ctx.closePath();
  };

  // Layer 1: Wide soft ambient occlusion halo hugging the entire vehicle perimeter
  ctx.save();
  ctx.filter = 'blur(20px)';
  ctx.fillStyle = 'rgba(14, 20, 34, 0.24)';
  drawRoundedRect(26, 24, 204, 208, 52);
  ctx.fill();
  ctx.restore();

  // Layer 2: Soft directional daylight drop shadow offset slightly away from key sun (+X,+Z -> -X,-Z)
  ctx.save();
  ctx.filter = 'blur(13px)';
  ctx.fillStyle = 'rgba(12, 18, 30, 0.34)';
  drawRoundedRect(36, 30, 178, 192, 42);
  ctx.fill();
  ctx.restore();

  // Layer 3: Smooth mid underbody chassis ambient occlusion
  ctx.save();
  ctx.filter = 'blur(8px)';
  ctx.fillStyle = 'rgba(10, 15, 26, 0.48)';
  drawRoundedRect(48, 40, 160, 176, 34);
  ctx.fill();
  ctx.restore();

  // Layer 4: Grounded underbody core shadow (soft, never harsh solid black)
  ctx.save();
  ctx.filter = 'blur(4.5px)';
  ctx.fillStyle = 'rgba(8, 12, 22, 0.62)';
  drawRoundedRect(60, 52, 136, 152, 26);
  ctx.fill();
  ctx.restore();

  // Layer 5: Subtle wheel-arch ambient occlusion bloom + crisp tyre contact pads at all 4 corners
  const tyrePads = [
    [40, 60, 26, 44],
    [190, 60, 26, 44],
    [40, 152, 26, 44],
    [190, 152, 26, 44]
  ];
  ctx.save();
  ctx.filter = 'blur(7px)';
  ctx.fillStyle = 'rgba(10, 16, 28, 0.34)';
  for (const [tx, ty, tw, th] of tyrePads) {
    drawRoundedRect(tx - 4, ty - 4, tw + 8, th + 8, 12);
    ctx.fill();
  }
  ctx.restore();

  ctx.save();
  ctx.filter = 'blur(3.2px)';
  ctx.fillStyle = 'rgba(6, 10, 18, 0.72)';
  for (const [tx, ty, tw, th] of tyrePads) {
    drawRoundedRect(tx, ty, tw, th, 9);
    ctx.fill();
  }
  ctx.restore();

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = 4;

  const geo = new THREE.PlaneGeometry(1, 1);
  geo.rotateX(-Math.PI / 2);

  const mat = new THREE.MeshBasicMaterial({
    map: tex,
    transparent: true,
    opacity: 0.86,
    depthWrite: false,
    polygonOffset: true,
    polygonOffsetFactor: -1,
    polygonOffsetUnits: -1
  });
  return { geo, mat, tex };
}

/**
 * Soft radial contact shadow under passenger feet (opacity 0.72).
 */
function createRoundShadowAsset() {
  const size = 128;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  const grad = ctx.createRadialGradient(size / 2, size / 2, 8, size / 2, size / 2, size / 2);
  grad.addColorStop(0.0, 'rgba(6, 10, 22, 0.92)');
  grad.addColorStop(0.45, 'rgba(8, 13, 26, 0.56)');
  grad.addColorStop(0.76, 'rgba(10, 16, 30, 0.18)');
  grad.addColorStop(1.0, 'rgba(10, 16, 30, 0.0)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, size, size);

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;

  const geo = new THREE.PlaneGeometry(1, 1);
  geo.rotateX(-Math.PI / 2);

  const mat = new THREE.MeshBasicMaterial({
    map: tex,
    transparent: true,
    opacity: 0.72,
    depthWrite: false,
    polygonOffset: true,
    polygonOffsetFactor: -1,
    polygonOffsetUnits: -1
  });
  return { geo, mat, tex };
}

/**
 * Glowing selection halo for interactive VIP Clear mode on blocked vehicles.
 */
function createClearHaloAsset() {
  const size = 128;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, size, size);

  const drawRR = (x, y, w, h, r) => {
    ctx.beginPath();
    ctx.moveTo(x + r, y);
    ctx.lineTo(x + w - r, y);
    ctx.quadraticCurveTo(x + w, y, x + w, y + r);
    ctx.lineTo(x + w, y + h - r);
    ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
    ctx.lineTo(x + r, y + h);
    ctx.quadraticCurveTo(x, y + h, x, y + h - r);
    ctx.lineTo(x, y + r);
    ctx.quadraticCurveTo(x, y, x + r, y);
    ctx.closePath();
  };

  ctx.save();
  ctx.filter = 'blur(5px)';
  drawRR(14, 14, 100, 100, 24);
  ctx.strokeStyle = 'rgba(255, 214, 10, 0.95)';
  ctx.lineWidth = 10;
  ctx.stroke();
  ctx.restore();

  drawRR(14, 14, 100, 100, 24);
  ctx.strokeStyle = '#FFF06B';
  ctx.lineWidth = 5;
  ctx.stroke();

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  const geo = new THREE.PlaneGeometry(1, 1);
  geo.rotateX(-Math.PI / 2);
  const mat = new THREE.MeshBasicMaterial({
    map: tex,
    transparent: true,
    opacity: 0.92,
    depthWrite: false
  });
  return { geo, mat, tex };
}

/**
 * Rich 128px 7-lobe volumetric soft smoke cloud texture for visible, natural exhaust, braking & collision plumes.
 */
function createSmokePuffTexture() {
  const size = 128;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, size, size);

  const lobes = [
    { x: 64, y: 64, r: 50, a: 0.72 },
    { x: 46, y: 58, r: 36, a: 0.56 },
    { x: 82, y: 60, r: 35, a: 0.54 },
    { x: 62, y: 44, r: 34, a: 0.52 },
    { x: 66, y: 82, r: 33, a: 0.44 },
    { x: 48, y: 76, r: 28, a: 0.38 },
    { x: 80, y: 46, r: 27, a: 0.36 }
  ];
  for (const lb of lobes) {
    const grad = ctx.createRadialGradient(lb.x, lb.y, 3, lb.x, lb.y, lb.r);
    grad.addColorStop(0.0, `rgba(255, 255, 255, ${lb.a})`);
    grad.addColorStop(0.45, `rgba(242, 246, 251, ${lb.a * 0.62})`);
    grad.addColorStop(0.78, `rgba(220, 228, 238, ${lb.a * 0.22})`);
    grad.addColorStop(1.0, 'rgba(210, 218, 228, 0.0)');
    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.arc(lb.x, lb.y, lb.r, 0, Math.PI * 2);
    ctx.fill();
  }

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.needsUpdate = true;
  return tex;
}

/**
 * Crisp 64px glowing 4-point star sparkle texture for passenger collection & vehicle exit bursts.
 */
function createSparkleTexture() {
  const size = 64;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, size, size);

  const cx = size / 2;
  const cy = size / 2;

  // Soft outer halo
  const halo = ctx.createRadialGradient(cx, cy, 2, cx, cy, 28);
  halo.addColorStop(0.0, 'rgba(255, 255, 255, 0.95)');
  halo.addColorStop(0.35, 'rgba(255, 255, 255, 0.45)');
  halo.addColorStop(1.0, 'rgba(255, 255, 255, 0.0)');
  ctx.fillStyle = halo;
  ctx.fillRect(0, 0, size, size);

  // Crisp 4-point star core
  ctx.fillStyle = '#FFFFFF';
  ctx.beginPath();
  for (let i = 0; i < 8; i++) {
    const r = i % 2 === 0 ? 26 : 7;
    const ang = (i * Math.PI) / 4;
    const x = cx + Math.cos(ang) * r;
    const y = cy + Math.sin(ang) * r;
    if (i === 0) ctx.moveTo(x, y);
    else ctx.lineTo(x, y);
  }
  ctx.closePath();
  ctx.fill();

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.needsUpdate = true;
  return tex;
}

function shortestAngleDelta(from, to) {
  let diff = ((to - from + Math.PI) % (Math.PI * 2)) - Math.PI;
  if (diff < -Math.PI) diff += Math.PI * 2;
  return diff;
}

function expAlpha(rate, dt) {
  return 1 - Math.exp(-rate * dt);
}

class AirportParking3DEngine {
  constructor() {
    this.stage = document.getElementById('stage');
    this.canvas = document.getElementById('viewport');
    this.showBounds = false;
    this.paused = false;
    this.inputBlocked = true; // Blocked during initial loading screen until dismissed
    this.rafId = 0;

    this.levelData = null;
    this.activeSessionId = 0;
    this.isLoadingLevel = false;
    this.levelReady = false;
    this.gridCols = 9;
    this.gridRows = 9;
    this.gridSize = 9;
    this.unlockedBays = 4;
    this.pickupSlots = [null, null, null, null, null, null];

    this.vehicles = new Map();
    this.passengers = [];
    this.boardingPassengers = [];
    this.boardingCooldown = 0;
    this.moveHistory = [];
    this.movesCount = 0;
    this.earnedCoinsTotal = 0;
    this.clearModeActive = false;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;
    this.uniformBadgeWorldY = 0.44;
    this._lastStateKey = '';

    this.groundPlane = new THREE.Plane(new THREE.Vector3(0, 1, 0), 0);
    this.raycaster = new THREE.Raycaster();
    this.boardBounds = null;
    this.pickupSlotMetrics = [];
    this.lockedSlotMeshes = new Map();
    this.lockedSlotBounds = new Map();
    this.pressedLockedSlots = new Set();
    this.cellUnit = 1.10;

    // Reusable scratch vectors, boxes & planes (zero per-frame heap allocations)
    this._tmpVecA = new THREE.Vector3();
    this._tmpVecB = new THREE.Vector3();
    this._tmpVecC = new THREE.Vector3();
    this._tmpBoxA = new THREE.Box3();
    this._tmpBoxB = new THREE.Box3();
    this._tmpPlane = new THREE.Plane(new THREE.Vector3(0, 1, 0), 0);
    this._ndc = new THREE.Vector2();

    // Cached raycast pick meshes, capacity badge cache & 3D passenger pool
    this._activePickMeshes = [];
    this._pickMeshesDirty = true;
    this.passengerPool = new Map();
    this.badgeTextureCache = new Map();

    // Pointer state (strictly per-pointerId to prevent multi-touch/neighbour confusion)
    this.activePointerId = null;
    this.pointerDown = null;
    this.pressedVehicle = null;
    this.pointerDownTime = 0;
    this.dragVehicle = null;
    this.dragHandled = false;

    // Shared GPU assets
    this.arrowAsset = createCrispRoofArrowAsset();
    this.shadowAsset = createContactShadowAsset();
    this.roundShadowAsset = createRoundShadowAsset();
    this.clearHaloAsset = createClearHaloAsset();
    this.smokeTex = createSmokePuffTexture();
    this.sparkleTex = createSparkleTexture();
    this.passengerGeo = this.createPassengerGeometries();
    this.passengerMats = this.createPassengerMaterials();
    this._vehicleHitGeo = new THREE.BoxGeometry(1, 1, 1);
    this._vehicleHitMat = new THREE.MeshBasicMaterial({
      transparent: true,
      opacity: 0,
      depthWrite: false,
      colorWrite: false
    });
    this._parkedNeedColors = new Set();
    this._loadSeq = 0;
    this.horizontalSlotCount = 14;
    this.stairStartIdx = 19;

    this.initRenderer();
    this.initScene();
    this.initEffectPools();
    this.calibrateLayoutToBackground();

    this.assetManager = new VehicleAssetManager((snapshot) => {
      notifyAndroid('onAssetStatusChanged', snapshot);
    });
    // Progressive non-blocking background warm-up after engineReady so cold start never stalls
    setTimeout(() => {
      this.assetManager.preloadAllVehicleModels((loaded, total) => {
        notifyAndroid('onPreloadProgress', { loaded, total });
      });
    }, 120);

    this.bindPointerEvents();
    this.bindResize();
    this.clock = new THREE.Clock();
    this.animate = this.animate.bind(this);
    this.startLoop();

    notifyAndroid('onEngineReady', { ready: true });
  }

  initRenderer() {
    try {
      this.renderer = new THREE.WebGLRenderer({
        canvas: this.canvas,
        antialias: true,
        alpha: true,
        stencil: false,
        powerPreference: 'high-performance'
      });
    } catch (err) {
      const box = document.getElementById('webgl-error');
      const msg = document.getElementById('webgl-error-msg');
      box.style.display = 'flex';
      msg.textContent = `WebGL initialization failed: ${err?.message || err}`;
      notifyAndroid('onEngineError', { message: String(err) });
      throw err;
    }

    // Handle WebGL context loss gracefully without hanging or crashing the WebView
    this.canvas.addEventListener('webglcontextlost', (e) => {
      e.preventDefault();
      this.paused = true;
      if (this.rafId) {
        cancelAnimationFrame(this.rafId);
        this.rafId = 0;
      }
    }, false);
    this.canvas.addEventListener('webglcontextrestored', () => {
      this.paused = false;
      this.clock.getDelta();
      this.startLoop();
    }, false);

    this.renderer.setClearColor(0x000000, 0);
    // Crisp 2.0x max pixel ratio for sharp 3D toy vehicles & passengers while avoiding 3x WebView OOM
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2.0));
    this.renderer.setSize(this.stage.clientWidth, this.stage.clientHeight, false);
    // Adaptive shadow quality: Safe/Low on mobile WebView paired with 0.82-opacity vehicle & 0.72-opacity passenger contact shadows
    this.renderer.shadowMap.enabled = false;
    this.renderer.toneMapping = THREE.NeutralToneMapping;
    this.renderer.toneMappingExposure = 1.08;
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;
  }

  /**
   * High-contrast sunny automotive studio PMREM reflection map so curved 3D hoods,
   * fenders, chrome rims, and windshields catch razor-sharp liquid-gloss reflections.
   * Immediately disposes all temporary geometries/materials so GPU memory stays minimal.
   */
  buildAutomotiveStudioEnvMap() {
    const pmrem = new THREE.PMREMGenerator(this.renderer);
    const envScene = new THREE.Scene();
    envScene.background = new THREE.Color(0x5b96d6);

    const tempResources = [];
    const addPanel = (w, h, color, pos, rotX = 0, lookAtCenter = false) => {
      const geo = new THREE.PlaneGeometry(w, h);
      const mat = new THREE.MeshBasicMaterial({ color });
      const mesh = new THREE.Mesh(geo, mat);
      mesh.position.set(pos[0], pos[1], pos[2]);
      if (lookAtCenter) mesh.lookAt(0, 0, 0);
      else mesh.rotation.x = rotX;
      envScene.add(mesh);
      tempResources.push(geo, mat);
    };

    // Smooth, balanced studio softbox ribbons & natural concrete bounce for silky reflections without glare
    addPanel(56, 14, 0xf7fbff, [4, 17, 7], Math.PI / 2);
    addPanel(48, 11, 0xe4f3ff, [-5, 17, -9], Math.PI / 2);
    addPanel(32, 16, 0xfffcf2, [19, 14, 13], 0, true);
    addPanel(28, 14, 0xd8efff, [-19, 13, -7], 0, true);
    addPanel(28, 11, 0xf4f9ff, [0, 11, 21], 0, true);
    addPanel(82, 82, 0x4b5563, [0, -4, 0], -Math.PI / 2);

    const rt = pmrem.fromScene(envScene, 0.024);
    for (const res of tempResources) res.dispose();
    pmrem.dispose();
    return rt.texture;
  }

  initScene() {
    this.scene = new THREE.Scene();
    this.scene.background = null;
    this.scene.environment = this.buildAutomotiveStudioEnvMap();

    const w = this.stage.clientWidth || window.innerWidth;
    const h = this.stage.clientHeight || window.innerHeight;

    this.camera = new THREE.PerspectiveCamera(28, w / h, 0.5, 160);
    this.camera.position.set(0, 34, 18.5);
    this.camera.lookAt(0, 0, -1.2);
    this.camera.updateMatrixWorld(true);

    // Consistent bright daytime lighting rig with natural concrete bounce and crisp non-overexposed highlights
    const hemi = new THREE.HemisphereLight(0xf0f8ff, 0x4b5563, 0.76);
    this.scene.add(hemi);

    const sun = new THREE.DirectionalLight(0xfffdf5, 2.25);
    sun.position.set(9.5, 22, 10.5);
    this.scene.add(sun);

    const rimFill = new THREE.DirectionalLight(0xd6eeff, 0.88);
    rimFill.position.set(-11, 14, -7);
    this.scene.add(rimFill);

    const frontAccent = new THREE.DirectionalLight(0xfff8ee, 0.42);
    frontAccent.position.set(-6, 10, 14);
    this.scene.add(frontAccent);

    this.boardDecorGroup = new THREE.Group();
    this.lockedSlotsGroup = new THREE.Group();
    this.vehiclesGroup = new THREE.Group();
    this.passengersGroup = new THREE.Group();
    this.barrierGroup = new THREE.Group();
    this.effectsGroup = new THREE.Group();
    this.scene.add(this.boardDecorGroup);
    this.scene.add(this.lockedSlotsGroup);
    this.scene.add(this.vehiclesGroup);
    this.scene.add(this.passengersGroup);
    this.scene.add(this.barrierGroup);
    this.scene.add(this.effectsGroup);
  }

  initEffectPools() {
    // Lean 80-sprite zero-allocation smoke pool (visible billowing smoke with low draw/memory overhead)
    this.smokePool = [];
    for (let i = 0; i < 80; i++) {
      const mat = new THREE.SpriteMaterial({
        map: this.smokeTex,
        color: 0xeaf0f6,
        transparent: true,
        opacity: 0,
        depthWrite: false
      });
      const sprite = new THREE.Sprite(mat);
      sprite.raycast = NOOP_RAYCAST;
      sprite.visible = false;
      sprite.renderOrder = 6;
      this.effectsGroup.add(sprite);
      this.smokePool.push({
        sprite,
        mat,
        active: false,
        life: 0,
        maxLife: 0.68,
        vx: 0,
        vy: 0,
        vz: 0,
        drag: 1.5,
        startScale: 0.36,
        endScale: 1.48,
        peakOpacity: 0.66,
        rotSpeed: 0
      });
    }
    this.smokeCursor = 0;

    // Impact flash & subtle metallic impact flecks for blocked collisions
    this.sparkPool = [];
    for (let i = 0; i < 14; i++) {
      const mat = new THREE.SpriteMaterial({
        map: this.smokeTex,
        color: 0xfff4d6,
        transparent: true,
        opacity: 0,
        depthWrite: false
      });
      const sprite = new THREE.Sprite(mat);
      sprite.raycast = NOOP_RAYCAST;
      sprite.visible = false;
      sprite.renderOrder = 7;
      this.effectsGroup.add(sprite);
      this.sparkPool.push({
        sprite,
        mat,
        active: false,
        life: 0,
        maxLife: 0.22,
        vx: 0,
        vy: 0,
        vz: 0,
        baseScale: 0.20
      });
    }
    this.sparkCursor = 0;

    // 48-sprite zero-allocation celebration sparkle pool (passenger boarding pop + vehicle exit bursts)
    this.sparklePool = [];
    for (let i = 0; i < 48; i++) {
      const mat = new THREE.SpriteMaterial({
        map: this.sparkleTex,
        color: 0xffe44d,
        transparent: true,
        opacity: 0,
        depthWrite: false
      });
      const sprite = new THREE.Sprite(mat);
      sprite.raycast = NOOP_RAYCAST;
      sprite.visible = false;
      sprite.renderOrder = 9;
      this.effectsGroup.add(sprite);
      this.sparklePool.push({
        sprite,
        mat,
        active: false,
        life: 0,
        maxLife: 0.45,
        vx: 0,
        vy: 0,
        vz: 0,
        baseScale: 0.34,
        rotSpeed: 0
      });
    }
    this.sparkleCursor = 0;
  }

  clearActiveEffects() {
    if (this.smokePool) {
      for (let i = 0; i < this.smokePool.length; i++) {
        const p = this.smokePool[i];
        p.active = false;
        p.sprite.visible = false;
        p.mat.opacity = 0;
      }
    }
    if (this.sparkPool) {
      for (let i = 0; i < this.sparkPool.length; i++) {
        const sp = this.sparkPool[i];
        sp.active = false;
        sp.sprite.visible = false;
        sp.mat.opacity = 0;
      }
    }
    if (this.sparklePool) {
      for (let i = 0; i < this.sparklePool.length; i++) {
        const s = this.sparklePool[i];
        s.active = false;
        s.sprite.visible = false;
        s.mat.opacity = 0;
      }
    }
  }

  /**
   * Joyful lightweight star/sparkle burst for passenger collection, full vehicle exit, or level clear.
   */
  spawnCelebrationSparkles(worldPos, hexColor = 0xffe44d, count = 8, spread = 1.6, baseScale = 0.38) {
    if (!this.sparklePool) return;
    const accentColors = [hexColor, 0xffffff, 0xffe84d];
    for (let i = 0; i < count; i++) {
      const s = this.sparklePool[this.sparkleCursor];
      this.sparkleCursor = (this.sparkleCursor + 1) % this.sparklePool.length;
      const angle = (i / Math.max(1, count)) * Math.PI * 2 + (Math.random() - 0.5) * 0.45;
      const speed = spread * (0.55 + Math.random() * 0.65);

      s.active = true;
      s.life = 0;
      s.maxLife = 0.38 + Math.random() * 0.24;
      s.baseScale = baseScale * (0.78 + Math.random() * 0.45);
      s.mat.color.setHex(accentColors[i % accentColors.length]);
      s.mat.rotation = Math.random() * Math.PI;
      s.rotSpeed = (Math.random() - 0.5) * 6.5;
      s.sprite.visible = true;
      s.sprite.position.set(
        worldPos.x + (Math.random() - 0.5) * 0.28,
        (worldPos.y || 0.55) + 0.15 + Math.random() * 0.22,
        worldPos.z + (Math.random() - 0.5) * 0.28
      );
      s.vx = Math.cos(angle) * speed;
      s.vy = 1.45 + Math.random() * 1.15;
      s.vz = Math.sin(angle) * speed;
      s.sprite.scale.setScalar(s.baseScale * 0.4);
      s.mat.opacity = 1.0;
    }
  }

  /**
   * Rich, visibly billowing yet soft automotive tyre & exhaust smoke clouds behind moving vehicles.
   * Modes: 'drive' (steady trail), 'launch' (initial acceleration plume), 'brake' (pickup-bay stop puff).
   */
  spawnTyreSmoke(vehicle, dirX, dirZ, count = 3, mode = 'drive') {
    const isLaunch = mode === true || mode === 'launch';
    const isBrake = mode === 'brake';
    const scaleMul = vehicle.root.scale.x || 1.0;
    const unit = this.vehicleUnit || this.cellUnit;
    const rearOffset = (vehicle.scaledSize.length * unit * scaleMul) * (isBrake ? 0.36 : 0.48);
    const tyreHalfTrack = Math.max(0.20, (vehicle.scaledSize.width * unit * scaleMul) * 0.30);
    const pos = vehicle.root.position;
    const exhaustShades = [0xf2f6fa, 0xe4ebf2, 0xd8e0ea, 0xcbd4df];

    for (let i = 0; i < count; i++) {
      const p = this.smokePool[this.smokeCursor];
      this.smokeCursor = (this.smokeCursor + 1) % this.smokePool.length;

      const sideFactor = i % 2 === 0 ? -1 : 1;
      const side = sideFactor * tyreHalfTrack * (0.68 + Math.random() * 0.48);
      const perpX = -dirZ * side;
      const perpZ = dirX * side;
      const trailJitter = isLaunch ? Math.random() * 0.22 : Math.random() * 0.14;

      p.active = true;
      p.life = 0;
      p.maxLife = isLaunch
        ? (0.72 + Math.random() * 0.22)
        : (isBrake ? (0.56 + Math.random() * 0.18) : (0.62 + Math.random() * 0.20));
      p.drag = isBrake ? 2.2 : 1.55;
      p.mat.color.setHex(exhaustShades[i % exhaustShades.length]);
      p.mat.rotation = Math.random() * Math.PI * 2;
      p.rotSpeed = (Math.random() - 0.5) * 1.5;
      p.sprite.visible = true;
      p.sprite.position.set(
        pos.x - dirX * (rearOffset + trailJitter) + perpX + (Math.random() - 0.5) * 0.12,
        0.18 + Math.random() * 0.10,
        pos.z - dirZ * (rearOffset + trailJitter) + perpZ + (Math.random() - 0.5) * 0.12
      );
      const speedMul = isLaunch ? 1.32 : (isBrake ? 0.85 : 1.0);
      p.vx = (-dirX * (0.72 + Math.random() * 0.44) + (Math.random() - 0.5) * 0.50) * speedMul;
      p.vy = (0.76 + Math.random() * 0.42) * speedMul;
      p.vz = (-dirZ * (0.72 + Math.random() * 0.44) + (Math.random() - 0.5) * 0.50) * speedMul;
      p.startScale = isLaunch ? (0.42 + Math.random() * 0.10) : (isBrake ? 0.34 : (0.36 + Math.random() * 0.08));
      p.endScale = isLaunch ? (1.62 + Math.random() * 0.22) : (isBrake ? 1.32 : (1.46 + Math.random() * 0.20));
      p.peakOpacity = isLaunch ? 0.76 : (isBrake ? 0.62 : 0.68);
      p.sprite.scale.setScalar(p.startScale);
      p.mat.opacity = 0.01;
    }
  }

  /**
   * Rich natural grey/white collision smoke cloud + subtle fine metallic flecks at bumper impact.
   */
  spawnImpactBurst(worldPos, dirX = 0, dirZ = 0) {
    const collisionShades = [0xedf1f6, 0xdde4ec, 0xcdd6e0, 0xbfc8d4, 0xe4eaf1, 0xd2dae3];
    const puffCount = 11;
    for (let i = 0; i < puffCount; i++) {
      const p = this.smokePool[this.smokeCursor];
      this.smokeCursor = (this.smokeCursor + 1) % this.smokePool.length;
      const angle = (i / puffCount) * Math.PI * 2 + (Math.random() - 0.5) * 0.38;
      const spread = 0.62 + Math.random() * 0.62;

      p.active = true;
      p.life = 0;
      p.maxLife = 0.64 + Math.random() * 0.26;
      p.drag = 2.3;
      p.mat.color.setHex(collisionShades[i % collisionShades.length]);
      p.mat.rotation = Math.random() * Math.PI * 2;
      p.rotSpeed = (Math.random() - 0.5) * 1.9;
      p.sprite.visible = true;
      p.sprite.position.set(
        worldPos.x + (Math.random() - 0.5) * 0.18,
        0.32 + Math.random() * 0.14,
        worldPos.z + (Math.random() - 0.5) * 0.18
      );
      p.vx = Math.cos(angle) * spread - dirX * 0.24;
      p.vy = 0.92 + Math.random() * 0.56;
      p.vz = Math.sin(angle) * spread - dirZ * 0.24;
      p.startScale = 0.38 + Math.random() * 0.14;
      p.endScale = 1.48 + Math.random() * 0.42;
      p.peakOpacity = 0.72 + Math.random() * 0.10;
      p.sprite.scale.setScalar(p.startScale);
      p.mat.opacity = 0.04;
    }

    // Subtle crisp impact flecks (small, understated, realistic)
    for (let i = 0; i < 6; i++) {
      const sp = this.sparkPool[this.sparkCursor];
      this.sparkCursor = (this.sparkCursor + 1) % this.sparkPool.length;
      const angle = (i / 6) * Math.PI * 2 + Math.random() * 0.5;
      sp.active = true;
      sp.life = 0;
      sp.maxLife = 0.19 + Math.random() * 0.07;
      sp.baseScale = 0.18 + Math.random() * 0.06;
      sp.sprite.visible = true;
      sp.sprite.position.set(worldPos.x, 0.44, worldPos.z);
      sp.vx = Math.cos(angle) * (1.8 + Math.random() * 0.9);
      sp.vy = 1.5 + Math.random() * 0.7;
      sp.vz = Math.sin(angle) * (1.8 + Math.random() * 0.9);
      sp.sprite.scale.setScalar(sp.baseScale);
      sp.mat.opacity = 0.85;
    }
  }

  screenNormToGround(nx, ny) {
    this._ndc.set(nx * 2 - 1, -(ny * 2 - 1));
    this.raycaster.setFromCamera(this._ndc, this.camera);
    const out = new THREE.Vector3();
    this.raycaster.ray.intersectPlane(this.groundPlane, out);
    return out;
  }

  screenNormToPlaneY(nx, ny, planeY) {
    this._ndc.set(nx * 2 - 1, -(ny * 2 - 1));
    this.raycaster.setFromCamera(this._ndc, this.camera);
    this._tmpPlane.constant = -planeY;
    const out = new THREE.Vector3();
    this.raycaster.ray.intersectPlane(this._tmpPlane, out);
    out.y = planeY;
    return out;
  }

  sampleQueuePath(floatIdx, outVec) {
    const pts = this.queuePoints;
    const total = pts.length;
    if (total === 0) {
      outVec.copy(this.aircraftDoorPos || new THREE.Vector3());
      return outVec;
    }
    if (floatIdx <= 0) {
      outVec.copy(pts[0]);
      return outVec;
    }
    if (floatIdx >= total) {
      outVec.copy(this.aircraftDoorPos);
      return outVec;
    }
    const base = Math.floor(floatIdx);
    const frac = floatIdx - base;
    const pA = pts[base];
    const pB = base + 1 < total ? pts[base + 1] : this.aircraftDoorPos;
    outVec.lerpVectors(pA, pB, frac);
    return outVec;
  }

  calibrateLayoutToBackground() {
    const w = this.stage.clientWidth || window.innerWidth;
    const h = this.stage.clientHeight || window.innerHeight;
    this.camera.aspect = w / h;
    this.camera.updateProjectionMatrix();
    this.camera.updateMatrixWorld(true);

    const topLeft = this.screenNormToGround(BG_REGIONS.boardLeftX, BG_REGIONS.boardTopY);
    const topRight = this.screenNormToGround(BG_REGIONS.boardRightX, BG_REGIONS.boardTopY);
    const botLeft = this.screenNormToGround(BG_REGIONS.boardLeftX, BG_REGIONS.boardBottomY);
    const botRight = this.screenNormToGround(BG_REGIONS.boardRightX, BG_REGIONS.boardBottomY);

    const avgWidth = ((topRight.x - topLeft.x) + (botRight.x - botLeft.x)) * 0.5;
    const depth = botLeft.z - topLeft.z;

    this.boardBounds = {
      width: avgWidth,
      depth,
      minX: -avgWidth / 2,
      maxX: avgWidth / 2,
      minZ: topLeft.z,
      maxZ: botLeft.z
    };

    const { cellW, cellD } = this.getCellSpan();
    this.cellUnit = Math.min(cellW, cellD);
    this.vehicleUnit = this.cellUnit * this.getResponsiveVehicleScaleFactor();

    // True axis-aligned world-space rectangle for the 6-bay pickup tray so perspective foreshortening
    // is distortion-free and all 6 bay centers + locked 3D panels align with mathematical precision.
    const { texW, texH, padX, gap, slotW, slotY, slotH, topScreenY, botScreenY, midLeftScreenX, midRightScreenX } = PICKUP_TRAY_LAYOUT;
    const trayMidY = (topScreenY + botScreenY) * 0.5;
    const trayLeftPt = this.screenNormToGround(midLeftScreenX, trayMidY);
    const trayRightPt = this.screenNormToGround(midRightScreenX, trayMidY);
    const trayTopPt = this.screenNormToGround(0.5, topScreenY);
    const trayBotPt = this.screenNormToGround(0.5, botScreenY);
    const trayHalfW = Math.max(Math.abs(trayLeftPt.x), Math.abs(trayRightPt.x));

    this.pickupTrayBounds = {
      minX: -trayHalfW,
      maxX: trayHalfW,
      minZ: trayTopPt.z,
      maxZ: trayBotPt.z,
      width: trayHalfW * 2,
      depth: trayBotPt.z - trayTopPt.z
    };

    const vTop = slotY / texH;
    const vBot = (slotY + slotH) / texH;
    const slotMinZ = this.pickupTrayBounds.minZ + vTop * this.pickupTrayBounds.depth;
    const slotMaxZ = this.pickupTrayBounds.minZ + vBot * this.pickupTrayBounds.depth;
    const slotCenterZ = (slotMinZ + slotMaxZ) * 0.5;
    const slotDepth = slotMaxZ - slotMinZ;

    this.pickupSlotMetrics = Array.from({ length: 6 }, (_, i) => {
      const uLeft = (padX + i * (slotW + gap)) / texW;
      const uRight = (padX + i * (slotW + gap) + slotW) / texW;
      const minX = this.pickupTrayBounds.minX + uLeft * this.pickupTrayBounds.width;
      const maxX = this.pickupTrayBounds.minX + uRight * this.pickupTrayBounds.width;
      return {
        minX,
        maxX,
        minZ: slotMinZ,
        maxZ: slotMaxZ,
        center: new THREE.Vector3((minX + maxX) * 0.5, 0, slotCenterZ),
        width: maxX - minX,
        depth: slotDepth
      };
    });

    this.roadLaneZ = this.screenNormToGround(0.5, BG_REGIONS.roadLaneY).z;

    // Aeroplane entrance door origin (exact measured doorway at top of aircraft stairs in bg_airport.jpg)
    this.aircraftDoorPos = this.screenNormToPlaneY(
      BG_REGIONS.aircraftDoorX,
      BG_REGIONS.aircraftDoorY,
      1.16
    );

    // Continuous closely-spaced passenger queue path clear of left/right lamp posts:
    // Slots 0..13: Closely spaced horizontal waiting row across the terminal frontage (zero overlap, no big gaps)
    // Slots 14..18: Smooth closely-spaced back-tarmac connector behind the right half of the row
    // Slots 19..27: Single-file queue descending smoothly down the airplane staircase from the cabin door
    this.queuePoints = [];
    this.horizontalSlotCount = 14;
    for (let i = 0; i < this.horizontalSlotCount; i++) {
      const t = i / (this.horizontalSlotCount - 1);
      const nx = BG_REGIONS.queueStartX + t * (BG_REGIONS.queueEndX - BG_REGIONS.queueStartX);
      const pt = this.screenNormToGround(nx, BG_REGIONS.queueFrontY);
      pt.y = 0;
      this.queuePoints.push(pt);
    }

    const connectorStops = [
      { nx: 0.854, ny: 0.236, y: 0.0 },
      { nx: 0.806, ny: 0.231, y: 0.0 },
      { nx: 0.758, ny: 0.228, y: 0.0 },
      { nx: 0.710, ny: 0.226, y: 0.0 },
      { nx: 0.662, ny: 0.225, y: 0.0 }
    ];
    for (const cs of connectorStops) {
      this.queuePoints.push(this.screenNormToPlaneY(cs.nx, cs.ny, cs.y));
    }

    this.stairStartIdx = this.queuePoints.length; // index 19
    const stairStops = [
      { nx: 0.614, ny: 0.225, y: 0.00 },
      { nx: 0.607, ny: 0.216, y: 0.12 },
      { nx: 0.600, ny: 0.207, y: 0.26 },
      { nx: 0.593, ny: 0.198, y: 0.40 },
      { nx: 0.586, ny: 0.189, y: 0.54 },
      { nx: 0.579, ny: 0.180, y: 0.68 },
      { nx: 0.572, ny: 0.171, y: 0.82 },
      { nx: 0.565, ny: 0.162, y: 0.96 },
      { nx: 0.558, ny: 0.152, y: 1.10 }
    ];
    for (const st of stairStops) {
      this.queuePoints.push(this.screenNormToPlaneY(st.nx, st.ny, st.y));
    }

    this.buildQueueRopeBarrier();
    this.buildParkingSurfaceMarkings();
    this.buildConnectingDrivingLane();
    this.buildHorizontalRoadDivider();
    this.buildPickupBayStrip();
    this.buildLockedSlotPanels();
  }

  /**
   * Builds substantial polished platinum/silver stanchions (#C9D0D8 / #F4F6F8 / #737E8B)
   * with sculpted stepped weighted bases, collar rings, glossy spherical finials, and plush
   * draped deep burgundy/red velvet ropes (#A71935). Leaves the first 3 passengers 100% barrier-free.
   */
  buildQueueRopeBarrier() {
    if (!this.barrierGroup) return;
    while (this.barrierGroup.children.length > 0) {
      const child = this.barrierGroup.children[0];
      this.barrierGroup.remove(child);
    }

    const postCount = 6;
    const baseScale = Math.max(0.86, (this.boardBounds?.width || 9.5) * 0.132);
    const postH = 0.58 * baseScale;
    const postR = 0.042 * baseScale;
    const baseR = 0.158 * baseScale;
    const finialR = 0.068 * baseScale;

    // Polished platinum/silver metallic materials matching Image 2
    const platinumBodyMat = new THREE.MeshPhysicalMaterial({
      color: 0xc9d0d8,
      metalness: 0.92,
      roughness: 0.12,
      clearcoat: 1.0,
      clearcoatRoughness: 0.06,
      envMapIntensity: 1.95
    });
    const platinumHighlightMat = new THREE.MeshPhysicalMaterial({
      color: 0xf4f6f8,
      metalness: 0.95,
      roughness: 0.07,
      clearcoat: 1.0,
      clearcoatRoughness: 0.03,
      envMapIntensity: 2.25
    });
    const platinumShadowMat = new THREE.MeshStandardMaterial({
      color: 0x737e8b,
      metalness: 0.86,
      roughness: 0.24,
      envMapIntensity: 1.28
    });
    // Plush deep burgundy/red velvet rope material (#A71935)
    const redRopeMat = new THREE.MeshPhysicalMaterial({
      color: 0xa71935,
      emissive: 0x3b0612,
      emissiveIntensity: 0.18,
      metalness: 0.06,
      roughness: 0.40,
      sheen: 0.78,
      sheenColor: new THREE.Color(0xe34b67),
      clearcoat: 0.30,
      clearcoatRoughness: 0.32
    });

    const baseRimGeo = new THREE.CylinderGeometry(baseR * 0.96, baseR, 0.028 * baseScale, 20);
    const baseDomeGeo = new THREE.CylinderGeometry(baseR * 0.56, baseR * 0.94, 0.042 * baseScale, 20);
    const baseCollarGeo = new THREE.CylinderGeometry(postR * 1.48, baseR * 0.58, 0.030 * baseScale, 18);
    const postGeo = new THREE.CylinderGeometry(postR * 0.96, postR * 1.04, postH, 16);
    const ringCollarGeo = new THREE.TorusGeometry(postR * 1.24, postR * 0.26, 10, 18);
    ringCollarGeo.rotateX(Math.PI / 2);
    const neckCollarGeo = new THREE.CylinderGeometry(postR * 1.38, postR * 1.08, 0.040 * baseScale, 16);
    const finialGeo = new THREE.SphereGeometry(finialR, 18, 14);
    const claspGeo = new THREE.CylinderGeometry(0.038 * baseScale, 0.038 * baseScale, 0.056 * baseScale, 12);
    claspGeo.rotateZ(Math.PI / 2);

    const postTops = [];
    for (let i = 0; i < postCount; i++) {
      const t = i / (postCount - 1);
      const nx = BG_REGIONS.barrierStartX + t * (BG_REGIONS.barrierEndX - BG_REGIONS.barrierStartX);
      const groundPt = this.screenNormToGround(nx, BG_REGIONS.barrierY);

      const postGroup = new THREE.Group();
      postGroup.position.set(groundPt.x, 0, groundPt.z);

      // Soft elliptical ground shadow anchoring each heavy stanchion base
      const shadow = new THREE.Mesh(this.roundShadowAsset.geo, this.roundShadowAsset.mat);
      shadow.scale.set(baseR * 2.9, 1, baseR * 2.35);
      shadow.position.set(0.015 * baseScale, 0.009, 0.015 * baseScale);
      shadow.raycast = NOOP_RAYCAST;
      postGroup.add(shadow);

      // Sculpted 3-step weighted platinum base
      const baseRim = new THREE.Mesh(baseRimGeo, platinumShadowMat);
      baseRim.position.y = 0.014 * baseScale;
      baseRim.raycast = NOOP_RAYCAST;
      postGroup.add(baseRim);

      const baseDome = new THREE.Mesh(baseDomeGeo, platinumBodyMat);
      baseDome.position.y = 0.046 * baseScale;
      baseDome.raycast = NOOP_RAYCAST;
      postGroup.add(baseDome);

      const baseCollar = new THREE.Mesh(baseCollarGeo, platinumHighlightMat);
      baseCollar.position.y = 0.078 * baseScale;
      baseCollar.raycast = NOOP_RAYCAST;
      postGroup.add(baseCollar);

      // Polished vertical platinum shaft
      const pole = new THREE.Mesh(postGeo, platinumBodyMat);
      pole.position.y = postH * 0.5 + 0.068 * baseScale;
      pole.raycast = NOOP_RAYCAST;
      postGroup.add(pole);

      // Decorative metallic rope-attachment ring & recessed shadow groove
      const ropeHookY = postH * 0.85 + 0.068 * baseScale;
      const hookRing = new THREE.Mesh(ringCollarGeo, platinumShadowMat);
      hookRing.position.y = ropeHookY;
      hookRing.raycast = NOOP_RAYCAST;
      postGroup.add(hookRing);

      const neckCollar = new THREE.Mesh(neckCollarGeo, platinumBodyMat);
      neckCollar.position.y = postH + 0.045 * baseScale;
      neckCollar.raycast = NOOP_RAYCAST;
      postGroup.add(neckCollar);

      // Glossy bright platinum spherical ball finial (#F4F6F8)
      const finial = new THREE.Mesh(finialGeo, platinumHighlightMat);
      finial.position.y = postH + 0.095 * baseScale;
      finial.raycast = NOOP_RAYCAST;
      postGroup.add(finial);

      this.barrierGroup.add(postGroup);
      postTops.push(new THREE.Vector3(groundPt.x, ropeHookY, groundPt.z));
    }

    // Thick, lush deep burgundy velvet ropes (#A71935) draping smoothly between stanchions
    const ropeRadius = 0.032 * baseScale;
    const ropeSag = 0.195 * baseScale;
    for (let i = 0; i < postTops.length - 1; i++) {
      const p0 = postTops[i];
      const p2 = postTops[i + 1];
      const dir = new THREE.Vector3().subVectors(p2, p0);
      const span = dir.length();
      dir.normalize();
      const startPt = p0.clone().addScaledVector(dir, postR * 1.45);
      const endPt = p2.clone().addScaledVector(dir, -postR * 1.45);
      const mid = new THREE.Vector3(
        (startPt.x + endPt.x) * 0.5,
        Math.min(startPt.y, endPt.y) - ropeSag,
        (startPt.z + endPt.z) * 0.5 + 0.015 * baseScale
      );
      const curve = new THREE.QuadraticBezierCurve3(startPt, mid, endPt);
      const ropeGeo = new THREE.TubeGeometry(curve, 18, ropeRadius, 12, false);
      const ropeMesh = new THREE.Mesh(ropeGeo, redRopeMat);
      ropeMesh.raycast = NOOP_RAYCAST;
      this.barrierGroup.add(ropeMesh);

      // Soft ground shadow directly beneath the draped velvet rope
      const ropeShadow = new THREE.Mesh(this.roundShadowAsset.geo, this.roundShadowAsset.mat);
      ropeShadow.scale.set(span * 0.72, 1, 0.12 * baseScale);
      ropeShadow.position.set(mid.x, 0.008, mid.z + 0.035 * baseScale);
      ropeShadow.raycast = NOOP_RAYCAST;
      this.barrierGroup.add(ropeShadow);

      // Polished metallic rope snap-clasps at both ends
      for (const endPos of [startPt, endPt]) {
        const clasp = new THREE.Mesh(claspGeo, platinumHighlightMat);
        clasp.position.copy(endPos);
        clasp.raycast = NOOP_RAYCAST;
        this.barrierGroup.add(clasp);
      }
    }
  }

  /**
   * Generates a crisp, high-resolution 1024x1024 realistic deep charcoal blue-grey asphalt road texture:
   * Uniform fine mineral asphalt grain (#2A3547 / #313D51 / #38455A) with zero muddy blotches, stains, or cracks,
   * two clean vertical white dashed lane divider lines (#EEF3F8) splitting the road into 3 balanced lanes,
   * one centered bright white upward-pointing forward arrow, and subtle curb edge ambient occlusion.
   */
  getRealisticConcreteTexture() {
    if (this._concreteTex) return this._concreteTex;
    const size = 1024;
    const c = document.createElement('canvas');
    c.width = size;
    c.height = size;
    const ctx = c.getContext('2d');

    // Universal rounded-rect helper (avoids ctx.roundRect incompatibility on older Android WebViews)
    const fillRoundedRect = (x, y, w, h, r) => {
      const rr = Math.min(r, w * 0.5, h * 0.5);
      ctx.beginPath();
      ctx.moveTo(x + rr, y);
      ctx.lineTo(x + w - rr, y);
      ctx.quadraticCurveTo(x + w, y, x + w, y + rr);
      ctx.lineTo(x + w, y + h - rr);
      ctx.quadraticCurveTo(x + w, y + h, x + w - rr, y + h);
      ctx.lineTo(x + rr, y + h);
      ctx.quadraticCurveTo(x, y + h, x, y + h - rr);
      ctx.lineTo(x, y + rr);
      ctx.quadraticCurveTo(x, y, x + rr, y);
      ctx.closePath();
      ctx.fill();
    };

    // Clean, uniform deep charcoal blue-grey asphalt base (cool slate tint stays crisp under warm daylight)
    const baseGrad = ctx.createLinearGradient(0, 0, 0, size);
    baseGrad.addColorStop(0.0, '#2A3547');
    baseGrad.addColorStop(0.35, '#313D51');
    baseGrad.addColorStop(0.68, '#38455A');
    baseGrad.addColorStop(1.0, '#2E3A4D');
    ctx.fillStyle = baseGrad;
    ctx.fillRect(0, 0, size, size);

    // Subtle uniform daylight crown across road center (clean matte finish, zero blotches)
    const centerLift = ctx.createRadialGradient(
      size * 0.50, size * 0.50, size * 0.06,
      size * 0.50, size * 0.50, size * 0.66
    );
    centerLift.addColorStop(0.0, 'rgba(92, 110, 136, 0.11)');
    centerLift.addColorStop(0.65, 'rgba(56, 69, 90, 0.03)');
    centerLift.addColorStop(1.0, 'rgba(18, 24, 34, 0.12)');
    ctx.fillStyle = centerLift;
    ctx.fillRect(0, 0, size, size);

    let seed = 42197;
    const rand = () => {
      seed = (seed * 1664525 + 1013904223) >>> 0;
      return seed / 4294967296;
    };

    // Layer 1: Uniform fine-grain crushed-stone asphalt mineral aggregate texture (clean, modern pavement)
    for (let i = 0; i < 32000; i++) {
      const x = rand() * size;
      const y = rand() * size;
      const tone = rand();
      const s = tone > 0.88 ? (1.1 + rand() * 0.95) : (0.7 + rand() * 0.85);
      if (tone > 0.72) {
        ctx.fillStyle = 'rgba(142, 158, 182, 0.14)'; // cool fine light mineral fleck
      } else if (tone > 0.42) {
        ctx.fillStyle = 'rgba(84, 98, 120, 0.13)';   // mid slate-blue stone grain
      } else if (tone > 0.16) {
        ctx.fillStyle = 'rgba(26, 33, 45, 0.16)';    // dark asphalt binder pore
      } else {
        ctx.fillStyle = 'rgba(16, 22, 32, 0.18)';    // crisp micro-grain depth
      }
      ctx.fillRect(x, y, s, s);
    }

    // Layer 2: Fine subtle quartz mineral flecks for natural daylight asphalt realism
    for (let i = 0; i < 3200; i++) {
      const x = rand() * size;
      const y = rand() * size;
      const s = 0.75 + rand() * 0.75;
      ctx.fillStyle = rand() > 0.5 ? 'rgba(188, 202, 222, 0.11)' : 'rgba(154, 168, 190, 0.09)';
      ctx.fillRect(x, y, s, s);
    }

    // Layer 3: Crisp white painted road markings (#EEF3F8) — 2 vertical dashed lane dividers + 1 centered up arrow
    ctx.save();
    ctx.fillStyle = '#EEF3F8';
    ctx.globalAlpha = 0.92;

    // Two clean vertical dashed lane lines dividing the road into 3 balanced lanes
    const mainLaneXs = [size * 0.33, size * 0.67];
    const dashCount = 11;
    const topStart = size * 0.026;
    const totalSpan = size * 0.948;
    const dashStep = totalSpan / dashCount;
    const dashH = dashStep * 0.55;
    const dashW = 12;
    for (const lx of mainLaneXs) {
      for (let d = 0; d < dashCount; d++) {
        const dy = topStart + d * dashStep + (dashStep - dashH) * 0.5;
        fillRoundedRect(lx - dashW * 0.5, dy, dashW, dashH, 1.5);
      }
    }

    // One crisp bright white upward-pointing directional forward arrow centered in the middle lane
    ctx.globalAlpha = 0.90;
    const ax = size * 0.50;
    const ay = size * 0.51;
    ctx.beginPath();
    ctx.moveTo(ax, ay - 68);        // arrow tip pointing forward toward pickup bays
    ctx.lineTo(ax + 42, ay - 16);
    ctx.lineTo(ax + 17, ay - 16);
    ctx.lineTo(ax + 17, ay + 62);
    ctx.lineTo(ax - 17, ay + 62);
    ctx.lineTo(ax - 17, ay - 16);
    ctx.lineTo(ax - 42, ay - 16);
    ctx.closePath();
    ctx.fill();

    // Very fine micro-speckle over paint so markings feel authentically painted onto clean asphalt
    ctx.globalAlpha = 0.10;
    ctx.fillStyle = '#313D51';
    for (let i = 0; i < 220; i++) {
      const gx = ax - 42 + rand() * 84;
      const gy = ay - 68 + rand() * 130;
      ctx.fillRect(gx, gy, 1.4, 1.4);
    }
    ctx.restore();

    // Layer 4: Clean subtle curb-edge ambient occlusion framing all 4 parking boundaries
    const topAo = ctx.createLinearGradient(0, 0, 0, 48);
    topAo.addColorStop(0, 'rgba(10, 15, 24, 0.42)');
    topAo.addColorStop(0.5, 'rgba(14, 20, 32, 0.12)');
    topAo.addColorStop(1, 'rgba(14, 20, 32, 0.0)');
    ctx.fillStyle = topAo;
    ctx.fillRect(0, 0, size, 48);

    const botAo = ctx.createLinearGradient(0, size - 44, 0, size);
    botAo.addColorStop(0, 'rgba(14, 20, 32, 0.0)');
    botAo.addColorStop(0.6, 'rgba(14, 20, 32, 0.12)');
    botAo.addColorStop(1, 'rgba(10, 15, 24, 0.36)');
    ctx.fillStyle = botAo;
    ctx.fillRect(0, size - 44, size, 44);

    const leftAo = ctx.createLinearGradient(0, 0, 56, 0);
    leftAo.addColorStop(0, 'rgba(10, 15, 24, 0.44)');
    leftAo.addColorStop(0.45, 'rgba(14, 20, 32, 0.12)');
    leftAo.addColorStop(1, 'rgba(14, 20, 32, 0.0)');
    ctx.fillStyle = leftAo;
    ctx.fillRect(0, 0, 56, size);

    const rightAo = ctx.createLinearGradient(size - 56, 0, size, 0);
    rightAo.addColorStop(0, 'rgba(14, 20, 32, 0.0)');
    rightAo.addColorStop(0.55, 'rgba(14, 20, 32, 0.12)');
    rightAo.addColorStop(1, 'rgba(10, 15, 24, 0.44)');
    ctx.fillStyle = rightAo;
    ctx.fillRect(size - 56, 0, 56, size);

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this._concreteTex = tex;
    return tex;
  }

  /**
   * Matching 512x512 clean fine-grain asphalt micro-bump texture providing crisp tactile pavement
   * depth under directional airport daylight with zero cracks or rough noise.
   */
  getAsphaltBumpTexture() {
    if (this._asphaltBumpTex) return this._asphaltBumpTex;
    const size = 512;
    const c = document.createElement('canvas');
    c.width = size;
    c.height = size;
    const ctx = c.getContext('2d');
    ctx.fillStyle = '#808080';
    ctx.fillRect(0, 0, size, size);

    let seed = 88413;
    const rand = () => {
      seed = (seed * 1664525 + 1013904223) >>> 0;
      return seed / 4294967296;
    };

    for (let i = 0; i < 12000; i++) {
      const x = rand() * size;
      const y = rand() * size;
      const s = 0.65 + rand() * 1.15;
      const lum = Math.floor(110 + rand() * 36);
      ctx.fillStyle = `rgb(${lum},${lum},${lum})`;
      ctx.fillRect(x, y, s, s);
    }

    const tex = new THREE.CanvasTexture(c);
    tex.wrapS = THREE.RepeatWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.repeat.set(3, 3);
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.needsUpdate = true;
    this._asphaltBumpTex = tex;
    return tex;
  }

  /**
   * Bold glossy diagonal yellow (#FFD000 / #FACC15) and charcoal-black (#181C24) 3D safety curb stripes
   * with sculpted bevel shading along the top edge.
   */
  getSafetyStripeTexture() {
    if (this._safetyStripeTex) return this._safetyStripeTex;
    const w = 64;
    const h = 512;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');

    ctx.fillStyle = '#171717';
    ctx.fillRect(0, 0, w, h);

    const stripeGrad = ctx.createLinearGradient(0, 0, w, 0);
    stripeGrad.addColorStop(0.0, '#FACC15');
    stripeGrad.addColorStop(0.5, '#FFD21C');
    stripeGrad.addColorStop(1.0, '#EAB308');
    ctx.fillStyle = stripeGrad;
    const stripePeriod = 34;
    for (let y = -w; y < h + w; y += stripePeriod) {
      ctx.beginPath();
      ctx.moveTo(0, y);
      ctx.lineTo(w, y + 20);
      ctx.lineTo(w, y + 20 + stripePeriod * 0.52);
      ctx.lineTo(0, y + stripePeriod * 0.52);
      ctx.closePath();
      ctx.fill();
    }

    // Subtle matte-beveled curb shading without excessive glare
    const gloss = ctx.createLinearGradient(0, 0, w, 0);
    gloss.addColorStop(0.0, 'rgba(0, 0, 0, 0.34)');
    gloss.addColorStop(0.24, 'rgba(255, 255, 255, 0.16)');
    gloss.addColorStop(0.55, 'rgba(255, 255, 255, 0.05)');
    gloss.addColorStop(0.84, 'rgba(0, 0, 0, 0.16)');
    gloss.addColorStop(1.0, 'rgba(0, 0, 0, 0.40)');
    ctx.fillStyle = gloss;
    ctx.fillRect(0, 0, w, h);

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.wrapS = THREE.ClampToEdgeWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 2;
    tex.needsUpdate = true;
    this._safetyStripeTex = tex;
    return tex;
  }

  /**
   * Builds the realistic asphalt puzzle board, thick beveled 3D yellow/black hazard safety barriers,
   * and warm light-stone apron coping edges.
   */
  buildParkingSurfaceMarkings() {
    if (!this.boardDecorGroup || !this.boardBounds) return;
    while (this.boardDecorGroup.children.length > 0) {
      const old = this.boardDecorGroup.children[0];
      this.boardDecorGroup.remove(old);
      old.geometry?.dispose?.();
      if (old.material && !old.material._shared) old.material.dispose?.();
    }

    const tl = this.screenNormToGround(0.068, 0.422);
    const tr = this.screenNormToGround(0.932, 0.422);
    const bl = this.screenNormToGround(0.044, 0.896);
    const br = this.screenNormToGround(0.956, 0.896);

    // Subdivided 16x16 bilinear trapezoid mesh with strict upward (+Y) CCW winding so the road deck
    // is never backface-culled and vertical white dashed lane lines remain razor-straight in perspective.
    const gridSegs = 16;
    const vertsPerSide = gridSegs + 1;
    const positions = new Float32Array(vertsPerSide * vertsPerSide * 3);
    const normals = new Float32Array(vertsPerSide * vertsPerSide * 3);
    const uvs = new Float32Array(vertsPerSide * vertsPerSide * 2);
    const indices = [];

    let vPtr = 0;
    let uPtr = 0;
    for (let r = 0; r <= gridSegs; r++) {
      const tZ = r / gridSegs;
      const leftX = tl.x + (bl.x - tl.x) * tZ;
      const rightX = tr.x + (br.x - tr.x) * tZ;
      const rowZ = tl.z + (bl.z - tl.z) * tZ;
      for (let c = 0; c <= gridSegs; c++) {
        const tX = c / gridSegs;
        positions[vPtr] = leftX + (rightX - leftX) * tX;
        positions[vPtr + 1] = 0.002;
        positions[vPtr + 2] = rowZ;
        normals[vPtr] = 0;
        normals[vPtr + 1] = 1;
        normals[vPtr + 2] = 0;
        vPtr += 3;

        uvs[uPtr] = tX;
        uvs[uPtr + 1] = 1.0 - tZ;
        uPtr += 2;
      }
    }

    for (let r = 0; r < gridSegs; r++) {
      for (let c = 0; c < gridSegs; c++) {
        const p00 = r * vertsPerSide + c;
        const p10 = p00 + 1;
        const p01 = (r + 1) * vertsPerSide + c;
        const p11 = p01 + 1;
        // CCW upward-facing triangles: (p00 -> p01 -> p11) and (p00 -> p11 -> p10) => normal = (0, +1, 0)
        indices.push(p00, p01, p11, p00, p11, p10);
      }
    }

    const concreteGeo = new THREE.BufferGeometry();
    concreteGeo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    concreteGeo.setAttribute('normal', new THREE.BufferAttribute(normals, 3));
    concreteGeo.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
    concreteGeo.setIndex(indices);

    if (!this._concreteMat) {
      this._concreteMat = new THREE.MeshStandardMaterial({
        color: 0xffffff,
        map: this.getRealisticConcreteTexture(),
        bumpMap: this.getAsphaltBumpTexture(),
        bumpScale: 0.012,
        roughness: 0.90,
        metalness: 0.02,
        envMapIntensity: 0.14
      });
      this._concreteMat._shared = true;
    }
    const concreteDeck = new THREE.Mesh(concreteGeo, this._concreteMat);
    concreteDeck.receiveShadow = false;
    concreteDeck.renderOrder = 1;
    concreteDeck.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(concreteDeck);

    if (!this._safetyCurbMat) {
      this._safetyCurbMat = new THREE.MeshPhysicalMaterial({
        map: this.getSafetyStripeTexture(),
        roughness: 0.36,
        metalness: 0.05,
        clearcoat: 0.34,
        clearcoatRoughness: 0.26,
        envMapIntensity: 0.42
      });
      this._safetyCurbMat._shared = true;
    }
    if (!this._stoneCurbMat) {
      this._stoneCurbMat = new THREE.MeshStandardMaterial({
        color: 0xe2dfd7,
        roughness: 0.68,
        metalness: 0.04,
        envMapIntensity: 0.30
      });
      this._stoneCurbMat._shared = true;
    }

    const curbHeight = 0.28;
    const curbWidth = 0.44;

    const addCurbAlongEdge = (pStart, pEnd, outwardSign, mat) => {
      const midX = (pStart.x + pEnd.x) * 0.5;
      const midZ = (pStart.z + pEnd.z) * 0.5;
      const dx = pEnd.x - pStart.x;
      const dz = pEnd.z - pStart.z;
      const len = Math.hypot(dx, dz);
      const angleY = Math.atan2(dx, dz);

      const curbGeo = new THREE.BoxGeometry(curbWidth, curbHeight, len + 0.18);
      const curb = new THREE.Mesh(curbGeo, mat);
      curb.position.set(midX + outwardSign * (curbWidth * 0.46), curbHeight * 0.5, midZ);
      curb.rotation.y = angleY;
      curb.raycast = NOOP_RAYCAST;
      this.boardDecorGroup.add(curb);

      // Rounded top crown bevel for premium 3D safety barrier silhouette
      const capGeo = new THREE.BoxGeometry(curbWidth * 0.78, 0.06, len + 0.14);
      const cap = new THREE.Mesh(capGeo, mat);
      cap.position.set(midX + outwardSign * (curbWidth * 0.46), curbHeight + 0.025, midZ);
      cap.rotation.y = angleY;
      cap.raycast = NOOP_RAYCAST;
      this.boardDecorGroup.add(cap);
    };

    addCurbAlongEdge(tl, bl, -1, this._safetyCurbMat);
    addCurbAlongEdge(tr, br, 1, this._safetyCurbMat);

    // Keep the top entrance completely open & seamless with the connected parking slot asphalt
    // (no horizontal coping bars or dividing seams between the main parking area and slots)

    const botCurbLen = Math.abs(br.x - bl.x) + curbWidth * 1.15;
    const botCurb = new THREE.Mesh(
      new THREE.BoxGeometry(botCurbLen, 0.18, 0.28),
      this._stoneCurbMat
    );
    botCurb.position.set((bl.x + br.x) * 0.5, 0.09, bl.z + 0.12);
    botCurb.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(botCurb);

    const cornerGeo = new THREE.BoxGeometry(0.58, 0.22, 0.28);
    const blCorner = new THREE.Mesh(cornerGeo, this._stoneCurbMat);
    blCorner.position.set(bl.x + 0.06, 0.11, bl.z - 0.06);
    blCorner.rotation.y = Math.PI / 4;
    blCorner.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(blCorner);

    const brCorner = new THREE.Mesh(cornerGeo, this._stoneCurbMat);
    brCorner.position.set(br.x - 0.06, 0.11, br.z - 0.06);
    brCorner.rotation.y = -Math.PI / 4;
    brCorner.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(brCorner);
  }

  /**
   * Generates the seamless 6-slot passenger pickup parking bays directly integrated into the
   * connected charcoal road surface: dark navy parking pockets (#142B46) with crisp open-bottom
   * platinum silver stall outlines (#D7DDE5) that flow directly onto the main road with zero
   * floating tray lip, drop shadow, or dividing bottom horizontal bar.
   */
  getPickupBayStripTexture() {
    if (this._pickupStripTex) return this._pickupStripTex;
    const w = 1024;
    const h = 256;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.clearRect(0, 0, w, h);

    // Exact shared pixel constants from PICKUP_TRAY_LAYOUT
    const { padX, gap, slotW, slotY, slotH } = PICKUP_TRAY_LAYOUT;

    let seed = 13579;
    const rand = () => {
      seed = (seed * 1664525 + 1013904223) >>> 0;
      return seed / 4294967296;
    };

    for (let i = 0; i < 6; i++) {
      const sx = padX + i * (slotW + gap);
      const r = 16;

      // Clean dark navy bay interior (#142B46) neatly bounded inside the parking slot tray
      const bayGrad = ctx.createLinearGradient(sx, slotY, sx, slotY + slotH);
      bayGrad.addColorStop(0.0, '#132842');
      bayGrad.addColorStop(0.55, '#18314E');
      bayGrad.addColorStop(1.0, '#1B3554');

      ctx.save();
      ctx.beginPath();
      ctx.roundRect(sx, slotY, slotW, slotH, r);
      ctx.fillStyle = bayGrad;
      ctx.fill();
      ctx.clip();

      // Subtle dark asphalt fine mineral grain inside each bay
      for (let g = 0; g < 520; g++) {
        const gx = sx + rand() * slotW;
        const gy = slotY + rand() * slotH;
        const gs = 0.8 + rand() * 1.1;
        ctx.fillStyle = rand() > 0.5 ? 'rgba(130, 152, 182, 0.075)' : 'rgba(6, 14, 28, 0.12)';
        ctx.fillRect(gx, gy, gs, gs);
      }
      ctx.restore();

      // Crisp rounded platinum silver stall border (#D7DDE5) clearly framing all 4 slot boundaries
      ctx.beginPath();
      ctx.roundRect(sx, slotY, slotW, slotH, r);
      ctx.strokeStyle = '#D7DDE5';
      ctx.lineWidth = 4.5;
      ctx.stroke();
    }

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this._pickupStripTex = tex;
    return tex;
  }

  /**
   * Generates a clean, continuous 1024x512 charcoal blue-grey asphalt texture matching the exact
   * main parking deck (#2A3547 / #313D51 / #38455A) beneath the parking tray and connecting road.
   */
  getConnectingRoadTexture() {
    if (this._connectingRoadTex) return this._connectingRoadTex;
    const w = 1024;
    const h = 512;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');

    // Exact matching deep charcoal blue-grey asphalt seamlessly uniting slots & main lot
    const roadGrad = ctx.createLinearGradient(0, 0, 0, h);
    roadGrad.addColorStop(0.0, '#2A3547');
    roadGrad.addColorStop(0.35, '#2E3A4D');
    roadGrad.addColorStop(0.75, '#313D51');
    roadGrad.addColorStop(1.0, '#2A3547');
    ctx.fillStyle = roadGrad;
    ctx.fillRect(0, 0, w, h);

    // Fine crushed-stone asphalt mineral grain matching the main parking deck
    let seed = 73911;
    const rand = () => {
      seed = (seed * 1664525 + 1013904223) >>> 0;
      return seed / 4294967296;
    };
    for (let i = 0; i < 12000; i++) {
      const gx = rand() * w;
      const gy = rand() * h;
      const gs = 0.8 + rand() * 1.1;
      ctx.fillStyle = rand() > 0.5 ? 'rgba(155, 174, 200, 0.095)' : 'rgba(12, 18, 28, 0.14)';
      ctx.fillRect(gx, gy, gs, gs);
    }

    // Subtle soft terminal sidewalk edge shadow along the very top edge behind the slots
    const topEdge = ctx.createLinearGradient(0, 0, 0, 20);
    topEdge.addColorStop(0.0, 'rgba(12, 20, 34, 0.36)');
    topEdge.addColorStop(1.0, 'rgba(12, 20, 34, 0.0)');
    ctx.fillStyle = topEdge;
    ctx.fillRect(0, 0, w, 20);

    // Clean subtle horizontal connecting road corridor shading right below the parking-slot tray
    const laneTopY = Math.round(h * 0.62);
    const laneBandGrad = ctx.createLinearGradient(0, laneTopY, 0, h);
    laneBandGrad.addColorStop(0.0, 'rgba(26, 36, 52, 0.0)');
    laneBandGrad.addColorStop(0.14, 'rgba(30, 42, 62, 0.42)');
    laneBandGrad.addColorStop(0.86, 'rgba(30, 42, 62, 0.42)');
    laneBandGrad.addColorStop(1.0, 'rgba(26, 36, 52, 0.0)');
    ctx.fillStyle = laneBandGrad;
    ctx.fillRect(0, laneTopY, w, h - laneTopY);

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this._connectingRoadTex = tex;
    return tex;
  }

  /**
   * High-contrast horizontal road divider band matching the attached screenshot:
   * - Opaque dark slate-blue asphalt road lane (#2A435D / #2F4964 / #263D55) with fine mineral grain
   * - Crisp solid bright-white/silver top & bottom edge borders separating the tray above and lot below
   * - 10 bold, evenly spaced, pill-rounded bright white dashed lane markings (#F3F6FA) across the center
   */
  getHorizontalRoadDividerTexture() {
    if (this._horizontalRoadDividerTex) return this._horizontalRoadDividerTex;
    const w = 1024;
    const h = 160;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.clearRect(0, 0, w, h);

    // Soft grounded shadow immediately below the bottom border separating road strip from main lot
    const bottomShadow = ctx.createLinearGradient(0, 148, 0, h);
    bottomShadow.addColorStop(0.0, 'rgba(8, 16, 28, 0.42)');
    bottomShadow.addColorStop(1.0, 'rgba(8, 16, 28, 0.0)');
    ctx.fillStyle = bottomShadow;
    ctx.fillRect(0, 148, w, h - 148);

    // Main horizontal slate-blue asphalt road band matching parking deck & tray asphalt tone
    const bandTop = 4;
    const bandBot = 148;
    const bandH = bandBot - bandTop;
    const roadGrad = ctx.createLinearGradient(0, bandTop, 0, bandBot);
    roadGrad.addColorStop(0.0, '#2B445E');
    roadGrad.addColorStop(0.5, '#304A65');
    roadGrad.addColorStop(1.0, '#273E56');
    ctx.fillStyle = roadGrad;
    ctx.fillRect(0, bandTop, w, bandH);

    // Subtle crushed-stone asphalt mineral grain consistent with the main parking lot deck
    let seed = 91823;
    const rand = () => {
      seed = (seed * 1664525 + 1013904223) >>> 0;
      return seed / 4294967296;
    };
    for (let i = 0; i < 4200; i++) {
      const gx = rand() * w;
      const gy = bandTop + rand() * bandH;
      const gs = 0.8 + rand() * 1.1;
      ctx.fillStyle = rand() > 0.5 ? 'rgba(170, 192, 218, 0.085)' : 'rgba(10, 18, 30, 0.12)';
      ctx.fillRect(gx, gy, gs, gs);
    }

    // Crisp solid bright-white / light-silver horizontal top border line below the parking slots
    ctx.fillStyle = '#EEF3F8';
    ctx.fillRect(0, bandTop, w, 7);
    ctx.fillStyle = 'rgba(10, 18, 32, 0.24)';
    ctx.fillRect(0, bandTop + 7, w, 3);

    // Crisp solid bright-white / light-silver horizontal bottom border line above the parking area
    ctx.fillStyle = 'rgba(10, 18, 32, 0.20)';
    ctx.fillRect(0, bandBot - 10, w, 3);
    ctx.fillStyle = '#EEF3F8';
    ctx.fillRect(0, bandBot - 7, w, 7);

    // 10 crisp, bold, pill-rounded white dashed lane markings centered vertically in the road divider
    const dashCount = 10;
    const marginX = 28;
    const spanW = w - marginX * 2;
    const slotW = spanW / dashCount;
    const dashW = slotW * 0.47;
    const dashH = 22;
    const dashY = bandTop + (bandH - dashH) * 0.5;
    const dashR = 11;

    ctx.save();
    for (let i = 0; i < dashCount; i++) {
      const dx = marginX + i * slotW + (slotW - dashW) * 0.5;
      // Subtle grounded asphalt edge shadow beneath each white dash
      ctx.fillStyle = 'rgba(8, 16, 28, 0.30)';
      ctx.beginPath();
      ctx.roundRect(dx, dashY + 3, dashW, dashH, dashR);
      ctx.fill();
      // Crisp bright white road marking (#F3F6FA) matching vertical parking lot lane dashes
      ctx.fillStyle = '#F3F6FA';
      ctx.beginPath();
      ctx.roundRect(dx, dashY, dashW, dashH, dashR);
      ctx.fill();
    }
    ctx.restore();

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this._horizontalRoadDividerTex = tex;
    return tex;
  }

  /**
   * Renders the seamless continuous asphalt surface bridging from the top of the 6 parking slots
   * directly into the main parking lot as a subdivided bilinear trapezoid (zero perspective UV shear).
   */
  buildConnectingDrivingLane() {
    if (!this.boardDecorGroup) return;
    const tl = this.screenNormToGround(0.096, 0.276);
    const tr = this.screenNormToGround(0.904, 0.276);
    const bl = this.screenNormToGround(0.068, 0.424);
    const br = this.screenNormToGround(0.932, 0.424);

    const segX = 12;
    const segZ = 4;
    const cols = segX + 1;
    const rows = segZ + 1;
    const positions = new Float32Array(cols * rows * 3);
    const normals = new Float32Array(cols * rows * 3);
    const uvs = new Float32Array(cols * rows * 2);
    const indices = [];

    let vPtr = 0;
    let uPtr = 0;
    for (let r = 0; r <= segZ; r++) {
      const tZ = r / segZ;
      const leftX = tl.x + (bl.x - tl.x) * tZ;
      const rightX = tr.x + (br.x - tr.x) * tZ;
      const rowZ = tl.z + (bl.z - tl.z) * tZ;
      for (let c = 0; c <= segX; c++) {
        const tX = c / segX;
        positions[vPtr] = leftX + (rightX - leftX) * tX;
        positions[vPtr + 1] = 0.0026;
        positions[vPtr + 2] = rowZ;
        normals[vPtr] = 0;
        normals[vPtr + 1] = 1;
        normals[vPtr + 2] = 0;
        vPtr += 3;
        uvs[uPtr] = tX;
        uvs[uPtr + 1] = 1.0 - tZ;
        uPtr += 2;
      }
    }
    for (let r = 0; r < segZ; r++) {
      for (let c = 0; c < segX; c++) {
        const p00 = r * cols + c;
        const p10 = p00 + 1;
        const p01 = (r + 1) * cols + c;
        const p11 = p01 + 1;
        indices.push(p00, p01, p11, p00, p11, p10);
      }
    }

    const geo = new THREE.BufferGeometry();
    geo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    geo.setAttribute('normal', new THREE.BufferAttribute(normals, 3));
    geo.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
    geo.setIndex(indices);

    if (!this._connectingRoadMat) {
      this._connectingRoadMat = new THREE.MeshStandardMaterial({
        color: 0xffffff,
        map: this.getConnectingRoadTexture(),
        bumpMap: this.getAsphaltBumpTexture(),
        bumpScale: 0.012,
        roughness: 0.90,
        metalness: 0.02,
        envMapIntensity: 0.14
      });
      this._connectingRoadMat._shared = true;
    }

    const roadMesh = new THREE.Mesh(geo, this._connectingRoadMat);
    roadMesh.renderOrder = 1;
    roadMesh.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(roadMesh);
  }

  /**
   * Renders the full-width horizontal road divider strip with solid white top/bottom edges and
   * 10 dashed white lane markings directly below the parking slots (0.367) and above the main
   * parking area (0.422), aligned cleanly across all Android screen sizes and aspect ratios.
   */
  buildHorizontalRoadDivider() {
    if (!this.boardDecorGroup) return;
    const topY = 0.369;
    const botY = 0.417;
    const tl = this.screenNormToGround(0.048, topY);
    const tr = this.screenNormToGround(0.952, topY);
    const bl = this.screenNormToGround(0.042, botY);
    const br = this.screenNormToGround(0.958, botY);

    const segX = 16;
    const segZ = 4;
    const cols = segX + 1;
    const rows = segZ + 1;
    const positions = new Float32Array(cols * rows * 3);
    const uvs = new Float32Array(cols * rows * 2);
    const indices = [];

    let vPtr = 0;
    let uPtr = 0;
    for (let r = 0; r <= segZ; r++) {
      const tZ = r / segZ;
      const leftX = tl.x + (bl.x - tl.x) * tZ;
      const rightX = tr.x + (br.x - tr.x) * tZ;
      const rowZ = tl.z + (bl.z - tl.z) * tZ;
      for (let c = 0; c <= segX; c++) {
        const tX = c / segX;
        positions[vPtr] = leftX + (rightX - leftX) * tX;
        positions[vPtr + 1] = 0.0034;
        positions[vPtr + 2] = rowZ;
        vPtr += 3;
        uvs[uPtr] = tX;
        uvs[uPtr + 1] = 1.0 - tZ;
        uPtr += 2;
      }
    }
    for (let r = 0; r < segZ; r++) {
      for (let c = 0; c < segX; c++) {
        const p00 = r * cols + c;
        const p10 = p00 + 1;
        const p01 = (r + 1) * cols + c;
        const p11 = p01 + 1;
        indices.push(p00, p01, p11, p00, p11, p10);
      }
    }

    const geo = new THREE.BufferGeometry();
    geo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    geo.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
    geo.setIndex(indices);

    if (!this._horizontalRoadDividerMat) {
      this._horizontalRoadDividerMat = new THREE.MeshBasicMaterial({
        map: this.getHorizontalRoadDividerTexture(),
        transparent: true,
        depthWrite: false,
        polygonOffset: true,
        polygonOffsetFactor: -1,
        polygonOffsetUnits: -1
      });
      this._horizontalRoadDividerMat._shared = true;
    }

    const dividerMesh = new THREE.Mesh(geo, this._horizontalRoadDividerMat);
    dividerMesh.renderOrder = 2;
    dividerMesh.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(dividerMesh);
  }

  /**
   * Renders the 6 open-bottom parking bay markings flush on the continuous asphalt road surface,
   * aligned with this.pickupTrayBounds & this.pickupSlotMetrics.
   */
  buildPickupBayStrip() {
    if (!this.boardDecorGroup || !this.pickupTrayBounds) return;
    const { width, depth, minZ, maxZ } = this.pickupTrayBounds;
    const geo = new THREE.PlaneGeometry(width, depth);
    geo.rotateX(-Math.PI / 2);

    if (!this._pickupStripMat) {
      this._pickupStripMat = new THREE.MeshBasicMaterial({
        map: this.getPickupBayStripTexture(),
        transparent: true,
        depthWrite: false,
        polygonOffset: true,
        polygonOffsetFactor: -1,
        polygonOffsetUnits: -1
      });
      this._pickupStripMat._shared = true;
    }

    const stripMesh = new THREE.Mesh(geo, this._pickupStripMat);
    stripMesh.position.set(0, 0.0036, (minZ + maxZ) * 0.5);
    stripMesh.renderOrder = 2;
    stripMesh.raycast = NOOP_RAYCAST;
    this.boardDecorGroup.add(stripMesh);
  }

  /**
   * Generates a premium, polished 3D-style top-surface texture for the solid 3D locked parking slot
   * panels (Slots 5 & 6): rich illuminated royal-to-sapphire blue gradient (#22A2FF -> #0759B8 -> #03357D),
   * backlit radial glow, glossy curved top specular highlight, double-beveled luminous cyan border (#18BFFF),
   * sculpted metallic silver-white 3D padlock (#EAF5FF), glossy green (+) badge, crisp high-contrast
   * "Unlock" typography with dark navy outline, and glossy yellow (#FFD21C) & black (#171717) safety stripes.
   */
  getLockedSlotPanelTexture() {
    if (this._lockedSlotPanelTex) return this._lockedSlotPanelTex;
    const w = 512;
    const h = 768;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');

    // Deep outer metallic bevel recess
    ctx.fillStyle = '#032252';
    ctx.fillRect(0, 0, w, h);

    // Rich vibrant electric-cyan-to-cobalt gradient with bright glossy depth
    const bgGrad = ctx.createLinearGradient(0, 12, 0, h - 12);
    bgGrad.addColorStop(0.0, '#44DCFF');
    bgGrad.addColorStop(0.26, '#1494FF');
    bgGrad.addColorStop(0.66, '#0964D6');
    bgGrad.addColorStop(1.0, '#043C94');
    ctx.save();
    ctx.beginPath();
    ctx.roundRect(10, 10, w - 20, h - 20, 44);
    ctx.fillStyle = bgGrad;
    ctx.fill();
    ctx.clip();

    // Bright backlit radial sunburst behind the 3D golden-white padlock
    const centerGlow = ctx.createRadialGradient(w * 0.5, h * 0.34, 18, w * 0.5, h * 0.36, w * 0.68);
    centerGlow.addColorStop(0.0, 'rgba(180, 246, 255, 0.56)');
    centerGlow.addColorStop(0.50, 'rgba(56, 212, 255, 0.22)');
    centerGlow.addColorStop(1.0, 'rgba(4, 60, 148, 0.0)');
    ctx.fillStyle = centerGlow;
    ctx.fillRect(0, 0, w, h);

    // Curved glossy top glass reflection arc
    ctx.beginPath();
    ctx.ellipse(w * 0.5, h * 0.04, w * 0.72, h * 0.26, 0, 0, Math.PI * 2);
    const sheenGrad = ctx.createLinearGradient(0, 0, 0, h * 0.32);
    sheenGrad.addColorStop(0.0, 'rgba(255, 255, 255, 0.54)');
    sheenGrad.addColorStop(0.55, 'rgba(190, 246, 255, 0.18)');
    sheenGrad.addColorStop(1.0, 'rgba(156, 238, 255, 0.0)');
    ctx.fillStyle = sheenGrad;
    ctx.fill();

    // Subtle sparkle stars near padlock corners for premium polish
    const drawSparkle = (sx, sy, sr, col) => {
      ctx.fillStyle = col;
      ctx.beginPath();
      ctx.moveTo(sx, sy - sr);
      ctx.quadraticCurveTo(sx, sy, sx + sr, sy);
      ctx.quadraticCurveTo(sx, sy, sx, sy + sr);
      ctx.quadraticCurveTo(sx, sy, sx - sr, sy);
      ctx.quadraticCurveTo(sx, sy, sx, sy - sr);
      ctx.closePath();
      ctx.fill();
    };
    drawSparkle(w * 0.20, h * 0.19, 22, 'rgba(255, 252, 190, 0.92)');
    drawSparkle(w * 0.27, h * 0.12, 13, 'rgba(255, 255, 255, 0.88)');
    drawSparkle(w * 0.82, h * 0.44, 16, 'rgba(255, 252, 190, 0.85)');

    // Subtle dark recessed vignette along bottom wall for sculptural 3D inset feel
    const innerEdgeGrad = ctx.createLinearGradient(0, h * 0.74, 0, h);
    innerEdgeGrad.addColorStop(0.0, 'rgba(2, 20, 56, 0.0)');
    innerEdgeGrad.addColorStop(1.0, 'rgba(2, 20, 56, 0.36)');
    ctx.fillStyle = innerEdgeGrad;
    ctx.fillRect(0, h * 0.74, w, h * 0.26);
    ctx.restore();

    // Premium bright golden-gold outer bevel frame matching game popups
    const borderGrad = ctx.createLinearGradient(0, 12, 0, h - 12);
    borderGrad.addColorStop(0.0, '#FFF59D');
    borderGrad.addColorStop(0.28, '#FFD21C');
    borderGrad.addColorStop(0.72, '#F59E0B');
    borderGrad.addColorStop(1.0, '#FFE45C');
    ctx.save();
    ctx.shadowColor = 'rgba(255, 210, 28, 0.65)';
    ctx.shadowBlur = 22;
    ctx.strokeStyle = borderGrad;
    ctx.lineWidth = 24;
    ctx.beginPath();
    ctx.roundRect(14, 14, w - 28, h - 28, 42);
    ctx.stroke();
    ctx.restore();

    // Crisp recessed dark-blue bevel channel + luminous cyan inner rim
    ctx.strokeStyle = 'rgba(3, 30, 74, 0.72)';
    ctx.lineWidth = 6;
    ctx.beginPath();
    ctx.roundRect(28, 28, w - 56, h - 56, 33);
    ctx.stroke();

    ctx.strokeStyle = 'rgba(186, 246, 255, 0.88)';
    ctx.lineWidth = 4;
    ctx.beginPath();
    ctx.roundRect(34, 34, w - 68, h - 68, 29);
    ctx.stroke();

    // --- Sculpted 3D glossy gold & platinum padlock ---
    const lockCx = w * 0.50;
    const lockTopY = h * 0.125;
    const lockW = 244;
    const lockH = 266;
    const lockLeft = lockCx - lockW * 0.5;

    ctx.save();
    ctx.fillStyle = 'rgba(2, 22, 62, 0.48)';
    ctx.beginPath();
    ctx.ellipse(lockCx, lockTopY + lockH + 6, lockW * 0.42, 16, 0, 0, Math.PI * 2);
    ctx.fill();

    // Shackle shadow
    ctx.lineCap = 'round';
    ctx.strokeStyle = 'rgba(2, 26, 70, 0.48)';
    ctx.lineWidth = 40;
    ctx.beginPath();
    ctx.arc(lockCx, lockTopY + 78, 58, Math.PI, 0, false);
    ctx.stroke();

    // Bright chrome-platinum shackle
    const shackleGrad = ctx.createLinearGradient(lockCx - 64, lockTopY, lockCx + 64, lockTopY + 120);
    shackleGrad.addColorStop(0.0, '#FFFFFF');
    shackleGrad.addColorStop(0.5, '#EAF5FF');
    shackleGrad.addColorStop(1.0, '#B0D0EE');
    ctx.strokeStyle = shackleGrad;
    ctx.lineWidth = 34;
    ctx.beginPath();
    ctx.arc(lockCx, lockTopY + 66, 58, Math.PI, 0, false);
    ctx.moveTo(lockCx - 58, lockTopY + 66);
    ctx.lineTo(lockCx - 58, lockTopY + 116);
    ctx.moveTo(lockCx + 58, lockTopY + 66);
    ctx.lineTo(lockCx + 58, lockTopY + 116);
    ctx.stroke();

    ctx.strokeStyle = 'rgba(255, 255, 255, 0.90)';
    ctx.lineWidth = 9;
    ctx.beginPath();
    ctx.arc(lockCx - 2, lockTopY + 62, 61, Math.PI * 1.12, Math.PI * 1.72, false);
    ctx.stroke();
    ctx.restore();

    // Soft drop shadow beneath padlock body
    ctx.fillStyle = 'rgba(2, 26, 72, 0.52)';
    ctx.beginPath();
    ctx.roundRect(lockLeft + 16, lockTopY + 116, lockW - 32, lockH - 104, 36);
    ctx.fill();

    // Bright glossy golden 3D padlock body (#FFF6A8 -> #FFD21C -> #F59E0B)
    const bodyGrad = ctx.createLinearGradient(0, lockTopY + 100, 0, lockTopY + lockH);
    bodyGrad.addColorStop(0.0, '#FFF8B8');
    bodyGrad.addColorStop(0.42, '#FFD21C');
    bodyGrad.addColorStop(0.84, '#F59E0B');
    bodyGrad.addColorStop(1.0, '#D97706');
    ctx.fillStyle = bodyGrad;
    ctx.beginPath();
    ctx.roundRect(lockLeft + 16, lockTopY + 100, lockW - 32, lockH - 104, 36);
    ctx.fill();

    ctx.strokeStyle = 'rgba(255, 253, 232, 0.92)';
    ctx.lineWidth = 6;
    ctx.beginPath();
    ctx.roundRect(lockLeft + 20, lockTopY + 104, lockW - 40, lockH - 112, 32);
    ctx.stroke();

    // Deep royal-amber keyhole cutout
    const keyGrad = ctx.createLinearGradient(0, lockTopY + 138, 0, lockTopY + 224);
    keyGrad.addColorStop(0.0, '#5C2400');
    keyGrad.addColorStop(1.0, '#92400E');
    ctx.fillStyle = keyGrad;
    ctx.beginPath();
    ctx.arc(lockCx, lockTopY + 160, 24, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.moveTo(lockCx - 12, lockTopY + 165);
    ctx.lineTo(lockCx + 12, lockTopY + 165);
    ctx.lineTo(lockCx + 19, lockTopY + 220);
    ctx.lineTo(lockCx - 19, lockTopY + 220);
    ctx.closePath();
    ctx.fill();

    // --- Prominent glossy 3D emerald (+) unlock indicator orb at top-right ---
    const badgeCx = w * 0.78;
    const badgeCy = h * 0.165;
    const badgeR = 56;
    ctx.save();
    ctx.shadowColor = 'rgba(2, 22, 61, 0.58)';
    ctx.shadowBlur = 16;
    ctx.shadowOffsetY = 7;
    const plusGrad = ctx.createLinearGradient(badgeCx, badgeCy - badgeR, badgeCx, badgeCy + badgeR);
    plusGrad.addColorStop(0.0, '#62FF32');
    plusGrad.addColorStop(0.55, '#1CD82A');
    plusGrad.addColorStop(1.0, '#009E24');
    ctx.fillStyle = plusGrad;
    ctx.beginPath();
    ctx.arc(badgeCx, badgeCy, badgeR, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    ctx.fillStyle = 'rgba(255, 255, 255, 0.38)';
    ctx.beginPath();
    ctx.ellipse(badgeCx, badgeCy - badgeR * 0.36, badgeR * 0.56, badgeR * 0.28, 0, 0, Math.PI * 2);
    ctx.fill();

    ctx.strokeStyle = '#FFFFFF';
    ctx.lineWidth = 9;
    ctx.beginPath();
    ctx.arc(badgeCx, badgeCy, badgeR - 3, 0, Math.PI * 2);
    ctx.stroke();

    ctx.strokeStyle = '#FFFFFF';
    ctx.lineWidth = 16;
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(badgeCx - 24, badgeCy);
    ctx.lineTo(badgeCx + 24, badgeCy);
    ctx.moveTo(badgeCx, badgeCy - 24);
    ctx.lineTo(badgeCx, badgeCy + 24);
    ctx.stroke();

    // --- Glossy pill badge behind high-contrast "UNLOCK" label ---
    ctx.save();
    const pillX = 48;
    const pillY = h * 0.565;
    const pillW = w - 96;
    const pillH = 122;
    const pillGrad = ctx.createLinearGradient(0, pillY, 0, pillY + pillH);
    pillGrad.addColorStop(0.0, '#18B6FF');
    pillGrad.addColorStop(0.55, '#076CE0');
    pillGrad.addColorStop(1.0, '#0443A3');
    ctx.fillStyle = pillGrad;
    ctx.beginPath();
    ctx.roundRect(pillX, pillY, pillW, pillH, 60);
    ctx.fill();
    ctx.strokeStyle = '#FFE875';
    ctx.lineWidth = 7;
    ctx.stroke();

    ctx.font = '900 94px "Fredoka", "Nunito", "Segoe UI", system-ui, sans-serif';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.lineJoin = 'round';
    ctx.lineWidth = 15;
    ctx.strokeStyle = '#032154';
    ctx.shadowColor = 'rgba(2, 18, 52, 0.85)';
    ctx.shadowBlur = 12;
    ctx.shadowOffsetY = 5;
    ctx.strokeText('Unlock', w * 0.5, pillY + pillH * 0.52);
    ctx.shadowColor = 'transparent';
    const textGrad = ctx.createLinearGradient(0, pillY + 20, 0, pillY + pillH - 14);
    textGrad.addColorStop(0.0, '#FFFFFF');
    textGrad.addColorStop(0.70, '#FFFDF0');
    textGrad.addColorStop(1.0, '#FFE98A');
    ctx.fillStyle = textGrad;
    ctx.fillText('Unlock', w * 0.5, pillY + pillH * 0.52);
    ctx.restore();

    // --- Bold glossy diagonal yellow (#FFD21C) & black (#171717) safety stripe bar at bottom ---
    const hazX = 40;
    const hazY = h - 134;
    const hazW = w - 80;
    const hazH = 88;
    ctx.save();
    ctx.beginPath();
    ctx.roundRect(hazX, hazY, hazW, hazH, 20);
    ctx.clip();

    const yelGrad = ctx.createLinearGradient(0, hazY, 0, hazY + hazH);
    yelGrad.addColorStop(0.0, '#FFE44D');
    yelGrad.addColorStop(0.55, '#FFD21C');
    yelGrad.addColorStop(1.0, '#E3A800');
    ctx.fillStyle = yelGrad;
    ctx.fillRect(hazX, hazY, hazW, hazH);

    ctx.fillStyle = '#171717';
    const stripeW = hazH * 0.70;
    const step = stripeW * 2;
    for (let sx = hazX - hazH; sx < hazX + hazW + hazH; sx += step) {
      ctx.beginPath();
      ctx.moveTo(sx, hazY + hazH);
      ctx.lineTo(sx + hazH * 0.72, hazY);
      ctx.lineTo(sx + hazH * 0.72 + stripeW, hazY);
      ctx.lineTo(sx + stripeW, hazY + hazH);
      ctx.closePath();
      ctx.fill();
    }

    // Subtle top specular polish across the safety stripe bar
    const hazGloss = ctx.createLinearGradient(0, hazY, 0, hazY + hazH * 0.45);
    hazGloss.addColorStop(0.0, 'rgba(255, 255, 255, 0.28)');
    hazGloss.addColorStop(1.0, 'rgba(255, 255, 255, 0.0)');
    ctx.fillStyle = hazGloss;
    ctx.fillRect(hazX, hazY, hazW, hazH * 0.45);
    ctx.restore();

    // Dark beveled channel outline around safety stripe bar
    ctx.strokeStyle = '#0B2147';
    ctx.lineWidth = 8;
    ctx.beginPath();
    ctx.roundRect(hazX, hazY, hazW, hazH, 20);
    ctx.stroke();

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this._lockedSlotPanelTex = tex;
    return tex;
  }

  /**
   * Generates the front bevel edge texture for the solid 3D locked slot blocks facing the road,
   * visually anchoring the raised cyan-rimmed barrier directly onto the parking-slot platform.
   */
  getLockedSlotFrontBevelTexture() {
    if (this._lockedSlotFrontTex) return this._lockedSlotFrontTex;
    const w = 512;
    const h = 96;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');

    const grad = ctx.createLinearGradient(0, 0, 0, h);
    grad.addColorStop(0.0, '#7CEAFF');
    grad.addColorStop(0.16, '#18BFFF');
    grad.addColorStop(0.34, '#0759B8');
    grad.addColorStop(1.0, '#03204C');
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);

    // Metallic safety-stripe accent trim along lower front face
    const trimY = h * 0.52;
    const trimH = h * 0.34;
    ctx.save();
    ctx.beginPath();
    ctx.rect(22, trimY, w - 44, trimH);
    ctx.clip();
    ctx.fillStyle = '#FFD21C';
    ctx.fillRect(22, trimY, w - 44, trimH);
    ctx.fillStyle = '#171717';
    for (let x = -40; x < w + 40; x += 48) {
      ctx.beginPath();
      ctx.moveTo(x, trimY + trimH);
      ctx.lineTo(x + 18, trimY);
      ctx.lineTo(x + 42, trimY);
      ctx.lineTo(x + 24, trimY + trimH);
      ctx.closePath();
      ctx.fill();
    }
    ctx.restore();

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this._lockedSlotFrontTex = tex;
    return tex;
  }

  /**
   * Builds solid 3D platform-attached locked parking panels for Slots 5 & 6 (indices 4 & 5)
   * directly on the parking-slot platform with glossy clearcoat finish, real 3D Z-buffer depth
   * occlusion (depthTest: true, depthWrite: true), and solid world-space collision bounds so
   * vehicles NEVER pass underneath, through, or behind locked panels at any level or screen size.
   */
  buildLockedSlotPanels() {
    if (!this.lockedSlotsGroup) return;
    while (this.lockedSlotsGroup.children.length > 0) {
      const child = this.lockedSlotsGroup.children[0];
      this.lockedSlotsGroup.remove(child);
      child.traverse?.((node) => {
        if (node.isMesh) {
          node.geometry?.dispose?.();
          if (Array.isArray(node.material)) {
            node.material.forEach((m) => { if (m && !m._shared) m.dispose?.(); });
          } else if (node.material && !node.material._shared) {
            node.material.dispose?.();
          }
        }
      });
    }
    this.lockedSlotMeshes.clear();
    this.lockedSlotBounds.clear();

    if (!this._lockedSlotTopMat) {
      const topTex = this.getLockedSlotPanelTexture();
      this._lockedSlotTopMat = new THREE.MeshPhysicalMaterial({
        color: 0xffffff,
        map: topTex,
        emissive: 0xffffff,
        emissiveMap: topTex,
        emissiveIntensity: 0.36,
        roughness: 0.22,
        metalness: 0.10,
        clearcoat: 0.55,
        clearcoatRoughness: 0.16,
        envMapIntensity: 0.55,
        depthTest: true,
        depthWrite: true
      });
      this._lockedSlotTopMat._shared = true;
    }

    if (!this._lockedSlotFrontMat) {
      const frontTex = this.getLockedSlotFrontBevelTexture();
      this._lockedSlotFrontMat = new THREE.MeshPhysicalMaterial({
        color: 0xffffff,
        map: frontTex,
        emissive: 0x0a4a9e,
        emissiveIntensity: 0.30,
        roughness: 0.24,
        metalness: 0.18,
        clearcoat: 0.45,
        clearcoatRoughness: 0.20,
        depthTest: true,
        depthWrite: true
      });
      this._lockedSlotFrontMat._shared = true;
    }

    if (!this._lockedSlotSideMat) {
      this._lockedSlotSideMat = new THREE.MeshPhysicalMaterial({
        color: 0x0b57b5,
        emissive: 0x063173,
        emissiveIntensity: 0.32,
        roughness: 0.26,
        metalness: 0.18,
        clearcoat: 0.40,
        clearcoatRoughness: 0.22,
        depthTest: true,
        depthWrite: true
      });
      this._lockedSlotSideMat._shared = true;
    }

    if (!this._lockedSlotBaseMat) {
      this._lockedSlotBaseMat = new THREE.MeshStandardMaterial({
        color: 0x06244f,
        roughness: 0.38,
        metalness: 0.34,
        depthTest: true,
        depthWrite: true
      });
      this._lockedSlotBaseMat._shared = true;
    }

    if (!this._lockedSlotShadowMat) {
      this._lockedSlotShadowMat = new THREE.MeshBasicMaterial({
        color: 0x030a18,
        transparent: true,
        opacity: 0.42,
        depthTest: true,
        depthWrite: false
      });
      this._lockedSlotShadowMat._shared = true;
    }

    // BoxGeometry face material order: [+X right, -X left, +Y top, -Y bottom, +Z front, -Z back]
    const slabMaterials = [
      this._lockedSlotSideMat,
      this._lockedSlotSideMat,
      this._lockedSlotTopMat,
      this._lockedSlotBaseMat,
      this._lockedSlotFrontMat,
      this._lockedSlotSideMat
    ];

    const lockedIndices = [4, 5];
    for (const slotIdx of lockedIndices) {
      const slot = this.pickupSlotMetrics?.[slotIdx];
      if (!slot) continue;

      // Strictly inset inside each recessed dark-navy bay pocket so the platinum-silver bay borders
      // remain cleanly visible on all 4 sides with zero overlap onto adjacent slots or road markings.
      const insetX = slot.width * 0.048;
      const insetZ = slot.depth * 0.052;
      const minX = slot.minX + insetX;
      const maxX = slot.maxX - insetX;
      const minZ = slot.minZ + insetZ;
      const maxZ = slot.maxZ - insetZ;
      const width = Math.max(0.24, maxX - minX);
      const depth = Math.max(0.32, maxZ - minZ);
      const cx = slot.center.x;
      const cz = slot.center.z;

      const panelGroup = new THREE.Group();
      panelGroup.name = `locked_slot_panel_${slotIdx + 1}`;
      panelGroup.position.set(cx, 0, cz);
      panelGroup.userData.slotIndex = slotIdx;
      panelGroup.userData.pressAmt = 0;

      // Grounded contact shadow strictly contained inside the recessed parking bay
      const shadowGeo = new THREE.PlaneGeometry(width * 1.02, depth * 1.02);
      shadowGeo.rotateX(-Math.PI / 2);
      const shadowMesh = new THREE.Mesh(shadowGeo, this._lockedSlotShadowMat);
      shadowMesh.position.set(0, 0.007, 0.006);
      shadowMesh.renderOrder = 3;
      shadowMesh.raycast = NOOP_RAYCAST;
      panelGroup.add(shadowMesh);

      // Anchored armored platform collar welded directly inside the bay pocket (y = 0.006..0.032)
      const collarH = 0.026;
      const collarGeo = new THREE.BoxGeometry(width * 0.995, collarH, depth * 0.995);
      const collarMesh = new THREE.Mesh(collarGeo, this._lockedSlotBaseMat);
      collarMesh.position.set(0, 0.006 + collarH * 0.5, 0);
      collarMesh.raycast = NOOP_RAYCAST;
      panelGroup.add(collarMesh);

      // Sleek solid raised 3D Unlock barrier slab (y = 0.018..0.092) — low enough to prevent
      // perspective top-face overhang past the slot border while retaining true Z-buffer occlusion
      const slabH = 0.074;
      const slabGeo = new THREE.BoxGeometry(width * 0.96, slabH, depth * 0.96);
      const slabMesh = new THREE.Mesh(slabGeo, slabMaterials);
      slabMesh.position.set(0, 0.018 + slabH * 0.5, 0);
      slabMesh.raycast = NOOP_RAYCAST;
      panelGroup.add(slabMesh);

      this.lockedSlotsGroup.add(panelGroup);
      this.lockedSlotMeshes.set(slotIdx, panelGroup);

      // Solid 3D blocking collision volume strictly matching this locked parking bay
      this.lockedSlotBounds.set(
        slotIdx,
        new THREE.Box3(
          new THREE.Vector3(slot.minX, 0, slot.minZ),
          new THREE.Vector3(slot.maxX, 0.95, slot.maxZ)
        )
      );
    }

    this.syncLockedSlotPanels();
  }

  /**
   * Synchronizes visibility & solid collision state of locked 3D parking slot panels (Slots 5 & 6)
   * with this.unlockedBays. Unlocking a slot immediately removes its 3D block and collision volume.
   */
  syncLockedSlotPanels() {
    if (!this.lockedSlotMeshes) return;
    for (const [slotIdx, panelGroup] of this.lockedSlotMeshes.entries()) {
      const isLocked = slotIdx >= this.unlockedBays;
      panelGroup.visible = isLocked;
    }
  }

  isPickupSlotLocked(slotIdx) {
    return slotIdx < 0 || slotIdx >= this.unlockedBays;
  }

  /**
   * Computes a collision-safe road lane Z strictly in front of all active locked 3D slot colliders
   * (and inside the existing road corridor above the parking lot) so vehicles driving horizontally
   * along the road NEVER pass underneath, through, or behind the locked panels.
   */
  getSafeRoadLaneZ(vehicle = null) {
    let safeZ = this.roadLaneZ;
    let maxLockedFrontZ = -Infinity;

    if (this.lockedSlotBounds) {
      for (const [slotIdx, box] of this.lockedSlotBounds.entries()) {
        if (slotIdx >= this.unlockedBays && box) {
          maxLockedFrontZ = Math.max(maxLockedFrontZ, box.max.z);
        }
      }
    }

    if (Number.isFinite(maxLockedFrontZ)) {
      const unit = this.vehicleUnit || this.cellUnit;
      const carWidth = vehicle?.scaledSize?.width
        ? Math.min(0.95, vehicle.scaledSize.width * unit * 0.86)
        : 0.76;
      const minClearZ = maxLockedFrontZ + carWidth * 0.5 + 0.08;
      // Stay cleanly on the road corridor strictly above the parking deck's top row
      const roadMaxZ = this.boardBounds
        ? Math.max(this.roadLaneZ, this.boardBounds.minZ - 0.14)
        : minClearZ;
      safeZ = Math.max(safeZ, Math.min(minClearZ, roadMaxZ));
    }

    return safeZ;
  }

  /**
   * Responsive board vehicle scale factor calibrated per density tier:
   * - Up to 35-40 cars (6x7..10x11): natural normal vehicle size with crisp spacing
   * - 50 cars (11x13): clean lane & bumper spacing
   * - 60 cars (12x14, Levels 101-150): reference Level 115 proportion
   * - 70-75 cars (12x17, Levels 151-200): preserves normal Level 115 vehicle visibility & crisp gaps
   * - 85 cars (13x18, Levels 201-250): balanced square-cell portrait sizing with ~18-23% clearance
   * - 90-110+ cars (14x19..15x21, Levels 251+): smooth proportional scaling with zero overlap.
   */
  getResponsiveVehicleScaleFactor() {
    const cols = this.gridCols || 10;
    const rows = this.gridRows || 11;
    const count = this.levelData?.vehicles?.length || 0;
    const levelNum = Number(this.levelData?.number || 0);
    let baseFactor;
    if (cols <= 6 || (count > 0 && count <= 18)) baseFactor = 0.93;
    else if (cols <= 8 || (count > 0 && count <= 28)) baseFactor = 0.95;
    else if (cols <= 10 || (count > 0 && count <= 42)) baseFactor = 0.97;
    else if (cols <= 11 || (count > 0 && count <= 52)) baseFactor = 0.95;
    else if ((cols <= 12 && rows <= 14) || (count > 0 && count <= 64)) baseFactor = 0.94;
    else if ((cols <= 12 && rows <= 17) || (count > 0 && count <= 76)) baseFactor = 0.93;
    else if ((cols <= 13 && rows <= 18) || (count > 0 && count <= 88)) baseFactor = 0.92;
    else baseFactor = 0.91;

    // Reduce width, height, and proportional dimensions of all cars & buses by exactly 15% on Levels 1-10 only;
    // retain original dimensions from Level 11 onward.
    if (levelNum >= 1 && levelNum <= 10) {
      return baseFactor * 0.85;
    }
    return baseFactor;
  }

  /**
   * Vehicles MUST maintain exact 1.0x visual size and proportions before entering,
   * while moving into, and after reaching the waiting parking slots (zero automatic shrinking).
   */
  computeBayFitScale(_vehicle, _slotIndex) {
    return 1.0;
  }

  /**
   * Computes the resting parking-slot world position so every waiting vehicle is positioned
   * cleanly in the exact horizontal and vertical center of its respective upper parking slot
   * across all screen resolutions and aspect ratios (never protruding below the slot boundary).
   */
  getPickupParkPosition(vehicle, slotIndex) {
    const slot = this.pickupSlotMetrics?.[slotIndex];
    if (!slot) return new THREE.Vector3(0, 0, this.roadLaneZ || 0);
    const unit = this.vehicleUnit || this.cellUnit;
    const roofWorldY = (vehicle?.roofCenterY || 0.68) * unit;
    // Slight perspective roof-pitch compensation keeps the 3D vehicle visually centered inside its slot box
    // without ever pushing the rear bumper below the slot bottom boundary (slot.maxZ).
    const visualCenterOffsetZ = Math.min(slot.depth * 0.045, roofWorldY * 0.09);
    const targetZ = slot.center.z + visualCenterOffsetZ;
    return new THREE.Vector3(slot.center.x, 0, targetZ);
  }

  getCellSpan() {
    if (!this.boardBounds) return { cellW: 1.15, cellD: 1.15 };
    return {
      cellW: this.boardBounds.width / this.gridCols,
      cellD: this.boardBounds.depth / this.gridRows
    };
  }

  gridToWorldCenter(row, col, length, orientation) {
    const { cellW, cellD } = this.getCellSpan();
    const minX = this.boardBounds.minX;
    const minZ = this.boardBounds.minZ;
    if (orientation === 'H') {
      return new THREE.Vector3(
        minX + (col + length / 2) * cellW,
        0,
        minZ + (row + 0.5) * cellD
      );
    } else {
      return new THREE.Vector3(
        minX + (col + 0.5) * cellW,
        0,
        minZ + (row + length / 2) * cellD
      );
    }
  }

  // --- ORIGINAL SMOOTH GLOSSY FACELESS 3D TOY PASSENGERS (Zero Eyes, Zero Nose, Zero Mouth, Zero Hair) ---
  createPassengerGeometries() {
    const waistRing = new THREE.TorusGeometry(0.146, 0.014, 10, 24);
    waistRing.rotateX(Math.PI / 2);
    return {
      head: new THREE.SphereGeometry(0.205, 32, 24),
      neck: new THREE.CylinderGeometry(0.084, 0.106, 0.088, 20),
      torso: new THREE.CapsuleGeometry(0.160, 0.20, 14, 24),
      waistRing,
      hips: new THREE.SphereGeometry(0.154, 20, 16),
      arm: new THREE.CapsuleGeometry(0.052, 0.195, 10, 18),
      leg: new THREE.CapsuleGeometry(0.060, 0.215, 10, 18),
      foot: new THREE.SphereGeometry(0.064, 16, 12),
      seatedHead: new THREE.SphereGeometry(0.160, 18, 14),
      seatedTorso: new THREE.CapsuleGeometry(0.118, 0.120, 8, 14)
    };
  }

  createPassengerMaterials() {
    // High-contrast vibrant candy-toy palette with subtly richer matching pants/waist shade
    // for crystal-clear 3D torso-to-leg separation without adding any facial features.
    const vibrantSpecs = {
      BLUE:   { top: 0x0878e8, pants: 0x0554b3, em: 0x0664c9, rough: 0.09, metal: 0.04, env: 1.54 },
      RED:    { top: 0xe92738, pants: 0xb31424, em: 0xc91a2a, rough: 0.09, metal: 0.04, env: 1.54 },
      YELLOW: { top: 0xffc928, pants: 0xd99608, em: 0xe0aa08, rough: 0.09, metal: 0.04, env: 1.48 },
      PINK:   { top: 0xec3aa8, pants: 0xb51f7c, em: 0xcf298f, rough: 0.09, metal: 0.04, env: 1.54 },
      GREEN:  { top: 0x13c957, pants: 0x0b963d, em: 0x0eb049, rough: 0.09, metal: 0.04, env: 1.54 },
      SILVER: { top: 0xe2ecf7, pants: 0xaabed4, em: 0xcad9eb, rough: 0.10, metal: 0.22, env: 1.60 },
      BLACK:  { top: 0x172d49, pants: 0x0d1b30, em: 0x0c1b33, rough: 0.12, metal: 0.12, env: 1.50 }
    };

    const matMap = {};
    this.passengerPantsMats = {};

    for (const [key, info] of Object.entries(COLOR_PALETTE)) {
      const vs = vibrantSpecs[key] || {
        top: info.hex,
        pants: info.hex,
        em: info.emissive,
        rough: 0.11,
        metal: 0.04,
        env: 1.45
      };

      matMap[key] = new THREE.MeshPhysicalMaterial({
        color: vs.top,
        emissive: vs.em,
        emissiveIntensity: key === 'BLACK' ? 0.06 : 0.08,
        roughness: vs.rough,
        metalness: vs.metal,
        clearcoat: 1.0,
        clearcoatRoughness: 0.025,
        reflectivity: 0.98,
        envMapIntensity: vs.env
      });

      this.passengerPantsMats[key] = new THREE.MeshPhysicalMaterial({
        color: vs.pants,
        emissive: vs.em,
        emissiveIntensity: key === 'BLACK' ? 0.03 : 0.04,
        roughness: vs.rough + 0.04,
        metalness: vs.metal,
        clearcoat: 0.92,
        clearcoatRoughness: 0.05,
        reflectivity: 0.92,
        envMapIntensity: vs.env * 0.90
      });
    }
    return matMap;
  }

  createCartoonPassengerMesh(colorKey) {
    const bodyMat = this.passengerMats[colorKey] || this.passengerMats.BLUE;
    const pantsMat = (this.passengerPantsMats && this.passengerPantsMats[colorKey]) || bodyMat;

    const addPart = (parent, geo, x, y, z, sx = 1, sy = 1, sz = 1, mat = bodyMat) => {
      const m = new THREE.Mesh(geo, mat);
      m.position.set(x, y, z);
      m.scale.set(sx, sy, sz);
      m.castShadow = false;
      m.raycast = NOOP_RAYCAST;
      parent.add(m);
      return m;
    };

    const root = new THREE.Group();
    const bodyGroup = new THREE.Group();
    root.add(bodyGroup);

    // 1. Smooth completely faceless spherical glossy toy head + clean neck separation
    addPart(bodyGroup, this.passengerGeo.head, 0, 0.782, 0, 1, 1, 1, bodyMat);
    addPart(bodyGroup, this.passengerGeo.neck, 0, 0.582, 0, 1, 1, 1, pantsMat);

    // 2. Plump rounded glossy toy torso + crisp waist separation ring + matching-colour pants hips
    addPart(bodyGroup, this.passengerGeo.torso, 0, 0.432, 0, 1.02, 1.0, 0.94, bodyMat);
    addPart(bodyGroup, this.passengerGeo.waistRing, 0, 0.312, 0, 1.01, 1.0, 0.94, pantsMat);
    addPart(bodyGroup, this.passengerGeo.hips, 0, 0.282, 0, 1.01, 0.78, 0.93, pantsMat);

    // 3. Smooth rounded pivoting arms hanging naturally at the sides
    const makeArm = (xOffset, restZ) => {
      const pivot = new THREE.Group();
      pivot.position.set(xOffset, 0.518, 0);
      pivot.rotation.z = restZ;
      addPart(pivot, this.passengerGeo.arm, 0, -0.105, 0, 1, 1, 1, bodyMat);
      bodyGroup.add(pivot);
      return pivot;
    };
    const leftArm = makeArm(-0.198, 0.18);
    const rightArm = makeArm(0.198, -0.18);

    // 4. Smooth full-length rounded standing pants legs & cute rounded feet
    const makeLeg = (xOffset) => {
      const hipPivot = new THREE.Group();
      hipPivot.position.set(xOffset, 0.275, 0);
      addPart(hipPivot, this.passengerGeo.leg, 0, -0.125, 0, 1, 1, 1, pantsMat);
      addPart(hipPivot, this.passengerGeo.foot, 0, -0.245, 0.024, 1.0, 0.74, 1.32, pantsMat);
      bodyGroup.add(hipPivot);
      return hipPivot;
    };
    const leftLeg = makeLeg(-0.075);
    const rightLeg = makeLeg(0.075);

    const shadow = new THREE.Mesh(this.roundShadowAsset.geo, this.roundShadowAsset.mat);
    shadow.scale.set(0.60, 1, 0.54);
    shadow.position.y = 0.01;
    shadow.raycast = NOOP_RAYCAST;
    root.add(shadow);

    // Neat, compact toy-character scale preserving smooth faceless passenger proportions
    const s = Math.max(0.80, (this.boardBounds?.width || 9.5) * 0.126);
    root.scale.setScalar(s);

    return {
      root,
      bodyGroup,
      leftLeg,
      rightLeg,
      leftArm,
      rightArm,
      shadow,
      colorKey
    };
  }

  acquirePassengerMesh(colorKey) {
    const bucket = this.passengerPool.get(colorKey);
    let char;
    if (bucket && bucket.length > 0) {
      char = bucket.pop();
    } else {
      char = this.createCartoonPassengerMesh(colorKey);
    }
    char.root.visible = true;
    char.root.rotation.set(0, 0, 0);
    char.bodyGroup.position.set(0, 0, 0);
    char.bodyGroup.scale.setScalar(1);
    char.leftLeg.rotation.set(0, 0, 0);
    char.rightLeg.rotation.set(0, 0, 0);
    if (char.leftArm) char.leftArm.rotation.set(0, 0, 0.18);
    if (char.rightArm) char.rightArm.rotation.set(0, 0, -0.18);
    if (char.shadow) char.shadow.visible = true;
    return char;
  }

  releasePassengerMesh(colorKey, charObj) {
    if (!charObj) return;
    if (charObj.root.parent) {
      charObj.root.parent.remove(charObj.root);
    }
    charObj.root.visible = false;
    const key = colorKey || charObj.colorKey || 'BLUE';
    let bucket = this.passengerPool.get(key);
    if (!bucket) {
      bucket = [];
      this.passengerPool.set(key, bucket);
    }
    if (bucket.length < 48) {
      bucket.push(charObj);
    }
  }

  recycleAllPassengers() {
    for (let i = 0; i < this.passengers.length; i++) {
      const p = this.passengers[i];
      this.releasePassengerMesh(p.colorKey, p.mesh);
    }
    for (let i = 0; i < this.boardingPassengers.length; i++) {
      const b = this.boardingPassengers[i];
      this.releasePassengerMesh(b.passenger.colorKey, b.passenger.mesh);
    }
    while (this.passengersGroup.children.length > 0) {
      this.passengersGroup.remove(this.passengersGroup.children[0]);
    }
    this.passengers = [];
    this.boardingPassengers = [];
    this.boardingCooldown = 0;
  }

  buildPassengerQueue(colorGroups) {
    this.recycleAllPassengers();

    const baseScale = Math.max(0.80, (this.boardBounds?.width || 9.5) * 0.126);
    const doorPathIdx = this.queuePoints.length;

    colorGroups.forEach((colorKey, idx) => {
      const isVisibleSlot = idx < this.queuePoints.length;
      let char = null;

      // Lazy-materialize 3D passenger meshes ONLY for visible queue slots (prevents 300-450+ off-screen nodes)
      if (isVisibleSlot) {
        char = this.acquirePassengerMesh(colorKey);
        const startPathIdx = Math.min(doorPathIdx, idx + 0.35);
        this.sampleQueuePath(startPathIdx, char.root.position);
        const stairFactor = Math.max(
          0,
          Math.min(1, (idx - (this.stairStartIdx - 1)) / Math.max(1, doorPathIdx - (this.stairStartIdx - 1)))
        );
        const initScale = baseScale * (idx >= this.horizontalSlotCount ? (0.90 - stairFactor * 0.28) : 1.0);
        char.root.scale.setScalar(initScale);
        char.root.rotation.y = idx >= this.stairStartIdx ? 0.38 : 0;
        char.root.visible = true;
        if (char.shadow) char.shadow.visible = char.root.position.y < 0.05;
        this.passengersGroup.add(char.root);
      }

      this.passengers.push({
        id: `p_${idx}_${colorKey}`,
        colorKey,
        mesh: char,
        baseScale,
        pathIdx: isVisibleSlot ? Math.min(doorPathIdx, idx + 0.35) : doorPathIdx,
        targetIdx: isVisibleSlot ? idx : doorPathIdx,
        targetPos: this.getQueueSlotPosition(idx),
        moveDelay: isVisibleSlot ? Math.min(0.04, idx * 0.004) : 0,
        wasVisible: isVisibleSlot,
        emerged: isVisibleSlot,
        phase: idx * 0.47
      });
    });
  }

  ensurePassengerMeshAttached(p) {
    if (!p) return null;
    if (!p.mesh) {
      p.mesh = this.acquirePassengerMesh(p.colorKey);
      this.passengersGroup.add(p.mesh.root);
    } else if (p.mesh.root.parent !== this.passengersGroup) {
      this.passengersGroup.add(p.mesh.root);
    }
    return p.mesh;
  }

  getQueueSlotPosition(index) {
    if (index < this.queuePoints.length) {
      return this.queuePoints[index].clone();
    }
    return this.aircraftDoorPos.clone();
  }

  refreshQueueTargets(staggered = false) {
    const doorPathIdx = this.queuePoints.length;
    for (let idx = 0; idx < this.passengers.length; idx++) {
      const p = this.passengers[idx];
      const shouldBeVisible = idx < doorPathIdx;
      if (!shouldBeVisible && !p.wasVisible && !p.mesh) {
        p.targetIdx = doorPathIdx;
        continue;
      }

      const prevTarget = p.targetIdx;
      p.targetIdx = shouldBeVisible ? idx : doorPathIdx;
      if (shouldBeVisible) {
        p.targetPos.copy(this.queuePoints[idx]);
      } else {
        p.targetPos.copy(this.aircraftDoorPos);
      }

      if (shouldBeVisible && (!p.wasVisible || !p.mesh)) {
        const mesh = this.ensurePassengerMeshAttached(p);
        p.wasVisible = true;
        p.emerged = true;
        p.pathIdx = doorPathIdx;
        mesh.root.position.copy(this.aircraftDoorPos);
        mesh.root.scale.setScalar(p.baseScale * 0.48);
        mesh.root.rotation.y = 0.42;
        mesh.root.visible = true;
        if (mesh.shadow) mesh.shadow.visible = false;
        p.moveDelay = 0;
      } else if (!shouldBeVisible) {
        p.wasVisible = false;
        p.emerged = false;
        p.pathIdx = doorPathIdx;
        if (p.mesh) {
          this.releasePassengerMesh(p.colorKey, p.mesh);
          p.mesh = null;
        }
      } else if (staggered && prevTarget !== p.targetIdx) {
        // Minimal organic ripple so the entire queue flows forward continuously without awkward pauses
        p.moveDelay = Math.min(0.055, idx * 0.004) / PASSENGER_SPEED_MULTIPLIER;
      }
    }
  }

  // --- MINIATURE SEATED FACELESS GLOSSY 3D PASSENGERS INSIDE VEHICLES ---
  syncSeatedPassengers(v) {
    if (!v || !v.seatedGroup) return;
    const desired = Math.max(0, Math.min(v.capacity, v.seatedCount || 0));
    while (v.seatedGroup.children.length > desired) {
      v.seatedGroup.remove(v.seatedGroup.children[v.seatedGroup.children.length - 1]);
    }
    if (v.seatedGroup.children.length >= desired) return;

    const bodyMat = this.passengerMats[v.colorKey] || this.passengerMats.BLUE;
    const unit = this.vehicleUnit || this.cellUnit;
    const scaledW = (v.scaledSize?.width || 0.9) * unit;
    const scaledL = (v.scaledSize?.length || 1.8) * unit;
    const roofY = (v.roofCenterY || 0.72) * unit;
    const rows = Math.max(1, Math.ceil(v.capacity / 2));
    const colSpread = Math.min(0.24, scaledW * 0.22);
    const rowSpan = Math.min(scaledL * 0.46, rows * 0.28);
    const seatY = Math.max(0.24, roofY * 0.56);

    while (v.seatedGroup.children.length < desired) {
      const idx = v.seatedGroup.children.length;
      const col = idx % 2;
      const row = Math.floor(idx / 2);
      const bust = new THREE.Group();

      const head = new THREE.Mesh(this.passengerGeo.seatedHead, bodyMat);
      head.position.set(0, 0.21, 0);
      head.raycast = NOOP_RAYCAST;
      bust.add(head);

      const torso = new THREE.Mesh(this.passengerGeo.seatedTorso, bodyMat);
      torso.position.set(0, 0.04, 0);
      torso.raycast = NOOP_RAYCAST;
      bust.add(torso);

      const x = (col === 0 ? -1 : 1) * colSpread;
      const zFrac = rows === 1 ? 0 : (row / (rows - 1) - 0.5);
      const z = -zFrac * rowSpan;
      bust.position.set(x, seatY, z);
      bust.scale.setScalar(Math.max(0.55, Math.min(0.86, scaledW * 0.62)));
      v.seatedGroup.add(bust);
    }
  }

  // --- LIVE CAPACITY BADGE SPRITE ABOVE PICKUP VEHICLES ---
  getCapacityBadgeTexture(boarded, capacity, colorKey) {
    const isFull = boarded >= capacity;
    const cacheKey = `${boarded}_${capacity}_${isFull ? 'FULL' : colorKey}`;
    if (this.badgeTextureCache.has(cacheKey)) {
      return this.badgeTextureCache.get(cacheKey);
    }

    const w = 256;
    const h = 116;
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.clearRect(0, 0, w, h);

    const drawPill = (x, y, pw, ph, r) => {
      ctx.beginPath();
      ctx.moveTo(x + r, y);
      ctx.lineTo(x + pw - r, y);
      ctx.quadraticCurveTo(x + pw, y, x + pw, y + r);
      ctx.lineTo(x + pw, y + ph - r);
      ctx.quadraticCurveTo(x + pw, y + ph, x + pw - r, y + ph);
      ctx.lineTo(x + r, y + ph);
      ctx.quadraticCurveTo(x, y + ph, x, y + ph - r);
      ctx.lineTo(x, y + r);
      ctx.quadraticCurveTo(x, y, x + r, y);
      ctx.closePath();
    };

    const accentHex = isFull ? '#4ADE80' : (COLOR_PALETTE[colorKey]?.css || '#0A84FF');

    // Deep-navy glossy pill body with crisp shadow
    ctx.save();
    ctx.shadowColor = 'rgba(2, 6, 18, 0.62)';
    ctx.shadowBlur = 12;
    ctx.shadowOffsetY = 4;
    drawPill(12, 12, w - 24, h - 24, 46);
    const pillGrad = ctx.createLinearGradient(0, 12, 0, h - 12);
    pillGrad.addColorStop(0.0, '#162A52');
    pillGrad.addColorStop(0.55, '#0B162E');
    pillGrad.addColorStop(1.0, '#071024');
    ctx.fillStyle = pillGrad;
    ctx.fill();
    ctx.restore();

    // Subtle top specular gloss band inside pill
    ctx.save();
    drawPill(20, 18, w - 40, (h - 36) * 0.44, 24);
    const sheen = ctx.createLinearGradient(0, 18, 0, 18 + (h - 36) * 0.44);
    sheen.addColorStop(0.0, 'rgba(255, 255, 255, 0.24)');
    sheen.addColorStop(1.0, 'rgba(255, 255, 255, 0.0)');
    ctx.fillStyle = sheen;
    ctx.fill();
    ctx.restore();

    // Colour-matched outer border
    drawPill(12, 12, w - 24, h - 24, 46);
    ctx.strokeStyle = accentHex;
    ctx.lineWidth = 10;
    ctx.stroke();

    // Crisp inner white rim
    drawPill(19, 19, w - 38, h - 38, 39);
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.90)';
    ctx.lineWidth = 3.5;
    ctx.stroke();

    // High-DPI boarded/capacity label
    ctx.font = '900 52px sans-serif';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillStyle = isFull ? '#4ADE80' : '#FFFFFF';
    ctx.fillText(`${boarded}/${capacity}`, w * 0.5, h * 0.53);

    const tex = new THREE.CanvasTexture(c);
    tex.colorSpace = THREE.SRGBColorSpace;
    tex.generateMipmaps = true;
    tex.minFilter = THREE.LinearMipmapLinearFilter;
    tex.magFilter = THREE.LinearFilter;
    tex.anisotropy = 4;
    tex.needsUpdate = true;
    this.badgeTextureCache.set(cacheKey, tex);
    return tex;
  }

  /**
   * Standard Level-1-calibrated passenger count badge dimensions (level-independent, vehicle-independent)
   * strictly sized inside each parking slot width so adjacent badges NEVER overlap on any level.
   */
  getUniformBadgeMetrics() {
    const slot = this.pickupSlotMetrics?.[0];
    const slotW = slot ? slot.width : 1.05;
    const width = Math.min(0.86, slotW * 0.80);
    const height = width * (108 / 256);
    return { width, height };
  }

  createCapacityBadgeSprite(capacity, colorKey, roofY) {
    const tex = this.getCapacityBadgeTexture(0, capacity, colorKey);
    const mat = new THREE.SpriteMaterial({
      map: tex,
      transparent: true,
      depthTest: false,
      depthWrite: false
    });
    const sprite = new THREE.Sprite(mat);
    const { width, height } = this.getUniformBadgeMetrics();
    sprite.scale.set(width, height, 1);
    sprite.position.set(0, Math.min(0.72, Math.max(0.44, roofY + 0.16)), 0);
    sprite.visible = false;
    sprite.renderOrder = 12;
    sprite.raycast = NOOP_RAYCAST;
    return sprite;
  }

  updateCapacityBadge(v) {
    if (!v || !v.capacityBadge) return;
    const shown = v.state === 'AT_PICKUP' || v.state === 'DEPARTING';
    v.capacityBadge.visible = shown;
    if (!shown) return;
    const count = Math.min(v.capacity, v.seatedCount ?? v.boarded);
    const tex = this.getCapacityBadgeTexture(count, v.capacity, v.colorKey);
    if (v.capacityBadge.material.map !== tex) {
      v.capacityBadge.material.map = tex;
      v.capacityBadge.material.needsUpdate = true;
    }

    // Enforce Level-1 uniform badge size, aspect, and snug lower alignment right at the top of each slot
    const { width, height } = this.getUniformBadgeMetrics();
    const invS = 1 / Math.max(0.001, v.root?.scale?.x || 1);
    v.capacityBadge.scale.set(width * invS, height * invS, 1);

    const unit = this.vehicleUnit || this.cellUnit;
    const roofWorldY = (v.roofCenterY || 0.72) * unit;

    if (v.state === 'AT_PICKUP' && v.pickupSlotIndex >= 0 && this.pickupSlotMetrics?.[v.pickupSlotIndex]) {
      const slot = this.pickupSlotMetrics[v.pickupSlotIndex];
      // Lower badge snugly down onto the upper rim of the parking slot right above the waiting vehicle
      // (projects cleanly to screenY ~= 0.288 across 9:20, 9:16, and 3:4 screens — zero gap, zero overlap)
      const targetWorldY = this.uniformBadgeWorldY || 0.44;
      const targetWorldZ = slot.minZ + slot.depth * 0.20;
      // Parked vehicles face -Z (rotation.y = Math.PI), so local (x, z) maps to world (pos.x - x, pos.z - z)
      const localX = -(slot.center.x - v.root.position.x) * invS;
      const localZ = -(targetWorldZ - v.root.position.z) * invS;
      v.capacityBadge.position.set(localX, targetWorldY * invS, localZ);
    } else {
      const departWorldY = Math.max(0.62, roofWorldY + 0.20);
      v.capacityBadge.position.set(0, departWorldY * invS, 0);
    }
  }

  /**
   * Bold high-contrast directional roof arrow centred cleanly on the vehicle roof,
   * scaled proportionally across 15-car to 85-car boards so every arrow stays crisp and readable.
   */
  createFlushRoofArrow(scaledW, scaledL, roofCenterY) {
    const arrowMesh = new THREE.Mesh(this.arrowAsset.geo, this.arrowAsset.mat);
    const unit = this.vehicleUnit || this.cellUnit;
    const isDenseGrid = (this.gridCols || 10) >= 12 || (this.gridRows || 11) >= 15;
    const arrowSize = isDenseGrid
      ? Math.max(0.24, Math.min(scaledW * 0.76, scaledL * 0.46, unit * 0.70))
      : Math.max(0.26, Math.min(scaledW * 0.68, scaledL * 0.42, unit * 0.64));
    arrowMesh.scale.set(arrowSize, 1, arrowSize);
    arrowMesh.position.set(0, roofCenterY + (isDenseGrid ? 0.038 : 0.035), 0);
    arrowMesh.renderOrder = 4;
    arrowMesh.raycast = NOOP_RAYCAST;
    return arrowMesh;
  }

  /**
   * Single lightweight invisible bounding-box raycast proxy per vehicle.
   * Replaces ~15-20 detailed child-mesh raycast tests per car with 1 box test (~15x faster on 50-84 car grids).
   */
  createVehicleHitProxy(vehicleId, scaledW, scaledL, roofY) {
    const hitW = Math.max(0.32, scaledW * 1.06);
    const hitH = Math.max(0.50, roofY * 1.18);
    const hitL = Math.max(0.55, scaledL * 1.05);
    const proxy = new THREE.Mesh(this._vehicleHitGeo, this._vehicleHitMat);
    proxy.scale.set(hitW, hitH, hitL);
    proxy.position.set(0, hitH * 0.5, 0);
    proxy.userData.vehicleId = vehicleId;
    proxy.renderOrder = 0;
    return proxy;
  }

  invalidatePickCache() {
    this._pickMeshesDirty = true;
  }

  disposeLevelVehicles() {
    for (const v of this.vehicles.values()) {
      if (v.boxHelper) {
        v.boxHelper.geometry?.dispose?.();
        v.boxHelper.material?.dispose?.();
      }
      if (v.capacityBadge) {
        v.capacityBadge.material?.dispose?.();
      }
    }
    while (this.vehiclesGroup.children.length > 0) {
      this.vehiclesGroup.remove(this.vehiclesGroup.children[0]);
    }
    this.vehicles.clear();
    this._activePickMeshes.length = 0;
    this.invalidatePickCache();
  }

  hotSwapVehicleModel(vehicleId, realPrepared) {
    const v = this.vehicles.get(vehicleId);
    if (!v || !realPrepared || v.state === 'DEPARTED') return;

    const unit = this.vehicleUnit || this.cellUnit;
    const scaledW = realPrepared.metrics.scaledSize.width * unit;
    const scaledL = realPrepared.metrics.scaledSize.length * unit;
    const roofY = realPrepared.metrics.roofCenterY * unit;

    while (v.modelHolder.children.length > 0) {
      v.modelHolder.remove(v.modelHolder.children[0]);
    }

    const modelClone = realPrepared.templateRoot.clone(true);
    applyVibrantAutomotivePaint(modelClone, v.colorKey);
    enhanceVehicleToyDetails(modelClone, v.modelId, v.colorKey, realPrepared.metrics);
    modelClone.scale.setScalar(unit);
    v.modelHolder.add(modelClone);

    const arrowMesh = this.createFlushRoofArrow(scaledW, scaledL, roofY);
    arrowMesh.visible = v.state === 'ON_BOARD';
    v.modelHolder.add(arrowMesh);

    if (v.seatedGroup) {
      v.modelHolder.add(v.seatedGroup);
    }

    const hitProxy = this.createVehicleHitProxy(v.id, scaledW, scaledL, roofY);
    v.modelHolder.add(hitProxy);

    const pickMeshes = [hitProxy];
    const wheelMeshes = [];
    modelClone.traverse((node) => {
      if (node.userData.isWheelGroup) {
        wheelMeshes.push(node);
      }
      if (node.isMesh) {
        node.userData.vehicleId = v.id;
        node.raycast = NOOP_RAYCAST;
        if (node.userData.isWheel && !node.userData.isWheelGroup) wheelMeshes.push(node);
      }
    });

    v.modelClone = modelClone;
    v.arrowGroup = arrowMesh;
    v.arrowBaseY = roofY + 0.035;
    v.roofCenterY = realPrepared.metrics.roofCenterY;
    v.pickMeshes = pickMeshes;
    v.wheelMeshes = wheelMeshes;
    v.scaledSize = realPrepared.metrics.scaledSize;
    v.scaleFactor = realPrepared.metrics.scaleFactor;

    if (v.shadowPlane) {
      v.shadowPlane.scale.set(scaledW * 1.24, 1, scaledL * 1.14);
    }
    if (v.clearHalo) {
      v.clearHalo.scale.set(scaledW * 1.26, 1, scaledL * 1.18);
    }
    if (v.capacityBadge) {
      v.capacityBadge.position.set(0, roofY + 0.58, 0);
    }
    if (v.state === 'AT_PICKUP' && v.pickupSlotIndex >= 0) {
      v.root.scale.setScalar(1.0);
      v.root.position.copy(this.getPickupParkPosition(v, v.pickupSlotIndex));
    }
    this.syncSeatedPassengers(v);
    this.updateCapacityBadge(v);
    this.invalidatePickCache();
  }

  /**
   * Immediately wipes active level vehicles, slots, passengers, and Out-of-Space flags when leaving
   * a level or returning to Homepage so stale level state can NEVER bleed into a newly opened level.
   */
  clearActiveLevel() {
    this._loadSeq += 1;
    this.isLoadingLevel = true;
    this.levelReady = false;
    this.activeSessionId = 0;
    this.levelData = null;
    this.unlockedBays = 4;
    this.pickupSlots = [null, null, null, null, null, null];
    this.moveHistory = [];
    this.movesCount = 0;
    this.earnedCoinsTotal = 0;
    this.boardingCooldown = 0;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;
    this._lastStateKey = '';

    notifyAndroid('onStopEngine', { vehicleId: '', withBrake: false });
    this.resetPointerState();
    this.setClearMode(false);
    this.disposeLevelVehicles();
    this.recycleAllPassengers();
    this.clearActiveEffects();
    this.syncLockedSlotPanels();
    if (this.renderer && this.scene && this.camera) {
      this.renderer.render(this.scene, this.camera);
    }
  }

  // --- STRICT VALIDATED LEVEL LOADING (Low-Memory Safe: No Blocking renderer.compile()!) ---
  async loadLevel(levelPayload, sessionId = 0) {
    const seq = ++this._loadSeq;
    this.isLoadingLevel = true;
    this.levelReady = false;
    this.activeSessionId = Number(sessionId) || 0;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;
    this.pickupSlots = [null, null, null, null, null, null];
    this.moveHistory = [];
    this.movesCount = 0;
    this.boardingCooldown = 0;
    this._lastStateKey = '';

    let level;
    try {
      level = typeof levelPayload === 'string' ? JSON.parse(levelPayload) : levelPayload;
    } catch (parseErr) {
      notifyAndroid('onLevelLoadError', { message: 'Failed to parse level data. Tap Retry.' });
      return;
    }

    const boardCheck = this.assertValidBoardLayout(level);
    if (!boardCheck.valid) {
      console.error('Board layout invariant failed:', boardCheck.reason);
      notifyAndroid('onLevelLoadError', {
        message: `Level layout validation failed: ${boardCheck.reason}`
      });
      return;
    }

    notifyAndroid('onStopEngine', { vehicleId: '', withBrake: false });
    notifyAndroid('onLevelLoadProgress', { progress: 0.12 });

    this.resetPointerState();
    this.setClearMode(false);
    this.disposeLevelVehicles();
    this.recycleAllPassengers();
    this.clearActiveEffects();
    if (this.renderer && this.scene && this.camera) {
      this.renderer.render(this.scene, this.camera);
    }

    const neededModels = Array.from(new Set(level.vehicles.map((v) => v.variant || v.modelId)));
    const loadRes = this.assetManager.areModelsReady(neededModels)
      ? { allLoaded: true, loadedCount: neededModels.length, totalCount: neededModels.length, failedIds: [] }
      : await this.assetManager.ensureAllModelsStrict(neededModels, (loaded, total) => {
          if (seq !== this._loadSeq) return;
          const frac = 0.14 + (loaded / Math.max(1, total)) * 0.58;
          notifyAndroid('onLevelLoadProgress', { progress: frac });
        });

    if (seq !== this._loadSeq) return;

    if (!loadRes.allLoaded && this.assetManager.templates.size === 0) {
      notifyAndroid('onLevelLoadError', {
        message: 'Unable to download 3D vehicle models. Please check your connection and tap Retry.'
      });
      return;
    }

    notifyAndroid('onLevelLoadProgress', { progress: 0.76 });

    this.levelData = level;
    this.gridCols = level.gridCols || level.gridSize || 9;
    this.gridRows = level.gridRows || level.gridSize || 9;
    this.gridSize = Math.max(this.gridCols, this.gridRows);
    // Session-scoped unlocked bays synchronized from Android (resets to 4 on every fresh level/restart!)
    this.unlockedBays = Math.max(4, Math.min(6, this.unlockedBays || 4));
    this.pickupSlots = [null, null, null, null, null, null];
    this.moveHistory = [];
    this.movesCount = 0;
    this.earnedCoinsTotal = 0;
    this.boardingCooldown = 0;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;
    this._lastStateKey = '';

    this.calibrateLayoutToBackground();
    this.syncLockedSlotPanels();

    const vehicleUnit = this.vehicleUnit || this.cellUnit;
    let spawnFailures = 0;

    for (const vSpec of level.vehicles) {
      try {
        const assetMeta = ASSET_MAP.get(vSpec.modelId) || ASSET_MAP.get('sedan');
        const templateKey = vSpec.variant || vSpec.modelId;
        const prepared = this.assetManager.getTemplateWithFallback(templateKey, vSpec.modelId);
        if (!prepared) {
          spawnFailures += 1;
          continue;
        }

        let arrowDir = vSpec.arrowDir;
        if (vSpec.orientation === 'H' && arrowDir !== 'E' && arrowDir !== 'W') arrowDir = 'E';
        if (vSpec.orientation === 'V' && arrowDir !== 'N' && arrowDir !== 'S') arrowDir = 'N';

        const colorKey = COLOR_PALETTE[vSpec.colorGroup]
          ? vSpec.colorGroup
          : (assetMeta.defaultColor || 'BLUE');

        const root = new THREE.Group();
        root.name = `vehicle_${vSpec.id}`;

        const scaledW = prepared.metrics.scaledSize.width * vehicleUnit;
        const scaledL = prepared.metrics.scaledSize.length * vehicleUnit;
        const roofY = prepared.metrics.roofCenterY * vehicleUnit;

        const isDenseLot = this.gridCols >= 12 || this.gridRows >= 15;
        const shadowPlane = new THREE.Mesh(this.shadowAsset.geo, this.shadowAsset.mat);
        shadowPlane.scale.set(
          scaledW * (isDenseLot ? 1.10 : 1.22),
          1,
          scaledL * (isDenseLot ? 1.05 : 1.12)
        );
        shadowPlane.position.y = 0.014;
        shadowPlane.renderOrder = 2;
        shadowPlane.raycast = NOOP_RAYCAST;
        root.add(shadowPlane);

        const clearHalo = new THREE.Mesh(this.clearHaloAsset.geo, this.clearHaloAsset.mat);
        clearHalo.scale.set(
          scaledW * (isDenseLot ? 1.14 : 1.24),
          1,
          scaledL * (isDenseLot ? 1.08 : 1.16)
        );
        clearHalo.position.y = 0.026;
        clearHalo.renderOrder = 3;
        clearHalo.visible = false;
        clearHalo.raycast = NOOP_RAYCAST;
        root.add(clearHalo);

        const modelHolder = new THREE.Group();
        const modelClone = prepared.templateRoot.clone(true);
        applyVibrantAutomotivePaint(modelClone, colorKey);
        enhanceVehicleToyDetails(modelClone, vSpec.modelId, colorKey, prepared.metrics);
        modelClone.scale.setScalar(vehicleUnit);
        modelHolder.add(modelClone);

        const arrowMesh = this.createFlushRoofArrow(scaledW, scaledL, roofY);
        modelHolder.add(arrowMesh);

        const seatedGroup = new THREE.Group();
        seatedGroup.raycast = NOOP_RAYCAST;
        modelHolder.add(seatedGroup);

        root.add(modelHolder);

        const capacity = vSpec.capacity || assetMeta.capacity || (vSpec.length === 3 ? 8 : 4);
        const capacityBadge = this.createCapacityBadgeSprite(capacity, colorKey, roofY);
        root.add(capacityBadge);

        const localBox = new THREE.Box3().setFromObject(modelClone);
        const boxHelper = new THREE.Box3Helper(localBox, 0x38bdf8);
        boxHelper.visible = this.showBounds;
        boxHelper.raycast = NOOP_RAYCAST;
        root.add(boxHelper);

        const dirInfo = DIR_VECTORS[arrowDir];
        root.rotation.y = dirInfo.yaw;
        const worldPos = this.gridToWorldCenter(vSpec.row, vSpec.col, vSpec.length, vSpec.orientation);
        root.position.copy(worldPos);

        const hitProxy = this.createVehicleHitProxy(vSpec.id, scaledW, scaledL, roofY);
        modelHolder.add(hitProxy);

        const pickMeshes = [hitProxy];
        const wheelMeshes = [];
        modelClone.traverse((node) => {
          if (node.userData.isWheelGroup) {
            wheelMeshes.push(node);
          }
          if (node.isMesh) {
            node.userData.vehicleId = vSpec.id;
            node.raycast = NOOP_RAYCAST;
            if (node.userData.isWheel && !node.userData.isWheelGroup) wheelMeshes.push(node);
          }
        });

        this.vehiclesGroup.add(root);

        this.vehicles.set(vSpec.id, {
          id: vSpec.id,
          modelId: vSpec.modelId,
          name: assetMeta.name,
          category: assetMeta.category,
          colorKey,
          capacity,
          boarded: 0,
          seatedCount: 0,
          row: vSpec.row,
          col: vSpec.col,
          length: vSpec.length,
          orientation: vSpec.orientation,
          arrowDir,
          state: 'ON_BOARD',
          pickupSlotIndex: -1,
          root,
          modelHolder,
          modelClone,
          seatedGroup,
          shadowPlane,
          clearHalo,
          capacityBadge,
          pickMeshes,
          wheelMeshes,
          arrowGroup: arrowMesh,
          arrowBaseY: roofY + 0.035,
          roofCenterY: prepared.metrics.roofCenterY,
          boxHelper,
          scaledSize: prepared.metrics.scaledSize,
          scaleFactor: prepared.metrics.scaleFactor,
          anim: null,
          vibeAnim: null,
          bounceTimer: 0,
          selectPopTimer: 0,
          pressAmt: 0,
          smokeTimer: 0,
          phase: (this.vehicles.size * 0.71) % (Math.PI * 2)
        });

        if (prepared.isFallback) {
          this.assetManager.onModelReady(vSpec.modelId, (realPrepared) => {
            this.hotSwapVehicleModel(vSpec.id, realPrepared);
          });
        }
      } catch (vehErr) {
        spawnFailures += 1;
        console.error('Failed to spawn vehicle:', vSpec.id, vehErr);
      }
    }

    if (seq !== this._loadSeq) return;
    notifyAndroid('onLevelLoadProgress', { progress: 0.86 });

    const queueColors = this.buildLevelPassengerOrder(level);
    const queueCheck = this.assertValidPassengerQueue(queueColors);
    if (!queueCheck.valid) {
      console.error('Passenger queue invariant failed:', queueCheck.reason);
      notifyAndroid('onLevelLoadError', {
        message: `Level queue validation failed: ${queueCheck.reason}`
      });
      return;
    }

    this.buildPassengerQueue(queueColors);
    this.invalidatePickCache();

    if (spawnFailures > 0 || this.vehicles.size !== level.vehicles.length || this.passengers.length === 0) {
      notifyAndroid('onLevelLoadError', {
        message: 'Some vehicles or passengers failed to initialize. Tap Retry to reload.'
      });
      return;
    }

    // Fixed snug level-wide baseline height for all waiting passenger count badges right above each slot
    this.uniformBadgeWorldY = 0.44;

    // Render verified frame 1 behind loading screen (avoid synchronous renderer.compile() GPU stall!)
    notifyAndroid('onLevelLoadProgress', { progress: 0.94 });
    if (this.renderer && this.scene && this.camera) {
      this.renderer.render(this.scene, this.camera);
    }

    // Mark level fully initialized ONLY after vehicles, passengers & slot states are verified clean
    this.isLoadingLevel = false;
    this.levelReady = true;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;

    this.emitGameState(true);
    this.clock.getDelta();

    notifyAndroid('onLevelReady', {
      levelNumber: level.number,
      sessionId: this.activeSessionId,
      vehicleCount: this.vehicles.size,
      passengerCount: this.passengers.length,
      verified: true
    });

    this.assetManager.hydrateModelsSilently(neededModels);
  }

  /**
   * Automated pre-start board validation verifying:
   * 1) All vehicles have valid orientation, arrowDir, length, and strictly in-bounds cells.
   * 2) Zero overlapping vehicles and zero head-to-head opposing pairs.
   * 3) Every single vehicle can legally exit along its arrow direction (zero circular deadlocks).
   */
  assertValidBoardLayout(level) {
    if (!level || !Array.isArray(level.vehicles) || level.vehicles.length === 0) {
      return { valid: false, reason: 'Level has no vehicles' };
    }
    const gridCols = Number(level.gridCols || level.gridSize || 0);
    const gridRows = Number(level.gridRows || level.gridSize || 0);
    if (gridCols <= 0 || gridRows <= 0) {
      return { valid: false, reason: `Invalid grid dimensions ${gridCols}x${gridRows}` };
    }

    const occ = Array.from({ length: gridRows }, () => new Int32Array(gridCols).fill(-1));
    const parsed = [];
    for (let idx = 0; idx < level.vehicles.length; idx++) {
      const v = level.vehicles[idx];
      const ori = v?.orientation;
      const dir = v?.arrowDir;
      const len = Number(v?.length || 2);
      const row = Number(v?.row);
      const col = Number(v?.col);
      if ((ori !== 'H' && ori !== 'V') || len < 2 || len > 3) {
        return { valid: false, reason: `Invalid vehicle spec at index ${idx}` };
      }
      const validDir = (ori === 'H' && (dir === 'E' || dir === 'W')) ||
        (ori === 'V' && (dir === 'N' || dir === 'S'));
      if (!validDir) {
        return { valid: false, reason: `Arrow ${dir} does not match orientation ${ori}` };
      }
      for (let k = 0; k < len; k++) {
        const r = ori === 'H' ? row : row + k;
        const c = ori === 'H' ? col + k : col;
        if (r < 0 || r >= gridRows || c < 0 || c >= gridCols) {
          return { valid: false, reason: `Vehicle ${v.id || idx} out of bounds at (${r},${c})` };
        }
        if (occ[r][c] !== -1) {
          return { valid: false, reason: `Vehicle ${v.id || idx} overlaps at (${r},${c})` };
        }
        occ[r][c] = idx;
      }
      parsed.push({ row, col, len, ori, dir });
    }

    const alive = new Uint8Array(parsed.length).fill(1);
    let remaining = parsed.length;
    while (remaining > 0) {
      let progressed = false;
      for (let i = 0; i < parsed.length; i++) {
        if (!alive[i]) continue;
        const p = parsed[i];
        let clear = true;
        if (p.dir === 'W') {
          for (let c = 0; c < p.col; c++) if (occ[p.row][c] !== -1) { clear = false; break; }
        } else if (p.dir === 'E') {
          for (let c = p.col + p.len; c < gridCols; c++) if (occ[p.row][c] !== -1) { clear = false; break; }
        } else if (p.dir === 'N') {
          for (let r = 0; r < p.row; r++) if (occ[r][p.col] !== -1) { clear = false; break; }
        } else {
          for (let r = p.row + p.len; r < gridRows; r++) if (occ[r][p.col] !== -1) { clear = false; break; }
        }
        if (clear) {
          alive[i] = 0;
          remaining -= 1;
          progressed = true;
          for (let k = 0; k < p.len; k++) {
            const r = p.ori === 'H' ? p.row : p.row + k;
            const c = p.ori === 'H' ? p.col + k : p.col;
            occ[r][c] = -1;
          }
        }
      }
      if (!progressed) {
        return { valid: false, reason: 'Board contains a blocking cycle or permanently trapped vehicle' };
      }
    }
    return { valid: true, reason: null };
  }

  /**
   * Automated pre-start assertion verifying:
   * 1) No contiguous colour run has an odd length (must be 2, 4, 6, 8, ...).
   * 2) Total passengers per colour == total vehicle seats per colour.
   * 3) Grand total passengers == sum of all vehicle capacities.
   */
  assertValidPassengerQueue(queueColors) {
    if (!Array.isArray(queueColors) || queueColors.length === 0) {
      return { valid: false, reason: 'Passenger queue is empty' };
    }

    // 1. Check every contiguous same-colour run has strictly EVEN length
    let runStart = 0;
    while (runStart < queueColors.length) {
      const col = queueColors[runStart];
      let runEnd = runStart + 1;
      while (runEnd < queueColors.length && queueColors[runEnd] === col) {
        runEnd++;
      }
      const runLen = runEnd - runStart;
      if (runLen % 2 !== 0) {
        return { valid: false, reason: `Odd passenger run (${runLen} ${col}) at index ${runStart}` };
      }
      runStart = runEnd;
    }

    // 2. Compare per-colour counts & grand total against spawned vehicles
    const seatsByColor = new Map();
    let totalSeats = 0;
    for (const v of this.vehicles.values()) {
      seatsByColor.set(v.colorKey, (seatsByColor.get(v.colorKey) || 0) + v.capacity);
      totalSeats += v.capacity;
    }

    if (queueColors.length !== totalSeats) {
      return { valid: false, reason: `Total passengers (${queueColors.length}) != total seats (${totalSeats})` };
    }

    const paxByColor = new Map();
    for (const c of queueColors) {
      paxByColor.set(c, (paxByColor.get(c) || 0) + 1);
    }

    for (const [colorKey, seats] of seatsByColor.entries()) {
      const pax = paxByColor.get(colorKey) || 0;
      if (pax !== seats) {
        return { valid: false, reason: `Colour ${colorKey} mismatch: ${pax} passengers vs ${seats} seats` };
      }
    }
    if (paxByColor.size !== seatsByColor.size) {
      return { valid: false, reason: 'Queue contains a colour not present on the board' };
    }
    return { valid: true, reason: null };
  }

  buildLevelPassengerOrder(level) {
    // Use the deterministic 4-slot-solver-verified passenger queue when provided
    if (Array.isArray(level.passengerQueue) && level.passengerQueue.length > 0) {
      const valid = level.passengerQueue.filter((c) => Boolean(COLOR_PALETTE[c]));
      if (valid.length > 0 && this.assertValidPassengerQueue(valid).valid) {
        return valid;
      }
    }
    // Fallback: emit each vehicle's exact EVEN capacity as a whole even batch
    const batches = [];
    for (const vSpec of level.vehicles) {
      if (!this.vehicles.has(vSpec.id)) continue;
      const v = this.vehicles.get(vSpec.id);
      batches.push({
        colorKey: v.colorKey,
        count: v.capacity,
        priority: this.evaluateForwardPath(v).canExit ? 0 : 1
      });
    }
    batches.sort((a, b) => a.priority - b.priority);

    const queue = [];
    for (const b of batches) {
      for (let i = 0; i < b.count; i++) {
        queue.push(b.colorKey);
      }
    }
    return queue;
  }

  getOccupiedCells(vehicle, rowOverride = null, colOverride = null) {
    const r0 = rowOverride !== null ? rowOverride : vehicle.row;
    const c0 = colOverride !== null ? colOverride : vehicle.col;
    const cells = [];
    for (let i = 0; i < vehicle.length; i++) {
      if (vehicle.orientation === 'H') {
        cells.push({ r: r0, c: c0 + i });
      } else {
        cells.push({ r: r0 + i, c: c0 });
      }
    }
    return cells;
  }

  findBoardVehicleAt(r, c, ignoreId) {
    for (const v of this.vehicles.values()) {
      if (v.state !== 'ON_BOARD' || v.id === ignoreId) continue;
      for (const cell of this.getOccupiedCells(v)) {
        if (cell.r === r && cell.c === c) return v;
      }
    }
    return null;
  }

  evaluateForwardPath(vehicle) {
    const dirInfo = DIR_VECTORS[vehicle.arrowDir];
    let step = 1;
    const maxSteps = Math.max(this.gridCols, this.gridRows) + 1;
    while (step <= maxSteps) {
      const nr = vehicle.row + dirInfo.dr * step;
      const nc = vehicle.col + dirInfo.dc * step;
      const cells = this.getOccupiedCells(vehicle, nr, nc);
      let anyInside = false;
      for (const cell of cells) {
        if (cell.r >= 0 && cell.r < this.gridRows && cell.c >= 0 && cell.c < this.gridCols) {
          anyInside = true;
          const hit = this.findBoardVehicleAt(cell.r, cell.c, vehicle.id);
          if (hit) {
            return { canExit: false, blocker: hit, stepsBeforeHit: step - 1 };
          }
        }
      }
      if (!anyInside) {
        return { canExit: true, blocker: null, stepsBeforeHit: step };
      }
      step += 1;
    }
    return { canExit: true, blocker: null, stepsBeforeHit: 0 };
  }

  countOccupiedSlots() {
    let count = 0;
    for (let i = 0; i < this.unlockedBays; i++) {
      if (this.pickupSlots[i] !== null) count += 1;
    }
    return count;
  }

  findFreePickupSlot() {
    for (let i = 0; i < this.unlockedBays; i++) {
      if (this.pickupSlots[i] === null) return i;
    }
    return -1;
  }

  buildRectilinearExitWaypoints(v, slotPos) {
    const startPos = v.root.position.clone();
    const outerLeftX = this.boardBounds.minX - 0.68;
    const outerRightX = this.boardBounds.maxX + 0.68;
    const outerBotZ = this.boardBounds.maxZ + 0.56;
    const roadZ = this.getSafeRoadLaneZ(v);

    const pts = [startPos];

    if (v.arrowDir === 'N') {
      pts.push(new THREE.Vector3(startPos.x, 0, roadZ));
      pts.push(new THREE.Vector3(slotPos.x, 0, roadZ));
      pts.push(slotPos.clone());
    } else if (v.arrowDir === 'E') {
      pts.push(new THREE.Vector3(outerRightX, 0, startPos.z));
      pts.push(new THREE.Vector3(outerRightX, 0, roadZ));
      pts.push(new THREE.Vector3(slotPos.x, 0, roadZ));
      pts.push(slotPos.clone());
    } else if (v.arrowDir === 'W') {
      pts.push(new THREE.Vector3(outerLeftX, 0, startPos.z));
      pts.push(new THREE.Vector3(outerLeftX, 0, roadZ));
      pts.push(new THREE.Vector3(slotPos.x, 0, roadZ));
      pts.push(slotPos.clone());
    } else {
      const sideX = startPos.x >= 0 ? outerRightX : outerLeftX;
      pts.push(new THREE.Vector3(startPos.x, 0, outerBotZ));
      pts.push(new THREE.Vector3(sideX, 0, outerBotZ));
      pts.push(new THREE.Vector3(sideX, 0, roadZ));
      pts.push(new THREE.Vector3(slotPos.x, 0, roadZ));
      pts.push(slotPos.clone());
    }
    return pts;
  }

  computeTotalPathLength(waypoints) {
    let total = 0;
    for (let i = 0; i < waypoints.length - 1; i++) {
      total += waypoints[i].distanceTo(waypoints[i + 1]);
    }
    return Math.max(0.1, total);
  }

  // --- FULL SNAPSHOT STATE CAPTURE FOR COMPLETE UNDO ---
  captureSnapshot() {
    const vehicleSnapshots = [];
    for (const v of this.vehicles.values()) {
      let snapState = v.state;
      let snapPos = v.root.position.clone();
      let snapYaw = v.root.rotation.y;
      let snapScale = v.root.scale.x;

      // Normalize any vehicle currently in-transit to its deterministic resting state
      if (snapState === 'TO_PICKUP' && v.pickupSlotIndex >= 0 && this.pickupSlotMetrics[v.pickupSlotIndex]) {
        snapState = 'AT_PICKUP';
        snapPos = this.getPickupParkPosition(v, v.pickupSlotIndex);
        snapYaw = Math.PI;
        snapScale = 1.0;
      } else if (snapState === 'DEPARTING') {
        snapState = 'DEPARTED';
      }

      vehicleSnapshots.push({
        id: v.id,
        state: snapState,
        pickupSlotIndex: snapState === 'AT_PICKUP' ? v.pickupSlotIndex : -1,
        boarded: v.boarded,
        seatedCount: v.boarded,
        pos: snapPos,
        yaw: snapYaw,
        scale: 1.0,
        visible: snapState !== 'DEPARTED'
      });
    }

    // Include any passengers currently mid-run back at the front of the queue snapshot
    const queueColors = [];
    for (const b of this.boardingPassengers) {
      // Revert in-flight boarding on the target vehicle snapshot so counts stay 100% consistent
      const targetSnap = vehicleSnapshots.find((s) => s.id === b.vehicle.id);
      if (targetSnap && targetSnap.boarded > 0) {
        targetSnap.boarded -= 1;
        targetSnap.seatedCount = targetSnap.boarded;
      }
      queueColors.push(b.passenger.colorKey);
    }
    for (const p of this.passengers) {
      queueColors.push(p.colorKey);
    }

    return {
      vehicles: vehicleSnapshots,
      pickupSlots: [...this.pickupSlots],
      queueColors,
      movesCount: this.movesCount,
      earnedCoinsTotal: this.earnedCoinsTotal
    };
  }

  tryDispatchVehicle(vehicleId, bypassBlockCheck = false) {
    if (!this.levelReady || this.isLoadingLevel || !this.levelData) return false;
    const v = this.vehicles.get(vehicleId);
    if (!v || v.state !== 'ON_BOARD' || v.anim) return false;
    if (this.pressedVehicle === v) {
      this.pressedVehicle = null;
    }

    // Trigger subtle Android native haptic pulse once when the player selects an active vehicle
    notifyAndroid('onVehicleSelected', { vehicleId: v.id });

    const freeSlot = this.findFreePickupSlot();
    if (freeSlot === -1 || this.isPickupSlotLocked(freeSlot)) {
      const dirInfo = DIR_VECTORS[v.arrowDir];
      this.triggerBlockedHit(v, null, dirInfo);
      // Only trigger Out of Space when BOTH conditions hold:
      // (1) all unlocked slots are settled & occupied, AND (2) no waiting passenger can board any available vehicle.
      if (this.isTrueOutOfSpaceState()) {
        this._outOfSpaceSent = true;
        this.outOfSpaceTriggered = true;
        notifyAndroid('onOutOfSpace', {
          levelNumber: this.levelData.number,
          sessionId: this.activeSessionId,
          occupiedSlots: this.countOccupiedSlots(),
          unlockedBays: this.unlockedBays,
          hasValidBoardingMatch: false,
          anyVehicleMoving: false
        });
      }
      return false;
    }

    if (!bypassBlockCheck) {
      const check = this.evaluateForwardPath(v);
      if (!check.canExit) {
        const dirInfo = DIR_VECTORS[v.arrowDir];
        this.triggerBlockedHit(v, check.blocker, dirInfo);
        notifyAndroid('onCollisionBlocked', {
          vehicleId: v.id,
          vehicleName: v.name,
          blockerName: check.blocker ? check.blocker.name : 'Blocked Vehicle'
        });
        return false;
      }
    }

    // Pre-compute path, slot target, and vectors BEFORE mutating board/slot state (transactional safety!)
    const slotMetric = this.pickupSlotMetrics[freeSlot];
    const dirInfo = DIR_VECTORS[v.arrowDir];
    if (!slotMetric || !slotMetric.center || !dirInfo) {
      return false;
    }
    const parkPos = this.getPickupParkPosition(v, freeSlot);
    const waypoints = this.buildRectilinearExitWaypoints(v, parkPos);
    const totalLength = this.computeTotalPathLength(waypoints);
    const bayScale = 1.0;

    // Capture full reversible snapshot before mutating state
    const snapshot = this.captureSnapshot();
    const prevArrowVisible = v.arrowGroup ? v.arrowGroup.visible : true;

    try {
      this.moveHistory.push(snapshot);
      if (this.moveHistory.length > 60) {
        this.moveHistory.shift();
      }

      this.pickupSlots[freeSlot] = v.id;
      v.pickupSlotIndex = freeSlot;
      v.state = 'TO_PICKUP';
      if (v.arrowGroup) v.arrowGroup.visible = false;
      if (v.clearHalo) v.clearHalo.visible = false;
      this._outOfSpaceSent = false;
      this.outOfSpaceTriggered = false;
      this.invalidatePickCache();
      this.movesCount += 1;

      v.selectPopTimer = 0;
      v.smokeTimer = 0;
      this.spawnTyreSmoke(v, dirInfo.vx, dirInfo.vz, 9, 'launch');
      if (bypassBlockCheck) {
        this.spawnCelebrationSparkles(v.root.position, 0xffe44d, 8, 1.6, 0.36);
      }

      v.anim = {
        type: 'DRIVE_TO_BAY',
        waypoints,
        segIndex: 0,
        segDist: 0,
        traveledDist: 0,
        totalLength,
        speed: 14.2,
        targetScale: bayScale,
        elapsed: 0
      };

      notifyAndroid('onPlayEngine', {
        vehicleId: v.id,
        modelId: v.modelId,
        isDeparture: false
      });

      this.emitGameState();
      return true;
    } catch (dispatchErr) {
      // Atomic rollback so a runtime error can NEVER freeze a vehicle or corrupt occupancy/slots
      console.error('tryDispatchVehicle rollback:', v.id, dispatchErr);
      if (this.pickupSlots[freeSlot] === v.id) {
        this.pickupSlots[freeSlot] = null;
      }
      v.pickupSlotIndex = -1;
      v.state = 'ON_BOARD';
      v.anim = null;
      if (v.arrowGroup) v.arrowGroup.visible = prevArrowVisible;
      if (this.moveHistory.length > 0 && this.moveHistory[this.moveHistory.length - 1] === snapshot) {
        this.moveHistory.pop();
        this.movesCount = snapshot.movesCount;
      }
      this.invalidatePickCache();
      this.emitGameState(true);
      return false;
    }
  }

  /**
   * 3-phase bumper-to-bumper blocked collision animation:
   * (1) rapid forward surge to exact bumper gap, (2) dual chassis impact + horn + spark/smoke burst + blocker jolt, (3) damped recoil & exact return.
   */
  triggerBlockedHit(selected, blocker, dirInfo) {
    const startPos = selected.root.position.clone();
    let contactDist = 0.24;

    if (blocker) {
      selected.root.updateMatrixWorld(true);
      blocker.root.updateMatrixWorld(true);
      this._tmpBoxA.setFromObject(selected.modelClone);
      this._tmpBoxB.setFromObject(blocker.modelClone);

      let gap = 0.20;
      if (dirInfo.vx > 0) {
        gap = this._tmpBoxB.min.x - this._tmpBoxA.max.x;
      } else if (dirInfo.vx < 0) {
        gap = this._tmpBoxA.min.x - this._tmpBoxB.max.x;
      } else if (dirInfo.vz > 0) {
        gap = this._tmpBoxB.min.z - this._tmpBoxA.max.z;
      } else if (dirInfo.vz < 0) {
        gap = this._tmpBoxA.min.z - this._tmpBoxB.max.z;
      }
      contactDist = Math.max(0.06, gap - 0.015);
    }

    const surgeDuration = Math.max(0.09, Math.min(0.22, contactDist / 13.5 + 0.055));
    const recoilDuration = 0.26;

    selected.anim = {
      type: 'BLOCKED_HIT',
      elapsed: 0,
      surgeDuration,
      recoilDuration,
      totalDuration: surgeDuration + recoilDuration,
      startPos,
      vx: dirInfo.vx,
      vz: dirInfo.vz,
      contactDist,
      impacted: false,
      blocker
    };
  }

  processBoarding(dt) {
    if (this.boardingCooldown > 0) {
      this.boardingCooldown = Math.max(0, this.boardingCooldown - dt);
      return;
    }
    if (this.passengers.length === 0) return;
    if (this.boardingPassengers.length >= MAX_CONCURRENT_BOARDING_PASSENGERS) return;

    const frontPassenger = this.passengers[0];
    if (!frontPassenger.emerged || Math.abs(frontPassenger.pathIdx - frontPassenger.targetIdx) > 0.26) {
      return;
    }

    let matchedVehicle = null;
    for (let i = 0; i < this.unlockedBays; i++) {
      const vid = this.pickupSlots[i];
      if (!vid) continue;
      const v = this.vehicles.get(vid);
      if (v && v.state === 'AT_PICKUP' && v.colorKey === frontPassenger.colorKey && v.boarded < v.capacity) {
        matchedVehicle = v;
        break;
      }
    }

    if (!matchedVehicle) return;

    // Original natural FIFO passenger boarding cadence & duration into parked vehicles
    this.boardingCooldown = PASSENGER_BOARDING_COOLDOWN_SEC;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;
    this.passengers.shift();
    const frontMesh = this.ensurePassengerMeshAttached(frontPassenger);
    this.refreshQueueTargets(true);
    matchedVehicle.boarded += 1;
    notifyAndroid('onPlayPassengerPop', { step: matchedVehicle.boarded });

    const targetCarPos = matchedVehicle.root.position;
    this.boardingPassengers.push({
      passenger: frontPassenger,
      vehicle: matchedVehicle,
      startPos: frontMesh.root.position.clone(),
      endPos: new THREE.Vector3(targetCarPos.x, 0.22, targetCarPos.z),
      elapsed: 0,
      duration: PASSENGER_BOARDING_DURATION_SEC,
      isLastPassengerForCar: matchedVehicle.boarded >= matchedVehicle.capacity
    });
  }

  departFullVehicle(v) {
    if (v.state !== 'AT_PICKUP') return;
    v.state = 'DEPARTING';
    this.updateCapacityBadge(v);
    if (v.pickupSlotIndex >= 0) {
      this.pickupSlots[v.pickupSlotIndex] = null;
      v.pickupSlotIndex = -1;
    }
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;

    // Coins are awarded exclusively after completing the entire level (0 coins during gameplay)
    notifyAndroid('onPlayExitSuccess', {});
    notifyAndroid('onPlayEngine', {
      vehicleId: v.id,
      modelId: v.modelId,
      isDeparture: true
    });

    const startPos = v.root.position.clone();
    const safeRoadZ = this.getSafeRoadLaneZ(v);
    const waypoints = [
      startPos,
      new THREE.Vector3(startPos.x, 0, safeRoadZ),
      new THREE.Vector3(startPos.x + 15.0, 0, safeRoadZ)
    ];
    v.smokeTimer = 0;
    this.spawnTyreSmoke(v, 0, 1, 8, 'launch');
    this.spawnCelebrationSparkles(startPos, COLOR_PALETTE[v.colorKey]?.hex || 0xffe44d, 10, 1.9, 0.42);

    v.anim = {
      type: 'DEPART',
      waypoints,
      segIndex: 0,
      segDist: 0,
      traveledDist: 0,
      totalLength: this.computeTotalPathLength(waypoints),
      speed: 16.5,
      elapsed: 0
    };
    this.emitGameState();
  }

  /**
   * Returns true if any vehicle is currently driving into a parking slot, departing, or animating.
   */
  isAnyVehicleMoving() {
    for (const v of this.vehicles.values()) {
      if (v.state === 'TO_PICKUP' || v.state === 'DEPARTING' || v.anim !== null) {
        return true;
      }
    }
    return false;
  }

  /**
   * Returns true if the waiting front passenger group can board any vehicle occupying
   * an unlocked parking slot (matching colour with remaining seat capacity), OR if any
   * parked vehicle is already at full capacity and about to depart.
   */
  hasValidPassengerBoardingMatch() {
    if (this.boardingPassengers.length > 0) return true;
    if (this.passengers.length === 0) return false;
    const frontColor = this.passengers[0].colorKey;
    for (let i = 0; i < this.unlockedBays; i++) {
      const vid = this.pickupSlots[i];
      if (!vid) continue;
      const v = this.vehicles.get(vid);
      if (!v) continue;
      // Full parked vehicle is about to depart and free a slot
      if (v.state === 'AT_PICKUP' && v.boarded >= v.capacity) {
        return true;
      }
      // Valid passenger-to-vehicle colour & capacity match exists
      if ((v.state === 'AT_PICKUP' || v.state === 'TO_PICKUP') && v.colorKey === frontColor && v.boarded < v.capacity) {
        return true;
      }
    }
    return false;
  }

  /**
   * Strict two-condition Out of Space evaluator:
   * Returns true ONLY when:
   * 1. Active, initialized level session with real moves made and no vehicles/passengers moving.
   * 2. ALL currently unlocked parking slots are settled & occupied by parked vehicles.
   * 3. NO waiting passenger group can board any available parked vehicle (no valid colour/capacity match).
   */
  isTrueOutOfSpaceState() {
    if (!this.levelReady || this.isLoadingLevel || !this.levelData) return false;
    if (this.activeSessionId <= 0 || this.movesCount <= 0) return false;
    if (this.vehicles.size === 0 || this.passengers.length === 0) return false;
    if (this.boardingPassengers.length > 0) return false;
    if (this.findFreePickupSlot() !== -1) return false;
    if (this.countOccupiedSlots() < this.unlockedBays) return false;
    if (this.isAnyVehicleMoving()) return false;

    // Verify every unlocked slot holds a settled parked vehicle that still needs passengers
    for (let i = 0; i < this.unlockedBays; i++) {
      const vid = this.pickupSlots[i];
      if (!vid) return false;
      const v = this.vehicles.get(vid);
      if (!v || v.state !== 'AT_PICKUP' || v.boarded >= v.capacity) {
        return false;
      }
    }

    if (this.hasValidPassengerBoardingMatch()) return false;
    return true;
  }

  // --- STRICT AUTOMATIC OUT-OF-SPACE CHECK (Zero Deadlock Detection, Strict Level Isolation) ---
  checkAutomaticOutOfSpace() {
    if (this._outOfSpaceSent) return;
    if (!this.isTrueOutOfSpaceState()) return;

    this._outOfSpaceSent = true;
    this.outOfSpaceTriggered = true;
    notifyAndroid('onOutOfSpace', {
      levelNumber: this.levelData.number,
      sessionId: this.activeSessionId,
      occupiedSlots: this.countOccupiedSlots(),
      unlockedBays: this.unlockedBays,
      hasValidBoardingMatch: false,
      anyVehicleMoving: false
    });
  }

  // --- BOOSTERS: FULL SNAPSHOT UNDO, INTERACTIVE CLEAR VIP, SMART SORT ---
  undoLastMove() {
    if (this.moveHistory.length === 0) return false;
    this.resetPointerState();
    this.setClearMode(false);
    notifyAndroid('onStopEngine', { vehicleId: '', withBrake: false });

    const snap = this.moveHistory.pop();
    this.pickupSlots = [...snap.pickupSlots];

    for (const vs of snap.vehicles) {
      const v = this.vehicles.get(vs.id);
      if (!v) continue;
      v.state = vs.state;
      v.pickupSlotIndex = vs.pickupSlotIndex;
      v.boarded = vs.boarded;
      v.seatedCount = vs.seatedCount;
      v.anim = null;
      v.vibeAnim = null;
      v.bounceTimer = 0;
      v.selectPopTimer = 0;
      v.root.visible = vs.visible;
      v.root.position.copy(vs.pos);
      v.root.rotation.y = vs.yaw;
      v.root.scale.setScalar(vs.scale);
      v.modelHolder.rotation.set(0, 0, 0);
      v.modelHolder.position.set(0, 0, 0);
      v.modelHolder.scale.setScalar(1);
      if (v.seatedGroup) v.seatedGroup.position.set(0, 0, 0);
      v.arrowGroup.visible = vs.state === 'ON_BOARD';
      if (v.clearHalo) v.clearHalo.visible = false;
      this.syncSeatedPassengers(v);
      this.updateCapacityBadge(v);
    }

    this.buildPassengerQueue(snap.queueColors);
    this.movesCount = snap.movesCount;
    this.earnedCoinsTotal = 0;

    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;
    this.invalidatePickCache();
    this.emitGameState(true);
    return true;
  }

  setClearMode(active) {
    const next = Boolean(active);
    if (this.clearModeActive === next) {
      this.refreshClearHalos();
      return;
    }
    this.clearModeActive = next;
    this.refreshClearHalos();
    notifyAndroid('onClearModeChanged', { active: this.clearModeActive });
  }

  refreshClearHalos() {
    let anyBlocked = false;
    if (this.clearModeActive) {
      for (const v of this.vehicles.values()) {
        if (v.state === 'ON_BOARD' && !this.evaluateForwardPath(v).canExit) {
          anyBlocked = true;
          break;
        }
      }
    }
    for (const v of this.vehicles.values()) {
      if (!v.clearHalo) continue;
      if (!this.clearModeActive || v.state !== 'ON_BOARD') {
        v.clearHalo.visible = false;
      } else {
        const isBlocked = !this.evaluateForwardPath(v).canExit;
        v.clearHalo.visible = anyBlocked ? isBlocked : true;
      }
    }
  }

  toggleClearVipMode() {
    if (this.clearModeActive) {
      this.setClearMode(false);
      return false;
    }
    if (!this.levelReady || this.isLoadingLevel || !this.levelData) return false;
    if (this.findFreePickupSlot() === -1) {
      if (this.isTrueOutOfSpaceState()) {
        this._outOfSpaceSent = true;
        this.outOfSpaceTriggered = true;
        notifyAndroid('onOutOfSpace', {
          levelNumber: this.levelData.number,
          sessionId: this.activeSessionId,
          occupiedSlots: this.countOccupiedSlots(),
          unlockedBays: this.unlockedBays,
          hasValidBoardingMatch: false,
          anyVehicleMoving: false
        });
      }
      return false;
    }
    let hasOnBoard = false;
    for (const v of this.vehicles.values()) {
      if (v.state === 'ON_BOARD') {
        hasOnBoard = true;
        break;
      }
    }
    if (!hasOnBoard) return false;
    this.setClearMode(true);
    return true;
  }

  useClearVipBooster() {
    return this.toggleClearVipMode();
  }

  /**
   * Pure queue-order, capacity-aware passenger sorting algorithm:
   * - Accepts active pickup vehicles in exact queue order and current waiting passengers.
   * - Dynamically allocates up to `Math.max(0, v.capacity - v.boarded)` matching waiting passengers
   *   per pickup vehicle in exact queue order (supporting 2, 3, 4, 5, 6, 8, or any capacity).
   * - Preserves exact passenger count, passenger colours, and relative order of all unassigned passengers.
   * - Returns null if no rearrangement is possible or the colour sequence is already optimally ordered.
   */
  computeSortedPassengerQueue(activePickupVehicles, waitingPassengers) {
    if (!Array.isArray(activePickupVehicles) || activePickupVehicles.length === 0) return null;
    if (!Array.isArray(waitingPassengers) || waitingPassengers.length === 0) return null;

    const colorPools = new Map();
    for (let i = 0; i < waitingPassengers.length; i++) {
      const c = waitingPassengers[i].colorKey;
      let pool = colorPools.get(c);
      if (!pool) {
        pool = [];
        colorPools.set(c, pool);
      }
      pool.push(i);
    }

    const colorCursor = new Map();
    const allocatedMask = new Uint8Array(waitingPassengers.length);
    const sortedFront = [];

    for (let vIdx = 0; vIdx < activePickupVehicles.length; vIdx++) {
      const v = activePickupVehicles[vIdx];
      const needed = Math.max(0, (Number(v.capacity) || 0) - (Number(v.boarded) || 0));
      if (needed <= 0) continue;

      const pool = colorPools.get(v.colorKey);
      if (!pool || pool.length === 0) continue;

      let cursor = colorCursor.get(v.colorKey) || 0;
      let taken = 0;
      while (taken < needed && cursor < pool.length) {
        const pIdx = pool[cursor++];
        allocatedMask[pIdx] = 1;
        sortedFront.push(waitingPassengers[pIdx]);
        taken += 1;
      }
      colorCursor.set(v.colorKey, cursor);
    }

    if (sortedFront.length === 0) return null;

    const reordered = sortedFront.slice();
    for (let i = 0; i < waitingPassengers.length; i++) {
      if (!allocatedMask[i]) {
        reordered.push(waitingPassengers[i]);
      }
    }

    if (reordered.length !== waitingPassengers.length) return null;

    let orderChanged = false;
    for (let i = 0; i < reordered.length; i++) {
      if (reordered[i].colorKey !== waitingPassengers[i].colorKey) {
        orderChanged = true;
        break;
      }
    }
    if (!orderChanged) return null;

    return reordered;
  }

  /**
   * Queue-order, per-vehicle capacity passenger sorting:
   * - Inspects ONLY active vehicles currently in unlocked pickup bays (0 .. unlockedBays - 1)
   *   that still need passengers, strictly in their exact pickup queue order.
   * - Dynamically reads each vehicle's colour and remaining needed seats (capacity - boarded).
   * - Groups waiting passengers into consecutive capacity-matched blocks matching each pickup vehicle,
   *   leaving remaining unassigned waiting passengers behind them in their original relative order.
   * - Never alters passenger colours, already-boarded passengers, vehicle positions, or board vehicles.
   * - Smoothly animates passengers into their new slots without overlapping or stalling boarding.
   */
  useSortBooster() {
    if (this.passengers.length === 0) return false;
    this.setClearMode(false);

    const activePickupVehicles = [];
    for (let i = 0; i < this.unlockedBays; i++) {
      const vid = this.pickupSlots[i];
      if (!vid) continue;
      const v = this.vehicles.get(vid);
      if (v && (v.state === 'AT_PICKUP' || v.state === 'TO_PICKUP') && v.boarded < v.capacity) {
        activePickupVehicles.push(v);
      }
    }

    // Do not rearrange or consume Sort if there are no active waiting vehicles in pickup bays
    if (activePickupVehicles.length === 0) return false;

    const reordered = this.computeSortedPassengerQueue(activePickupVehicles, this.passengers);
    if (!reordered) return false;

    this.passengers = reordered;
    this._outOfSpaceSent = false;
    this.outOfSpaceTriggered = false;

    // Smooth monotonic queue placement so sorted passengers glide cleanly into place without
    // overlapping each other or backtracking up the aircraft stairs, and boarding resumes immediately.
    const doorPathIdx = this.queuePoints.length;
    const visibleLimit = Math.min(this.passengers.length, doorPathIdx);
    // First pass: release any meshes pushed outside the visible queue window back to pool
    for (let idx = visibleLimit; idx < this.passengers.length; idx++) {
      const p = this.passengers[idx];
      p.wasVisible = false;
      p.emerged = false;
      p.targetIdx = doorPathIdx;
      p.pathIdx = doorPathIdx;
      p.targetPos.copy(this.aircraftDoorPos);
      if (p.mesh) {
        this.releasePassengerMesh(p.colorKey, p.mesh);
        p.mesh = null;
      }
      p.moveDelay = 0;
    }
    // Second pass: materialize & position only visible front passengers
    for (let idx = 0; idx < visibleLimit; idx++) {
      const p = this.passengers[idx];
      const mesh = this.ensurePassengerMeshAttached(p);
      p.wasVisible = true;
      p.emerged = true;
      p.targetIdx = idx;
      p.targetPos.copy(this.queuePoints[idx]);
      const startIdx = Math.min(doorPathIdx, idx + 0.95);
      p.pathIdx = startIdx;
      if (this.sampleQueuePath && mesh?.root) {
        this.sampleQueuePath(startIdx, mesh.root.position);
        mesh.root.visible = true;
        mesh.root.scale.setScalar(p.baseScale);
        if (mesh.shadow) mesh.shadow.visible = mesh.root.position.y < 0.05;
      }
      p.moveDelay = Math.min(0.045, idx * 0.004) / PASSENGER_SPEED_MULTIPLIER;
    }

    if (visibleLimit > 0 && this.queuePoints[0] && this.spawnCelebrationSparkles) {
      const frontColorHex = COLOR_PALETTE[this.passengers[0].colorKey]?.hex || 0x4ade80;
      this.spawnCelebrationSparkles(this.queuePoints[0], frontColorHex, 8, 1.4, 0.35);
    }

    this.boardingCooldown = 0;
    this.emitGameState(true);
    return true;
  }

  /**
   * Subtle, celebratory visual unlock glow directly over a newly unlocked pickup bay
   * (zero blocking text popup or toast interruption).
   */
  spawnSlotUnlockGlow(slotIndex) {
    const metric = this.pickupSlotMetrics?.[slotIndex];
    if (!metric || !this.scene) return;
    if (!this.unlockGlows) this.unlockGlows = [];

    const padW = Math.max(0.75, metric.width * 0.90);
    const padD = Math.max(0.95, metric.depth * 0.88);
    const geo = new THREE.PlaneGeometry(padW, padD);
    geo.rotateX(-Math.PI / 2);

    const mat = new THREE.MeshBasicMaterial({
      color: 0x34d399,
      transparent: true,
      opacity: 0.72,
      depthWrite: false,
      blending: THREE.AdditiveBlending
    });

    const mesh = new THREE.Mesh(geo, mat);
    mesh.position.set(metric.center.x, 0.032, metric.center.z);
    mesh.renderOrder = 6;
    mesh.raycast = NOOP_RAYCAST;
    this.scene.add(mesh);

    this.unlockGlows.push({
      mesh,
      geo,
      mat,
      elapsed: 0,
      duration: 0.88
    });

    this.spawnCelebrationSparkles(
      new THREE.Vector3(metric.center.x, 0.35, metric.center.z),
      0x34d399,
      10,
      1.35,
      0.34
    );
  }

  setUnlockedBays(count) {
    const prev = this.unlockedBays;
    this.unlockedBays = Math.max(4, Math.min(6, count));
    if (this.pressedLockedSlots) {
      this.pressedLockedSlots.clear();
    }
    this.syncLockedSlotPanels();
    if (this.unlockedBays > prev && this.levelReady && !this.isLoadingLevel) {
      this._outOfSpaceSent = false;
      this.outOfSpaceTriggered = false;
      for (let idx = prev; idx < this.unlockedBays; idx++) {
        this.spawnSlotUnlockGlow(idx);
      }
    }
    // Never emit stale state from a previous level while switching/loading levels!
    if (this.levelReady && !this.isLoadingLevel && this.levelData) {
      this.emitGameState(true);
    }
  }

  setLockedSlotPressed(slotIdx, pressed) {
    if (!this.pressedLockedSlots) this.pressedLockedSlots = new Set();
    if (pressed && slotIdx >= this.unlockedBays) {
      this.pressedLockedSlots.add(slotIdx);
    } else {
      this.pressedLockedSlots.delete(slotIdx);
    }
  }

  setShowBounds(enabled) {
    this.showBounds = Boolean(enabled);
    for (const v of this.vehicles.values()) {
      v.boxHelper.visible = this.showBounds;
    }
  }

  setSoundMuted(_muted) {
    // Handled natively in Android GameSoundManager
  }

  resetPointerState() {
    this.activePointerId = null;
    this.dragVehicle = null;
    this.pressedVehicle = null;
    this.pointerDown = null;
    this.pointerDownTime = 0;
    this.dragHandled = false;
  }

  setInputBlocked(blocked) {
    this.inputBlocked = Boolean(blocked);
    if (this.inputBlocked) {
      this.resetPointerState();
      if (this.pressedLockedSlots) this.pressedLockedSlots.clear();
    }
  }

  setPaused(isPaused) {
    const next = Boolean(isPaused);
    if (this.paused === next) return;
    this.paused = next;
    if (this.paused) {
      this.resetPointerState();
      if (this.pressedLockedSlots) this.pressedLockedSlots.clear();
      if (this.rafId) {
        cancelAnimationFrame(this.rafId);
        this.rafId = 0;
      }
    } else {
      this.clock.getDelta();
      this.startLoop();
    }
  }

  startLoop() {
    if (!this.paused && !this.rafId) {
      this.rafId = requestAnimationFrame(this.animate);
    }
  }

  async verifyAllAssets() {
    await this.assetManager.verifyAndLoadAll();
  }

  // --- PRECISION 3D RAYCAST VEHICLE SELECTION (Zero Shadow/Box/Neighbour Interference!) ---
  getNdc(clientX, clientY) {
    const rect = this.canvas.getBoundingClientRect();
    if (rect.width <= 0 || rect.height <= 0) return null;
    const normX = (clientX - rect.left) / rect.width;
    const normY = (clientY - rect.top) / rect.height;
    if (normX < 0 || normX > 1 || normY < 0.37 || normY > 0.908) {
      return null;
    }
    this._ndc.set(normX * 2 - 1, -(normY * 2 - 1));
    return this._ndc;
  }

  pickBoardVehicle(clientX, clientY) {
    if (this.inputBlocked) return null;
    const ndc = this.getNdc(clientX, clientY);
    if (!ndc) return null;

    if (this._pickMeshesDirty) {
      this._activePickMeshes.length = 0;
      for (const v of this.vehicles.values()) {
        if (v.state === 'ON_BOARD' && v.pickMeshes.length > 0) {
          v.root.updateMatrixWorld(true);
          for (let i = 0; i < v.pickMeshes.length; i++) {
            this._activePickMeshes.push(v.pickMeshes[i]);
          }
        }
      }
      this._pickMeshesDirty = false;
    }
    if (this._activePickMeshes.length === 0) return null;

    this.raycaster.setFromCamera(ndc, this.camera);
    const hits = this.raycaster.intersectObjects(this._activePickMeshes, false);
    if (hits.length === 0) return null;

    const exactId = hits[0].object?.userData?.vehicleId;
    if (exactId && this.vehicles.has(exactId)) {
      const picked = this.vehicles.get(exactId);
      if (picked.state === 'ON_BOARD' && !picked.anim) {
        return picked;
      }
    }
    return null;
  }

  handleVehicleSelection(vehicle) {
    if (!vehicle || vehicle.state !== 'ON_BOARD' || vehicle.anim) return false;
    try {
      if (this.clearModeActive) {
        const dispatched = this.tryDispatchVehicle(vehicle.id, true);
        if (dispatched) {
          this.setClearMode(false);
          notifyAndroid('onClearVipConsumed', { vehicleId: vehicle.id });
        }
        return dispatched;
      }
      return this.tryDispatchVehicle(vehicle.id, false);
    } catch (err) {
      console.error('handleVehicleSelection error:', vehicle?.id, err);
      return false;
    }
  }

  bindPointerEvents() {
    this.canvas.addEventListener('pointerdown', (e) => {
      if (this.inputBlocked) return;
      // Auto-recover if a previous pointer gesture never received pointerup/pointercancel from OS
      if (this.activePointerId !== null) {
        const staleMs = (typeof performance !== 'undefined' ? performance.now() : Date.now()) - this.pointerDownTime;
        if (staleMs > 1200) {
          this.resetPointerState();
        } else {
          return;
        }
      }
      const picked = this.pickBoardVehicle(e.clientX, e.clientY);
      if (picked) {
        this.activePointerId = e.pointerId;
        this.dragVehicle = picked;
        this.pressedVehicle = picked;
        this.dragHandled = false;
        this.pointerDown = { x: e.clientX, y: e.clientY };
        this.pointerDownTime = typeof performance !== 'undefined' ? performance.now() : Date.now();
      }
    }, { passive: true });

    this.canvas.addEventListener('pointermove', (e) => {
      if (this.inputBlocked || e.pointerId !== this.activePointerId) return;
      if (!this.dragVehicle || this.dragHandled || !this.pointerDown) return;

      const dx = e.clientX - this.pointerDown.x;
      const dy = e.clientY - this.pointerDown.y;
      const dist = Math.hypot(dx, dy);
      if (dist < 22) return;

      const dirInfo = DIR_VECTORS[this.dragVehicle.arrowDir];
      this._tmpVecA.copy(this.dragVehicle.root.position).project(this.camera);
      this._tmpVecB
        .copy(this.dragVehicle.root.position)
        .add(this._tmpVecC.set(dirInfo.vx * 1.5, 0, dirInfo.vz * 1.5))
        .project(this.camera);

      const sdx = this._tmpVecB.x - this._tmpVecA.x;
      const sdy = -(this._tmpVecB.y - this._tmpVecA.y);
      const slen = Math.hypot(sdx, sdy) || 1;
      const alignment = (dx * sdx + dy * sdy) / (dist * slen);

      this.dragHandled = true;
      if (alignment > 0.35 || this.clearModeActive) {
        const target = this.dragVehicle;
        try {
          this.handleVehicleSelection(target);
        } finally {
          this.resetPointerState();
        }
      }
    }, { passive: true });

    const onUp = (e) => {
      if (e.pointerId !== this.activePointerId) return;
      const target = this.dragVehicle;
      const downPos = this.pointerDown;
      const alreadyHandled = this.dragHandled;
      // Release pointer lock FIRST via finally guarantee so input can NEVER stay stuck
      try {
        if (!this.inputBlocked && target && !alreadyHandled && downPos) {
          const moveDist = Math.hypot(e.clientX - downPos.x, e.clientY - downPos.y);
          if (moveDist < 28) {
            const releaseHit = this.pickBoardVehicle(e.clientX, e.clientY);
            if (!releaseHit || releaseHit.id === target.id) {
              this.handleVehicleSelection(target);
            }
          }
        }
      } finally {
        this.resetPointerState();
      }
    };

    const onCancel = (e) => {
      if (e.pointerId === this.activePointerId) {
        this.resetPointerState();
      }
    };

    this.canvas.addEventListener('pointerup', onUp, { passive: true });
    this.canvas.addEventListener('pointercancel', onCancel, { passive: true });
    window.addEventListener('blur', () => this.resetPointerState());
    document.addEventListener('visibilitychange', () => {
      if (document.hidden) this.resetPointerState();
    });
  }

  bindResize() {
    window.addEventListener('resize', () => {
      const w = this.stage.clientWidth || window.innerWidth;
      const h = this.stage.clientHeight || window.innerHeight;
      this.renderer.setSize(w, h, false);
      this.calibrateLayoutToBackground();
      this.refreshQueueTargets(false);
      for (const v of this.vehicles.values()) {
        if (v.state === 'ON_BOARD' && !v.anim) {
          v.root.position.copy(this.gridToWorldCenter(v.row, v.col, v.length, v.orientation));
        } else if (v.state === 'AT_PICKUP' && v.pickupSlotIndex >= 0) {
          v.root.position.copy(this.getPickupParkPosition(v, v.pickupSlotIndex));
          v.root.scale.setScalar(1.0);
          this.updateCapacityBadge(v);
        }
      }
      this.invalidatePickCache();
    });
  }

  emitGameState(force = false) {
    if (!this.levelReady || this.isLoadingLevel || !this.levelData) {
      return;
    }

    let onBoardCount = 0;
    let activeTotal = 0;
    let departedCount = 0;

    for (const v of this.vehicles.values()) {
      if (v.state === 'ON_BOARD') onBoardCount += 1;
      if (v.state === 'DEPARTED') {
        departedCount += 1;
      } else {
        activeTotal += 1;
      }
    }

    const canUndo = this.moveHistory.length > 0;

    // Genuine level completion requires active initialized gameplay with actual moves made
    // and EVERY vehicle departed + EVERY passenger boarded.
    const isComplete =
      this.levelReady &&
      !this.isLoadingLevel &&
      this.vehicles.size > 0 &&
      this.movesCount > 0 &&
      activeTotal === 0 &&
      departedCount === this.vehicles.size &&
      this.passengers.length === 0 &&
      this.boardingPassengers.length === 0;

    const remPax = this.passengers.length + this.boardingPassengers.length;
    const occupiedSlots = this.countOccupiedSlots();
    const stateKey = `${this.levelData.number}|${this.activeSessionId}|${this.movesCount}|${occupiedSlots}|${onBoardCount}|${departedCount}|${this.unlockedBays}|${canUndo}|${isComplete}|${this.clearModeActive}`;
    if (!force && stateKey === this._lastStateKey) {
      return;
    }
    this._lastStateKey = stateKey;

    notifyAndroid('onGameStateChanged', {
      levelNumber: this.levelData.number,
      sessionId: this.activeSessionId,
      moves: this.movesCount,
      occupiedSlots,
      remainingVehicles: onBoardCount,
      departedVehicles: departedCount,
      remainingPassengers: remPax,
      totalVehicles: this.vehicles.size,
      unlockedBays: this.unlockedBays,
      canUndo,
      isComplete
    });
  }

  // --- MAIN RENDER LOOP ---
  animate() {
    if (this.paused) {
      this.rafId = 0;
      return;
    }
    this.rafId = requestAnimationFrame(this.animate);

    const dt = Math.min(this.clock.getDelta(), 0.05);
    const tNow = this.clock.elapsedTime;
    const scaleSmooth = expAlpha(9.5, dt);
    const walkYawSmooth = expAlpha(14.5, dt);
    const idleYawSmooth = expAlpha(11.0, dt);
    const legRelaxSmooth = expAlpha(16.0, dt);

    // Collect colours of currently parked pickup vehicles needing passengers (reuse Set, zero GC)
    const parkedNeedColors = this._parkedNeedColors;
    parkedNeedColors.clear();
    for (let i = 0; i < this.unlockedBays; i++) {
      const vid = this.pickupSlots[i];
      if (!vid) continue;
      const pv = this.vehicles.get(vid);
      if (pv && pv.state === 'AT_PICKUP' && pv.boarded < pv.capacity) {
        parkedNeedColors.add(pv.colorKey);
      }
    }

    // 1. Trigger FIFO passenger boarding (~145ms cadence)
    this.processBoarding(dt);

    // 2. Smooth passenger stair descent, tarmac queue motion, idle breathing & excited arm waving
    const visibleLimit = Math.min(this.passengers.length, this.queuePoints.length);
    const doorPathIdx = this.queuePoints.length;
    for (let i = 0; i < visibleLimit; i++) {
      const p = this.passengers[i];
      if (!p.mesh) {
        this.ensurePassengerMeshAttached(p);
      }
      const isExcited = p.pathIdx < this.horizontalSlotCount && parkedNeedColors.has(p.colorKey);

      if (p.moveDelay > 0) {
        p.moveDelay = Math.max(0, p.moveDelay - dt);
        if (p.emerged) {
          p.mesh.bodyGroup.position.y = Math.abs(Math.sin(tNow * 3.4 + p.phase)) * 0.03;
          p.mesh.leftLeg.rotation.x *= (1 - legRelaxSmooth);
          p.mesh.rightLeg.rotation.x *= (1 - legRelaxSmooth);
        }
        continue;
      }

      if (!p.emerged) {
        p.emerged = true;
        p.pathIdx = doorPathIdx;
        p.mesh.root.position.copy(this.aircraftDoorPos);
        p.mesh.root.scale.setScalar(p.baseScale * 0.45);
        p.mesh.root.visible = true;
      }

      const stairBaseIdx = Math.max(0, this.stairStartIdx - 1);
      const stairFactor = Math.max(0, Math.min(1, (p.pathIdx - stairBaseIdx) / Math.max(1, doorPathIdx - stairBaseIdx)));
      const connectorFactor = p.pathIdx >= this.horizontalSlotCount ? 0.90 : 1.0;
      const desiredScale = p.baseScale * (connectorFactor - stairFactor * 0.28);
      const nextScale = THREE.MathUtils.lerp(p.mesh.root.scale.x, desiredScale, scaleSmooth);
      p.mesh.root.scale.setScalar(nextScale);

      const effectiveTargetIdx = i > 0
        ? Math.max(p.targetIdx, this.passengers[i - 1].pathIdx + 0.92)
        : p.targetIdx;

      const remainingSlots = p.pathIdx - effectiveTargetIdx;
      if (Math.abs(remainingSlots) > 0.010) {
        const slotsPerSec = (p.pathIdx >= this.stairStartIdx ? 7.2 : 10.8) * PASSENGER_SPEED_MULTIPLIER;
        const step = Math.min(Math.abs(remainingSlots), dt * slotsPerSec);
        const prevPos = this._tmpVecA.copy(p.mesh.root.position);
        p.pathIdx -= Math.sign(remainingSlots) * step;
        this.sampleQueuePath(p.pathIdx, this._tmpVecB);
        p.mesh.root.position.copy(this._tmpVecB);

        const moveDx = this._tmpVecB.x - prevPos.x;
        const moveDz = this._tmpVecB.z - prevPos.z;
        if (Math.hypot(moveDx, moveDz) > 0.002) {
          const walkYaw = Math.atan2(moveDx, moveDz);
          p.mesh.root.rotation.y += shortestAngleDelta(p.mesh.root.rotation.y, walkYaw) * walkYawSmooth;
        }

        const stride = Math.sin(tNow * (13.2 * PASSENGER_SPEED_MULTIPLIER) + p.phase);
        p.mesh.leftLeg.rotation.x = stride * 0.48;
        p.mesh.rightLeg.rotation.x = -stride * 0.48;
        if (p.mesh.leftArm && p.mesh.rightArm) {
          p.mesh.leftArm.rotation.x = -stride * 0.38;
          p.mesh.rightArm.rotation.x = stride * 0.38;
          p.mesh.leftArm.rotation.z = THREE.MathUtils.lerp(p.mesh.leftArm.rotation.z, 0.20, legRelaxSmooth);
          p.mesh.rightArm.rotation.z = THREE.MathUtils.lerp(p.mesh.rightArm.rotation.z, -0.20, legRelaxSmooth);
        }
        p.mesh.bodyGroup.position.y = Math.abs(stride) * 0.055;
        if (p.mesh.shadow) p.mesh.shadow.visible = p.mesh.root.position.y < 0.05;
      } else {
        p.pathIdx = effectiveTargetIdx;
        this.sampleQueuePath(p.pathIdx, this._tmpVecB);
        p.mesh.root.position.copy(this._tmpVecB);
        const idleYaw = p.pathIdx >= this.stairStartIdx ? 0.38 : 0;
        p.mesh.root.rotation.y += shortestAngleDelta(p.mesh.root.rotation.y, idleYaw) * idleYawSmooth;
        p.mesh.leftLeg.rotation.x *= (1 - legRelaxSmooth);
        p.mesh.rightLeg.rotation.x *= (1 - legRelaxSmooth);

        if (isExcited) {
          // Excited arm-waving & joyful bounce when a matching car is waiting in a pickup bay!
          const wave = Math.sin(tNow * 11.5 + p.phase);
          p.mesh.bodyGroup.position.y = Math.abs(Math.sin(tNow * 6.5 + p.phase)) * 0.085;
          if (p.mesh.leftArm && p.mesh.rightArm) {
            p.mesh.leftArm.rotation.x *= (1 - legRelaxSmooth);
            p.mesh.rightArm.rotation.x *= (1 - legRelaxSmooth);
            p.mesh.leftArm.rotation.z = THREE.MathUtils.lerp(p.mesh.leftArm.rotation.z, -2.55 + wave * 0.45, legRelaxSmooth);
            p.mesh.rightArm.rotation.z = THREE.MathUtils.lerp(p.mesh.rightArm.rotation.z, 2.55 - wave * 0.45, legRelaxSmooth);
          }
        } else {
          // Gentle idle breathing bob
          p.mesh.bodyGroup.position.y = Math.abs(Math.sin(tNow * 3.1 + p.phase)) * 0.026;
          if (p.mesh.leftArm && p.mesh.rightArm) {
            p.mesh.leftArm.rotation.x *= (1 - legRelaxSmooth);
            p.mesh.rightArm.rotation.x *= (1 - legRelaxSmooth);
            p.mesh.leftArm.rotation.z = THREE.MathUtils.lerp(p.mesh.leftArm.rotation.z, 0.18, legRelaxSmooth);
            p.mesh.rightArm.rotation.z = THREE.MathUtils.lerp(p.mesh.rightArm.rotation.z, -0.18, legRelaxSmooth);
          }
        }
        if (p.mesh.shadow) p.mesh.shadow.visible = p.mesh.root.position.y < 0.05;
      }
    }

    // 3. Animate passengers running/hopping lively into matching parked vehicles
    for (let i = this.boardingPassengers.length - 1; i >= 0; i--) {
      const b = this.boardingPassengers[i];
      b.elapsed += dt;
      const t = Math.min(1, b.elapsed / b.duration);
      const walkT = t * t * (3 - 2 * t);
      b.passenger.mesh.root.position.lerpVectors(b.startPos, b.endPos, walkT);
      const wdx = b.endPos.x - b.startPos.x;
      const wdz = b.endPos.z - b.startPos.z;
      if (Math.hypot(wdx, wdz) > 0.01) {
        const targetYaw = Math.atan2(wdx, wdz);
        b.passenger.mesh.root.rotation.y += shortestAngleDelta(b.passenger.mesh.root.rotation.y, targetYaw) * walkYawSmooth;
      }

      b.passenger.mesh.bodyGroup.position.y = Math.abs(Math.sin(t * Math.PI * 4)) * 0.14 + Math.sin(t * Math.PI) * 0.24;
      b.passenger.mesh.leftLeg.rotation.x = Math.sin(t * Math.PI * 8) * 0.62;
      b.passenger.mesh.rightLeg.rotation.x = -Math.sin(t * Math.PI * 8) * 0.62;
      if (b.passenger.mesh.leftArm && b.passenger.mesh.rightArm) {
        b.passenger.mesh.leftArm.rotation.z = -1.6;
        b.passenger.mesh.rightArm.rotation.z = 1.6;
      }

      if (t > 0.78) {
        b.passenger.mesh.bodyGroup.scale.setScalar(Math.max(0.01, 1 - (t - 0.78) / 0.22));
      }

      if (t >= 1) {
        this.releasePassengerMesh(b.passenger.colorKey, b.passenger.mesh);
        this.boardingPassengers.splice(i, 1);

        b.vehicle.seatedCount = Math.min(b.vehicle.capacity, (b.vehicle.seatedCount || 0) + 1);
        this.syncSeatedPassengers(b.vehicle);
        this.updateCapacityBadge(b.vehicle);
        b.vehicle.bounceTimer = 0.11;
        this.spawnCelebrationSparkles(
          b.vehicle.root.position,
          COLOR_PALETTE[b.passenger.colorKey]?.hex || 0xffe44d,
          5,
          1.35,
          0.30
        );

        if (b.isLastPassengerForCar || b.vehicle.seatedCount >= b.vehicle.capacity) {
          this.departFullVehicle(b.vehicle);
        }
      }
    }

    // 3b. Smooth 115ms non-scaling press depth for locked 3D parking slot panels (zero shrinking)
    if (this.lockedSlotMeshes && this.lockedSlotMeshes.size > 0) {
      const slotPressRate = dt / 0.115;
      for (const [slotIdx, panelGroup] of this.lockedSlotMeshes.entries()) {
        if (!panelGroup.visible) {
          panelGroup.userData.pressAmt = 0;
          panelGroup.scale.setScalar(1);
          panelGroup.position.y = 0;
          continue;
        }
        const target = this.pressedLockedSlots && this.pressedLockedSlots.has(slotIdx) ? 1 : 0;
        const cur = panelGroup.userData.pressAmt || 0;
        if (cur !== target) {
          const next = target > cur
            ? Math.min(1, cur + slotPressRate)
            : Math.max(0, cur - slotPressRate);
          panelGroup.userData.pressAmt = next;
          const eased = next * next * (3 - 2 * next);
          panelGroup.scale.setScalar(1);
          panelGroup.position.y = -0.022 * eased;
        }
      }
    }

    // 4. Update vehicles: gentle roof arrow bobbing, Clear VIP halo pulse, seated passenger bounce, wheel spin & movement
    for (const v of this.vehicles.values()) {
      if (v.state === 'DEPARTED') continue;
      if (v.state === 'ON_BOARD' && v.arrowGroup && v.arrowGroup.visible) {
        v.arrowGroup.position.y = v.arrowBaseY + Math.sin(tNow * 3.8 + v.phase) * 0.022;
      }
      if (v.clearHalo && v.clearHalo.visible) {
        const pulse = 1.0 + Math.sin(tNow * 7.5) * 0.05;
        const unit = this.vehicleUnit || this.cellUnit;
        const isDenseLot = this.gridCols >= 12 || this.gridRows >= 15;
        const bw = (v.scaledSize?.width || 0.9) * unit * (isDenseLot ? 1.14 : 1.26);
        const bl = (v.scaledSize?.length || 1.8) * unit * (isDenseLot ? 1.08 : 1.18);
        v.clearHalo.scale.set(bw * pulse, 1, bl * pulse);
      }
      if (v.seatedGroup && v.seatedCount > 0) {
        if (v.state === 'DEPARTING') {
          v.seatedGroup.position.y = Math.abs(Math.sin(tNow * 14.0 + v.phase)) * 0.048;
        } else if (v.state === 'AT_PICKUP') {
          v.seatedGroup.position.y = Math.abs(Math.sin(tNow * 4.2 + v.phase)) * 0.018;
        }
      }

      // Smooth 115ms non-scaling downward depth while player touches/holds a vehicle
      const isVehiclePressed = this.pressedVehicle === v && v.state === 'ON_BOARD' && !v.anim;
      const targetPress = isVehiclePressed ? 1 : 0;
      const curPress = v.pressAmt || 0;
      if (curPress !== targetPress) {
        const pressRate = dt / 0.115;
        v.pressAmt = targetPress > curPress
          ? Math.min(1, curPress + pressRate)
          : Math.max(0, curPress - pressRate);
      }
      const pressEased = (v.pressAmt || 0) * (v.pressAmt || 0) * (3 - 2 * (v.pressAmt || 0));
      const pressDepthY = -0.025 * pressEased;

      if (v.bounceTimer > 0) {
        v.bounceTimer = Math.max(0, v.bounceTimer - dt);
        v.modelHolder.position.y = Math.sin((v.bounceTimer / 0.11) * Math.PI) * 0.085 + pressDepthY;
      } else if (v.modelHolder.position.y !== pressDepthY) {
        v.modelHolder.position.y = pressDepthY;
      }

      if (v.selectPopTimer > 0) {
        v.selectPopTimer = Math.max(0, v.selectPopTimer - dt);
        const popS = 1.0 + Math.sin((v.selectPopTimer / 0.16) * Math.PI) * 0.08;
        v.modelHolder.scale.setScalar(popS);
      } else if (v.modelHolder.scale.x !== 1) {
        v.modelHolder.scale.setScalar(1);
      }

      if (v.vibeAnim) {
        v.vibeAnim.elapsed += dt;
        const vt = Math.min(1, v.vibeAnim.elapsed / v.vibeAnim.duration);
        const damp = (1 - vt) * (1 - vt);
        const shove = Math.sin(Math.min(1, vt * 3.2) * Math.PI) * 0.13 * (1 - vt);
        const vib = Math.sin(vt * Math.PI * 8) * 0.075 * damp;
        const disp = shove + vib;
        v.root.position.set(
          v.vibeAnim.origin.x + v.vibeAnim.vx * disp,
          0,
          v.vibeAnim.origin.z + v.vibeAnim.vz * disp
        );
        v.modelHolder.rotation.z = Math.sin(vt * Math.PI * 5) * 0.085 * damp;
        v.modelHolder.rotation.x = Math.sin(vt * Math.PI * 4) * 0.065 * damp;

        if (vt >= 1) {
          v.root.position.copy(v.vibeAnim.origin);
          v.modelHolder.rotation.x = 0;
          v.modelHolder.rotation.z = 0;
          v.vibeAnim = null;
        }
      }

      if (!v.anim) continue;

      try {
        if (v.anim.type === 'BLOCKED_HIT') {
          const a = v.anim;
          a.elapsed += dt;

          let offset = 0;
          let pitch = 0;
          let roll = 0;

          if (a.elapsed < a.surgeDuration) {
            const p = a.elapsed / a.surgeDuration;
            const ease = p * p;
            offset = ease * a.contactDist;
            pitch = -0.045 * ease;
          } else {
            if (!a.impacted) {
              a.impacted = true;
              notifyAndroid('onPlayHorn', { modelId: v.modelId });

              const unit = this.vehicleUnit || this.cellUnit;
              const frontHalf = (v.scaledSize.length * unit) * 0.50;
              this._tmpVecC.set(
                a.startPos.x + a.vx * (a.contactDist + frontHalf),
                0,
                a.startPos.z + a.vz * (a.contactDist + frontHalf)
              );
              this.spawnImpactBurst(this._tmpVecC, a.vx, a.vz);

              if (a.blocker && a.blocker.state === 'ON_BOARD' && !a.blocker.anim) {
                const bOrigin = a.blocker.vibeAnim
                  ? a.blocker.vibeAnim.origin.clone()
                  : a.blocker.root.position.clone();
                a.blocker.vibeAnim = {
                  elapsed: 0,
                  duration: 0.28,
                  origin: bOrigin,
                  vx: a.vx,
                  vz: a.vz
                };
              }
            }

            const r = Math.min(1, (a.elapsed - a.surgeDuration) / a.recoilDuration);
            const damp = 1 - r;
            const mainReturn = a.contactDist * Math.pow(1 - r, 2.2);
            const recoilBounce = -0.075 * Math.sin(Math.min(1, r * 1.8) * Math.PI) * damp;
            const vib = Math.sin(r * Math.PI * 7) * 0.045 * damp * damp;
            offset = mainReturn + recoilBounce + vib;
            pitch = Math.sin(r * Math.PI * 3.0) * 0.11 * damp;
            roll = Math.sin(r * Math.PI * 6.0) * 0.045 * damp * damp;
          }

          v.root.position.set(
            a.startPos.x + a.vx * offset,
            0,
            a.startPos.z + a.vz * offset
          );
          v.modelHolder.rotation.x = pitch;
          v.modelHolder.rotation.z = roll;

          if (a.elapsed >= a.totalDuration) {
            v.root.position.copy(a.startPos);
            v.modelHolder.rotation.x = 0;
            v.modelHolder.rotation.z = 0;
            v.anim = null;
          }
        } else if (v.anim.type === 'DRIVE_TO_BAY' || v.anim.type === 'DEPART') {
          const a = v.anim;
          a.elapsed += dt;

          const accelT = Math.min(1, a.elapsed / 0.28);
          const accelMul = 0.48 + 0.52 * (accelT * accelT * (3 - 2 * accelT));
          const distLeft = Math.max(0, a.totalLength - a.traveledDist);
          const decelMul = (a.type === 'DRIVE_TO_BAY' && distLeft < 2.2)
            ? (0.45 + 0.55 * (distLeft / 2.2))
            : 1.0;

          const stepDist = a.speed * accelMul * decelMul * dt;
          let remainingDist = stepDist;
          a.traveledDist += stepDist;

          // Spin tagged wheel meshes proportionally to distance driven
          if (v.wheelMeshes && v.wheelMeshes.length > 0) {
            const wheelSpin = stepDist * 2.8;
            for (let w = 0; w < v.wheelMeshes.length; w++) {
              v.wheelMeshes[w].rotation.x += wheelSpin;
            }
          }

          let ndx = 0;
          let ndz = 1;
          let finished = false;
          let targetYaw = v.root.rotation.y;

          while (remainingDist > 0 && a.segIndex < a.waypoints.length - 1) {
            const p0 = a.waypoints[a.segIndex];
            const p1 = a.waypoints[a.segIndex + 1];
            const dx = p1.x - p0.x;
            const dz = p1.z - p0.z;
            const segLen = Math.hypot(dx, dz);

            if (segLen < 0.001) {
              a.segIndex += 1;
              a.segDist = 0;
              continue;
            }

            ndx = dx / segLen;
            ndz = dz / segLen;
            targetYaw = Math.atan2(dx, dz);
            const leftOnSeg = segLen - a.segDist;

            if (remainingDist >= leftOnSeg) {
              remainingDist -= leftOnSeg;
              v.root.position.copy(p1);
              a.segIndex += 1;
              a.segDist = 0;
              if (a.segIndex >= a.waypoints.length - 1) {
                finished = true;
                break;
              }
            } else {
              a.segDist += remainingDist;
              remainingDist = 0;
              const frac = a.segDist / segLen;
              v.root.position.set(p0.x + dx * frac, 0, p0.z + dz * frac);
            }
          }

          const prevYaw = v.root.rotation.y;
          if (a.type === 'DRIVE_TO_BAY' && a.segIndex === 0) {
            v.root.rotation.y = DIR_VECTORS[v.arrowDir].yaw;
          } else {
            v.root.rotation.y += shortestAngleDelta(v.root.rotation.y, targetYaw) * expAlpha(18.5, dt);
          }
          const yawTurnRate = shortestAngleDelta(prevYaw, v.root.rotation.y);

          if (a.type === 'DRIVE_TO_BAY') {
            // Preserve exact 1.0x vehicle size throughout driving and bay parking (zero scaling/resizing)
            if (v.root.scale.x !== 1.0) {
              v.root.scale.setScalar(1.0);
            }
          }

          // Dynamic suspension pitch on launch + gentle body roll during turns
          const targetPitch = a.elapsed < 0.24 ? -0.038 : 0.0;
          const targetRoll = THREE.MathUtils.clamp(-yawTurnRate * 1.4, -0.08, 0.08);
          v.modelHolder.rotation.x = THREE.MathUtils.lerp(v.modelHolder.rotation.x, targetPitch, expAlpha(11.0, dt));
          v.modelHolder.rotation.z = THREE.MathUtils.lerp(v.modelHolder.rotation.z, targetRoll, expAlpha(12.0, dt));
          v.modelHolder.position.y = Math.abs(Math.sin(a.elapsed * 22)) * 0.013;

          v.smokeTimer += dt;
          if (!finished && v.smokeTimer >= 0.028) {
            v.smokeTimer = 0;
            this.spawnTyreSmoke(v, ndx, ndz, 2, 'drive');
          }

          if (finished) {
            v.modelHolder.rotation.x = 0;
            v.modelHolder.rotation.z = 0;
            v.modelHolder.position.y = 0;
            if (a.type === 'DRIVE_TO_BAY') {
              v.state = 'AT_PICKUP';
              v.root.position.copy(this.getPickupParkPosition(v, v.pickupSlotIndex));
              v.root.rotation.y = Math.PI;
              v.root.scale.setScalar(1.0);
              v.anim = null;
              this.updateCapacityBadge(v);
              this.spawnTyreSmoke(v, 0, -1, 4, 'brake');
              notifyAndroid('onStopEngine', { vehicleId: v.id, withBrake: true });
              this.emitGameState();
            } else {
              v.state = 'DEPARTED';
              v.root.visible = false;
              if (v.capacityBadge) v.capacityBadge.visible = false;
              v.anim = null;
              notifyAndroid('onStopEngine', { vehicleId: v.id, withBrake: false });
              this.emitGameState(true);
            }
          }
        }
      } catch (animErr) {
        // Safe recovery if a vehicle animation ever fails mid-flight so gameplay never locks
        console.error('Vehicle animation recovery:', v.id, animErr);
        const failedType = v.anim?.type;
        v.modelHolder.rotation.set(0, 0, 0);
        v.modelHolder.position.set(0, 0, 0);
        if (failedType === 'BLOCKED_HIT') {
          if (v.anim?.startPos) v.root.position.copy(v.anim.startPos);
          v.anim = null;
        } else if (failedType === 'DRIVE_TO_BAY') {
          v.state = 'AT_PICKUP';
          v.root.position.copy(this.getPickupParkPosition(v, v.pickupSlotIndex));
          v.root.rotation.y = Math.PI;
          v.root.scale.setScalar(1.0);
          v.anim = null;
          this.updateCapacityBadge(v);
          notifyAndroid('onStopEngine', { vehicleId: v.id, withBrake: true });
          this.emitGameState(true);
        } else if (failedType === 'DEPART') {
          v.state = 'DEPARTED';
          v.root.visible = false;
          if (v.capacityBadge) v.capacityBadge.visible = false;
          v.anim = null;
          notifyAndroid('onStopEngine', { vehicleId: v.id, withBrake: false });
          this.emitGameState(true);
        } else {
          v.anim = null;
        }
      }
    }

    // 5. Strict automatic Out of Space detection (only when all slots full & nothing moving/boarding)
    this.checkAutomaticOutOfSpace();

    // 6. Update pooled exhaust, braking & collision smoke sprites
    for (let i = 0; i < this.smokePool.length; i++) {
      const p = this.smokePool[i];
      if (!p.active) continue;
      p.life += dt;
      const u = p.life / p.maxLife;
      if (u >= 1) {
        p.active = false;
        p.sprite.visible = false;
        continue;
      }
      const dragFactor = Math.exp(-p.drag * dt);
      p.vx *= dragFactor;
      p.vz *= dragFactor;
      p.sprite.position.x += p.vx * dt;
      p.sprite.position.y += p.vy * dt;
      p.sprite.position.z += p.vz * dt;
      p.mat.rotation += p.rotSpeed * dt;

      const grow = 1 - (1 - u) * (1 - u);
      const sc = p.startScale + (p.endScale - p.startScale) * grow;
      p.sprite.scale.setScalar(sc);

      const fi = Math.min(1, u / 0.12);
      const fadeIn = fi * fi * (3 - 2 * fi);
      const fadeOut = Math.pow(1 - u, 1.45);
      p.mat.opacity = p.peakOpacity * fadeIn * fadeOut;
    }

    // 7. Update pooled impact sparks
    for (let i = 0; i < this.sparkPool.length; i++) {
      const p = this.sparkPool[i];
      if (!p.active) continue;
      p.life += dt;
      const u = p.life / p.maxLife;
      if (u >= 1) {
        p.active = false;
        p.sprite.visible = false;
        continue;
      }
      p.sprite.position.x += p.vx * dt;
      p.sprite.position.y += p.vy * dt;
      p.sprite.position.z += p.vz * dt;
      p.vy -= 7.2 * dt;
      p.sprite.scale.setScalar(p.baseScale * (1 - u * 0.65));
      p.mat.opacity = 0.85 * (1 - u);
    }

    // 8. Update pooled celebration sparkles (boarding, VIP clear, departure)
    for (let i = 0; i < this.sparklePool.length; i++) {
      const p = this.sparklePool[i];
      if (!p.active) continue;
      p.life += dt;
      const u = p.life / p.maxLife;
      if (u >= 1) {
        p.active = false;
        p.sprite.visible = false;
        continue;
      }
      p.sprite.position.x += p.vx * dt;
      p.sprite.position.y += p.vy * dt;
      p.sprite.position.z += p.vz * dt;
      p.vy -= 4.2 * dt;
      p.mat.rotation += p.rotSpeed * dt;
      const pop = u < 0.22 ? (u / 0.22) : Math.max(0, 1 - (u - 0.22) / 0.78);
      p.sprite.scale.setScalar(p.baseScale * (0.45 + pop * 0.85));
      p.mat.opacity = Math.min(1, pop * 1.15);
    }

    // 9. Update subtle newly-unlocked parking slot glow highlights
    if (this.unlockGlows && this.unlockGlows.length > 0) {
      for (let i = this.unlockGlows.length - 1; i >= 0; i--) {
        const g = this.unlockGlows[i];
        g.elapsed += dt;
        const u = Math.min(1, g.elapsed / g.duration);
        if (u >= 1) {
          this.scene.remove(g.mesh);
          g.geo.dispose();
          g.mat.dispose();
          this.unlockGlows.splice(i, 1);
          continue;
        }
        const pulse = Math.sin(u * Math.PI);
        const scale = 0.94 + u * 0.18;
        g.mesh.scale.set(scale, 1, scale);
        g.mat.opacity = 0.68 * pulse * (1 - u * 0.35);
      }
    }

    this.renderer.render(this.scene, this.camera);
  }
}

const engine = new AirportParking3DEngine();

window.ParkGridAPI = {
  loadLevel: (jsonStr, sessionId = 0) => engine.loadLevel(jsonStr, sessionId),
  clearActiveLevel: () => engine.clearActiveLevel(),
  undo: () => engine.undoLastMove(),
  useClearVip: () => engine.useClearVipBooster(),
  toggleClearVipMode: () => engine.toggleClearVipMode(),
  useSort: () => engine.useSortBooster(),
  setUnlockedBays: (count) => engine.setUnlockedBays(count),
  setLockedSlotPressed: (slotIdx, pressed) => engine.setLockedSlotPressed(slotIdx, pressed),
  setShowBounds: (enabled) => engine.setShowBounds(enabled),
  setSoundMuted: (muted) => engine.setSoundMuted(muted),
  setInputBlocked: (blocked) => engine.setInputBlocked(blocked),
  setPaused: (paused) => engine.setPaused(paused),
  verifyAllAssets: () => engine.verifyAllAssets()
};
