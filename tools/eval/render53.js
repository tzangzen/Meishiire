#!/usr/bin/env node
// P53a 合成名片无头渲染脚本（依赖 @napi-rs/canvas）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53.js tools/eval/output/s53
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53.js tools/eval/output/s53 --from 1 --to 300

const fs = require("fs");
const path = require("path");
const { createCanvas, GlobalFonts } = require(process.env.P53_CANVAS || "@napi-rs/canvas");
const logic = require(process.env.P53_LOGIC || "./synth53_logic.js");

const FONT_DIR = process.env.P53_FONT_DIR || "/mnt/c/Windows/Fonts";

// 字体路径常量表（仅使用确认存在的字体文件）
const FONT_CONFIG = {
  ja: {
    regular: { file: "meiryo.ttc", family: "S53_JA_REG" },
    bold: { file: "meiryob.ttc", family: "S53_JA_BOLD" }
  },
  "zh-CN": {
    regular: { file: "msyh.ttc", family: "S53_ZHCN_REG" },
    bold: { file: "msyhbd.ttc", family: "S53_ZHCN_BOLD" }
  },
  "zh-TW": {
    regular: { file: "msjh.ttc", family: "S53_ZHTW_REG" },
    bold: { file: "msjhbd.ttc", family: "S53_ZHTW_BOLD" }
  },
  en: {
    regular: { file: "arial.ttf", family: "S53_EN_REG" },
    bold: { file: "arialbd.ttf", family: "S53_EN_BOLD" }
  }
};

function registerAllFonts() {
  for (const [lang, pair] of Object.entries(FONT_CONFIG)) {
    for (const weight of ["regular", "bold"]) {
      const entry = pair[weight];
      const fullPath = path.join(FONT_DIR, entry.file);
      if (!fs.existsSync(fullPath)) {
        console.error(`[FATAL] 缺少字体文件 (${lang}/${weight}): ${fullPath}`);
        process.exit(1);
      }
      const ok = GlobalFonts.registerFromPath(fullPath, entry.family);
      if (!ok) {
        console.error(`[FATAL] 字体注册失败 (${lang}/${weight}): ${fullPath}`);
        process.exit(1);
      }
    }
  }
}

function makeFontResolver(lang) {
  const pair = FONT_CONFIG[lang];
  if (!pair) {
    throw new Error(`未配置语言字体: ${lang}`);
  }
  return function resolve(isBold) {
    return isBold ? pair.bold.family : pair.regular.family;
  };
}

function applyShadowGradient(ctx, w, h, shadowType) {
  if (shadowType === "radial") {
    const grad = ctx.createRadialGradient(w * 0.28, h * 0.28, Math.min(w, h) * 0.1, w * 0.5, h * 0.5, Math.max(w, h) * 0.82);
    grad.addColorStop(0, "rgba(255,255,255,0.06)");
    grad.addColorStop(1, "rgba(0,0,0,0.20)");
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);
  } else {
    const grad = ctx.createLinearGradient(0, 0, w, h);
    grad.addColorStop(0, "rgba(255,255,255,0.04)");
    grad.addColorStop(0.6, "rgba(0,0,0,0.06)");
    grad.addColorStop(1, "rgba(0,0,0,0.19)");
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, w, h);
  }
}

function applyPixelNoise(ctx, w, h, noiseLevel, seed) {
  const imgData = ctx.getImageData(0, 0, w, h);
  const data = imgData.data;
  const rng = logic.createRng(seed);
  const amp = noiseLevel * 255 * 2;
  const half = noiseLevel * 255;
  for (let i = 0; i < data.length; i += 4) {
    const d = rng() * amp - half;
    const r = data[i] + d;
    const g = data[i + 1] + d;
    const b = data[i + 2] + d;
    data[i] = r < 0 ? 0 : (r > 255 ? 255 : r);
    data[i + 1] = g < 0 ? 0 : (g > 255 ? 255 : g);
    data[i + 2] = b < 0 ? 0 : (b > 255 ? 255 : b);
  }
  ctx.putImageData(imgData, 0, 0);
}

// 计算将单位正方形 (0,0)-(1,0)-(1,1)-(0,1) 映射到凸四边形 p0..p3 的 3x3 逆单应矩阵
function computeInverseHomography(p0, p1, p2, p3) {
  const dx1 = p1[0] - p2[0];
  const dx2 = p3[0] - p2[0];
  const sx = p0[0] - p1[0] + p2[0] - p3[0];
  const dy1 = p1[1] - p2[1];
  const dy2 = p3[1] - p2[1];
  const sy = p0[1] - p1[1] + p2[1] - p3[1];
  const det = dx1 * dy2 - dx2 * dy1;
  const g = (sx * dy2 - dx2 * sy) / det;
  const h = (dx1 * sy - sx * dy1) / det;
  const a = p1[0] - p0[0] + g * p1[0];
  const b = p3[0] - p0[0] + h * p3[0];
  const c = p0[0];
  const d = p1[1] - p0[1] + g * p1[1];
  const e = p3[1] - p0[1] + h * p3[1];
  const f = p0[1];

  // 3x3 伴随矩阵（与标量因子无关，齐次坐标归一化时相消）
  return [
    e - f * h, c * h - b, b * f - c * e,
    f * g - d, a - c * g, c * d - a * f,
    d * h - e * g, b * g - a * h, a * e - b * d
  ];
}

function rotatePoint(x, y, cx, cy, cosA, sinA) {
  const dx = x - cx;
  const dy = y - cy;
  return [
    cx + dx * cosA - dy * sinA,
    cy + dx * sinA + dy * cosA
  ];
}

function applyPhotoTransform(blurCanvas, w, h, card, d) {
  const margin = d.margin_px;
  const outW = w + margin * 2;
  const outH = h + margin * 2;
  const outCanvas = createCanvas(outW, outH);
  const outCtx = outCanvas.getContext("2d");

  // 1. 桌面背景底色
  outCtx.fillStyle = d.bg_tone;
  outCtx.fillRect(0, 0, outW, outH);

  // 2. 计算旋转 + 四角透视偏移后的目标四角坐标
  const rad = (d.rotation_deg * Math.PI) / 180;
  const cosA = Math.cos(rad);
  const sinA = Math.sin(rad);
  const cx = outW / 2;
  const cy = outH / 2;
  const p = d.perspective_pct;

  const baseCorners = [
    [margin + p.tl[0] * w, margin + p.tl[1] * h],
    [margin + w + p.tr[0] * w, margin + p.tr[1] * h],
    [margin + w + p.br[0] * w, margin + h + p.br[1] * h],
    [margin + p.bl[0] * w, margin + h + p.bl[1] * h]
  ];
  const dstCorners = baseCorners.map(([x, y]) => rotatePoint(x, y, cx, cy, cosA, sinA));

  // 3. 名片投影（模拟实体卡离桌阴影）
  outCtx.save();
  outCtx.fillStyle = "rgba(15, 23, 42, 0.22)";
  outCtx.beginPath();
  outCtx.moveTo(dstCorners[0][0] + 10, dstCorners[0][1] + 14);
  outCtx.lineTo(dstCorners[1][0] + 10, dstCorners[1][1] + 14);
  outCtx.lineTo(dstCorners[2][0] + 10, dstCorners[2][1] + 14);
  outCtx.lineTo(dstCorners[3][0] + 10, dstCorners[3][1] + 14);
  outCtx.closePath();
  outCtx.fill();
  outCtx.restore();

  // 4. 逆向单应变换 + 双线性插值采样
  const srcCtx = blurCanvas.getContext("2d");
  const srcImg = srcCtx.getImageData(0, 0, w, h);
  const src = srcImg.data;
  const outImg = outCtx.getImageData(0, 0, outW, outH);
  const dst = outImg.data;

  const inv = computeInverseHomography(dstCorners[0], dstCorners[1], dstCorners[2], dstCorners[3]);

  const minX = Math.max(0, Math.floor(Math.min(dstCorners[0][0], dstCorners[1][0], dstCorners[2][0], dstCorners[3][0])) - 1);
  const maxX = Math.min(outW - 1, Math.ceil(Math.max(dstCorners[0][0], dstCorners[1][0], dstCorners[2][0], dstCorners[3][0])) + 1);
  const minY = Math.max(0, Math.floor(Math.min(dstCorners[0][1], dstCorners[1][1], dstCorners[2][1], dstCorners[3][1])) - 1);
  const maxY = Math.min(outH - 1, Math.ceil(Math.max(dstCorners[0][1], dstCorners[1][1], dstCorners[2][1], dstCorners[3][1])) + 1);

  const m0 = inv[0], m1 = inv[1], m2 = inv[2];
  const m3 = inv[3], m4 = inv[4], m5 = inv[5];
  const m6 = inv[6], m7 = inv[7], m8 = inv[8];

  for (let y = minY; y <= maxY; y++) {
    const rowBaseU = m1 * y + m2;
    const rowBaseV = m4 * y + m5;
    const rowBaseW = m7 * y + m8;
    const dstRowOffset = y * outW;

    for (let x = minX; x <= maxX; x++) {
      const denom = m6 * x + rowBaseW;
      if (denom === 0) continue;
      const un = (m0 * x + rowBaseU) / denom;
      const vn = (m3 * x + rowBaseV) / denom;
      if (un < 0 || un > 1 || vn < 0 || vn > 1) continue;

      const sx = un * (w - 1);
      const sy = vn * (h - 1);
      const x0 = sx | 0;
      const y0 = sy | 0;
      const x1 = x0 + 1 < w ? x0 + 1 : x0;
      const y1 = y0 + 1 < h ? y0 + 1 : y0;
      const fx = sx - x0;
      const fy = sy - y0;
      const fx1 = 1 - fx;
      const fy1 = 1 - fy;

      const w00 = fx1 * fy1;
      const w10 = fx * fy1;
      const w01 = fx1 * fy;
      const w11 = fx * fy;

      const i00 = (y0 * w + x0) * 4;
      const i10 = (y0 * w + x1) * 4;
      const i01 = (y1 * w + x0) * 4;
      const i11 = (y1 * w + x1) * 4;
      const di = (dstRowOffset + x) * 4;

      dst[di] = src[i00] * w00 + src[i10] * w10 + src[i01] * w01 + src[i11] * w11;
      dst[di + 1] = src[i00 + 1] * w00 + src[i10 + 1] * w10 + src[i01 + 1] * w01 + src[i11 + 1] * w11;
      dst[di + 2] = src[i00 + 2] * w00 + src[i10 + 2] * w10 + src[i01 + 2] * w01 + src[i11 + 2] * w11;
      dst[di + 3] = 255;
    }
  }

  outCtx.putImageData(outImg, 0, 0);
  return outCanvas;
}

function renderCardToCanvas(card, idx) {
  const { w, h } = logic.getCardDimensions(card.template_id);
  const srcCanvas = createCanvas(w, h);
  const srcCtx = srcCanvas.getContext("2d");
  const fontResolver = makeFontResolver(card.lang);

  logic.renderCardContent(srcCtx, w, h, card, fontResolver);

  if (!card.distortion || card.distortion.type === "clean") {
    return srcCanvas;
  }

  const d = card.distortion;
  applyShadowGradient(srcCtx, w, h, d.shadow_type);

  // 高斯模糊 (0.6 - 1.4px)
  const blurCanvas = createCanvas(w, h);
  const blurCtx = blurCanvas.getContext("2d");
  blurCtx.fillStyle = card.palette.bg;
  blurCtx.fillRect(0, 0, w, h);
  blurCtx.filter = `blur(${d.blur_px}px)`;
  blurCtx.drawImage(srcCanvas, 0, 0);
  blurCtx.filter = "none";

  // 像素噪点（按卡片序号确定性播种）
  applyPixelNoise(blurCtx, w, h, d.noise_level, 5305 + idx);

  // 旋转 + 轻微透视 + 留边背景
  return applyPhotoTransform(blurCanvas, w, h, card, d);
}

function encodeJpegBuffer(canvas, qualityFloat) {
  const qInt = Math.max(1, Math.min(100, Math.round((qualityFloat || 0.85) * 100)));
  if (typeof canvas.encodeSync === "function") {
    try {
      return canvas.encodeSync("jpeg", qInt);
    } catch (_) {
      try {
        return canvas.encodeSync("jpeg", { quality: qInt });
      } catch (_) {}
    }
  }
  try {
    return canvas.toBuffer("image/jpeg", qInt);
  } catch (_) {
    return canvas.toBuffer("image/jpeg", { quality: qInt });
  }
}

const USAGE_TEXT = [
  "用法:",
  "  P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53.js <输出目录>",
  "  P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53.js <输出目录> --from 1 --to 300"
].join("\n");

function parsePositiveInt(raw, flagName) {
  if (raw === undefined || !/^[1-9]\d*$/.test(raw)) {
    throw new Error(`参数 ${flagName} 必须为正整数（1 起算），收到: ${raw === undefined ? "<缺少值>" : raw}`);
  }
  const n = Number(raw);
  if (!Number.isSafeInteger(n)) {
    throw new Error(`参数 ${flagName} 超出安全整数范围: ${raw}`);
  }
  return n;
}

function parseCliArgs(argv) {
  let outArg = null;
  const bounds = { from: null, to: null };

  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i];
    if (arg.startsWith("--from") || arg.startsWith("--to")) {
      const eqIdx = arg.indexOf("=");
      const flag = eqIdx === -1 ? arg : arg.slice(0, eqIdx);
      if (flag !== "--from" && flag !== "--to") {
        throw new Error(`未知参数: ${arg}`);
      }
      const rawVal = eqIdx === -1 ? argv[++i] : arg.slice(eqIdx + 1);
      const key = flag.slice(2);
      if (bounds[key] !== null) {
        throw new Error(`重复指定 ${flag}`);
      }
      bounds[key] = parsePositiveInt(rawVal, flag);
    } else if (arg.startsWith("-")) {
      throw new Error(`未知参数: ${arg}`);
    } else {
      if (outArg !== null) {
        throw new Error(`多余的位置参数: ${arg}`);
      }
      outArg = arg;
    }
  }

  if (!outArg) {
    throw new Error("缺少 <输出目录> 参数");
  }
  if (bounds.from !== null && bounds.to !== null && bounds.from > bounds.to) {
    throw new Error(`范围非法: --from (${bounds.from}) 大于 --to (${bounds.to})`);
  }

  return { outArg, from: bounds.from, to: bounds.to };
}

function main() {
  let parsed;
  try {
    parsed = parseCliArgs(process.argv.slice(2));
  } catch (err) {
    console.error(`[render53] 参数错误: ${err.message}`);
    console.error(USAGE_TEXT);
    process.exit(1);
  }

  const outDir = path.resolve(process.cwd(), parsed.outArg);
  const cards = logic.build600Cases();

  const from = parsed.from !== null ? parsed.from : 1;
  const to = parsed.to !== null ? parsed.to : cards.length;
  if (from < 1 || to > cards.length || from > to) {
    console.error(`[render53] 范围越界: from=${from}, to=${to}，有效范围为 1..${cards.length}`);
    process.exit(1);
  }

  registerAllFonts();
  fs.mkdirSync(outDir, { recursive: true });

  // 先写出全部 600 条元数据，避免后续渲染中途终止导致缺失
  const groundTruth = cards.map(c => logic.formatForGroundTruth(c));
  const manifest = cards.map(c => logic.formatForManifest(c));
  const splits = logic.computeSplitSummary(cards);
  fs.writeFileSync(path.join(outDir, "ground_truth.json"), JSON.stringify(groundTruth, null, 2));
  fs.writeFileSync(path.join(outDir, "manifest.json"), JSON.stringify(manifest, null, 2));
  fs.writeFileSync(path.join(outDir, "splits.json"), JSON.stringify(splits, null, 2));

  const startIdx = from - 1;
  const endIdx = to - 1;
  let cleanCount = 0;
  let photoCount = 0;

  for (let i = startIdx; i <= endIdx; i++) {
    const card = cards[i];
    const finalCanvas = renderCardToCanvas(card, i);
    const jpegBuf = encodeJpegBuffer(finalCanvas, card.distortion.jpeg_quality);
    fs.writeFileSync(path.join(outDir, card.image_filename), jpegBuf);
    if (card.distortion.type === "clean") cleanCount++;
    else photoCount++;
  }

  console.log(`[render53] 已生成第 ${from}..${to} 张（共 ${endIdx - startIdx + 1} 张 / 总计 ${cards.length} 张）名片至 ${outDir}`);
  console.log(`[render53] 本批 clean=${cleanCount}, photo=${photoCount}`);
}

main();
