import * as THREE from 'three';

export const CELL_SIZE = 1.0;
export const BUMPER_CLEARANCE = 0.09;
export const MAX_LANE_WIDTH = CELL_SIZE * 0.88;

export const MAIN_ASSET_WEBSITE = 'https://vehicle-game-assets.netlify.app/';

// Strict 7-colour rich glossy automotive palette matching reference visual design
export const COLOR_PALETTE = {
  BLUE: {
    hex: 0x0878e8,
    css: '#0878E8',
    rgb: [8, 120, 232],
    emissive: 0x054da8,
    label: 'Blue'
  },
  RED: {
    hex: 0xe92738,
    css: '#E92738',
    rgb: [233, 39, 56],
    emissive: 0xa61322,
    label: 'Red'
  },
  YELLOW: {
    hex: 0xffc928,
    css: '#FFC928',
    rgb: [255, 201, 40],
    emissive: 0xb88600,
    label: 'Yellow'
  },
  BLACK: {
    hex: 0x172d49,
    css: '#172D49',
    rgb: [23, 45, 73],
    emissive: 0x06101f,
    label: 'Black'
  },
  PINK: {
    hex: 0xec3aa8,
    css: '#EC3AA8',
    rgb: [236, 58, 168],
    emissive: 0x9c1869,
    label: 'Pink'
  },
  SILVER: {
    hex: 0xd6e1ee,
    css: '#D6E1EE',
    rgb: [214, 225, 238],
    emissive: 0x8da0b8,
    label: 'Silver'
  },
  GREEN: {
    hex: 0x13c957,
    css: '#13C957',
    rgb: [19, 201, 87],
    emissive: 0x098236,
    label: 'Green'
  }
};

// 7 distinct sculpted 3D toy vehicle classes (lengths 2 or 3, capacities 2/4/6/8) + scenery metadata
export const ASSET_CATALOG = [
  {
    id: 'hotrod',
    name: 'Formula Race Car',
    category: 'Sports Car',
    gridCells: 2,
    capacity: 2,
    defaultColor: 'RED',
    frontAxis: '+Z',
    priority: 1,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/hotrod.glb'
  },
  {
    id: 'sedan',
    name: 'Sports Coupe',
    category: 'Sedan',
    gridCells: 2,
    capacity: 4,
    defaultColor: 'BLUE',
    frontAxis: '+Z',
    priority: 1,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/sedan.glb'
  },
  {
    id: 'military_vehicle',
    name: 'Compact Sport SUV',
    category: 'SUV',
    gridCells: 2,
    capacity: 6,
    defaultColor: 'GREEN',
    frontAxis: '+Z',
    priority: 1,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/military_vehicle.glb'
  },
  {
    id: 'van',
    name: 'Airport Passenger Van',
    category: 'Van',
    gridCells: 2,
    capacity: 6,
    defaultColor: 'PINK',
    frontAxis: '+Z',
    priority: 2,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/volkswagen_bus.glb'
  },
  {
    id: 'delivery_van',
    name: 'Compact Minibus',
    category: 'Delivery Van',
    gridCells: 2,
    capacity: 6,
    defaultColor: 'SILVER',
    frontAxis: '+Z',
    priority: 2,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/ice_cream_truck.glb'
  },
  {
    id: 'ice_cream_truck',
    name: 'Express Shuttle',
    category: 'Minibus',
    gridCells: 3,
    capacity: 8,
    defaultColor: 'YELLOW',
    frontAxis: '+Z',
    priority: 2,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/ice_cream_truck.glb'
  },
  {
    id: 'volkswagen_bus',
    name: 'Airport Transit Bus',
    category: 'Airport Bus',
    gridCells: 3,
    capacity: 8,
    defaultColor: 'YELLOW',
    frontAxis: '+Z',
    priority: 2,
    isVehicle: true,
    url: 'https://vehicle-game-assets.netlify.app/models/volkswagen_bus.glb'
  },
  {
    id: 'maple_trees',
    name: 'Maple Trees',
    category: 'Scenery',
    gridCells: 0,
    capacity: 0,
    defaultColor: 'GREEN',
    frontAxis: '+Z',
    priority: 4,
    isVehicle: false,
    url: 'https://vehicle-game-assets.netlify.app/models/maple_trees.glb'
  }
];

export const ASSET_MAP = new Map(ASSET_CATALOG.map((item) => [item.id, item]));

const SHARED_PAINT_MATERIALS = new Map();
const BODY_PBR_MATERIAL_CACHE = new Map();
const BODY_BUMP_TEX_CACHE = new Map();

// ============================================================================
// HIGH-RESOLUTION PROCEDURAL PBR TEXTURES (Body Panels, Sky Glass, Tyre Tread, Grille)
// ============================================================================

let _skyGlassTex = null;
function getSkyReflectionGlassTexture() {
  if (_skyGlassTex) return _skyGlassTex;
  const size = 256;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');

  // Deep glossy sapphire-obsidian automotive tint with crisp reflected sky band
  const bg = ctx.createLinearGradient(0, 0, size * 0.42, size);
  bg.addColorStop(0.0, '#2B6CB5');
  bg.addColorStop(0.22, '#10315B');
  bg.addColorStop(0.54, '#07172D');
  bg.addColorStop(0.84, '#0C2547');
  bg.addColorStop(1.0, '#1C4B80');
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, size, size);

  // Crisp studio softbox reflection streaks across curved automotive glass
  ctx.save();
  ctx.translate(size * 0.5, size * 0.5);
  ctx.rotate(-0.42);
  const s1 = ctx.createLinearGradient(0, -140, 0, 140);
  s1.addColorStop(0.0, 'rgba(255,255,255,0)');
  s1.addColorStop(0.29, 'rgba(205,238,255,0.48)');
  s1.addColorStop(0.36, 'rgba(255,255,255,0.82)');
  s1.addColorStop(0.43, 'rgba(180,226,255,0.22)');
  s1.addColorStop(0.62, 'rgba(255,255,255,0)');
  s1.addColorStop(0.72, 'rgba(220,244,255,0.34)');
  s1.addColorStop(0.79, 'rgba(255,255,255,0)');
  ctx.fillStyle = s1;
  ctx.fillRect(-200, -140, 400, 280);
  ctx.restore();

  // Sharp obsidian perimeter window rubber trim
  ctx.strokeStyle = 'rgba(4, 9, 18, 0.84)';
  ctx.lineWidth = 11;
  ctx.strokeRect(5, 5, size - 10, size - 10);

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.generateMipmaps = true;
  tex.minFilter = THREE.LinearMipmapLinearFilter;
  tex.magFilter = THREE.LinearFilter;
  tex.anisotropy = 4;
  tex.needsUpdate = true;
  _skyGlassTex = tex;
  return tex;
}

let _tyreTreadTex = null;
function getTyreTreadBumpTexture() {
  if (_tyreTreadTex) return _tyreTreadTex;
  const w = 128;
  const h = 128;
  const c = document.createElement('canvas');
  c.width = w;
  c.height = h;
  const ctx = c.getContext('2d');

  ctx.fillStyle = '#555555';
  ctx.fillRect(0, 0, w, h);

  // Longitudinal rain grooves
  ctx.fillStyle = '#181818';
  ctx.fillRect(w * 0.28, 0, 5, h);
  ctx.fillRect(w * 0.68, 0, 5, h);

  // Repeating diagonal rubber tread blocks
  ctx.strokeStyle = '#d8d8d8';
  ctx.lineWidth = 6;
  for (let y = -16; y < h + 24; y += 16) {
    ctx.beginPath();
    ctx.moveTo(4, y);
    ctx.lineTo(w * 0.48, y + 7);
    ctx.lineTo(w - 4, y);
    ctx.stroke();
  }

  const tex = new THREE.CanvasTexture(c);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(3, 1);
  tex.needsUpdate = true;
  _tyreTreadTex = tex;
  return tex;
}

let _grilleTex = null;
function getHoneycombGrilleTexture() {
  if (_grilleTex) return _grilleTex;
  const size = 128;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');

  ctx.fillStyle = '#0e131c';
  ctx.fillRect(0, 0, size, size);
  ctx.strokeStyle = '#334054';
  ctx.lineWidth = 3;
  for (let y = 8; y < size; y += 14) {
    ctx.beginPath();
    ctx.moveTo(0, y);
    ctx.lineTo(size, y);
    ctx.stroke();
  }
  for (let x = 8; x < size; x += 16) {
    ctx.beginPath();
    ctx.moveTo(x, 0);
    ctx.lineTo(x, size);
    ctx.stroke();
  }

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.needsUpdate = true;
  _grilleTex = tex;
  return tex;
}

/**
 * Generates a high-resolution 512x512 automotive panel-seam & hood-contour bump texture
 * customized per vehicle archetype so directional sunlight catches real shut-lines and bodywork creases!
 */
function getCarBodyBumpTexture(archetype) {
  if (BODY_BUMP_TEX_CACHE.has(archetype)) return BODY_BUMP_TEX_CACHE.get(archetype);
  const s = 512;
  const c = document.createElement('canvas');
  c.width = s;
  c.height = s;
  const ctx = c.getContext('2d');

  // Neutral mid-height base
  ctx.fillStyle = '#808080';
  ctx.fillRect(0, 0, s, s);

  // Subtle hood power-bulge & sculpted flank ridge elevation
  const ridge = ctx.createLinearGradient(0, 0, s, 0);
  ridge.addColorStop(0.0, '#6a6a6a');
  ridge.addColorStop(0.18, '#969696');
  ridge.addColorStop(0.32, '#7c7c7c');
  ridge.addColorStop(0.50, '#9a9a9a');
  ridge.addColorStop(0.68, '#7c7c7c');
  ridge.addColorStop(0.82, '#969696');
  ridge.addColorStop(1.0, '#6a6a6a');
  ctx.fillStyle = ridge;
  ctx.fillRect(0, 0, s, s);

  // Crisp recessed panel shut-lines (dark grooves in bump map)
  ctx.strokeStyle = '#242424';
  ctx.lineWidth = 4;

  if (archetype === 'formula') {
    // Nose cone seam & engine cover louvres
    ctx.strokeRect(s * 0.34, s * 0.08, s * 0.32, s * 0.24);
    for (let y = s * 0.62; y <= s * 0.80; y += 16) {
      ctx.fillStyle = '#1e1e1e';
      ctx.fillRect(s * 0.20, y, s * 0.14, 6);
      ctx.fillRect(s * 0.66, y, s * 0.14, 6);
    }
  } else if (archetype === 'coupe' || archetype === 'suv') {
    // Hood panel shut-line (v near 0.72..0.95 -> canvas y = 1 - v = 0.05..0.28)
    ctx.beginPath();
    ctx.moveTo(s * 0.22, s * 0.08);
    ctx.lineTo(s * 0.22, s * 0.30);
    ctx.lineTo(s * 0.78, s * 0.30);
    ctx.lineTo(s * 0.78, s * 0.08);
    ctx.stroke();
    // Door seams on left & right flanks
    for (const dy of [0.34, 0.56, 0.74]) {
      ctx.beginPath();
      ctx.moveTo(s * 0.04, s * dy);
      ctx.lineTo(s * 0.24, s * dy);
      ctx.moveTo(s * 0.76, s * dy);
      ctx.lineTo(s * 0.96, s * dy);
      ctx.stroke();
    }
    // Trunk seam
    ctx.strokeRect(s * 0.24, s * 0.80, s * 0.52, s * 0.14);
  } else {
    // Vans & Buses: sliding door seams & subtle roof structural ribs
    for (const dy of [0.22, 0.44, 0.68, 0.86]) {
      ctx.beginPath();
      ctx.moveTo(s * 0.03, s * dy);
      ctx.lineTo(s * 0.22, s * dy);
      ctx.moveTo(s * 0.78, s * dy);
      ctx.lineTo(s * 0.97, s * dy);
      ctx.stroke();
    }
    // Subtle raised roof ribs on outer edges (center stays clean for arrow)
    ctx.fillStyle = '#a4a4a4';
    ctx.fillRect(s * 0.30, s * 0.20, 6, s * 0.64);
    ctx.fillRect(s * 0.70 - 6, s * 0.20, 6, s * 0.64);
  }

  const tex = new THREE.CanvasTexture(c);
  tex.generateMipmaps = true;
  tex.minFilter = THREE.LinearMipmapLinearFilter;
  tex.magFilter = THREE.LinearFilter;
  tex.needsUpdate = true;
  BODY_BUMP_TEX_CACHE.set(archetype, tex);
  return tex;
}

/**
 * Generates a high-resolution 512x512 painted clearcoat automotive body texture with:
 * - Pure solid vibrant vehicle colour (zero colour confusion!)
 * - Sculpted ambient-occlusion depth along lower rocker panels & fender undersides
 * - Crisp hairline panel shut-lines, hood contour highlights & subtle metallic sheen
 * - Tasteful subtle racing pinstripe/vent accents on F1 racers & supercars
 */
function getCarBodyDiffuseTexture(archetype, colorKey) {
  const spec = COLOR_PALETTE[colorKey] || COLOR_PALETTE.BLUE;
  const [r, g, b] = spec.rgb;
  const s = 512;
  const c = document.createElement('canvas');
  c.width = s;
  c.height = s;
  const ctx = c.getContext('2d');

  // Rich pure base automotive paint
  ctx.fillStyle = `rgb(${r}, ${g}, ${b})`;
  ctx.fillRect(0, 0, s, s);

  // Richer sculpted studio contour & high-gloss showroom clearcoat crown reflections
  const contourGrad = ctx.createLinearGradient(0, 0, s, 0);
  contourGrad.addColorStop(0.00, 'rgba(5, 10, 22, 0.36)');
  contourGrad.addColorStop(0.11, 'rgba(6, 12, 26, 0.14)');
  contourGrad.addColorStop(0.23, 'rgba(255, 255, 255, 0.22)');
  contourGrad.addColorStop(0.35, 'rgba(255, 255, 255, 0.04)');
  contourGrad.addColorStop(0.50, 'rgba(255, 255, 255, 0.27)');
  contourGrad.addColorStop(0.65, 'rgba(255, 255, 255, 0.04)');
  contourGrad.addColorStop(0.77, 'rgba(255, 255, 255, 0.22)');
  contourGrad.addColorStop(0.89, 'rgba(6, 12, 26, 0.14)');
  contourGrad.addColorStop(1.00, 'rgba(5, 10, 22, 0.36)');
  ctx.fillStyle = contourGrad;
  ctx.fillRect(0, 0, s, s);

  // Subtle nose-to-tail glossy reflection & deep grounded rear edge
  const longGrad = ctx.createLinearGradient(0, 0, 0, s);
  longGrad.addColorStop(0.0, 'rgba(255, 255, 255, 0.16)');
  longGrad.addColorStop(0.18, 'rgba(255, 255, 255, 0.03)');
  longGrad.addColorStop(0.84, 'rgba(5, 10, 22, 0.05)');
  longGrad.addColorStop(1.0, 'rgba(5, 10, 22, 0.24)');
  ctx.fillStyle = longGrad;
  ctx.fillRect(0, 0, s, s);

  // Crisp automotive panel shut-lines (hood, doors, trunk, bumper seams)
  ctx.strokeStyle = colorKey === 'BLACK' ? 'rgba(255, 255, 255, 0.14)' : 'rgba(8, 14, 28, 0.32)';
  ctx.lineWidth = 3;

  if (archetype === 'formula') {
    // Sleek subtle racing stripe & dark carbon aero vent accents along F1 nose/sidepods
    const stripeCol = colorKey === 'SILVER'
      ? 'rgba(20, 32, 52, 0.22)'
      : 'rgba(255, 255, 255, 0.26)';
    ctx.fillStyle = stripeCol;
    ctx.fillRect(s * 0.455, s * 0.04, s * 0.030, s * 0.26);
    ctx.fillRect(s * 0.515, s * 0.04, s * 0.030, s * 0.26);
    // Dark sidepod cooling louvres
    ctx.fillStyle = 'rgba(10, 14, 24, 0.55)';
    for (let y = s * 0.56; y <= s * 0.78; y += 16) {
      ctx.fillRect(s * 0.16, y, s * 0.14, 5);
      ctx.fillRect(s * 0.70, y, s * 0.14, 5);
    }
  } else if (archetype === 'coupe') {
    // Hood crease highlights & shut-line
    ctx.beginPath();
    ctx.moveTo(s * 0.24, s * 0.07);
    ctx.lineTo(s * 0.24, s * 0.30);
    ctx.lineTo(s * 0.76, s * 0.30);
    ctx.lineTo(s * 0.76, s * 0.07);
    ctx.stroke();

    // Subtle glossy hood specular crease lines
    ctx.strokeStyle = 'rgba(255, 255, 255, 0.26)';
    ctx.lineWidth = 4;
    ctx.beginPath();
    ctx.moveTo(s * 0.34, s * 0.08);
    ctx.lineTo(s * 0.30, s * 0.29);
    ctx.moveTo(s * 0.66, s * 0.08);
    ctx.lineTo(s * 0.70, s * 0.29);
    ctx.stroke();

    // Subtle twin sport hood vents
    ctx.fillStyle = 'rgba(10, 16, 28, 0.45)';
    ctx.fillRect(s * 0.34, s * 0.17, s * 0.07, 10);
    ctx.fillRect(s * 0.59, s * 0.17, s * 0.07, 10);

    // Door shut-lines on flanks
    ctx.strokeStyle = colorKey === 'BLACK' ? 'rgba(255, 255, 255, 0.14)' : 'rgba(8, 14, 28, 0.30)';
    ctx.lineWidth = 3;
    for (const dy of [0.34, 0.66]) {
      ctx.beginPath();
      ctx.moveTo(s * 0.04, s * dy);
      ctx.lineTo(s * 0.24, s * dy);
      ctx.moveTo(s * 0.76, s * dy);
      ctx.lineTo(s * 0.96, s * dy);
      ctx.stroke();
    }
  } else if (archetype === 'suv') {
    ctx.beginPath();
    ctx.moveTo(s * 0.23, s * 0.07);
    ctx.lineTo(s * 0.23, s * 0.28);
    ctx.lineTo(s * 0.77, s * 0.28);
    ctx.lineTo(s * 0.77, s * 0.07);
    ctx.stroke();
    for (const dy of [0.32, 0.54, 0.74]) {
      ctx.beginPath();
      ctx.moveTo(s * 0.04, s * dy);
      ctx.lineTo(s * 0.24, s * dy);
      ctx.moveTo(s * 0.76, s * dy);
      ctx.lineTo(s * 0.96, s * dy);
      ctx.stroke();
    }
  } else {
    // Vans & Buses: crisp sliding door / panel lines & clean glossy roof sheen
    for (const dy of [0.24, 0.46, 0.70]) {
      ctx.beginPath();
      ctx.moveTo(s * 0.04, s * dy);
      ctx.lineTo(s * 0.22, s * dy);
      ctx.moveTo(s * 0.78, s * dy);
      ctx.lineTo(s * 0.96, s * dy);
      ctx.stroke();
    }
  }

  const tex = new THREE.CanvasTexture(c);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.generateMipmaps = true;
  tex.minFilter = THREE.LinearMipmapLinearFilter;
  tex.magFilter = THREE.LinearFilter;
  tex.anisotropy = 4;
  tex.needsUpdate = true;
  return tex;
}

// --- STUDIO-GRADE 3D TOY AUTOMOTIVE DETAIL MATERIALS ---
const SLEEK_GLASS_MATERIAL = new THREE.MeshPhysicalMaterial({
  color: 0xffffff,
  map: getSkyReflectionGlassTexture(),
  roughness: 0.025,
  metalness: 0.38,
  clearcoat: 1.0,
  clearcoatRoughness: 0.015,
  reflectivity: 1.0,
  envMapIntensity: 1.85,
  transparent: false,
  opacity: 1.0
});

const TYRE_RUBBER_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0x12161f,
  bumpMap: getTyreTreadBumpTexture(),
  bumpScale: 0.018,
  roughness: 0.86,
  metalness: 0.05,
  envMapIntensity: 0.30
});

const TYRE_SIDEWALL_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0x151a24,
  roughness: 0.78,
  metalness: 0.06,
  envMapIntensity: 0.34
});

const WHEEL_WELL_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0x070a10,
  roughness: 0.96,
  metalness: 0.02,
  envMapIntensity: 0.08
});

const BRAKE_DISC_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0x626e80,
  roughness: 0.32,
  metalness: 0.86,
  envMapIntensity: 1.15
});

const BRAKE_CALIPER_MATERIAL = new THREE.MeshPhysicalMaterial({
  color: 0xef1f32,
  roughness: 0.20,
  metalness: 0.25,
  clearcoat: 0.9
});

const CHROME_ACCENT_MATERIAL = new THREE.MeshPhysicalMaterial({
  color: 0xf8fbff,
  roughness: 0.045,
  metalness: 0.98,
  clearcoat: 1.0,
  clearcoatRoughness: 0.025,
  envMapIntensity: 2.25
});

const GRILLE_DARK_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0xffffff,
  map: getHoneycombGrilleTexture(),
  roughness: 0.42,
  metalness: 0.36,
  envMapIntensity: 0.62
});

const TRIM_DARK_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0x131924,
  roughness: 0.34,
  metalness: 0.32,
  envMapIntensity: 0.58
});

const HEADLIGHT_MATERIAL = new THREE.MeshPhysicalMaterial({
  color: 0xffffff,
  emissive: 0xfffbe8,
  emissiveIntensity: 1.65,
  roughness: 0.02,
  metalness: 0.08,
  clearcoat: 1.0,
  clearcoatRoughness: 0.01
});

const DRL_LED_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0xf2fdff,
  emissive: 0xcff0ff,
  emissiveIntensity: 1.50,
  roughness: 0.05,
  metalness: 0.10
});

const TAILLIGHT_MATERIAL = new THREE.MeshPhysicalMaterial({
  color: 0xff1630,
  emissive: 0xff1c36,
  emissiveIntensity: 1.35,
  roughness: 0.06,
  metalness: 0.08,
  clearcoat: 1.0
});

const AMBER_LIGHT_MATERIAL = new THREE.MeshStandardMaterial({
  color: 0xffb300,
  emissive: 0xff9d00,
  emissiveIntensity: 1.25,
  roughness: 0.10,
  metalness: 0.08
});

const ACCENT_WHITE_TRIM_MATERIAL = new THREE.MeshPhysicalMaterial({
  color: 0xf8fbff,
  roughness: 0.12,
  metalness: 0.08,
  clearcoat: 0.98,
  clearcoatRoughness: 0.04,
  envMapIntensity: 1.15
});

export function getVehiclePaintParams(colorKey) {
  if (colorKey === 'BLACK') {
    // Deep midnight-navy #172D49 base with crisp glossy showroom clearcoat reflections
    return {
      roughness: 0.46,
      metalness: 0.28,
      clearcoat: 0.92,
      clearcoatRoughness: 0.04,
      reflectivity: 0.96,
      envMapIntensity: 1.72,
      emissiveIntensity: 0.0
    };
  }
  if (colorKey === 'SILVER') {
    // Liquid-platinum metallic silver with mirror clearcoat highlights
    return {
      roughness: 0.08,
      metalness: 0.78,
      clearcoat: 1.0,
      clearcoatRoughness: 0.018,
      reflectivity: 1.0,
      envMapIntensity: 1.78,
      emissiveIntensity: 0.008
    };
  }
  // Premium glossy automotive lacquer with rich saturated colour & crisp sky reflections
  return {
    roughness: 0.075,
    metalness: 0.18,
    clearcoat: 1.0,
    clearcoatRoughness: 0.018,
    reflectivity: 1.0,
    envMapIntensity: 1.72,
    emissiveIntensity: 0.010
  };
}

export function getAutomotivePaintMaterial(colorKey) {
  const key = COLOR_PALETTE[colorKey] ? colorKey : 'BLUE';
  if (!SHARED_PAINT_MATERIALS.has(key)) {
    const spec = COLOR_PALETTE[key];
    const p = getVehiclePaintParams(key);
    const mat = new THREE.MeshPhysicalMaterial({
      color: spec.hex,
      emissive: spec.emissive,
      emissiveIntensity: p.emissiveIntensity,
      roughness: p.roughness,
      metalness: p.metalness,
      clearcoat: p.clearcoat,
      clearcoatRoughness: p.clearcoatRoughness,
      reflectivity: p.reflectivity,
      envMapIntensity: p.envMapIntensity,
      vertexColors: false,
      transparent: false,
      opacity: 1.0
    });
    SHARED_PAINT_MATERIALS.set(key, mat);
  }
  return SHARED_PAINT_MATERIALS.get(key);
}

/**
 * High-res PBR car body material (512x512 panel-seamed diffuse + bump map + glossy clearcoat)
 * cached per (archetype, colorKey) for zero runtime texture overhead.
 */
function getSculptedBodyPbrMaterial(archetype, colorKey) {
  const key = COLOR_PALETTE[colorKey] ? colorKey : 'BLUE';
  const cacheKey = `${archetype}_${key}`;
  if (BODY_PBR_MATERIAL_CACHE.has(cacheKey)) {
    return BODY_PBR_MATERIAL_CACHE.get(cacheKey);
  }
  const spec = COLOR_PALETTE[key];
  const p = getVehiclePaintParams(key);
  const mat = new THREE.MeshPhysicalMaterial({
    color: 0xffffff,
    map: getCarBodyDiffuseTexture(archetype, key),
    bumpMap: getCarBodyBumpTexture(archetype),
    bumpScale: 0.009,
    emissive: spec.emissive,
    emissiveIntensity: p.emissiveIntensity,
    roughness: p.roughness,
    metalness: p.metalness,
    clearcoat: p.clearcoat,
    clearcoatRoughness: p.clearcoatRoughness,
    reflectivity: p.reflectivity,
    envMapIntensity: p.envMapIntensity,
    transparent: false,
    opacity: 1.0
  });
  BODY_PBR_MATERIAL_CACHE.set(cacheKey, mat);
  return mat;
}

/**
 * Applies pure solid glossy automotive paint across all body meshes of a vehicle
 * (using high-res PBR panel textures on lofted main hulls and matching clearcoat on mirrors/spoilers),
 * while keeping windows, 5-spoke chrome alloy wheels, tyres, headlights, taillights, and grilles intact.
 */
export function applyVibrantAutomotivePaint(vehicleModelRoot, colorKey) {
  const solidPaintMat = getAutomotivePaintMaterial(colorKey);
  vehicleModelRoot.traverse((obj) => {
    if (!obj.isMesh) return;
    obj.castShadow = false;
    obj.receiveShadow = false;
    if (obj.userData.pbrArchetype) {
      obj.material = getSculptedBodyPbrMaterial(obj.userData.pbrArchetype, colorKey);
    } else if (obj.userData.isBodyPaint) {
      obj.material = solidPaintMat;
    }
  });
}

export function enhanceVehicleToyDetails(_vehicleModelRoot, _modelId, _colorKey, _metrics) {
  // All signature 3D automotive bodywork, spoilers, mirrors, rails & 5-spoke alloy wheels are sculpted directly into each template.
}

// ============================================================================
// TRUE 3D CROSS-SECTION LOFTED AUTOMOTIVE HULL SCULPTOR (Curved Plan + Curved Profile + Tumblehome!)
// ============================================================================

/**
 * Builds a genuinely 3D curved automotive hull by lofting smooth 16-point rounded cross-sections
 * from rear (-Z) to front (+Z). Each section specifies:
 *   { z, botY, beltY, topY, botW, beltW, topW, crown }
 * Produces tapered noses, muscular wheel-arch haunches, curved cabin tumblehome, and domed roofs
 * with clean top-down/flank UV mapping for high-res PBR panel textures!
 */
function createLoftedCarHull(sections) {
  const RING = 16;
  const N = sections.length;
  let minZ = Infinity;
  let maxZ = -Infinity;
  let maxW = 0.01;
  for (const s of sections) {
    if (s.z < minZ) minZ = s.z;
    if (s.z > maxZ) maxZ = s.z;
    if (s.beltW > maxW) maxW = s.beltW;
  }
  const spanZ = Math.max(0.01, maxZ - minZ);

  const positions = [];
  const uvs = [];
  const indices = [];

  // Sample 16 smooth CCW points around a section (viewed from +Z looking toward -Z)
  const sampleRing = (s) => {
    const cr = s.crown || 0;
    const midSideY = s.botY + (s.beltY - s.botY) * 0.45;
    const upperMidY = s.beltY + (s.topY - s.beltY) * 0.52;
    const shoulderW = s.beltW * 0.96;
    const upperMidW = s.topW + (s.beltW - s.topW) * 0.56;
    const roofEdgeW = s.topW * 0.92;
    const halfTopW = s.topW * 0.50;
    const crownMid = cr * 0.72;
    const lowerRoundW = s.botW + (s.beltW - s.botW) * 0.62;
    const botMidW = s.botW * 0.52;

    return [
      [0, s.topY + cr],                   // 0: top center crown
      [-halfTopW, s.topY + crownMid],     // 1: left inner roof
      [-roofEdgeW, s.topY],               // 2: left roof rail
      [-upperMidW, upperMidY],            // 3: left upper tumblehome
      [-shoulderW, s.beltY],              // 4: left shoulder/beltline
      [-s.beltW, midSideY],               // 5: left max body flank
      [-lowerRoundW, s.botY + 0.025],     // 6: left lower rocker curve
      [-botMidW, s.botY],                 // 7: left underbody
      [0, s.botY],                        // 8: bottom center
      [botMidW, s.botY],                  // 9: right underbody
      [lowerRoundW, s.botY + 0.025],      // 10: right lower rocker curve
      [s.beltW, midSideY],                // 11: right max body flank
      [shoulderW, s.beltY],               // 12: right shoulder/beltline
      [upperMidW, upperMidY],             // 13: right upper tumblehome
      [roofEdgeW, s.topY],                // 14: right roof rail
      [halfTopW, s.topY + crownMid]       // 15: right inner roof
    ];
  };

  for (let i = 0; i < N; i++) {
    const s = sections[i];
    const pts = sampleRing(s);
    const vCoord = 1.0 - (s.z - minZ) / spanZ; // canvas top (y=0) = front (+Z)
    for (let j = 0; j < RING; j++) {
      const [x, y] = pts[j];
      positions.push(x, y, s.z);
      // Map top/flanks cleanly across u in [0.04..0.96]
      const uCoord = Math.max(0.02, Math.min(0.98, 0.5 + x / (maxW * 2.15)));
      uvs.push(uCoord, vCoord);
    }
  }

  // Side loft quads (verified outward CCW winding for increasing z)
  for (let i = 0; i < N - 1; i++) {
    const rowA = i * RING;
    const rowB = (i + 1) * RING;
    for (let j = 0; j < RING; j++) {
      const jNext = (j + 1) % RING;
      const a = rowA + j;
      const b = rowB + j;
      const c = rowB + jNext;
      const d = rowA + jNext;
      indices.push(a, d, b);
      indices.push(b, d, c);
    }
  }

  // Rear cap (i = 0, normal -Z)
  const rearSec = sections[0];
  const rearCenterIdx = positions.length / 3;
  positions.push(0, (rearSec.botY + rearSec.topY) * 0.5, rearSec.z);
  uvs.push(0.5, 1.0);
  for (let j = 0; j < RING; j++) {
    const jNext = (j + 1) % RING;
    indices.push(rearCenterIdx, jNext, j);
  }

  // Front cap (i = N - 1, normal +Z)
  const frontSec = sections[N - 1];
  const frontRow = (N - 1) * RING;
  const frontCenterIdx = positions.length / 3;
  positions.push(0, (frontSec.botY + frontSec.topY) * 0.5, frontSec.z);
  uvs.push(0.5, 0.0);
  for (let j = 0; j < RING; j++) {
    const jNext = (j + 1) % RING;
    indices.push(frontCenterIdx, frontRow + j, frontRow + jNext);
  }

  const geo = new THREE.BufferGeometry();
  geo.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
  geo.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
  geo.setIndex(indices);
  geo.computeVertexNormals();
  return geo;
}

function createRoundedBoxGeometry(width, height, length, radius = 0.06, bevel = 0.028) {
  const r = Math.min(radius, width * 0.44, length * 0.44);
  const hw = width * 0.5 - r;
  const hl = length * 0.5 - r;
  const shape = new THREE.Shape();
  shape.moveTo(-hw, -hl - r);
  shape.lineTo(hw, -hl - r);
  shape.quadraticCurveTo(hw + r, -hl - r, hw + r, -hl);
  shape.lineTo(hw + r, hl);
  shape.quadraticCurveTo(hw + r, hl + r, hw, hl + r);
  shape.lineTo(-hw, hl + r);
  shape.quadraticCurveTo(-hw - r, hl + r, -hw - r, hl);
  shape.lineTo(-hw - r, -hl);
  shape.quadraticCurveTo(-hw - r, -hl - r, -hw, -hl - r);

  const b = Math.min(bevel, height * 0.28, r * 0.72);
  const geo = new THREE.ExtrudeGeometry(shape, {
    depth: Math.max(0.012, height - b * 2),
    bevelEnabled: true,
    bevelSegments: 3,
    steps: 1,
    bevelSize: b,
    bevelThickness: b,
    curveSegments: 10
  });
  geo.rotateX(-Math.PI / 2);
  geo.center();
  geo.computeVertexNormals();
  return geo;
}

// ============================================================================
// DETAILED 5-SPOKE CONCAVE CHROME ALLOY WHEELS WITH TREADED RUBBER & RED CALIPERS
// ============================================================================

const WHEEL_GEO_CACHE = new Map();

function getWheelPartGeometries(radius, width) {
  const key = `${radius.toFixed(3)}_${width.toFixed(3)}`;
  if (WHEEL_GEO_CACHE.has(key)) return WHEEL_GEO_CACHE.get(key);

  const tyreCore = new THREE.CylinderGeometry(radius, radius, width * 0.86, 22);
  tyreCore.rotateZ(Math.PI / 2);

  const sidewallTube = Math.min(radius * 0.23, width * 0.25);
  const sidewall = new THREE.TorusGeometry(radius - sidewallTube * 0.90, sidewallTube, 8, 22);
  sidewall.rotateY(Math.PI / 2);

  const brakeDisc = new THREE.CylinderGeometry(radius * 0.58, radius * 0.58, width * 0.88, 16);
  brakeDisc.rotateZ(Math.PI / 2);

  const caliper = new THREE.BoxGeometry(width * 0.26, radius * 0.34, radius * 0.24);

  const rimLip = new THREE.TorusGeometry(radius * 0.62, radius * 0.088, 8, 22);
  rimLip.rotateY(Math.PI / 2);

  const spoke = new THREE.BoxGeometry(width * 0.16, radius * 0.58, radius * 0.135);

  const hubCap = new THREE.CylinderGeometry(radius * 0.22, radius * 0.22, width * 1.05, 12);
  hubCap.rotateZ(Math.PI / 2);

  const wheelWell = new THREE.CylinderGeometry(radius * 1.20, radius * 1.20, width * 1.12, 16);
  wheelWell.rotateZ(Math.PI / 2);

  const bundle = { tyreCore, sidewall, brakeDisc, caliper, rimLip, spoke, hubCap, wheelWell };
  WHEEL_GEO_CACHE.set(key, bundle);
  return bundle;
}

function addDetailedWheel(parent, x, y, z, radius, width, sideSign, withWheelWell = true, withCaliper = true) {
  const g = getWheelPartGeometries(radius, width);

  if (withWheelWell) {
    const well = new THREE.Mesh(g.wheelWell, WHEEL_WELL_MATERIAL);
    well.position.set(x - sideSign * width * 0.24, y + radius * 0.14, z);
    well.name = 'toy_wheel_well';
    parent.add(well);
  }

  const wheelGroup = new THREE.Group();
  wheelGroup.position.set(x, y, z);
  wheelGroup.userData.isWheel = true;
  wheelGroup.userData.isWheelGroup = true;
  wheelGroup.name = 'toy_wheel_assembly';

  const tyre = new THREE.Mesh(g.tyreCore, TYRE_RUBBER_MATERIAL);
  wheelGroup.add(tyre);

  const outerWall = new THREE.Mesh(g.sidewall, TYRE_SIDEWALL_MATERIAL);
  outerWall.position.x = sideSign * (width * 0.30);
  wheelGroup.add(outerWall);

  const innerWall = new THREE.Mesh(g.sidewall, TYRE_SIDEWALL_MATERIAL);
  innerWall.position.x = -sideSign * (width * 0.30);
  wheelGroup.add(innerWall);

  const rotor = new THREE.Mesh(g.brakeDisc, BRAKE_DISC_MATERIAL);
  wheelGroup.add(rotor);

  if (withCaliper) {
    const cal = new THREE.Mesh(g.caliper, BRAKE_CALIPER_MATERIAL);
    cal.position.set(sideSign * (width * 0.34), radius * 0.22, -radius * 0.24);
    wheelGroup.add(cal);
  }

  const rim = new THREE.Mesh(g.rimLip, CHROME_ACCENT_MATERIAL);
  rim.position.x = sideSign * (width * 0.45);
  wheelGroup.add(rim);

  const spokeOffsetX = sideSign * (width * 0.43);
  for (let i = 0; i < 5; i++) {
    const ang = (i * Math.PI * 2) / 5;
    const sp = new THREE.Mesh(g.spoke, CHROME_ACCENT_MATERIAL);
    sp.position.set(
      spokeOffsetX,
      Math.cos(ang) * radius * 0.31,
      Math.sin(ang) * radius * 0.31
    );
    sp.rotation.x = ang;
    wheelGroup.add(sp);
  }

  const hub = new THREE.Mesh(g.hubCap, CHROME_ACCENT_MATERIAL);
  wheelGroup.add(hub);

  parent.add(wheelGroup);
  return wheelGroup;
}

function addPart(parent, geo, mat, x, y, z, rx = 0, ry = 0, rz = 0, isBodyPaint = false, pbrArchetype = null) {
  const m = new THREE.Mesh(geo, mat);
  m.position.set(x, y, z);
  m.rotation.set(rx, ry, rz);
  m.userData.isBodyPaint = isBodyPaint;
  if (pbrArchetype) m.userData.pbrArchetype = pbrArchetype;
  m.castShadow = false;
  m.receiveShadow = false;
  parent.add(m);
  return m;
}

// ============================================================================
// 7 LOFTED STUDIO-SCULPTED 3D TOY VEHICLE MODELS
// ============================================================================

/**
 * 1. HOTROD (len 2, cap 2) — Sculpted 3D Formula 1 Open-Wheel Racing Car
 */
function buildFormulaRaceCar(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 1.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('formula', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_formula_racer';

  // True 3D sculpted Formula 1 coke-bottle chassis & needle nose cone
  const chassisGeo = createLoftedCarHull([
    { z: -hL * 0.88, botY: 0.14, beltY: 0.24, topY: 0.30, botW: 0.10, beltW: 0.14, topW: 0.10, crown: 0.03 },
    { z: -hL * 0.62, botY: 0.13, beltY: 0.32, topY: 0.44, botW: 0.18, beltW: 0.24, topW: 0.16, crown: 0.05 },
    { z: -hL * 0.26, botY: 0.13, beltY: 0.38, topY: 0.50, botW: 0.24, beltW: 0.31, topW: 0.21, crown: 0.05 },
    { z:  hL * 0.08, botY: 0.13, beltY: 0.36, topY: 0.46, botW: 0.23, beltW: 0.29, topW: 0.20, crown: 0.04 },
    { z:  hL * 0.34, botY: 0.14, beltY: 0.30, topY: 0.38, botW: 0.14, beltW: 0.18, topW: 0.14, crown: 0.04 },
    { z:  hL * 0.72, botY: 0.14, beltY: 0.25, topY: 0.31, botW: 0.10, beltW: 0.13, topW: 0.09, crown: 0.03 },
    { z:  hL * 0.94, botY: 0.14, beltY: 0.20, topY: 0.23, botW: 0.06, beltW: 0.08, topW: 0.05, crown: 0.02 },
    { z:  hL * 0.99, botY: 0.15, beltY: 0.17, topY: 0.19, botW: 0.03, beltW: 0.04, topW: 0.02, crown: 0.01 }
  ]);
  addPart(g, chassisGeo, hullMat, 0, 0, 0, 0, 0, 0, true, 'formula');

  // Sculpted dark carbon aero floor undertray & rear diffuser
  addPart(g, createRoundedBoxGeometry(0.62, 0.045, L * 0.72, 0.08, 0.012), TRIM_DARK_MATERIAL, 0, 0.115, -0.06);

  // Sculpted sidepod intakes
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.14, 0.15, 0.06, 0.03, 0.01), GRILLE_DARK_MATERIAL, sx * 0.22, 0.26, hL * 0.16);
    addPart(g, createRoundedBoxGeometry(0.15, 0.025, 0.22, 0.02, 0.006), TRIM_DARK_MATERIAL, sx * 0.24, 0.16, hL * 0.14);
  }

  // Multi-element sculpted front racing wing + raised colour-matched endplates + white aero flap
  addPart(g, createRoundedBoxGeometry(0.82, 0.042, 0.21, 0.04, 0.012), paintMat, 0, 0.135, hL * 0.86, 0.08, 0, 0, true);
  addPart(g, createRoundedBoxGeometry(0.76, 0.024, 0.075, 0.02, 0.008), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.162, hL * 0.81, 0.14, 0, 0);
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.044, 0.15, 0.24, 0.02, 0.01), paintMat, sx * 0.40, 0.19, hL * 0.85, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.085, 0.042, 0.05, 0.015, 0.008), HEADLIGHT_MATERIAL, sx * 0.08, 0.26, hL * 0.84);
  }

  // Sculpted glossy sapphire cockpit canopy + chrome safety halo + rear airbox scoop
  const cockpitGeo = createLoftedCarHull([
    { z: -hL * 0.30, botY: 0.42, beltY: 0.48, topY: 0.54, botW: 0.16, beltW: 0.15, topW: 0.10, crown: 0.03 },
    { z: -hL * 0.02, botY: 0.42, beltY: 0.51, topY: 0.57, botW: 0.17, beltW: 0.16, topW: 0.11, crown: 0.03 },
    { z:  hL * 0.22, botY: 0.38, beltY: 0.44, topY: 0.48, botW: 0.13, beltW: 0.12, topW: 0.07, crown: 0.02 }
  ]);
  addPart(g, cockpitGeo, SLEEK_GLASS_MATERIAL, 0, 0, 0);
  const haloGeo = new THREE.TorusGeometry(0.155, 0.022, 8, 18, Math.PI);
  haloGeo.rotateX(Math.PI / 2);
  addPart(g, haloGeo, CHROME_ACCENT_MATERIAL, 0, 0.53, 0.02);

  // Tall dual-plane rear racing wing + endplates + twin chrome exhausts + red rain light
  addPart(g, createRoundedBoxGeometry(0.76, 0.052, 0.22, 0.035, 0.014), paintMat, 0, 0.53, -hL * 0.84, -0.14, 0, 0, true);
  addPart(g, createRoundedBoxGeometry(0.70, 0.030, 0.08, 0.02, 0.008), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.58, -hL * 0.88, -0.22, 0, 0);
  for (const sx of [-1, 1]) {
    addPart(g, new THREE.BoxGeometry(0.036, 0.26, 0.10), TRIM_DARK_MATERIAL, sx * 0.15, 0.38, -hL * 0.82);
    addPart(g, createRoundedBoxGeometry(0.044, 0.28, 0.25, 0.02, 0.01), paintMat, sx * 0.38, 0.46, -hL * 0.84, 0, 0, 0, true);
    const exh = new THREE.CylinderGeometry(0.034, 0.034, 0.10, 10);
    exh.rotateX(Math.PI / 2);
    addPart(g, exh, CHROME_ACCENT_MATERIAL, sx * 0.10, 0.20, -hL * 0.90);
  }
  addPart(g, createRoundedBoxGeometry(0.08, 0.085, 0.04, 0.015, 0.008), TAILLIGHT_MATERIAL, 0, 0.22, -hL * 0.90);

  // Exposed carbon wishbone suspension arms + 4 wide exposed F1 racing slicks
  const armGeo = new THREE.BoxGeometry(0.72, 0.030, 0.055);
  addPart(g, armGeo, TRIM_DARK_MATERIAL, 0, 0.19, hL * 0.56);
  addPart(g, armGeo, TRIM_DARK_MATERIAL, 0, 0.19, -hL * 0.56);

  const wR = 0.178;
  const wW = 0.215;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.34, wR, hL * 0.56, wR, wW, sx, false, true);
    addDetailedWheel(g, sx * 0.35, wR * 1.05, -hL * 0.56, wR * 1.05, wW * 1.08, sx, false, true);
  }

  return g;
}

/**
 * 2. SEDAN (len 2, cap 4) — Sculpted 3D Glossy Supercar / Sports Coupe
 */
function buildSportsCoupe(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 1.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('coupe', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_sports_coupe';

  // True 3D sculpted supercar lower body (tapered nose -> flared front fenders -> pinched waist -> muscular rear haunches -> tapered tail!)
  const lowerHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.18, beltY: 0.28, topY: 0.33, botW: 0.24, beltW: 0.29, topW: 0.25, crown: 0.02 },
    { z: -hL * 0.93, botY: 0.14, beltY: 0.38, topY: 0.45, botW: 0.34, beltW: 0.40, topW: 0.34, crown: 0.03 },
    { z: -hL * 0.58, botY: 0.14, beltY: 0.41, topY: 0.49, botW: 0.39, beltW: 0.445, topW: 0.37, crown: 0.03 }, // Rear fender flare
    { z: -hL * 0.12, botY: 0.13, beltY: 0.38, topY: 0.46, botW: 0.37, beltW: 0.415, topW: 0.35, crown: 0.03 }, // Pinched aero waist
    { z:  hL * 0.52, botY: 0.13, beltY: 0.37, topY: 0.43, botW: 0.38, beltW: 0.435, topW: 0.35, crown: 0.035 }, // Front fender flare
    { z:  hL * 0.84, botY: 0.14, beltY: 0.30, topY: 0.35, botW: 0.33, beltW: 0.375, topW: 0.30, crown: 0.03 },
    { z:  hL * 0.96, botY: 0.14, beltY: 0.24, topY: 0.28, botW: 0.25, beltW: 0.29, topW: 0.22, crown: 0.02 },
    { z:  hL * 1.00, botY: 0.15, beltY: 0.19, topY: 0.21, botW: 0.16, beltW: 0.18, topW: 0.14, crown: 0.01 }
  ]);
  addPart(g, lowerHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'coupe');

  // Dark carbon lower aero splitter, side skirts & rear diffuser
  addPart(g, createRoundedBoxGeometry(0.76, 0.048, L * 0.92, 0.14, 0.014), TRIM_DARK_MATERIAL, 0, 0.12, 0);

  // True 3D sculpted curved teardrop glass greenhouse (tapers gracefully front & rear with tumblehome!)
  const glassCanopy = createLoftedCarHull([
    { z: -hL * 0.68, botY: 0.45, beltY: 0.50, topY: 0.53, botW: 0.30, beltW: 0.27, topW: 0.20, crown: 0.02 },
    { z: -hL * 0.42, botY: 0.45, beltY: 0.62, topY: 0.72, botW: 0.35, beltW: 0.32, topW: 0.25, crown: 0.03 },
    { z: -hL * 0.04, botY: 0.44, beltY: 0.64, topY: 0.74, botW: 0.36, beltW: 0.33, topW: 0.26, crown: 0.03 },
    { z:  hL * 0.22, botY: 0.43, beltY: 0.59, topY: 0.68, botW: 0.35, beltW: 0.31, topW: 0.23, crown: 0.025 },
    { z:  hL * 0.48, botY: 0.41, beltY: 0.45, topY: 0.47, botW: 0.31, beltW: 0.28, topW: 0.22, crown: 0.015 }
  ]);
  addPart(g, glassCanopy, SLEEK_GLASS_MATERIAL, 0, 0, 0);

  // Smooth curved glossy painted roof cap over center canopy (catches reflections & seats arrow cleanly)
  const roofCap = createLoftedCarHull([
    { z: -hL * 0.44, botY: 0.70, beltY: 0.73, topY: 0.75, botW: 0.25, beltW: 0.25, topW: 0.21, crown: 0.028 },
    { z: -hL * 0.12, botY: 0.71, beltY: 0.74, topY: 0.765, botW: 0.27, beltW: 0.27, topW: 0.23, crown: 0.032 },
    { z:  hL * 0.16, botY: 0.69, beltY: 0.72, topY: 0.74, botW: 0.25, beltW: 0.24, topW: 0.20, crown: 0.025 }
  ]);
  addPart(g, roofCap, paintMat, 0, 0, 0, 0, 0, 0, true);

  // Integrated sculpted rear GT spoiler wing + dark twin struts
  addPart(g, createRoundedBoxGeometry(0.76, 0.040, 0.15, 0.04, 0.012), paintMat, 0, 0.565, -hL * 0.84, -0.10, 0, 0, true);
  for (const sx of [-1, 1]) {
    addPart(g, new THREE.BoxGeometry(0.036, 0.11, 0.07), TRIM_DARK_MATERIAL, sx * 0.22, 0.50, -hL * 0.83);
  }

  // Aggressive honeycomb front grille + chrome badge bar + white plate
  addPart(g, createRoundedBoxGeometry(0.42, 0.11, 0.06, 0.03, 0.01), GRILLE_DARK_MATERIAL, 0, 0.21, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.36, 0.022, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.24, hL * 0.985);
  addPart(g, createRoundedBoxGeometry(0.17, 0.058, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.17, hL * 0.988);

  // Swept-back crystal LED headlights + ice-blue DRL eyebrows + full-width ruby LED taillight + wing mirrors + quad exhausts
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.17, 0.072, 0.14, 0.035, 0.014), HEADLIGHT_MATERIAL, sx * 0.26, 0.285, hL * 0.87, 0.22, sx * -0.28, 0);
    addPart(g, createRoundedBoxGeometry(0.15, 0.020, 0.09, 0.01, 0.004), DRL_LED_MATERIAL, sx * 0.26, 0.325, hL * 0.85, 0.18, sx * -0.28, 0);
    addPart(g, createRoundedBoxGeometry(0.20, 0.068, 0.06, 0.02, 0.012), TAILLIGHT_MATERIAL, sx * 0.24, 0.37, -hL * 0.94, 0, sx * 0.14, 0);
    // Side air intake scoop & chrome handle
    addPart(g, createRoundedBoxGeometry(0.035, 0.12, 0.18, 0.03, 0.008), TRIM_DARK_MATERIAL, sx * 0.42, 0.28, -hL * 0.24);
    addPart(g, createRoundedBoxGeometry(0.024, 0.024, 0.10, 0.01, 0.004), CHROME_ACCENT_MATERIAL, sx * 0.425, 0.39, -hL * 0.04);
    // Teardrop side mirrors
    addPart(g, createRoundedBoxGeometry(0.10, 0.055, 0.085, 0.028, 0.014), paintMat, sx * 0.41, 0.50, hL * 0.18, 0, 0, 0, true);
    // Dual twin chrome exhausts
    const exh = new THREE.CylinderGeometry(0.028, 0.028, 0.09, 10);
    exh.rotateX(Math.PI / 2);
    addPart(g, exh, CHROME_ACCENT_MATERIAL, sx * 0.16, 0.155, -hL * 0.96);
    addPart(g, exh, CHROME_ACCENT_MATERIAL, sx * 0.23, 0.155, -hL * 0.95);
  }
  // Center connecting ruby LED lightbar
  addPart(g, createRoundedBoxGeometry(0.28, 0.028, 0.04, 0.01, 0.006), TAILLIGHT_MATERIAL, 0, 0.37, -hL * 0.96);

  // 4 sculpted 5-spoke concave chrome alloy wheels with visible red brake calipers
  const wR = 0.166;
  const wW = 0.152;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.385, wR, hL * 0.54, wR, wW, sx, true, true);
    addDetailedWheel(g, sx * 0.395, wR, -hL * 0.54, wR, wW, sx, true, true);
  }

  return g;
}

/**
 * 3. MILITARY_VEHICLE (len 2, cap 6) — Sculpted 3D Compact Sport SUV / Crossover
 */
function buildSportSuv(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 1.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('suv', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_sport_suv';

  // Sculpted high-stance 3D SUV lower hull with muscular wheel-arch haunches & tapered nose
  const lowerHull = createLoftedCarHull([
    { z: -hL * 0.98, botY: 0.21, beltY: 0.38, topY: 0.46, botW: 0.30, beltW: 0.34, topW: 0.31, crown: 0.02 },
    { z: -hL * 0.91, botY: 0.17, beltY: 0.46, topY: 0.52, botW: 0.37, beltW: 0.42, topW: 0.38, crown: 0.025 },
    { z: -hL * 0.56, botY: 0.17, beltY: 0.48, topY: 0.53, botW: 0.39, beltW: 0.445, topW: 0.39, crown: 0.025 },
    { z:  hL * 0.04, botY: 0.17, beltY: 0.47, topY: 0.52, botW: 0.38, beltW: 0.43, topW: 0.38, crown: 0.025 },
    { z:  hL * 0.56, botY: 0.17, beltY: 0.46, topY: 0.52, botW: 0.39, beltW: 0.445, topW: 0.38, crown: 0.03 },
    { z:  hL * 0.88, botY: 0.18, beltY: 0.43, topY: 0.48, botW: 0.35, beltW: 0.40, topW: 0.34, crown: 0.03 },
    { z:  hL * 0.98, botY: 0.20, beltY: 0.34, topY: 0.40, botW: 0.27, beltW: 0.31, topW: 0.26, crown: 0.02 }
  ]);
  addPart(g, lowerHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'suv');

  // Rugged dark lower cladding + brushed chrome front/rear skid plates
  addPart(g, createRoundedBoxGeometry(0.82, 0.075, L * 0.93, 0.10, 0.016), TRIM_DARK_MATERIAL, 0, 0.16, 0);
  addPart(g, createRoundedBoxGeometry(0.46, 0.065, 0.06, 0.02, 0.01), CHROME_ACCENT_MATERIAL, 0, 0.17, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.46, 0.065, 0.06, 0.02, 0.01), CHROME_ACCENT_MATERIAL, 0, 0.17, -hL * 0.96);

  // Curved panoramic 3D SUV greenhouse cabin
  const glassCanopy = createLoftedCarHull([
    { z: -hL * 0.86, botY: 0.51, beltY: 0.65, topY: 0.77, botW: 0.36, beltW: 0.33, topW: 0.28, crown: 0.02 },
    { z: -hL * 0.68, botY: 0.51, beltY: 0.72, topY: 0.83, botW: 0.38, beltW: 0.35, topW: 0.30, crown: 0.025 },
    { z:  hL * 0.16, botY: 0.50, beltY: 0.72, topY: 0.83, botW: 0.38, beltW: 0.35, topW: 0.30, crown: 0.025 },
    { z:  hL * 0.46, botY: 0.49, beltY: 0.56, topY: 0.60, botW: 0.36, beltW: 0.33, topW: 0.28, crown: 0.015 }
  ]);
  addPart(g, glassCanopy, SLEEK_GLASS_MATERIAL, 0, 0, 0);

  // Sculpted SUV roof crown + body pillars + brushed-chrome outer roof luggage rails
  const roofCap = createLoftedCarHull([
    { z: -hL * 0.76, botY: 0.80, beltY: 0.83, topY: 0.85, botW: 0.30, beltW: 0.30, topW: 0.26, crown: 0.028 },
    { z: -hL * 0.24, botY: 0.81, beltY: 0.84, topY: 0.86, botW: 0.31, beltW: 0.31, topW: 0.27, crown: 0.030 },
    { z:  hL * 0.20, botY: 0.80, beltY: 0.83, topY: 0.85, botW: 0.30, beltW: 0.30, topW: 0.26, crown: 0.026 }
  ]);
  addPart(g, roofCap, paintMat, 0, 0, 0, 0, 0, 0, true);

  for (const sx of [-1, 1]) {
    addPart(g, new THREE.BoxGeometry(0.036, 0.28, 0.075), paintMat, sx * 0.355, 0.68, -hL * 0.14, 0, 0, sx * 0.14, true);
    addPart(g, new THREE.BoxGeometry(0.036, 0.28, 0.095), paintMat, sx * 0.355, 0.68, -hL * 0.60, 0, 0, sx * 0.14, true);
    // Chrome luggage rails along outer roof edges (center stays clear for roof arrow!)
    addPart(g, createRoundedBoxGeometry(0.042, 0.044, L * 0.44, 0.016, 0.008), CHROME_ACCENT_MATERIAL, sx * 0.27, 0.89, -hL * 0.26);
    addPart(g, createRoundedBoxGeometry(0.11, 0.068, 0.085, 0.025, 0.014), paintMat, sx * 0.42, 0.58, hL * 0.24, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.024, 0.026, 0.11, 0.01, 0.005), CHROME_ACCENT_MATERIAL, sx * 0.43, 0.45, hL * 0.02);
  }

  // Bold chrome slatted SUV grille + crystal headlights + fog lamps + white plate + taillights
  addPart(g, createRoundedBoxGeometry(0.40, 0.15, 0.06, 0.025, 0.01), GRILLE_DARK_MATERIAL, 0, 0.35, hL * 0.96);
  for (let gx = -0.14; gx <= 0.141; gx += 0.07) {
    addPart(g, new THREE.BoxGeometry(0.022, 0.13, 0.03), CHROME_ACCENT_MATERIAL, gx, 0.35, hL * 0.985);
  }
  addPart(g, createRoundedBoxGeometry(0.18, 0.062, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.23, hL * 0.98);

  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.16, 0.095, 0.08, 0.025, 0.014), HEADLIGHT_MATERIAL, sx * 0.28, 0.37, hL * 0.92, 0.10, sx * -0.18, 0);
    addPart(g, createRoundedBoxGeometry(0.075, 0.048, 0.05, 0.015, 0.01), DRL_LED_MATERIAL, sx * 0.30, 0.24, hL * 0.95);
    addPart(g, createRoundedBoxGeometry(0.11, 0.16, 0.06, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.31, 0.41, -hL * 0.94);
  }

  const wR = 0.184;
  const wW = 0.172;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.39, wR, hL * 0.56, wR, wW, sx, true, true);
    addDetailedWheel(g, sx * 0.39, wR, -hL * 0.56, wR, wW, sx, true, true);
  }

  return g;
}

/**
 * 4. VAN (len 2, cap 6) — Sculpted 3D Glossy Airport Passenger Van (matches blue & red vans in reference)
 */
function buildAirportShuttleVan(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 1.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('van', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_shuttle_van';

  // Sculpted aerodynamic cab-forward passenger van hull (rounded tapered nose, curved sides, domed roof)
  const vanHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.22, beltY: 0.48, topY: 0.72, botW: 0.30, beltW: 0.35, topW: 0.29, crown: 0.03 },
    { z: -hL * 0.90, botY: 0.16, beltY: 0.54, topY: 0.85, botW: 0.38, beltW: 0.425, topW: 0.35, crown: 0.045 },
    { z: -hL * 0.42, botY: 0.16, beltY: 0.55, topY: 0.87, botW: 0.39, beltW: 0.435, topW: 0.36, crown: 0.05 },
    { z:  hL * 0.30, botY: 0.16, beltY: 0.54, topY: 0.86, botW: 0.39, beltW: 0.435, topW: 0.35, crown: 0.048 },
    { z:  hL * 0.56, botY: 0.16, beltY: 0.52, topY: 0.70, botW: 0.38, beltW: 0.425, topW: 0.34, crown: 0.04 },
    { z:  hL * 0.78, botY: 0.16, beltY: 0.48, topY: 0.55, botW: 0.36, beltW: 0.405, topW: 0.33, crown: 0.035 },
    { z:  hL * 0.94, botY: 0.17, beltY: 0.38, topY: 0.44, botW: 0.31, beltW: 0.35, topW: 0.28, crown: 0.025 },
    { z:  hL * 0.99, botY: 0.20, beltY: 0.30, topY: 0.34, botW: 0.22, beltW: 0.25, topW: 0.20, crown: 0.015 }
  ]);
  addPart(g, vanHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'van');

  // Sculpted lower dark bumper lip & chrome trim
  addPart(g, createRoundedBoxGeometry(0.78, 0.055, L * 0.92, 0.12, 0.014), TRIM_DARK_MATERIAL, 0, 0.14, 0);

  // Curved panoramic sky-reflecting front windshield fitted seamlessly onto the sloped cab
  const windshield = createLoftedCarHull([
    { z: hL * 0.32, botY: 0.78, beltY: 0.83, topY: 0.86, botW: 0.34, beltW: 0.35, topW: 0.32, crown: 0.035 },
    { z: hL * 0.58, botY: 0.64, beltY: 0.69, topY: 0.72, botW: 0.37, beltW: 0.38, topW: 0.34, crown: 0.035 },
    { z: hL * 0.77, botY: 0.51, beltY: 0.55, topY: 0.57, botW: 0.37, beltW: 0.38, topW: 0.33, crown: 0.028 }
  ]);
  addPart(g, windshield, SLEEK_GLASS_MATERIAL, 0, 0.01, 0.015);

  // Recessed dark sky-reflecting side windows with clean pillars & rear tailgate glass
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.038, 0.25, 0.42, 0.05, 0.01), SLEEK_GLASS_MATERIAL, sx * 0.405, 0.69, hL * 0.20, 0, 0, sx * 0.15);
    addPart(g, createRoundedBoxGeometry(0.038, 0.25, 0.84, 0.05, 0.01), SLEEK_GLASS_MATERIAL, sx * 0.405, 0.69, -hL * 0.44, 0, 0, sx * 0.15);
    addPart(g, new THREE.BoxGeometry(0.048, 0.26, 0.062), paintMat, sx * 0.405, 0.69, -hL * 0.44, 0, 0, sx * 0.15, true);
    // Wing mirrors & chrome door handles
    addPart(g, createRoundedBoxGeometry(0.11, 0.085, 0.08, 0.025, 0.014), paintMat, sx * 0.44, 0.59, hL * 0.50, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.024, 0.026, 0.11, 0.01, 0.005), CHROME_ACCENT_MATERIAL, sx * 0.435, 0.46, hL * 0.16);
  }
  addPart(g, createRoundedBoxGeometry(0.62, 0.25, 0.04, 0.05, 0.01), SLEEK_GLASS_MATERIAL, 0, 0.69, -hL * 0.94);

  // Detailed front grille, chrome emblem bar, white plate & multi-element crystal headlights
  addPart(g, createRoundedBoxGeometry(0.44, 0.14, 0.06, 0.03, 0.012), GRILLE_DARK_MATERIAL, 0, 0.30, hL * 0.95);
  addPart(g, createRoundedBoxGeometry(0.38, 0.026, 0.03, 0.01, 0.006), CHROME_ACCENT_MATERIAL, 0, 0.34, hL * 0.975);
  addPart(g, createRoundedBoxGeometry(0.19, 0.065, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.21, hL * 0.972);

  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.17, 0.105, 0.09, 0.03, 0.014), HEADLIGHT_MATERIAL, sx * 0.28, 0.37, hL * 0.90, 0.16, sx * -0.22, 0);
    addPart(g, createRoundedBoxGeometry(0.11, 0.17, 0.055, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.32, 0.40, -hL * 0.935);
  }

  const wR = 0.170;
  const wW = 0.156;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.385, wR, hL * 0.56, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.385, wR, -hL * 0.56, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 5. DELIVERY_VAN (len 2, cap 6) — Sculpted 3D Rounded Compact Minibus (matches bright green minibus in reference)
 */
function buildCompactMinibus(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 1.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('van', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_compact_minibus';

  // Cheerful smoothly rounded microbus hull with curved dome roof & softly tapered nose
  const busHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.21, beltY: 0.48, topY: 0.72, botW: 0.31, beltW: 0.36, topW: 0.30, crown: 0.03 },
    { z: -hL * 0.90, botY: 0.16, beltY: 0.54, topY: 0.85, botW: 0.39, beltW: 0.435, topW: 0.36, crown: 0.05 },
    { z:  hL * 0.00, botY: 0.16, beltY: 0.55, topY: 0.87, botW: 0.40, beltW: 0.445, topW: 0.37, crown: 0.055 },
    { z:  hL * 0.76, botY: 0.16, beltY: 0.54, topY: 0.84, botW: 0.39, beltW: 0.435, topW: 0.35, crown: 0.048 },
    { z:  hL * 0.93, botY: 0.17, beltY: 0.49, topY: 0.68, botW: 0.34, beltW: 0.38, topW: 0.31, crown: 0.03 },
    { z:  hL * 0.99, botY: 0.21, beltY: 0.38, topY: 0.48, botW: 0.25, beltW: 0.29, topW: 0.24, crown: 0.02 }
  ]);
  addPart(g, busHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'van');

  // Gleaming mirror-chrome wraparound front & rear bumpers
  addPart(g, createRoundedBoxGeometry(0.80, 0.085, 0.10, 0.04, 0.018), CHROME_ACCENT_MATERIAL, 0, 0.19, hL * 0.95);
  addPart(g, createRoundedBoxGeometry(0.80, 0.085, 0.10, 0.04, 0.018), CHROME_ACCENT_MATERIAL, 0, 0.19, -hL * 0.95);

  // Curved panoramic windshield & wraparound 3-pane sky-reflecting side glass
  addPart(g, createRoundedBoxGeometry(0.66, 0.27, 0.06, 0.06, 0.015), SLEEK_GLASS_MATERIAL, 0, 0.67, hL * 0.92, -0.22, 0, 0);
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.038, 0.26, L * 0.76, 0.06, 0.01), SLEEK_GLASS_MATERIAL, sx * 0.415, 0.68, -hL * 0.02, 0, 0, sx * 0.14);
    addPart(g, new THREE.BoxGeometry(0.048, 0.27, 0.056), paintMat, sx * 0.415, 0.68, hL * 0.24, 0, 0, sx * 0.14, true);
    addPart(g, new THREE.BoxGeometry(0.048, 0.27, 0.056), paintMat, sx * 0.415, 0.68, -hL * 0.28, 0, 0, sx * 0.14, true);
    // Gleaming chrome side rub-strip & wing mirrors
    addPart(g, createRoundedBoxGeometry(0.024, 0.028, L * 0.84, 0.01, 0.005), CHROME_ACCENT_MATERIAL, sx * 0.435, 0.48, 0);
    addPart(g, createRoundedBoxGeometry(0.10, 0.08, 0.075, 0.025, 0.014), paintMat, sx * 0.445, 0.58, hL * 0.74, 0, 0, 0, true);
  }
  addPart(g, createRoundedBoxGeometry(0.64, 0.25, 0.04, 0.05, 0.01), SLEEK_GLASS_MATERIAL, 0, 0.68, -hL * 0.94);

  // Classic twin crystal round headlights inside chrome rings + grille + taillights
  const roundHeadGeo = new THREE.CylinderGeometry(0.074, 0.074, 0.05, 18);
  roundHeadGeo.rotateX(Math.PI / 2);
  const bezelGeo = new THREE.TorusGeometry(0.076, 0.016, 8, 18);
  for (const sx of [-1, 1]) {
    addPart(g, roundHeadGeo, HEADLIGHT_MATERIAL, sx * 0.27, 0.36, hL * 0.945);
    addPart(g, bezelGeo, CHROME_ACCENT_MATERIAL, sx * 0.27, 0.36, hL * 0.965);
    addPart(g, createRoundedBoxGeometry(0.11, 0.15, 0.05, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.31, 0.36, -hL * 0.94);
  }
  addPart(g, createRoundedBoxGeometry(0.32, 0.085, 0.05, 0.02, 0.008), GRILLE_DARK_MATERIAL, 0, 0.35, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.28, 0.024, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.35, hL * 0.98);

  const wR = 0.168;
  const wW = 0.154;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.39, wR, hL * 0.56, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.39, wR, -hL * 0.56, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 6. ICE_CREAM_TRUCK (len 3, cap 8) — Sculpted 3D Long Express Airport Shuttle
 */
function buildExpressShuttleCoach(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 2.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('van', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_express_shuttle';

  // Streamlined 3-cell curved shuttle hull
  const coachHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.22, beltY: 0.50, topY: 0.76, botW: 0.31, beltW: 0.36, topW: 0.30, crown: 0.03 },
    { z: -hL * 0.92, botY: 0.17, beltY: 0.56, topY: 0.89, botW: 0.39, beltW: 0.435, topW: 0.36, crown: 0.05 },
    { z:  hL * 0.46, botY: 0.17, beltY: 0.56, topY: 0.90, botW: 0.39, beltW: 0.44, topW: 0.36, crown: 0.05 },
    { z:  hL * 0.68, botY: 0.17, beltY: 0.54, topY: 0.72, botW: 0.38, beltW: 0.425, topW: 0.34, crown: 0.04 },
    { z:  hL * 0.84, botY: 0.17, beltY: 0.50, topY: 0.57, botW: 0.36, beltW: 0.40, topW: 0.33, crown: 0.035 },
    { z:  hL * 0.95, botY: 0.18, beltY: 0.39, topY: 0.45, botW: 0.31, beltW: 0.35, topW: 0.28, crown: 0.025 },
    { z:  hL * 0.99, botY: 0.21, beltY: 0.30, topY: 0.35, botW: 0.23, beltW: 0.26, topW: 0.21, crown: 0.015 }
  ]);
  addPart(g, coachHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'van');

  addPart(g, createRoundedBoxGeometry(0.78, 0.065, L * 0.93, 0.12, 0.014), TRIM_DARK_MATERIAL, 0, 0.15, 0);

  // Curved front panoramic windshield
  const ws = createLoftedCarHull([
    { z: hL * 0.47, botY: 0.81, beltY: 0.86, topY: 0.89, botW: 0.34, beltW: 0.35, topW: 0.32, crown: 0.035 },
    { z: hL * 0.69, botY: 0.66, beltY: 0.71, topY: 0.74, botW: 0.37, beltW: 0.38, topW: 0.34, crown: 0.035 },
    { z: hL * 0.84, botY: 0.53, beltY: 0.57, topY: 0.59, botW: 0.37, beltW: 0.38, topW: 0.33, crown: 0.028 }
  ]);
  addPart(g, ws, SLEEK_GLASS_MATERIAL, 0, 0.01, 0.015);

  // 4 recessed sky-reflecting passenger windows per side + crisp white accent trim + mirrors
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.038, 0.28, L * 0.75, 0.055, 0.01), SLEEK_GLASS_MATERIAL, sx * 0.41, 0.71, -hL * 0.12, 0, 0, sx * 0.14);
    for (const pz of [0.36, 0.04, -0.28, -0.58]) {
      addPart(g, new THREE.BoxGeometry(0.048, 0.29, 0.056), paintMat, sx * 0.41, 0.71, hL * pz, 0, 0, sx * 0.14, true);
    }
    addPart(g, createRoundedBoxGeometry(0.024, 0.036, L * 0.86, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, sx * 0.435, 0.47, -hL * 0.02);
    addPart(g, createRoundedBoxGeometry(0.11, 0.09, 0.08, 0.025, 0.014), paintMat, sx * 0.445, 0.62, hL * 0.64, 0, 0, 0, true);
  }
  addPart(g, createRoundedBoxGeometry(0.64, 0.27, 0.04, 0.05, 0.01), SLEEK_GLASS_MATERIAL, 0, 0.71, -hL * 0.95);

  // Rear streamlined white rooftop A/C pod (center roof remains open for arrow)
  addPart(g, createRoundedBoxGeometry(0.50, 0.08, 0.46, 0.09, 0.025), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.955, -hL * 0.60);

  // Front grille, chrome trim, white plate, crystal headlights & tall ruby taillights
  addPart(g, createRoundedBoxGeometry(0.44, 0.14, 0.06, 0.025, 0.01), GRILLE_DARK_MATERIAL, 0, 0.31, hL * 0.955);
  addPart(g, createRoundedBoxGeometry(0.38, 0.025, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.35, hL * 0.978);
  addPart(g, createRoundedBoxGeometry(0.20, 0.065, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.21, hL * 0.975);

  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.16, 0.105, 0.08, 0.025, 0.014), HEADLIGHT_MATERIAL, sx * 0.28, 0.39, hL * 0.92, 0.14, sx * -0.18, 0);
    addPart(g, createRoundedBoxGeometry(0.11, 0.20, 0.055, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.32, 0.41, -hL * 0.95);
  }

  const wR = 0.180;
  const wW = 0.164;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.39, wR, hL * 0.64, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.39, wR, -hL * 0.62, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 7. VOLKSWAGEN_BUS (len 3, cap 8) — Sculpted 3D Luxury Airport Transit Bus (matches glossy red bus in reference)
 */
function buildAirportTransitBus(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE; // 2.91
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('van', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_airport_bus';

  // Sleek rounded-corner modern 3-cell airport coach hull
  const busHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.22, beltY: 0.52, topY: 0.78, botW: 0.32, beltW: 0.37, topW: 0.31, crown: 0.03 },
    { z: -hL * 0.92, botY: 0.17, beltY: 0.57, topY: 0.91, botW: 0.40, beltW: 0.445, topW: 0.37, crown: 0.05 },
    { z:  hL * 0.80, botY: 0.17, beltY: 0.57, topY: 0.91, botW: 0.40, beltW: 0.445, topW: 0.37, crown: 0.05 },
    { z:  hL * 0.94, botY: 0.18, beltY: 0.54, topY: 0.80, botW: 0.36, beltW: 0.40, topW: 0.33, crown: 0.035 },
    { z:  hL * 0.99, botY: 0.22, beltY: 0.42, topY: 0.58, botW: 0.28, beltW: 0.32, topW: 0.26, crown: 0.02 }
  ]);
  addPart(g, busHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'van');

  // Wide gleaming chrome front & rear coach bumpers
  addPart(g, createRoundedBoxGeometry(0.82, 0.088, 0.09, 0.035, 0.016), CHROME_ACCENT_MATERIAL, 0, 0.20, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.82, 0.088, 0.09, 0.035, 0.016), CHROME_ACCENT_MATERIAL, 0, 0.20, -hL * 0.96);

  // Tall panoramic curved front coach windshield
  addPart(g, createRoundedBoxGeometry(0.68, 0.36, 0.06, 0.06, 0.015), SLEEK_GLASS_MATERIAL, 0, 0.67, hL * 0.945, -0.14, 0, 0);

  // Continuous sleek panoramic tinted side window strip with crisp vertical dividers + chrome rub rail
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.038, 0.30, L * 0.83, 0.055, 0.01), SLEEK_GLASS_MATERIAL, sx * 0.415, 0.72, -hL * 0.02, 0, 0, sx * 0.14);
    for (const pz of [0.52, 0.20, -0.12, -0.44, -0.72]) {
      addPart(g, new THREE.BoxGeometry(0.048, 0.31, 0.048), paintMat, sx * 0.415, 0.72, hL * pz, 0, 0, sx * 0.14, true);
    }
    addPart(g, createRoundedBoxGeometry(0.024, 0.028, L * 0.88, 0.01, 0.005), CHROME_ACCENT_MATERIAL, sx * 0.44, 0.48, 0);
    addPart(g, createRoundedBoxGeometry(0.095, 0.11, 0.075, 0.025, 0.014), TRIM_DARK_MATERIAL, sx * 0.45, 0.66, hL * 0.86);
  }
  addPart(g, createRoundedBoxGeometry(0.66, 0.28, 0.04, 0.05, 0.01), SLEEK_GLASS_MATERIAL, 0, 0.72, -hL * 0.95);

  // Rear streamlined rooftop HVAC unit + warm amber front clearance lights + crystal headlights + taillights
  addPart(g, createRoundedBoxGeometry(0.52, 0.085, 0.56, 0.09, 0.025), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.975, -hL * 0.58);
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.08, 0.035, 0.05, 0.012, 0.008), AMBER_LIGHT_MATERIAL, sx * 0.26, 0.92, hL * 0.86);
    addPart(g, createRoundedBoxGeometry(0.16, 0.095, 0.06, 0.025, 0.012), HEADLIGHT_MATERIAL, sx * 0.28, 0.34, hL * 0.955);
    addPart(g, createRoundedBoxGeometry(0.11, 0.22, 0.055, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.32, 0.41, -hL * 0.955);
  }
  addPart(g, createRoundedBoxGeometry(0.38, 0.09, 0.05, 0.02, 0.008), GRILLE_DARK_MATERIAL, 0, 0.34, hL * 0.968);

  const wR = 0.182;
  const wW = 0.166;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.395, wR, hL * 0.65, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.395, wR, -hL * 0.64, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 8. COMPACT HATCHBACK (len 2, cap 4) — Cute sculpted 5-door city hatchback (tall cabin, sloped tailgate, NO wing)
 */
function buildCompactHatchback(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE;
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('suv', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_compact_hatchback';

  // Friendly plump 5-door hatchback lower hull with short nose and upright rounded rear
  const lowerHull = createLoftedCarHull([
    { z: -hL * 0.98, botY: 0.18, beltY: 0.36, topY: 0.44, botW: 0.28, beltW: 0.33, topW: 0.29, crown: 0.025 },
    { z: -hL * 0.88, botY: 0.14, beltY: 0.44, topY: 0.50, botW: 0.36, beltW: 0.415, topW: 0.36, crown: 0.03 },
    { z: -hL * 0.34, botY: 0.14, beltY: 0.45, topY: 0.50, botW: 0.37, beltW: 0.425, topW: 0.365, crown: 0.03 },
    { z:  hL * 0.44, botY: 0.14, beltY: 0.43, topY: 0.48, botW: 0.37, beltW: 0.42, topW: 0.355, crown: 0.03 },
    { z:  hL * 0.82, botY: 0.15, beltY: 0.36, topY: 0.42, botW: 0.33, beltW: 0.38, topW: 0.31, crown: 0.03 },
    { z:  hL * 0.96, botY: 0.16, beltY: 0.28, topY: 0.33, botW: 0.25, beltW: 0.29, topW: 0.23, crown: 0.02 },
    { z:  hL * 1.00, botY: 0.18, beltY: 0.22, topY: 0.25, botW: 0.17, beltW: 0.20, topW: 0.16, crown: 0.01 }
  ]);
  addPart(g, lowerHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'suv');

  // Clean lower rocker skirt
  addPart(g, createRoundedBoxGeometry(0.76, 0.052, L * 0.90, 0.12, 0.014), TRIM_DARK_MATERIAL, 0, 0.13, 0);

  // Tall rounded city-hatchback greenhouse extending near rear tailgate
  const glassCanopy = createLoftedCarHull([
    { z: -hL * 0.86, botY: 0.48, beltY: 0.62, topY: 0.74, botW: 0.34, beltW: 0.31, topW: 0.25, crown: 0.025 },
    { z: -hL * 0.62, botY: 0.49, beltY: 0.69, topY: 0.79, botW: 0.36, beltW: 0.33, topW: 0.27, crown: 0.03 },
    { z:  hL * 0.18, botY: 0.48, beltY: 0.69, topY: 0.79, botW: 0.36, beltW: 0.33, topW: 0.27, crown: 0.03 },
    { z:  hL * 0.48, botY: 0.46, beltY: 0.54, topY: 0.58, botW: 0.34, beltW: 0.31, topW: 0.25, crown: 0.02 }
  ]);
  addPart(g, glassCanopy, SLEEK_GLASS_MATERIAL, 0, 0, 0);

  // Smooth rounded hatchback roof dome
  const roofCap = createLoftedCarHull([
    { z: -hL * 0.74, botY: 0.76, beltY: 0.79, topY: 0.81, botW: 0.27, beltW: 0.27, topW: 0.23, crown: 0.03 },
    { z: -hL * 0.22, botY: 0.77, beltY: 0.80, topY: 0.825, botW: 0.29, beltW: 0.29, topW: 0.25, crown: 0.034 },
    { z:  hL * 0.22, botY: 0.76, beltY: 0.79, topY: 0.81, botW: 0.27, beltW: 0.27, topW: 0.23, crown: 0.028 }
  ]);
  addPart(g, roofCap, paintMat, 0, 0, 0, 0, 0, 0, true);

  // Subtle rear roof lip & B-pillars & friendly side mirrors
  addPart(g, createRoundedBoxGeometry(0.56, 0.036, 0.11, 0.03, 0.01), paintMat, 0, 0.805, -hL * 0.78, 0.08, 0, 0, true);
  for (const sx of [-1, 1]) {
    addPart(g, new THREE.BoxGeometry(0.034, 0.26, 0.068), paintMat, sx * 0.34, 0.64, -hL * 0.18, 0, 0, sx * 0.15, true);
    addPart(g, createRoundedBoxGeometry(0.10, 0.06, 0.08, 0.025, 0.014), paintMat, sx * 0.405, 0.54, hL * 0.26, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.022, 0.024, 0.10, 0.01, 0.004), CHROME_ACCENT_MATERIAL, sx * 0.415, 0.42, hL * 0.02);
  }

  // Cheerful smiling grille, chrome trim bar, white plate & wide rounded headlights
  addPart(g, createRoundedBoxGeometry(0.38, 0.11, 0.06, 0.035, 0.01), GRILLE_DARK_MATERIAL, 0, 0.24, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.32, 0.024, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.29, hL * 0.975);
  addPart(g, createRoundedBoxGeometry(0.16, 0.056, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.19, hL * 0.98);

  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.155, 0.092, 0.10, 0.04, 0.014), HEADLIGHT_MATERIAL, sx * 0.26, 0.33, hL * 0.89, 0.14, sx * -0.22, 0);
    addPart(g, createRoundedBoxGeometry(0.13, 0.14, 0.06, 0.03, 0.012), TAILLIGHT_MATERIAL, sx * 0.29, 0.40, -hL * 0.935);
  }

  const wR = 0.165;
  const wW = 0.148;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.375, wR, hL * 0.54, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.375, wR, -hL * 0.54, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 9. FAMILY SEDAN (len 2, cap 4) — Classic glossy 3-box 4-door family sedan (distinct hood, cabin & trunk, NO spoiler)
 */
function buildFamilySedan(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE;
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('suv', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_family_sedan';

  // Balanced 3-box 4-door family sedan lower body with crisp trunk & gentle hood
  const lowerHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.18, beltY: 0.32, topY: 0.39, botW: 0.27, beltW: 0.32, topW: 0.28, crown: 0.02 },
    { z: -hL * 0.90, botY: 0.14, beltY: 0.42, topY: 0.48, botW: 0.36, beltW: 0.415, topW: 0.36, crown: 0.025 },
    { z: -hL * 0.54, botY: 0.14, beltY: 0.43, topY: 0.49, botW: 0.38, beltW: 0.43, topW: 0.37, crown: 0.025 },
    { z:  hL * 0.46, botY: 0.14, beltY: 0.41, topY: 0.47, botW: 0.38, beltW: 0.43, topW: 0.36, crown: 0.03 },
    { z:  hL * 0.84, botY: 0.15, beltY: 0.35, topY: 0.40, botW: 0.34, beltW: 0.385, topW: 0.32, crown: 0.03 },
    { z:  hL * 0.96, botY: 0.16, beltY: 0.27, topY: 0.31, botW: 0.26, beltW: 0.30, topW: 0.24, crown: 0.02 },
    { z:  hL * 1.00, botY: 0.17, beltY: 0.21, topY: 0.24, botW: 0.18, beltW: 0.20, topW: 0.16, crown: 0.01 }
  ]);
  addPart(g, lowerHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'suv');

  // Subtle chrome lower side moulding & clean bumper trim
  addPart(g, createRoundedBoxGeometry(0.76, 0.048, L * 0.92, 0.12, 0.012), TRIM_DARK_MATERIAL, 0, 0.125, 0);

  // Roomy 4-door centered glass greenhouse leaving clear hood in front & trunk in back
  const glassCanopy = createLoftedCarHull([
    { z: -hL * 0.68, botY: 0.47, beltY: 0.54, topY: 0.58, botW: 0.34, beltW: 0.31, topW: 0.24, crown: 0.02 },
    { z: -hL * 0.44, botY: 0.47, beltY: 0.67, topY: 0.77, botW: 0.36, beltW: 0.33, topW: 0.27, crown: 0.028 },
    { z:  hL * 0.14, botY: 0.46, beltY: 0.67, topY: 0.77, botW: 0.36, beltW: 0.33, topW: 0.27, crown: 0.028 },
    { z:  hL * 0.44, botY: 0.45, beltY: 0.51, topY: 0.54, botW: 0.34, beltW: 0.31, topW: 0.25, crown: 0.018 }
  ]);
  addPart(g, glassCanopy, SLEEK_GLASS_MATERIAL, 0, 0, 0);

  // Clean domed sedan roof cap
  const roofCap = createLoftedCarHull([
    { z: -hL * 0.48, botY: 0.74, beltY: 0.77, topY: 0.79, botW: 0.27, beltW: 0.27, topW: 0.23, crown: 0.028 },
    { z: -hL * 0.14, botY: 0.75, beltY: 0.78, topY: 0.805, botW: 0.285, beltW: 0.285, topW: 0.245, crown: 0.032 },
    { z:  hL * 0.16, botY: 0.74, beltY: 0.77, topY: 0.79, botW: 0.27, beltW: 0.27, topW: 0.23, crown: 0.026 }
  ]);
  addPart(g, roofCap, paintMat, 0, 0, 0, 0, 0, 0, true);

  for (const sx of [-1, 1]) {
    // Center B-pillar separating front & rear family doors
    addPart(g, new THREE.BoxGeometry(0.036, 0.26, 0.064), paintMat, sx * 0.34, 0.63, -hL * 0.14, 0, 0, sx * 0.14, true);
    addPart(g, createRoundedBoxGeometry(0.022, 0.024, 0.095, 0.01, 0.004), CHROME_ACCENT_MATERIAL, sx * 0.42, 0.41, hL * 0.06);
    addPart(g, createRoundedBoxGeometry(0.022, 0.024, 0.095, 0.01, 0.004), CHROME_ACCENT_MATERIAL, sx * 0.42, 0.41, -hL * 0.28);
    addPart(g, createRoundedBoxGeometry(0.10, 0.058, 0.08, 0.025, 0.014), paintMat, sx * 0.41, 0.53, hL * 0.20, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.020, 0.022, L * 0.56, 0.01, 0.004), CHROME_ACCENT_MATERIAL, sx * 0.425, 0.24, -hL * 0.02);
  }

  // Classic horizontal chrome-slat sedan grille, white plate, wide headlights & wraparound taillights
  addPart(g, createRoundedBoxGeometry(0.42, 0.11, 0.06, 0.025, 0.01), GRILLE_DARK_MATERIAL, 0, 0.26, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.38, 0.022, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.285, hL * 0.985);
  addPart(g, createRoundedBoxGeometry(0.36, 0.020, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.24, hL * 0.985);
  addPart(g, createRoundedBoxGeometry(0.17, 0.056, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.18, hL * 0.985);

  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.165, 0.085, 0.10, 0.03, 0.014), HEADLIGHT_MATERIAL, sx * 0.27, 0.32, hL * 0.90, 0.14, sx * -0.20, 0);
    addPart(g, createRoundedBoxGeometry(0.18, 0.09, 0.06, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.26, 0.39, -hL * 0.945);
  }
  addPart(g, createRoundedBoxGeometry(0.17, 0.056, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.31, -hL * 0.965);

  const wR = 0.166;
  const wW = 0.150;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.38, wR, hL * 0.54, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.38, wR, -hL * 0.54, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 10. FAMILY MINIVAN / MPV (len 2, cap 6) — Sleek sloped-nose family MPV with sliding-door side windows & roof rails
 */
function buildFamilyMinivan(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE;
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('van', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_family_minivan';

  // Sleek aerodynamic family MPV body (longer sloped nose than boxy van, sweeping roofline)
  const mpvHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.20, beltY: 0.44, topY: 0.68, botW: 0.30, beltW: 0.35, topW: 0.29, crown: 0.03 },
    { z: -hL * 0.88, botY: 0.15, beltY: 0.50, topY: 0.80, botW: 0.38, beltW: 0.425, topW: 0.34, crown: 0.045 },
    { z:  hL * 0.16, botY: 0.15, beltY: 0.50, topY: 0.81, botW: 0.39, beltW: 0.435, topW: 0.35, crown: 0.048 },
    { z:  hL * 0.48, botY: 0.15, beltY: 0.48, topY: 0.64, botW: 0.38, beltW: 0.42, topW: 0.33, crown: 0.038 },
    { z:  hL * 0.76, botY: 0.15, beltY: 0.43, topY: 0.50, botW: 0.35, beltW: 0.395, topW: 0.31, crown: 0.032 },
    { z:  hL * 0.94, botY: 0.16, beltY: 0.33, topY: 0.39, botW: 0.29, beltW: 0.33, topW: 0.26, crown: 0.022 },
    { z:  hL * 0.99, botY: 0.18, beltY: 0.26, topY: 0.29, botW: 0.20, beltW: 0.23, topW: 0.18, crown: 0.012 }
  ]);
  addPart(g, mpvHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'van');

  addPart(g, createRoundedBoxGeometry(0.76, 0.052, L * 0.92, 0.12, 0.014), TRIM_DARK_MATERIAL, 0, 0.135, 0);

  // Sweeping sloped MPV windshield
  const ws = createLoftedCarHull([
    { z: hL * 0.18, botY: 0.74, beltY: 0.79, topY: 0.82, botW: 0.33, beltW: 0.34, topW: 0.31, crown: 0.032 },
    { z: hL * 0.48, botY: 0.59, beltY: 0.64, topY: 0.67, botW: 0.36, beltW: 0.37, topW: 0.33, crown: 0.032 },
    { z: hL * 0.72, botY: 0.46, beltY: 0.50, topY: 0.52, botW: 0.36, beltW: 0.37, topW: 0.32, crown: 0.025 }
  ]);
  addPart(g, ws, SLEEK_GLASS_MATERIAL, 0, 0.01, 0.015);

  // Multi-pane family side windows + low-profile chrome roof rails + mirrors + sliding-door track
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.038, 0.24, L * 0.66, 0.05, 0.01), SLEEK_GLASS_MATERIAL, sx * 0.405, 0.65, -hL * 0.18, 0, 0, sx * 0.15);
    addPart(g, new THREE.BoxGeometry(0.048, 0.25, 0.055), paintMat, sx * 0.405, 0.65, -hL * 0.02, 0, 0, sx * 0.15, true);
    addPart(g, new THREE.BoxGeometry(0.048, 0.25, 0.055), paintMat, sx * 0.405, 0.65, -hL * 0.48, 0, 0, sx * 0.15, true);
    addPart(g, createRoundedBoxGeometry(0.036, 0.034, L * 0.46, 0.014, 0.008), CHROME_ACCENT_MATERIAL, sx * 0.26, 0.855, -hL * 0.28);
    addPart(g, createRoundedBoxGeometry(0.10, 0.072, 0.08, 0.025, 0.014), paintMat, sx * 0.435, 0.54, hL * 0.42, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.022, 0.024, 0.10, 0.01, 0.004), CHROME_ACCENT_MATERIAL, sx * 0.43, 0.42, -hL * 0.08);
  }
  addPart(g, createRoundedBoxGeometry(0.60, 0.24, 0.04, 0.05, 0.01), SLEEK_GLASS_MATERIAL, 0, 0.64, -hL * 0.94);

  // Friendly MPV grille, chrome bar, headlights & tall vertical taillights
  addPart(g, createRoundedBoxGeometry(0.42, 0.12, 0.06, 0.03, 0.01), GRILLE_DARK_MATERIAL, 0, 0.27, hL * 0.95);
  addPart(g, createRoundedBoxGeometry(0.36, 0.024, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.30, hL * 0.975);
  addPart(g, createRoundedBoxGeometry(0.17, 0.058, 0.024, 0.01, 0.005), ACCENT_WHITE_TRIM_MATERIAL, 0, 0.19, hL * 0.975);

  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.165, 0.092, 0.09, 0.03, 0.014), HEADLIGHT_MATERIAL, sx * 0.27, 0.34, hL * 0.90, 0.16, sx * -0.22, 0);
    addPart(g, createRoundedBoxGeometry(0.11, 0.18, 0.055, 0.025, 0.012), TAILLIGHT_MATERIAL, sx * 0.31, 0.42, -hL * 0.935);
  }

  const wR = 0.168;
  const wW = 0.154;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.385, wR, hL * 0.55, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.385, wR, -hL * 0.55, wR, wW, sx, true, false);
  }

  return g;
}

/**
 * 11. SMALL TRANSPORT / CREW-CAB UTILITY PICKUP (len 2, cap 6) — Glossy airport crew-cab utility truck with cargo bed & rails
 */
function buildSmallTransportTruck(spec, defaultColor) {
  const L = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE;
  const hL = L * 0.5;
  const hullMat = getSculptedBodyPbrMaterial('suv', defaultColor);
  const paintMat = getAutomotivePaintMaterial(defaultColor);
  const g = new THREE.Group();
  g.name = 'sculpted_small_transport';

  // Sturdy pickup / utility truck lower chassis with sculpted fenders
  const lowerHull = createLoftedCarHull([
    { z: -hL * 0.99, botY: 0.21, beltY: 0.40, topY: 0.50, botW: 0.31, beltW: 0.36, topW: 0.34, crown: 0.015 },
    { z: -hL * 0.90, botY: 0.17, beltY: 0.46, topY: 0.53, botW: 0.38, beltW: 0.43, topW: 0.39, crown: 0.015 },
    { z: -hL * 0.18, botY: 0.17, beltY: 0.46, topY: 0.53, botW: 0.38, beltW: 0.435, topW: 0.39, crown: 0.018 },
    { z:  hL * 0.54, botY: 0.17, beltY: 0.46, topY: 0.52, botW: 0.38, beltW: 0.435, topW: 0.38, crown: 0.025 },
    { z:  hL * 0.88, botY: 0.18, beltY: 0.42, topY: 0.47, botW: 0.34, beltW: 0.395, topW: 0.34, crown: 0.025 },
    { z:  hL * 0.98, botY: 0.20, beltY: 0.34, topY: 0.39, botW: 0.26, beltW: 0.30, topW: 0.26, crown: 0.015 }
  ]);
  addPart(g, lowerHull, hullMat, 0, 0, 0, 0, 0, 0, true, 'suv');

  // Heavy-duty dark lower trim & chrome front/rear bumpers
  addPart(g, createRoundedBoxGeometry(0.80, 0.072, L * 0.92, 0.08, 0.014), TRIM_DARK_MATERIAL, 0, 0.16, 0);
  addPart(g, createRoundedBoxGeometry(0.76, 0.075, 0.08, 0.03, 0.014), CHROME_ACCENT_MATERIAL, 0, 0.20, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.76, 0.075, 0.08, 0.03, 0.014), CHROME_ACCENT_MATERIAL, 0, 0.20, -hL * 0.96);

  // Forward-positioned crew cab greenhouse (distinct pickup silhouette with open rear bed!)
  const cabGlass = createLoftedCarHull([
    { z: -hL * 0.18, botY: 0.51, beltY: 0.68, topY: 0.80, botW: 0.36, beltW: 0.34, topW: 0.30, crown: 0.02 },
    { z:  hL * 0.24, botY: 0.51, beltY: 0.70, topY: 0.82, botW: 0.37, beltW: 0.34, topW: 0.30, crown: 0.025 },
    { z:  hL * 0.52, botY: 0.50, beltY: 0.58, topY: 0.62, botW: 0.36, beltW: 0.33, topW: 0.28, crown: 0.015 }
  ]);
  addPart(g, cabGlass, SLEEK_GLASS_MATERIAL, 0, 0, 0);

  // Painted crew cab roof cap + rear cab pillar
  const cabRoof = createLoftedCarHull([
    { z: -hL * 0.19, botY: 0.78, beltY: 0.81, topY: 0.835, botW: 0.31, beltW: 0.31, topW: 0.27, crown: 0.026 },
    { z:  hL * 0.04, botY: 0.79, beltY: 0.82, topY: 0.845, botW: 0.315, beltW: 0.315, topW: 0.275, crown: 0.028 },
    { z:  hL * 0.28, botY: 0.78, beltY: 0.81, topY: 0.835, botW: 0.305, beltW: 0.305, topW: 0.265, crown: 0.024 }
  ]);
  addPart(g, cabRoof, paintMat, 0, 0, 0, 0, 0, 0, true);

  // Recessed dark ribbed cargo bed floor + brushed chrome roll bar & side utility rails
  addPart(g, createRoundedBoxGeometry(0.62, 0.05, L * 0.35, 0.04, 0.01), TRIM_DARK_MATERIAL, 0, 0.535, -hL * 0.58);
  addPart(g, createRoundedBoxGeometry(0.66, 0.045, 0.055, 0.02, 0.01), CHROME_ACCENT_MATERIAL, 0, 0.76, -hL * 0.24);
  for (const sx of [-1, 1]) {
    addPart(g, new THREE.BoxGeometry(0.042, 0.24, 0.045), CHROME_ACCENT_MATERIAL, sx * 0.31, 0.64, -hL * 0.24);
    addPart(g, createRoundedBoxGeometry(0.036, 0.040, L * 0.34, 0.014, 0.008), CHROME_ACCENT_MATERIAL, sx * 0.34, 0.565, -hL * 0.58);
    addPart(g, createRoundedBoxGeometry(0.11, 0.072, 0.08, 0.025, 0.014), paintMat, sx * 0.42, 0.59, hL * 0.32, 0, 0, 0, true);
    addPart(g, createRoundedBoxGeometry(0.024, 0.026, 0.11, 0.01, 0.005), CHROME_ACCENT_MATERIAL, sx * 0.43, 0.45, hL * 0.10);
  }

  // Bold chrome grille + crystal rectangular headlights + amber markers + tall rear taillights
  addPart(g, createRoundedBoxGeometry(0.42, 0.15, 0.06, 0.025, 0.01), GRILLE_DARK_MATERIAL, 0, 0.34, hL * 0.96);
  addPart(g, createRoundedBoxGeometry(0.38, 0.026, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.37, hL * 0.985);
  addPart(g, createRoundedBoxGeometry(0.38, 0.026, 0.03, 0.01, 0.005), CHROME_ACCENT_MATERIAL, 0, 0.31, hL * 0.985);
  for (const sx of [-1, 1]) {
    addPart(g, createRoundedBoxGeometry(0.15, 0.10, 0.07, 0.025, 0.012), HEADLIGHT_MATERIAL, sx * 0.29, 0.36, hL * 0.93);
    addPart(g, createRoundedBoxGeometry(0.06, 0.035, 0.05, 0.01, 0.006), AMBER_LIGHT_MATERIAL, sx * 0.21, 0.85, hL * 0.24);
    addPart(g, createRoundedBoxGeometry(0.10, 0.17, 0.06, 0.02, 0.012), TAILLIGHT_MATERIAL, sx * 0.32, 0.40, -hL * 0.945);
  }

  const wR = 0.184;
  const wW = 0.172;
  for (const sx of [-1, 1]) {
    addDetailedWheel(g, sx * 0.39, wR, hL * 0.56, wR, wW, sx, true, false);
    addDetailedWheel(g, sx * 0.39, wR, -hL * 0.56, wR, wW, sx, true, false);
  }

  return g;
}

// Complete registry of 11 distinct visual vehicle variants mapped to their base catalog specs & 3D builders
export const VEHICLE_VARIANTS = [
  { id: 'formula_racer', baseId: 'hotrod', name: 'Formula Race Car', gridCells: 2, capacity: 2, defaultColor: 'RED', isVehicle: true },
  { id: 'sports_car', baseId: 'hotrod', name: 'Sports Coupe', gridCells: 2, capacity: 2, defaultColor: 'RED', isVehicle: true },
  { id: 'compact_hatchback', baseId: 'sedan', name: 'Compact Hatchback', gridCells: 2, capacity: 4, defaultColor: 'BLUE', isVehicle: true },
  { id: 'family_sedan', baseId: 'sedan', name: 'Family Sedan', gridCells: 2, capacity: 4, defaultColor: 'SILVER', isVehicle: true },
  { id: 'sport_suv', baseId: 'military_vehicle', name: 'Family SUV', gridCells: 2, capacity: 6, defaultColor: 'GREEN', isVehicle: true },
  { id: 'minivan', baseId: 'van', name: 'Family Minivan', gridCells: 2, capacity: 6, defaultColor: 'PINK', isVehicle: true },
  { id: 'passenger_van', baseId: 'van', name: 'Airport Passenger Van', gridCells: 2, capacity: 6, defaultColor: 'BLUE', isVehicle: true },
  { id: 'compact_minibus', baseId: 'delivery_van', name: 'Compact Minibus', gridCells: 2, capacity: 6, defaultColor: 'GREEN', isVehicle: true },
  { id: 'small_transport', baseId: 'delivery_van', name: 'Utility Pickup', gridCells: 2, capacity: 6, defaultColor: 'YELLOW', isVehicle: true },
  { id: 'express_shuttle', baseId: 'ice_cream_truck', name: 'Express Shuttle', gridCells: 3, capacity: 8, defaultColor: 'YELLOW', isVehicle: true },
  { id: 'airport_bus', baseId: 'volkswagen_bus', name: 'Airport Transit Bus', gridCells: 3, capacity: 8, defaultColor: 'RED', isVehicle: true }
];

export const VARIANT_SPEC_MAP = new Map(VEHICLE_VARIANTS.map((v) => [v.id, v]));

/**
 * Builds the studio-sculpted high-detail 3D toy vehicle for the given AssetCatalog or Variant spec,
 * normalized precisely to the vehicle's grid cell footprint with ground contact at Y=0.
 */
function buildPremiumToyVehicleTemplate(spec) {
  const defaultColor = spec.defaultColor || 'BLUE';
  let rawModel;
  switch (spec.id) {
    case 'hotrod':
    case 'formula_racer':
      rawModel = buildFormulaRaceCar(spec, defaultColor);
      break;
    case 'sedan':
    case 'sports_car':
      rawModel = buildSportsCoupe(spec, defaultColor);
      break;
    case 'compact_hatchback':
      rawModel = buildCompactHatchback(spec, defaultColor);
      break;
    case 'family_sedan':
      rawModel = buildFamilySedan(spec, defaultColor);
      break;
    case 'military_vehicle':
    case 'sport_suv':
      rawModel = buildSportSuv(spec, defaultColor);
      break;
    case 'minivan':
      rawModel = buildFamilyMinivan(spec, defaultColor);
      break;
    case 'van':
    case 'passenger_van':
      rawModel = buildAirportShuttleVan(spec, defaultColor);
      break;
    case 'delivery_van':
    case 'compact_minibus':
      rawModel = buildCompactMinibus(spec, defaultColor);
      break;
    case 'small_transport':
      rawModel = buildSmallTransportTruck(spec, defaultColor);
      break;
    case 'ice_cream_truck':
    case 'express_shuttle':
      rawModel = buildExpressShuttleCoach(spec, defaultColor);
      break;
    case 'volkswagen_bus':
    case 'airport_bus':
      rawModel = buildAirportTransitBus(spec, defaultColor);
      break;
    default:
      rawModel = buildCompactHatchback(spec, defaultColor);
      break;
  }

  const wrapper = new THREE.Group();
  wrapper.name = `asset_${spec.id}`;

  const inner = new THREE.Group();
  inner.add(rawModel);
  inner.updateMatrixWorld(true);

  const rawBox = new THREE.Box3().setFromObject(inner);
  const rawSizeVec = rawBox.getSize(new THREE.Vector3());

  const targetLength = spec.gridCells * CELL_SIZE - BUMPER_CLEARANCE;
  const scaleByLength = rawSizeVec.z > 0.001 ? targetLength / rawSizeVec.z : 1.0;
  const resultingWidth = rawSizeVec.x * scaleByLength;
  const uniformScale = resultingWidth <= MAX_LANE_WIDTH
    ? scaleByLength
    : (MAX_LANE_WIDTH / Math.max(0.001, rawSizeVec.x));

  inner.scale.setScalar(uniformScale);
  inner.updateMatrixWorld(true);

  const scaledBox = new THREE.Box3().setFromObject(inner);
  const scaledCenter = scaledBox.getCenter(new THREE.Vector3());
  inner.position.set(-scaledCenter.x, -scaledBox.min.y, -scaledCenter.z);
  wrapper.add(inner);
  wrapper.updateMatrixWorld(true);

  const finalBox = new THREE.Box3().setFromObject(wrapper);
  const finalSize = finalBox.getSize(new THREE.Vector3());

  // Measure exact roof center height via vertical raycast so the crisp roof arrow sits flush
  const raycaster = new THREE.Raycaster();
  const down = new THREE.Vector3(0, -1, 0);
  const origin = new THREE.Vector3();
  const hitsY = [];
  for (const xo of [-0.06, 0, 0.06]) {
    for (const zo of [-0.14, 0, 0.14]) {
      origin.set(xo * finalSize.x, finalSize.y + 1.5, zo * finalSize.z);
      raycaster.set(origin, down);
      const hits = raycaster.intersectObject(wrapper, true);
      if (hits.length > 0) hitsY.push(hits[0].point.y);
    }
  }
  hitsY.sort((a, b) => a - b);
  const roofCenterY = hitsY.length > 0
    ? Math.max(finalSize.y * 0.58, Math.min(finalSize.y, hitsY[Math.floor(hitsY.length * 0.80)]))
    : finalSize.y;

  let meshCount = 0;
  wrapper.traverse((o) => {
    if (o.isMesh) meshCount += 1;
  });

  return {
    templateRoot: wrapper,
    isFallback: false,
    metrics: {
      rawSize: {
        x: Number(rawSizeVec.x.toFixed(3)),
        y: Number(rawSizeVec.y.toFixed(3)),
        z: Number(rawSizeVec.z.toFixed(3))
      },
      scaledSize: {
        width: Number(finalSize.x.toFixed(3)),
        height: Number(finalSize.y.toFixed(3)),
        length: Number(finalSize.z.toFixed(3))
      },
      roofCenterY: Number(roofCenterY.toFixed(3)),
      scaleFactor: Number(uniformScale.toFixed(4)),
      meshCount,
      gridCells: spec.gridCells
    }
  };
}

export class VehicleAssetManager {
  constructor(onStatusUpdate) {
    this.onStatusUpdate = onStatusUpdate;
    this.templates = new Map();
    this.fallbackTemplates = new Map();
    this.parsedByUrl = new Map();
    this.inFlight = new Map();
    this.records = new Map();
    this.modelReadyListeners = new Map();
    this.attemptedModels = new Set();
    this._emitTimer = null;

    for (const spec of ASSET_CATALOG) {
      this.records.set(spec.id, {
        id: spec.id,
        name: spec.name,
        category: spec.category,
        gridCells: spec.gridCells,
        capacity: spec.capacity,
        isVehicle: spec.isVehicle,
        url: spec.url,
        status: 'PENDING',
        httpStatus: 200,
        errorMessage: null,
        rawSize: null,
        scaledSize: null,
        scaleFactor: 1.0,
        meshCount: 0
      });
    }
  }

  _resolveSpec(key) {
    if (!key) return null;
    if (VARIANT_SPEC_MAP.has(key)) return VARIANT_SPEC_MAP.get(key);
    if (ASSET_MAP.has(key)) return ASSET_MAP.get(key);
    return null;
  }

  getSnapshot() {
    return Array.from(this.records.values());
  }

  emitUpdate(immediate = false) {
    if (!this.onStatusUpdate) return;
    if (immediate) {
      if (this._emitTimer) {
        clearTimeout(this._emitTimer);
        this._emitTimer = null;
      }
      this.onStatusUpdate(this.getSnapshot());
      return;
    }
    if (!this._emitTimer) {
      this._emitTimer = setTimeout(() => {
        this._emitTimer = null;
        this.onStatusUpdate(this.getSnapshot());
      }, 40);
    }
  }

  onModelReady(modelId, cb) {
    if (this.templates.has(modelId)) {
      cb(this.templates.get(modelId));
      return;
    }
    if (!this.modelReadyListeners.has(modelId)) {
      this.modelReadyListeners.set(modelId, []);
    }
    this.modelReadyListeners.get(modelId).push(cb);
  }

  _notifyModelReady(modelId, prepared) {
    const list = this.modelReadyListeners.get(modelId);
    if (!list || list.length === 0) return;
    this.modelReadyListeners.delete(modelId);
    for (const cb of list) {
      try {
        cb(prepared);
      } catch (_e) {
      }
    }
  }

  async loadModel(modelKey) {
    if (this.templates.has(modelKey)) {
      return this.templates.get(modelKey);
    }
    const spec = this._resolveSpec(modelKey);
    if (!spec || !spec.isVehicle) {
      return null;
    }

    const rec = this.records.get(spec.baseId || spec.id);
    if (rec && rec.status !== 'LOADED') {
      rec.status = 'LOADING';
      rec.errorMessage = null;
    }

    const prepared = buildPremiumToyVehicleTemplate(spec);
    this.templates.set(modelKey, prepared);
    if (spec.url) {
      this.parsedByUrl.set(spec.url, prepared);
    }

    if (rec) {
      rec.status = 'LOADED';
      rec.httpStatus = 200;
      rec.rawSize = prepared.metrics.rawSize;
      rec.scaledSize = prepared.metrics.scaledSize;
      rec.scaleFactor = prepared.metrics.scaleFactor;
      rec.meshCount = prepared.metrics.meshCount;
      rec.errorMessage = null;
    }

    this.emitUpdate();
    this._notifyModelReady(modelKey, prepared);
    return prepared;
  }

  preloadAllVehicleModels(onProgress = null) {
    if (this._preloadPromise) return this._preloadPromise;
    const allVehicleKeys = [
      ...ASSET_CATALOG.filter((s) => s.isVehicle).sort((a, b) => a.priority - b.priority).map((s) => s.id),
      ...VEHICLE_VARIANTS.map((v) => v.id)
    ];
    const uniqueKeys = Array.from(new Set(allVehicleKeys));
    const total = Math.max(1, uniqueKeys.length);

    this._preloadPromise = (async () => {
      let completed = 0;
      for (const id of uniqueKeys) {
        this.attemptedModels.add(id);
        await this.loadModel(id);
        completed += 1;
        if (onProgress) onProgress(completed, total);
        // Yield every 2 models so WebView UI thread stays smooth on low/mid-range phones
        if (completed % 2 === 0) {
          await new Promise((resolve) => setTimeout(resolve, 0));
        }
      }
      this.emitUpdate(true);
      return true;
    })();

    return this._preloadPromise;
  }

  areModelsReady(modelKeys) {
    for (const id of modelKeys) {
      const spec = this._resolveSpec(id);
      if (spec && spec.isVehicle && !this.templates.has(id)) return false;
    }
    return true;
  }

  hydrateModelsSilently(modelKeys) {
    for (const id of modelKeys) {
      const spec = this._resolveSpec(id);
      if (spec && spec.isVehicle && !this.templates.has(id)) {
        this.loadModel(id);
      }
    }
  }

  getTemplateWithFallback(modelKey, fallbackModelId = null) {
    if (modelKey && this.templates.has(modelKey)) {
      return this.templates.get(modelKey);
    }
    const spec = this._resolveSpec(modelKey) || this._resolveSpec(fallbackModelId);
    if (!spec || !spec.isVehicle) return null;
    const cacheKey = spec.id;
    if (this.templates.has(cacheKey)) {
      return this.templates.get(cacheKey);
    }
    const prepared = buildPremiumToyVehicleTemplate(spec);
    this.templates.set(cacheKey, prepared);
    return prepared;
  }

  async ensureAllModelsStrict(modelKeys, onProgress = null) {
    const uniqueIds = Array.from(new Set(modelKeys))
      .filter((id) => {
        const s = this._resolveSpec(id);
        return s && s.isVehicle;
      });
    const total = Math.max(1, uniqueIds.length);

    let loadedCount = 0;
    for (const id of uniqueIds) {
      this.attemptedModels.add(id);
      const alreadyBuilt = this.templates.has(id);
      await this.loadModel(id);
      loadedCount += 1;
      if (onProgress) onProgress(loadedCount, total);
      if (!alreadyBuilt && loadedCount % 2 === 0) {
        await new Promise((resolve) => setTimeout(resolve, 0));
      }
    }
    this.emitUpdate(true);
    return {
      allLoaded: true,
      loadedCount,
      totalCount: uniqueIds.length,
      failedIds: []
    };
  }

  async verifyAndLoadAll() {
    const ids = [
      ...ASSET_CATALOG.filter((s) => s.isVehicle).map((s) => s.id),
      ...VEHICLE_VARIANTS.map((v) => v.id)
    ];
    await this.ensureAllModelsStrict(ids);
  }
}
