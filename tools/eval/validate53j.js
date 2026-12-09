#!/usr/bin/env node
// P53j 合成名片离线全量校验脚本（依赖 @napi-rs/canvas 做 fillText 审计）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53j.js tools/eval/output/s53j

const fs = require("fs");
const path = require("path");
const vm = require("vm");
const { createCanvas, GlobalFonts } = require(process.env.P53_CANVAS || "@napi-rs/canvas");
const logic = require("./synth53j_logic.js");
const oldLogic = require("./synth53_logic.js");
const oldGLogic = require("./synth53g_logic.js");
const oldHLogic = require("./synth53h_logic.js");
const oldILogic = require("./synth53i_logic.js");
const legacyEngine = require("./synthesizer_logic.js");

const FONT_DIR = process.env.P53_FONT_DIR || "/mnt/c/Windows/Fonts";
const FONT_CONFIG = {
  ja: {
    regular: { file: "meiryo.ttc", family: "S53J_VAL_JA_REG" },
    bold: { file: "meiryob.ttc", family: "S53J_VAL_JA_BOLD" }
  },
  "zh-CN": {
    regular: { file: "msyh.ttc", family: "S53J_VAL_ZHCN_REG" },
    bold: { file: "msyhbd.ttc", family: "S53J_VAL_ZHCN_BOLD" }
  },
  "zh-TW": {
    regular: { file: "msjh.ttc", family: "S53J_VAL_ZHTW_REG" },
    bold: { file: "msjhbd.ttc", family: "S53J_VAL_ZHTW_BOLD" }
  },
  en: {
    regular: { file: "arial.ttf", family: "S53J_VAL_EN_REG" },
    bold: { file: "arialbd.ttf", family: "S53J_VAL_EN_BOLD" }
  }
};

let failCount = 0;
function ok(msg) {
  console.log(`[PASS] ${msg}`);
}
function fail(msg) {
  console.error(`[FAIL] ${msg}`);
  failCount++;
}

function registerFontsForAudit() {
  for (const [lang, pair] of Object.entries(FONT_CONFIG)) {
    for (const w of ["regular", "bold"]) {
      const p = path.join(FONT_DIR, pair[w].file);
      if (!fs.existsSync(p)) {
        fail(`缺少字体文件 (${lang}/${w}): ${p}`);
        return false;
      }
      GlobalFonts.registerFromPath(p, pair[w].family);
    }
  }
  return true;
}

function normNoSpace(s) {
  return String(s || "").replace(/[\s\u3000]+/g, "");
}

function normLower(s) {
  return normNoSpace(s).toLowerCase();
}

function digitsOnly(s) {
  return String(s || "").replace(/\D/g, "");
}

function normalizeNameCompanyKey(lastName, firstName, company) {
  const full = normLower(`${lastName || ""}${firstName || ""}`);
  const fullRev = normLower(`${firstName || ""}${lastName || ""}`);
  const co = normLower(company || "");
  return { k1: `${full}|${co}`, k2: `${fullRev}|${co}` };
}

function unwrapBucket(val) {
  if (Array.isArray(val)) return val;
  if (val && typeof val === "object" && (Array.isArray(val.shared) || Array.isArray(val.unseen))) {
    return [...(val.shared || []), ...(val.unseen || [])];
  }
  return [];
}

function collectS53VocabTokens(vocab, opts) {
  const exemptEnTitleHeads = opts && opts.exemptEnTitleHeads;
  const tokens = new Set();
  const add = (s, skipSet) => {
    const n = normLower(s);
    if (n && !(skipSet && skipSet.has(n))) tokens.add(n);
  };
  for (const [lang, v] of Object.entries(vocab || {})) {
    for (const item of unwrapBucket(v.lastNames)) {
      add(typeof item === "string" ? item : item.t);
    }
    for (const item of unwrapBucket(v.firstNames)) {
      add(typeof item === "string" ? item : item.t);
    }
    for (const field of [
      "middleInitials", "enFirstNames", "deptModifiers", "deptHeads",
      "titleModifiers", "titleHeads", "bilingualTitles", "slogans"
    ]) {
      const skipSet = (lang === "en" && field === "titleHeads") ? exemptEnTitleHeads : null;
      for (const s of unwrapBucket(v[field])) add(s, skipSet);
    }
    for (const co of unwrapBucket(v.companies)) {
      add(co.base);
      add(co.en);
      add(co.domain);
      const fullCo = co.prefixSuffix
        ? `${co.suffix}${co.base}`
        : (lang === "en" ? `${co.base} ${co.suffix}` : `${co.base}${co.suffix}`);
      add(fullCo);
    }
    for (const addr of unwrapBucket(v.addresses)) {
      add(addr.line1);
      add(addr.line2);
      add(`${addr.line1 || ""} ${addr.line2 || ""}`);
    }
  }
  return tokens;
}

function countVocabPoolOverlapByField(vocab, oldPoolTokens, exemptEnTitleHeads) {
  const counts = [];
  for (const [lang, v] of Object.entries(vocab || {})) {
    const checkField = (field, list, extractFn) => {
      const skipSet = (lang === "en" && field === "titleHeads") ? exemptEnTitleHeads : null;
      let overlap = 0;
      for (const item of unwrapBucket(list)) {
        const toks = extractFn(item).map(normLower).filter(Boolean);
        if (toks.some(t => oldPoolTokens.has(t) && !(skipSet && skipSet.has(t)))) overlap++;
      }
      if (overlap > 0) counts.push(`${lang}.${field}=${overlap}`);
    };
    checkField("lastNames", v.lastNames, item => [typeof item === "string" ? item : item.t]);
    checkField("firstNames", v.firstNames, item => [typeof item === "string" ? item : item.t]);
    for (const field of [
      "middleInitials", "enFirstNames", "deptModifiers", "deptHeads",
      "titleModifiers", "titleHeads", "bilingualTitles", "slogans"
    ]) {
      if (v[field] !== undefined) checkField(field, v[field], s => [s]);
    }
    checkField("companies", v.companies, co => {
      const fullCo = co.prefixSuffix
        ? `${co.suffix}${co.base}`
        : (lang === "en" ? `${co.base} ${co.suffix}` : `${co.base}${co.suffix}`);
      return [co.base, co.en, co.domain, fullCo];
    });
    checkField("addresses", v.addresses, addr => [
      addr.line1,
      addr.line2,
      `${addr.line1 || ""} ${addr.line2 || ""}`
    ]);
  }
  return counts;
}

function collectLegacyEngineVocabTokens(legacyVocab) {
  const tokens = new Set();
  const add = s => {
    const n = normLower(s);
    if (n) tokens.add(n);
  };
  for (const v of Object.values(legacyVocab || {})) {
    for (const field of [
      "firstNames", "lastNames", "companies", "companies_tw", "companies_hk",
      "depts", "titles", "slogans"
    ]) {
      if (Array.isArray(v[field])) {
        for (const s of v[field]) add(s);
      }
    }
    if (Array.isArray(v.cities)) {
      for (const c of v.cities) {
        if (c.city) {
          add(`${c.pref || ""}${c.city}`);
          add(c.bld);
          add(`${c.zip || ""} ${c.pref || ""}${c.city} ${c.bld || ""}`);
        }
        if (c.area) {
          add(`${c.prov || ""}${c.area}`);
          add(c.bld);
          add(`${c.prov || ""}${c.area}${c.bld || ""}`);
        }
      }
    }
    for (const cField of ["cities_tw", "cities_hk"]) {
      if (Array.isArray(v[cField])) {
        for (const c of v[cField]) add(c.addr);
      }
    }
    if (Array.isArray(v.locations)) {
      for (const loc of v.locations) {
        add(loc.addr);
        add(loc.web);
      }
    }
  }
  return tokens;
}

function collectLegacyFileTokens(legacyCasesPath) {
  const tokens = new Set();
  if (!fs.existsSync(legacyCasesPath)) return tokens;
  const rows = JSON.parse(fs.readFileSync(legacyCasesPath, "utf-8"));
  const add = s => {
    const n = normLower(s);
    if (n) tokens.add(n);
  };
  for (const r of rows) {
    const e = r.expected || {};
    add(e.lastName);
    add(e.firstName);
    add(e.company);
    add(e.department);
    add(e.title);
    add(e.address);
    const c = r.c || (r.input && r.input.c) || {};
    add(c.co);
    add(c.dept);
    add(c.ti);
    add(c.name);
    add(c.addr);
  }
  return tokens;
}

function main() {
  const targetArg = process.argv[2];
  if (!targetArg) {
    console.error("用法: P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53j.js <输出目录>");
    process.exit(1);
  }
  const outDir = path.resolve(process.cwd(), targetArg);
  if (!fs.existsSync(outDir) || !fs.statSync(outDir).isDirectory()) {
    console.error(`[FAIL] 输出目录不存在: ${outDir}`);
    process.exit(1);
  }

  console.log(`=== P53j 合成库校验: ${outDir} ===`);

  const gtPath = path.join(outDir, "ground_truth.json");
  const manifestPath = path.join(outDir, "manifest.json");
  const splitsPath = path.join(outDir, "splits.json");

  for (const p of [gtPath, manifestPath, splitsPath]) {
    if (!fs.existsSync(p)) {
      console.error(`[FAIL] 缺少必需文件: ${p}`);
      process.exit(1);
    }
  }

  const diskGt = JSON.parse(fs.readFileSync(gtPath, "utf-8"));
  const diskManifest = JSON.parse(fs.readFileSync(manifestPath, "utf-8"));
  const diskSplits = JSON.parse(fs.readFileSync(splitsPath, "utf-8"));

  // 1. 数量、集合、ID、文件一一对应
  if (!Array.isArray(diskGt) || diskGt.length !== 600) {
    fail(`ground_truth.json 条数应为 600，实际为 ${Array.isArray(diskGt) ? diskGt.length : "非数组"}`);
  } else {
    ok("ground_truth.json 总数恰好 600 条");
  }

  if (!Array.isArray(diskManifest) || diskManifest.length !== 600) {
    fail(`manifest.json 条数应为 600，实际为 ${Array.isArray(diskManifest) ? diskManifest.length : "非数组"}`);
  } else {
    ok("manifest.json 总数恰好 600 条");
  }

  if (diskSplits.total !== 600) {
    fail(`splits.json total 应为 600，实际为 ${diskSplits.total}`);
  }

  const seenIds = new Set();
  const setCounts = {};
  const langCounts = {};
  const langSetCounts = {};
  let correspondenceOk = true;
  let jpgOk = true;

  for (let i = 0; i < Math.min(diskGt.length, diskManifest.length); i++) {
    const g = diskGt[i];
    const m = diskManifest[i];
    const expId = "s53j_" + String(i + 1).padStart(4, "0");

    if (g.id !== expId || m.id !== expId) {
      fail(`索引 ${i} ID 不连续或不匹配: gt=${g.id}, manifest=${m.id}, expected=${expId}`);
      correspondenceOk = false;
    }
    if (seenIds.has(g.id)) {
      fail(`重复 ID: ${g.id}`);
      correspondenceOk = false;
    }
    seenIds.add(g.id);

    if (g.lang !== m.lang || g.set !== m.set || g.template_id !== m.template_id ||
        JSON.stringify(g.features) !== JSON.stringify(m.features)) {
      fail(`[${g.id}] ground_truth 与 manifest 元数据不一致`);
      correspondenceOk = false;
    }
    if (g.set !== "j") {
      fail(`[${g.id}] set 应为 j，实际为 ${g.set}`);
      correspondenceOk = false;
    }
    if (g.origin !== "s53j") {
      fail(`[${g.id}] origin 应为 s53j，实际为 ${g.origin}`);
      correspondenceOk = false;
    }
    if (g.image_filename !== `${g.id}.jpg`) {
      fail(`[${g.id}] image_filename 异常: ${g.image_filename}`);
      correspondenceOk = false;
    }
    if (g.lang === "ja" && (g.expected?.lastNameKana !== "" || g.expected?.firstNameKana !== "")) {
      fail(`[${g.id}] ja 卡不允许填假名: lastNameKana=${g.expected?.lastNameKana}, firstNameKana=${g.expected?.firstNameKana}`);
      correspondenceOk = false;
    }

    const jpgPath = path.join(outDir, `${g.id}.jpg`);
    if (!fs.existsSync(jpgPath) || fs.statSync(jpgPath).size === 0) {
      fail(`[${g.id}] 图片缺失或空文件: ${jpgPath}`);
      jpgOk = false;
    }

    setCounts[g.set] = (setCounts[g.set] || 0) + 1;
    langCounts[g.lang] = (langCounts[g.lang] || 0) + 1;
    langSetCounts[g.lang] = langSetCounts[g.lang] || {};
    langSetCounts[g.lang][g.set] = (langSetCounts[g.lang][g.set] || 0) + 1;
  }

  if (correspondenceOk) ok("ID 连续唯一且 ground_truth / manifest 一一对应 (origin=s53j, set=j)");
  if (jpgOk) ok("全部 600 张 .jpg 文件存在且非空");

  if (setCounts.j !== 600 || Object.keys(setCounts).length !== 1) {
    fail(`集合分布异常: ${JSON.stringify(setCounts)} (应全部为 j=600)`);
  } else {
    ok("集合数量校验通过: j=600");
  }

  for (const lang of logic.S53_LANGS) {
    const ls = langSetCounts[lang] || {};
    if (langCounts[lang] !== 150 || ls.j !== 150) {
      fail(`语言 ${lang} 分布异常: total=${langCounts[lang]}, j=${ls.j}`);
    }
  }
  ok("各语言配额校验通过 (ja/en/zh-CN/zh-TW 各 150)");

  // 2. 可复现性（内存重算 + vm 沙盒校验）
  const memCards = logic.build600Cases();
  const memGt = memCards.map(logic.formatForGroundTruth);
  const memManifest = memCards.map(logic.formatForManifest);
  if (JSON.stringify(memGt) !== JSON.stringify(diskGt)) {
    fail("ground_truth.json 与同种子内存重算结果不一致");
  } else {
    ok("ground_truth.json 可复现性校验通过（逐字一致）");
  }
  if (JSON.stringify(memManifest) !== JSON.stringify(diskManifest)) {
    fail("manifest.json 与同种子内存重算结果不一致");
  } else {
    ok("manifest.json 可复现性校验通过（逐字一致）");
  }

  const logicCode = fs.readFileSync(path.resolve(__dirname, "synth53j_logic.js"), "utf-8");
  const sandbox = {
    window: {}, console, Math, Date, parseInt, parseFloat,
    Number, String, Array, Object, Set, Map, RegExp, Error, JSON
  };
  sandbox.window = sandbox;
  const vmCtx = vm.createContext(sandbox);
  vm.runInContext(logicCode, vmCtx);
  const vmGt = vm.runInContext("build600Cases().map(formatForGroundTruth)", vmCtx);
  if (JSON.stringify(vmGt) !== JSON.stringify(diskGt)) {
    fail("vm 沙盒执行结果与磁盘 ground_truth.json 不一致");
  } else {
    ok("vm 沙盒仿真与 Node 结果 100% 逐字一致");
  }

  // 3. 画了什么就答什么（包一层 fillText 做渲染审计）
  const fontsReady = registerFontsForAudit();
  if (fontsReady) {
    let forwardOk = true;
    let reverseOk = true;
    let heroOk = true;
    let boundsOk = true;
    let overlapOk = true;
    let fontSizeOk = true;

    for (const card of memCards) {
      const { w, h } = logic.getCardDimensions(card.template_id);
      const canvas = createCanvas(w, h);
      const ctx = canvas.getContext("2d");
      const drawnCalls = [];
      const drawnBoxes = [];
      const isVerticalTpl = card.template_id === logic.S53_JA_VERTICAL_TEMPLATE;
      const origFillText = ctx.fillText.bind(ctx);
      ctx.fillText = function auditedFillText(text, x, y, maxW) {
        const str = String(text);
        drawnCalls.push(str);
        if (!isVerticalTpl || str.length > 1) {
          const fontMatch = /(\d+(?:\.\d+)?)px\b/.exec(ctx.font || "");
          const parsedFs = fontMatch ? parseFloat(fontMatch[1]) : NaN;
          if (!Number.isFinite(parsedFs) || parsedFs < 20) {
            fail(`[${card.id}] 字号过小审计失败: "${str}" ctx.font="${ctx.font}" (< 20px)`);
            fontSizeOk = false;
          }
          const metrics = ctx.measureText(str);
          const align = ctx.textAlign || "left";
          let left = x;
          if (align === "center") {
            left = x - metrics.width / 2;
          } else if (align === "right" || align === "end") {
            left = x - metrics.width;
          }
          const right = left + metrics.width;
          const ascent = metrics.actualBoundingBoxAscent || 0;
          const descent = metrics.actualBoundingBoxDescent || 0;
          const top = y - ascent;
          const bottom = y + descent;
          drawnBoxes.push({ text: str, left, top, right, bottom });
          if (left < 0 || top < 0 || right > w || bottom > h) {
            fail(`[${card.id}] 包围盒越界审计失败: "${str}" [${left.toFixed(1)}, ${top.toFixed(1)}, ${right.toFixed(1)}, ${bottom.toFixed(1)}] 超出画布 ${w}x${h}`);
            boundsOk = false;
          }
        }
        if (maxW !== undefined) return origFillText(text, x, y, maxW);
        return origFillText(text, x, y);
      };

      const pair = FONT_CONFIG[card.lang];
      const fontResolver = isBold => (isBold ? pair.bold.family : pair.regular.family);
      logic.renderCardContent(ctx, w, h, card, fontResolver);

      for (let i = 0; i < drawnBoxes.length; i++) {
        const a = drawnBoxes[i];
        for (let j = i + 1; j < drawnBoxes.length; j++) {
          const b = drawnBoxes[j];
          const overlapW = Math.min(a.right, b.right) - Math.max(a.left, b.left);
          const overlapH = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
          if (overlapW > 1 && overlapH > 1) {
            fail(`[${card.id}] 包围盒重叠审计失败: "${a.text}" 与 "${b.text}" 相交 ${overlapW.toFixed(1)}x${overlapH.toFixed(1)}px`);
            overlapOk = false;
          }
        }
      }

      const compactRendered = normNoSpace(drawnCalls.join(""));
      const digitsRendered = digitsOnly(drawnCalls.join(""));
      const exp = card.expected;

      const textFieldsToCheck = [
        ["lastName", exp.lastName],
        ["firstName", exp.firstName],
        ["company", exp.company],
        ["department", exp.department],
        ["email", exp.email],
        ["website", exp.website],
        ["address", exp.address]
      ];
      for (const [fname, fval] of textFieldsToCheck) {
        if (!fval) continue;
        const needle = normNoSpace(fval);
        if (!compactRendered.includes(needle)) {
          fail(`[${card.id}] 正向审计失败: expected.${fname}="${fval}" 未出现在实际绘制字符串中`);
          forwardOk = false;
        }
      }
      if (exp.title) {
        for (const tPart of exp.title.split("\n")) {
          if (tPart && !compactRendered.includes(normNoSpace(tPart))) {
            fail(`[${card.id}] 正向审计失败: expected.title 片段 "${tPart}" 未出现在实际绘制字符串中`);
            forwardOk = false;
          }
        }
      }
      for (const pField of ["phoneMain", "phoneDirect", "phoneMobile", "fax"]) {
        if (!exp[pField]) continue;
        const d = digitsOnly(exp[pField]);
        if (!digitsRendered.includes(d)) {
          fail(`[${card.id}] 正向审计失败: expected.${pField}="${exp[pField]}" 数字未出现在绘制文本中`);
          forwardOk = false;
        }
      }

      const r = card.render;
      const contactSet = new Set([
        r.mainLine, r.directLine, r.mobileLine, r.faxLine,
        r.emailLine, r.webLine, r.addrLine1, r.addrLine2, r.addrSingle
      ].filter(Boolean).map(normNoSpace));
      const decorativeSet = new Set((r.decorativeTexts || []).map(normNoSpace));
      const expectedParts = [
        exp.lastName, exp.firstName, exp.company, exp.department,
        ...(exp.title ? exp.title.split("\n") : [])
      ].filter(Boolean).map(normNoSpace);

      if (card.template_id !== logic.S53_JA_VERTICAL_TEMPLATE) {
        for (const rawStr of drawnCalls) {
          const ns = normNoSpace(rawStr);
          if (!ns || contactSet.has(ns) || decorativeSet.has(ns)) continue;
          const matchesExpected = expectedParts.some(p => ns.includes(p) || p.includes(ns));
          if (!matchesExpected) {
            fail(`[${card.id}] 反向审计失败: 实际绘制文本 "${rawStr}" 既不是装饰/联系行，也无法对应期望字段`);
            reverseOk = false;
          }
        }
      } else {
        const horizSkip = new Set([...contactSet, ...decorativeSet]);
        const vertChars = [];
        for (const rawStr of drawnCalls) {
          const ns = normNoSpace(rawStr);
          if (!ns || horizSkip.has(ns)) continue;
          vertChars.push(ns);
        }
        const vertJoined = vertChars.join("");
        for (const p of expectedParts) {
          if (!vertJoined.includes(p)) {
            fail(`[${card.id}] 竖排反向审计失败: 竖排绘制文本未包含期望 "${p}"`);
            reverseOk = false;
          }
        }
      }

      if (card.features.includes("company_hero") && !(r.coFontSize > r.nameFontSize)) {
        fail(`[${card.id}] company_hero 字体大小异常: co=${r.coFontSize} <= name=${r.nameFontSize}`);
        heroOk = false;
      }
    }

    if (forwardOk) ok("正向渲染审计通过（全部 600 张卡非空期望字段 100% 在 fillText 中出现）");
    if (reverseOk) ok("反向渲染审计通过（姓名/公司/部门/职位绘制文本均对应期望或明确装饰行）");
    if (heroOk) ok("company_hero 字号约束校验通过 (coFontSize > nameFontSize)");
    if (boundsOk) ok("包围盒画布越界审计通过（全部非竖排及竖排横排行均在画布范围内）");
    if (overlapOk) ok("包围盒重叠审计通过（同一张卡内任意两段文本无相交）");
    if (fontSizeOk) ok("最小字号审计通过（全部非竖排及竖排横排行字号均 >= 20px）");
  }

  // 4. 新库内 (姓名, 公司) 全局唯一 + 跨库（回归集 200 & 旧库 s53 600 & 旧库 s53g 600 & 旧库 s53h 600 & 旧库 s53i 600）归一化零重复
  const s53jPairSet = new Set();
  let pairUniqueOk = true;
  for (const card of memCards) {
    const exp = card.expected;
    const keys = normalizeNameCompanyKey(exp.lastName, exp.firstName, exp.company);
    if (s53jPairSet.has(keys.k1) || s53jPairSet.has(keys.k2)) {
      fail(`[${card.id}] 新库内 (姓名, 公司) 重复: ${keys.k1}`);
      pairUniqueOk = false;
    }
    s53jPairSet.add(keys.k1);
    s53jPairSet.add(keys.k2);
  }
  if (pairUniqueOk) ok("600 张新库内部 (姓名, 公司) 100% 不重复");

  function loadOldGt(relPath, label) {
    const p = path.resolve(__dirname, relPath);
    if (!fs.existsSync(p)) {
      fail(`旧 ${label} ground_truth.json 不存在（禁止跳过）: ${p}`);
      return null;
    }
    try {
      const parsed = JSON.parse(fs.readFileSync(p, "utf-8"));
      if (!Array.isArray(parsed) || parsed.length !== 600) {
        fail(`旧 ${label} ground_truth.json 条数异常（应为 600）: ${Array.isArray(parsed) ? parsed.length : "非数组"}`);
        return null;
      }
      return parsed;
    } catch (err) {
      fail(`读取旧 ${label} ground_truth.json 失败: ${err.message}`);
      return null;
    }
  }

  const oldS53Gt = loadOldGt("output/s53/ground_truth.json", "s53");
  const oldS53gGt = loadOldGt("output/s53g/ground_truth.json", "s53g");
  const oldS53hGt = loadOldGt("output/s53h/ground_truth.json", "s53h");
  const oldS53iGt = loadOldGt("output/s53i/ground_truth.json", "s53i");

  const reg200 = legacyEngine.ALL_200_CASES;
  if (!Array.isArray(reg200) || reg200.length !== 200) {
    fail(`回归集 ALL_200_CASES 条数异常: ${Array.isArray(reg200) ? reg200.length : "非数组"}`);
  }

  if (oldS53Gt && oldS53gGt && oldS53hGt && oldS53iGt) {
    const oldNames = new Set();
    const oldCompanies = new Set();
    const oldTitles = new Set();
    const oldDepts = new Set();
    const oldAddrs = new Set();
    const oldPairs = new Set();

    const indexOldEntries = list => {
      for (const item of list) {
        const e = item.expected || {};
        const n1 = normLower(`${e.lastName || ""}${e.firstName || ""}`);
        const n2 = normLower(`${e.firstName || ""}${e.lastName || ""}`);
        if (n1) oldNames.add(n1);
        if (n2) oldNames.add(n2);

        const co = normLower(e.company);
        if (co) oldCompanies.add(co);

        if (e.title) {
          oldTitles.add(normLower(e.title));
          for (const tp of e.title.split("\n")) {
            const ntp = normLower(tp);
            if (ntp) oldTitles.add(ntp);
          }
        }

        const dept = normLower(e.department);
        if (dept) oldDepts.add(dept);

        const addr = normLower(e.address);
        if (addr) oldAddrs.add(addr);

        const keys = normalizeNameCompanyKey(e.lastName, e.firstName, e.company);
        oldPairs.add(keys.k1);
        oldPairs.add(keys.k2);
      }
    };

    indexOldEntries(reg200);
    indexOldEntries(oldS53Gt);
    indexOldEntries(oldS53gGt);
    indexOldEntries(oldS53hGt);
    indexOldEntries(oldS53iGt);

    let crossCollisions = 0;
    for (const card of memCards) {
      const e = card.expected;
      const keys = normalizeNameCompanyKey(e.lastName, e.firstName, e.company);
      if (oldPairs.has(keys.k1) || oldPairs.has(keys.k2)) {
        fail(`[${card.id}] 跨库 (姓名, 公司) 碰撞: ${keys.k1}`);
        crossCollisions++;
      }
      const cn1 = normLower(`${e.lastName || ""}${e.firstName || ""}`);
      const cn2 = normLower(`${e.firstName || ""}${e.lastName || ""}`);
      if ((cn1 && oldNames.has(cn1)) || (cn2 && oldNames.has(cn2))) {
        fail(`[${card.id}] 跨库姓名归一化重复: "${e.lastName} ${e.firstName}"`);
        crossCollisions++;
      }
      const cCo = normLower(e.company);
      if (cCo && oldCompanies.has(cCo)) {
        fail(`[${card.id}] 跨库公司归一化重复: "${e.company}"`);
        crossCollisions++;
      }
      if (e.department) {
        const cDept = normLower(e.department);
        if (oldDepts.has(cDept)) {
          fail(`[${card.id}] 跨库部门归一化重复: "${e.department}"`);
          crossCollisions++;
        }
      }
      if (e.title) {
        const cTitleFull = normLower(e.title);
        if (oldTitles.has(cTitleFull)) {
          fail(`[${card.id}] 跨库职位归一化重复: "${e.title}"`);
          crossCollisions++;
        }
        for (const tp of e.title.split("\n")) {
          const ntp = normLower(tp);
          if (ntp && oldTitles.has(ntp)) {
            fail(`[${card.id}] 跨库职位行归一化重复: "${tp}"`);
            crossCollisions++;
          }
        }
      }
      if (e.address) {
        const cAddr = normLower(e.address);
        if (oldAddrs.has(cAddr)) {
          fail(`[${card.id}] 跨库地址归一化重复: "${e.address}"`);
          crossCollisions++;
        }
      }
      if (card.render.addrLine1 && oldAddrs.has(normLower(card.render.addrLine1))) {
        fail(`[${card.id}] 跨库地址首行归一化重复: "${card.render.addrLine1}"`);
        crossCollisions++;
      }
    }

    if (crossCollisions === 0) {
      ok("跨库（回归集 200 + 旧库 s53 + s53g + s53h + s53i 共 2400）姓名/公司/职位/部门/地址归一化零重复 (碰撞数=0)");
    }
  }

  // 5. 新池词条与旧池词条零交集检查（P53m 十词白名单仅在 en.titleHeads 中豁免）
  const P53M_TEN_ALLOWLIST = new Set([
    "facilitator", "estimator", "inspector", "curator", "registrar",
    "archivist", "trainer", "dispatcher", "surveyor", "trainee"
  ]);
  const newPoolTokens = collectS53VocabTokens(logic.S53_VOCAB);
  const checkPoolTokens = collectS53VocabTokens(logic.S53_VOCAB, {
    exemptEnTitleHeads: P53M_TEN_ALLOWLIST
  });
  const oldPoolTokens = new Set([
    ...collectS53VocabTokens(oldLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldGLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldHLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldILogic.S53_VOCAB),
    ...collectLegacyEngineVocabTokens(legacyEngine.VOCAB),
    ...collectLegacyFileTokens(path.resolve(__dirname, "legacy_cases.json"))
  ]);
  const enTitleHeadTokens = new Set(
    unwrapBucket(logic.S53_VOCAB?.en?.titleHeads).map(normLower).filter(Boolean)
  );
  const exemptedTokens = new Set();
  for (const tok of enTitleHeadTokens) {
    if (P53M_TEN_ALLOWLIST.has(tok) && oldPoolTokens.has(tok)) {
      exemptedTokens.add(tok);
    }
  }
  let poolOverlapCount = 0;
  for (const tok of checkPoolTokens) {
    if (oldPoolTokens.has(tok)) {
      poolOverlapCount++;
    }
  }
  console.log(`[INFO] 豁免词条数=${exemptedTokens.size}`);
  console.log(`[INFO] 新池词条数=${newPoolTokens.size}, 旧池词条数=${oldPoolTokens.size}, 交集数=${poolOverlapCount}`);
  if (poolOverlapCount > 0) {
    const fieldCounts = countVocabPoolOverlapByField(logic.S53_VOCAB, oldPoolTokens, P53M_TEN_ALLOWLIST);
    fail(`新旧词池存在交集 (交集词条数=${poolOverlapCount}, 每字段条数: ${fieldCounts.join(", ") || "0"})`);
  } else {
    ok("新池词条与旧池词条（s53 S53_VOCAB + s53g S53_VOCAB + s53h S53_VOCAB + s53i S53_VOCAB + synthesizer_logic.VOCAB + legacy_cases.json，豁免 en.titleHeads 十词白名单后）零交集 (交集数=0)");
  }

  // 6. 特征下限、模板覆盖、邮箱 ASCII、电话前缀、扰动参数范围
  const summary = logic.computeSplitSummary(memCards);
  let featCountOk = true;
  for (const lang of logic.S53_LANGS) {
    const applicable = logic.S53_APPLICABLE_FEATURES[lang];
    for (const f of applicable) {
      const st = summary.byLangFeature[lang]?.[f] || { j: 0, total: 0 };
      if (st.j < 14 || st.total < 14) {
        fail(`特征计数不足 (${lang}/${f}): j=${st.j}, total=${st.total} (< 14)`);
        featCountOk = false;
      }
    }
  }
  for (const card of memCards) {
    if (card.features.length < 1 || card.features.length > 3) {
      fail(`[${card.id}] 特征数超出 1-3: ${card.features.length}`);
      featCountOk = false;
    }
  }
  if (featCountOk) ok("特征计数下限校验通过 (每卡 1-3 个，每语言适用特征 >= 14)");

  // 模板 × 语言覆盖校验（T7 在全部语言出现，T8 在 ja 出现）
  let tplCoverOk = true;
  for (const lang of logic.S53_LANGS) {
    const expectedTpls = [...logic.S53_SEEN_TEMPLATES_COMMON, logic.S53_UNSEEN_TEMPLATE];
    if (lang === "ja") expectedTpls.push(logic.S53_JA_VERTICAL_TEMPLATE);

    for (const tpl of expectedTpls) {
      const cnt = memCards.filter(c => c.lang === lang && c.template_id === tpl).length;
      if (cnt === 0) {
        fail(`模板覆盖缺失: ${lang} / ${tpl} 计数为 0`);
        tplCoverOk = false;
      }
    }
  }
  if (tplCoverOk) ok("模板 × 语言覆盖校验通过（含 S53_T7_UNSEEN_CORNER 全语言覆盖）");

  // 邮箱、电话前缀、扰动参数
  const asciiEmailRegex = /^[a-zA-Z0-9]+([._-][a-zA-Z0-9]+)*@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
  let contactFormatOk = true;
  let distortOk = true;
  let cleanCount = 0;

  for (const card of memCards) {
    const e = card.expected;
    if (!e.email || !asciiEmailRegex.test(e.email) || /[^\x00-\x7F]/.test(e.email)) {
      fail(`[${card.id}] 邮箱非纯 ASCII 或格式非法: "${e.email}"`);
      contactFormatOk = false;
    }
    const allowedPres = logic.S53_ALLOWED_PHONE_PREFIXES[card.lang];
    for (const pf of ["phoneMain", "phoneDirect", "phoneMobile", "fax"]) {
      const val = e[pf];
      if (!val) continue;
      if (!allowedPres.some(pre => val.startsWith(pre))) {
        fail(`[${card.id}] ${pf}="${val}" 不符合 ${card.lang} 允许前缀表`);
        contactFormatOk = false;
      }
    }

    const d = card.distortion;
    if (d.type === "clean") {
      cleanCount++;
    } else if (d.type === "photo") {
      const absRot = Math.abs(d.rotation_deg);
      if (absRot < 1.5 || absRot > 4.0) {
        fail(`[${card.id}] rotation_deg 超出 ±1.5-4°: ${d.rotation_deg}`);
        distortOk = false;
      }
      if (d.blur_px < 0.6 || d.blur_px > 1.4) {
        fail(`[${card.id}] blur_px 超出 0.6-1.4: ${d.blur_px}`);
        distortOk = false;
      }
      if (d.jpeg_quality < 0.8 || d.jpeg_quality > 0.9) {
        fail(`[${card.id}] jpeg_quality 超出 0.8-0.9: ${d.jpeg_quality}`);
        distortOk = false;
      }
      for (const [dx, dy] of Object.values(d.perspective_pct)) {
        if (Math.abs(dx) > 0.02 || Math.abs(dy) > 0.02) {
          fail(`[${card.id}] 透视偏移超过 2%: (${dx}, ${dy})`);
          distortOk = false;
        }
      }
    } else {
      fail(`[${card.id}] 未知 distortion.type: ${d.type}`);
      distortOk = false;
    }
  }
  if (contactFormatOk) ok("全量邮箱纯 ASCII 与电话前缀校验通过");
  if (distortOk) ok(`扰动参数范围校验通过 (clean=${cleanCount}/${memCards.length}, 约 ${((cleanCount / memCards.length) * 100).toFixed(1)}%)`);

  // 6b & 6c. en 职位三类修饰词占比校验 + 中心词覆盖与统计校验
  const enModCounts = { func: 0, level: 0, none: 0 };
  let enTitleLineTotal = 0;
  let enModMetaOk = true;
  let enHeadMetaOk = true;

  const enVocab = logic.S53_VOCAB && logic.S53_VOCAB.en;
  const headsNew = Array.isArray(enVocab && enVocab.headsNew) ? enVocab.headsNew : [];
  const headsOld = Array.isArray(enVocab && enVocab.headsOld) ? enVocab.headsOld : [];
  const allEnHeads = Array.isArray(enVocab && enVocab.titleHeads) ? enVocab.titleHeads : [];
  const noneBlockedSet = new Set(
    (Array.isArray(enVocab && enVocab.noneBlockedHeads) ? enVocab.noneBlockedHeads : [])
      .map(h => String(h).toLowerCase())
  );

  if (headsNew.length !== 56) {
    fail(`en.headsNew 长度应为 56，实际为 ${headsNew.length}`);
    enHeadMetaOk = false;
  }
  if (headsOld.length < 12) {
    fail(`en.headsOld 长度应不少于 12，实际为 ${headsOld.length}`);
    enHeadMetaOk = false;
  }

  const headsNewSet = new Set(headsNew);
  const headsOldSet = new Set(headsOld);
  const headLineCounts = new Map();
  for (const h of allEnHeads) headLineCounts.set(h, 0);
  let headsNewLineCount = 0;
  let headsOldLineCount = 0;

  for (const card of memCards) {
    if (card.lang !== "en") continue;
    const classes = card._meta && card._meta.titleModClass;
    const heads = card._meta && card._meta.titleHeads;
    if (!Array.isArray(classes) || classes.length !== card.render.titles.length) {
      fail(`[${card.id}] _meta.titleModClass 缺失或与职位行数不匹配`);
      enModMetaOk = false;
      continue;
    }
    if (!Array.isArray(heads) || heads.length !== card.render.titles.length) {
      fail(`[${card.id}] _meta.titleHeads 缺失或与职位行数不匹配`);
      enHeadMetaOk = false;
      continue;
    }
    for (let idx = 0; idx < classes.length; idx++) {
      const cls = classes[idx];
      const hd = heads[idx];
      if (cls !== "func" && cls !== "level" && cls !== "none") {
        fail(`[${card.id}] 未知 en titleModClass: ${cls}`);
        enModMetaOk = false;
        continue;
      }
      if (cls === "none" && noneBlockedSet.has(String(hd).toLowerCase())) {
        fail(`[${card.id}] 被拦截的中心词出现了 none 类裸标题`);
        enHeadMetaOk = false;
      }
      enModCounts[cls]++;
      enTitleLineTotal++;
      headLineCounts.set(hd, (headLineCounts.get(hd) || 0) + 1);
      if (headsNewSet.has(hd)) {
        headsNewLineCount++;
      } else if (headsOldSet.has(hd)) {
        headsOldLineCount++;
      } else {
        fail(`[${card.id}] _meta.titleHeads 包含未知中心词`);
        enHeadMetaOk = false;
      }
    }
  }
  if (enTitleLineTotal === 0) {
    fail("en 职位总行数为 0，无法校验三类修饰词占比与中心词覆盖");
  } else {
    const pctFunc = (enModCounts.func / enTitleLineTotal) * 100;
    const pctLevel = (enModCounts.level / enTitleLineTotal) * 100;
    const pctNone = (enModCounts.none / enTitleLineTotal) * 100;
    console.log(
      `[INFO] en 职位修饰词分布 (总行数=${enTitleLineTotal}): func=${enModCounts.func} (${pctFunc.toFixed(1)}%), level=${enModCounts.level} (${pctLevel.toFixed(1)}%), none=${enModCounts.none} (${pctNone.toFixed(1)}%)`
    );
    if (
      !enModMetaOk ||
      pctFunc > 40 || pctFunc < 26 ||
      pctLevel > 40 || pctLevel < 26 ||
      pctNone > 40 || pctNone < 26
    ) {
      fail(
        `en 职位三类修饰词占比超出 26%-40% 范围: func=${pctFunc.toFixed(1)}%, level=${pctLevel.toFixed(1)}%, none=${pctNone.toFixed(1)}%`
      );
    } else {
      ok(
        `en 职位三类修饰词占比校验通过 (func=${pctFunc.toFixed(1)}%, level=${pctLevel.toFixed(1)}%, none=${pctNone.toFixed(1)}%, 总行数=${enTitleLineTotal})`
      );
    }

    const calcMinMed = arr => {
      if (arr.length === 0) return { min: 0, med: 0 };
      const s = arr.slice().sort((a, b) => a - b);
      const mid = Math.floor(s.length / 2);
      const med = s.length % 2 === 1 ? s[mid] : (s[mid - 1] + s[mid]) / 2;
      return { min: s[0], med };
    };
    const newCounts = headsNew.map(h => headLineCounts.get(h) || 0);
    const oldCounts = headsOld.map(h => headLineCounts.get(h) || 0);
    const allCounts = allEnHeads.map(h => headLineCounts.get(h) || 0);
    const missingNewCount = newCounts.filter(c => c < 1).length;
    const statNew = calcMinMed(newCounts);
    const statOld = calcMinMed(oldCounts);
    const statAll = calcMinMed(allCounts);
    const pctNew = (headsNewLineCount / enTitleLineTotal) * 100;
    const pctOld = (headsOldLineCount / enTitleLineTotal) * 100;

    console.log(
      `[INFO] en 中心词覆盖 (headsNew=${headsNew.length}, headsOld=${headsOld.length}, 总行数=${enTitleLineTotal}): ` +
      `headsNew次数 min=${statNew.min}/med=${statNew.med}, headsOld次数 min=${statOld.min}/med=${statOld.med}, ` +
      `全体次数 min=${statAll.min}/med=${statAll.med}; ` +
      `headsNew行占比=${pctNew.toFixed(1)}% (${headsNewLineCount}), headsOld行占比=${pctOld.toFixed(1)}% (${headsOldLineCount})`
    );
    if (!enHeadMetaOk || missingNewCount > 0) {
      fail(`en headsNew 中心词覆盖失败: 缺失词数=${missingNewCount}/${headsNew.length}`);
    } else {
      ok(`en headsNew 全部 56 词覆盖校验通过 (min=${statNew.min}, med=${statNew.med}, headsNew行占比=${pctNew.toFixed(1)}%, headsOld行占比=${pctOld.toFixed(1)}%)`);
    }
  }

  // 7. 汇总打印
  console.log("\n--- 1) 语言 × 集合 计数 ---");
  console.table(summary.byLangSet);

  console.log("\n--- 2) 语言 × 模板 计数 ---");
  console.table(summary.byLangTemplate);

  console.log("\n--- 3) 语言 × 特征 计数 (j / total) ---");
  for (const lang of logic.S53_LANGS) {
    console.log(`[${lang}]`);
    console.table(summary.byLangFeature[lang]);
  }

  if (failCount > 0) {
    console.error(`\n[FAILED] 共发现 ${failCount} 项错误`);
    process.exit(1);
  }
  console.log("\n[ALL PASS] P53j 合成库全量校验通过！");
  process.exit(0);
}

main();
