#!/usr/bin/env node
const fs = require("fs");
const path = require("path");
const engine = require("./synthesizer_logic.js");

const targetArg = process.argv[2];
if (!targetArg) {
  console.error("用法: node tools/eval/check_export.js <目录或json路径>");
  process.exit(1);
}

const resolvedPath = path.resolve(process.cwd(), targetArg);
if (!fs.existsSync(resolvedPath)) {
  console.error("[FAIL] 路径不存在: " + resolvedPath);
  process.exit(1);
}

let gtPath = resolvedPath;
let imgDir = null;
if (fs.statSync(resolvedPath).isDirectory()) {
  imgDir = resolvedPath;
  gtPath = path.join(resolvedPath, "ground_truth.json");
} else if (fs.existsSync(path.join(path.dirname(resolvedPath), "case_001.jpg"))) {
  imgDir = path.dirname(resolvedPath);
}

console.log("=== 开始执行 Meishiire 导出产物完整性与一致性核验 ===");
console.log("- 待核验 ground_truth.json: " + gtPath);
if (imgDir) console.log("- 待核验图片目录: " + imgDir);

let candidateGt;
try {
  candidateGt = JSON.parse(fs.readFileSync(gtPath, "utf-8"));
} catch (e) {
  console.error("[FAIL] 解析 JSON 失败: " + e.message);
  process.exit(1);
}

if (!Array.isArray(candidateGt) || candidateGt.length !== 200) {
  console.error("[FAIL] 用例数必须为 200，实际: " + (candidateGt ? candidateGt.length : 0));
  process.exit(1);
}
console.log("[PASS] 导出用例总数恰好 200 条");

const engineGt = engine.exportGroundTruthList(engine.ALL_200_CASES);
const expKeys = [
  "lastName", "firstName", "lastNameKana", "firstNameKana",
  "company", "department", "title", "phoneMain", "phoneDirect",
  "phoneMobile", "fax", "email", "website", "address", "extraNotes"
];
let jsonDiffCount = 0;
for (let i = 0; i < 200; i++) {
  const c = candidateGt[i], e = engineGt[i], cid = "case_" + String(i + 1).padStart(3, "0");
  for (const k of ["id", "image_filename", "set", "category", "feature", "origin", "lang"]) {
    if (c[k] !== e[k]) {
      console.error(`[FAIL] [${cid}] 字段 ${k}: 导出="${c[k]}" vs 期望="${e[k]}"`);
      jsonDiffCount++;
    }
  }
  for (const ek of expKeys) {
    if ((c.expected?.[ek] || "") !== (e.expected?.[ek] || "")) {
      console.error(`[FAIL] [${cid}] expected.${ek}: 导出="${c.expected?.[ek]}" vs 期望="${e.expected?.[ek]}"`);
      jsonDiffCount++;
    }
  }
}
if (jsonDiffCount === 0) console.log("[PASS] 导出的 ground_truth.json 与引擎输出 100% 逐字段完全一致");
else process.exit(1);

// 核对旧用例期望值与权威 legacy_cases.json
const BASELINE_PATH = path.resolve(__dirname, "legacy_cases.json");
const baselineGt = JSON.parse(fs.readFileSync(BASELINE_PATH, "utf-8"));
let legacyDiffCount = 0;
for (let i = 0; i < 57; i++) {
  const b = baselineGt[i], c = candidateGt[i], cid = "case_" + String(i + 1).padStart(3, "0");
  for (const ek of expKeys) {
    const bVal = b.expected?.[ek] || "", cVal = c.expected?.[ek] || "";
    if (bVal !== cVal) {
      console.error(`[FAIL] [${cid}] 旧用例 expected.${ek} 偏离基准: 导出="${cVal}" vs 基准="${bVal}"`);
      legacyDiffCount++;
    }
  }
}
if (legacyDiffCount === 0) console.log("[PASS] case_001 至 case_057 期望值与权威基准逐字完全一致");
else process.exit(1);

// 邮箱纯 ASCII 与非空核验
const asciiEmailRegex = /^[a-zA-Z0-9]+([._-][a-zA-Z0-9]+)*@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
let emailFailCount = 0;
for (const item of candidateGt) {
  const email = item.expected?.email;
  if (email && (!asciiEmailRegex.test(email) || /[^\x00-\x7F]/.test(email))) {
    console.error(`[FAIL] [${item.id}] 邮箱非法或非 ASCII: ${email}`);
    emailFailCount++;
  }
}
if (emailFailCount === 0) console.log("[PASS] 全量用例邮箱纯 ASCII 校验通过");
else process.exit(1);

// 图片完整性与 manifest 校验
if (imgDir) {
  let imgMissing = 0;
  for (let i = 1; i <= 200; i++) {
    const fn = "case_" + String(i).padStart(3, "0") + ".jpg";
    const p = path.join(imgDir, fn);
    if (!fs.existsSync(p) || fs.statSync(p).size === 0) {
      console.error("[FAIL] 图片缺失或空: " + fn);
      imgMissing++;
    }
  }
  if (imgMissing === 0) console.log("[PASS] 恰好 200 张图片全部存在且非空");
  else process.exit(1);

  const manifestPath = path.join(imgDir, "manifest.json");
  if (!fs.existsSync(manifestPath)) {
    console.error("[FAIL] 缺失 manifest.json");
    process.exit(1);
  }
  const manifest = JSON.parse(fs.readFileSync(manifestPath, "utf-8"));
  let manifestDiff = 0;
  for (let i = 0; i < 200; i++) {
    if (manifest[i].id !== candidateGt[i].id || manifest[i].lang !== candidateGt[i].lang) {
      console.error(`[FAIL] manifest lang 不匹配: [${manifest[i].id}] ${manifest[i].lang} vs ${candidateGt[i].lang}`);
      manifestDiff++;
    }
  }
  if (manifestDiff === 0) console.log("[PASS] manifest.json 与 ground_truth.json 的语言标签逐条完全一致");
  else process.exit(1);
}

console.log("\n[SUCCESS] 导出产物所有检查项全部通过，可以安全替换测试资源！");
