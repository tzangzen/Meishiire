#!/usr/bin/env node
// P53n 合成名片离线全量校验脚本（依赖 @napi-rs/canvas 做 fillText 审计）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53n.js tools/eval/output/s53n

const fs = require("fs");
const path = require("path");
const vm = require("vm");
const { createCanvas, GlobalFonts } = require(process.env.P53_CANVAS || "@napi-rs/canvas");
const logic = require("./synth53n_logic.js");
const oldLogic = require("./synth53_logic.js");
const oldGLogic = require("./synth53g_logic.js");
const oldHLogic = require("./synth53h_logic.js");
const oldILogic = require("./synth53i_logic.js");
const oldJLogic = require("./synth53j_logic.js");
const oldKLogic = require("./synth53k_logic.js");
const oldLLogic = require("./synth53l_logic.js");
const oldMLogic = require("./synth53m_logic.js");
const legacyEngine = require("./synthesizer_logic.js");

const FONT_DIR = process.env.P53_FONT_DIR || "/mnt/c/Windows/Fonts";
const FONT_CONFIG = {
  ja: {
    regular: { file: "meiryo.ttc", family: "S53N_VAL_JA_REG" },
    bold: { file: "meiryob.ttc", family: "S53N_VAL_JA_BOLD" }
  },
  "zh-CN": {
    regular: { file: "msyh.ttc", family: "S53N_VAL_ZHCN_REG" },
    bold: { file: "msyhbd.ttc", family: "S53N_VAL_ZHCN_BOLD" }
  },
  "zh-TW": {
    regular: { file: "msjh.ttc", family: "S53N_VAL_ZHTW_REG" },
    bold: { file: "msjhbd.ttc", family: "S53N_VAL_ZHTW_BOLD" }
  },
  en: {
    regular: { file: "arial.ttf", family: "S53N_VAL_EN_REG" },
    bold: { file: "arialbd.ttf", family: "S53N_VAL_EN_BOLD" }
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

const P61_HEADS_ALL = [
  "Officer", "Director", "Manager", "Engineer", "Architect", "President", "Consultant", "Analyst", "Specialist", "Counsel",
  "Lead", "Advisor", "Partner", "Associate", "Executive", "Coordinator", "Supervisor", "Representative", "Developer", "Designer",
  "Scientist", "Researcher", "Accountant", "Administrator", "Controller", "Strategist", "Planner", "Producer", "Editor", "Attorney",
  "Auditor", "Recruiter", "Technician", "Programmer", "Secretary", "Assistant", "Chairman", "Chairwoman", "Chairperson", "Principal",
  "Owner", "Founder", "Co-Founder", "Instructor", "Professor", "Lecturer", "Physician", "Treasurer", "Superintendent", "Liaison",
  "Practitioner", "Facilitator", "Estimator", "Inspector", "Investigator", "Curator", "Mediator", "Moderator", "Translator", "Evaluator",
  "Examiner", "Educator", "Negotiator", "Mentor", "Registrar", "Archivist", "Economist", "Therapist", "Pharmacist", "Psychologist",
  "Receptionist", "Journalist", "Technologist", "Publicist", "Chemist", "Biologist", "Geologist", "Trainer", "Buyer", "Dispatcher",
  "Reporter", "Writer", "Organizer", "Scheduler", "Surveyor", "Appraiser", "Underwriter", "Adjuster", "Photographer", "Teacher",
  "Lawyer", "Merchandiser", "Copywriter", "Statistician", "Clinician", "Librarian", "Electrician", "Attendant", "Agent", "Intern",
  "Clerk", "Trainee", "Notary", "Actuary", "Detective", "Nurse", "Foreman"
];
const P61_HEADS_ALL_ALLOWLIST = new Set(P61_HEADS_ALL.map(normLower));
const P61_HEADS_HIGH_SET = new Set([
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
]);
const P61_DICT_LEADS = ["Centre", "Laboratory", "R&D", "HR", "IT", "Administration"];
const P61_DICT_LEADS_SET = new Set(P61_DICT_LEADS.map(normLower));
const P61_RANK_LEADS = [
  "Senior", "Lead", "Associate", "Assistant", "Managing", "Executive",
  "Deputy", "Junior", "Staff", "Interim", "Acting", "Visiting"
];
const P61_RANK_LEADS_SET = new Set(P61_RANK_LEADS.map(normLower));
const P61_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman",
  "founder", "co-founder", "owner", "chairman", "chairwoman", "chairperson"
]);
const P61_EN_DEPT_MID_RANKS_SET = new Set(["Staff", "Lead", "Assistant", "Associate", "Deputy", "Junior"]);
const P61_DEPT_SUFFIXES = {
  en: ["2", "3", "4", "A", "B", "C"],
  "zh-CN": ["1", "2", "3", "A", "B", "I"],
  "zh-TW": ["1", "2", "3", "A", "B", "I"]
};
const P61_DEPT_SUFFIXES_ALLOWLIST = {
  en: new Set(P61_DEPT_SUFFIXES.en.map(normLower)),
  "zh-CN": new Set(P61_DEPT_SUFFIXES["zh-CN"].map(normLower)),
  "zh-TW": new Set(P61_DEPT_SUFFIXES["zh-TW"].map(normLower))
};
const P61_EXEMPT_TITLE_CLASSES = new Set(["plain", "rank", "dict"]);
const P61_ALL_TITLE_CLASSES = ["plain", "rank", "rankFunc", "func", "level", "lone", "dict"];
const P61_ALL_SEP_KINDS = ["space", "ideographic", "pipe", "slash", "dot", "fullwidthSlash"];
const P61_VISIBLE_SEP_KINDS = new Set(["pipe", "slash", "dot", "fullwidthSlash"]);

function getFieldAllowlist(lang, field, exemptP58Fixed) {
  if (!exemptP58Fixed) return null;
  if (lang === "en") {
    if (field === "titleHeads") return P61_HEADS_ALL_ALLOWLIST;
    if (field === "titleModClasses.rank" || field === "titleModifiers") return P61_RANK_LEADS_SET;
    if (field === "titleModClasses.dict") return P61_DICT_LEADS_SET;
  }
  if (field === "deptSuffixes" && P61_DEPT_SUFFIXES_ALLOWLIST[lang]) {
    return P61_DEPT_SUFFIXES_ALLOWLIST[lang];
  }
  return null;
}

function collectS53VocabTokens(vocab, opts) {
  const exemptP58Fixed = Boolean(opts && opts.exemptP58Fixed);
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
      const skipSet = getFieldAllowlist(lang, field, exemptP58Fixed);
      for (const s of unwrapBucket(v[field])) add(s, skipSet);
    }
    if (v.titleModClasses && typeof v.titleModClasses === "object") {
      for (const [cls, clsArr] of Object.entries(v.titleModClasses)) {
        const skipSet = getFieldAllowlist(lang, `titleModClasses.${cls}`, exemptP58Fixed);
        for (const s of unwrapBucket(clsArr)) add(s, skipSet);
      }
    }
    if (v.deptSuffixes !== undefined) {
      const skipSet = getFieldAllowlist(lang, "deptSuffixes", exemptP58Fixed);
      for (const s of unwrapBucket(v.deptSuffixes)) add(s, skipSet);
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

function countVocabPoolOverlapByField(vocab, oldPoolTokens, exemptP58Fixed) {
  const counts = [];
  for (const [lang, v] of Object.entries(vocab || {})) {
    const checkField = (field, list, extractFn) => {
      const skipSet = getFieldAllowlist(lang, field, exemptP58Fixed);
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
    if (v.titleModClasses && typeof v.titleModClasses === "object") {
      for (const [cls, clsArr] of Object.entries(v.titleModClasses)) {
        checkField(`titleModClasses.${cls}`, clsArr, s => [s]);
      }
    }
    if (v.deptSuffixes !== undefined) {
      checkField("deptSuffixes", v.deptSuffixes, s => [s]);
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

function exactArrayMatch(arr, expected) {
  return Array.isArray(arr) &&
    arr.length === expected.length &&
    arr.every((w, i) => w === expected[i]);
}

function main() {
  const targetArg = process.argv[2];
  if (!targetArg) {
    console.error("用法: P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53n.js <输出目录>");
    process.exit(1);
  }
  const outDir = path.resolve(process.cwd(), targetArg);
  if (!fs.existsSync(outDir) || !fs.statSync(outDir).isDirectory()) {
    console.error(`[FAIL] 输出目录不存在: ${outDir}`);
    process.exit(1);
  }

  console.log(`=== P53n 合成库校验: ${outDir} ===`);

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
    const expId = "s53n_" + String(i + 1).padStart(4, "0");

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
    if (g.set !== "n") {
      fail(`[${g.id}] set 应为 n，实际为 ${g.set}`);
      correspondenceOk = false;
    }
    if (g.origin !== "s53n") {
      fail(`[${g.id}] origin 应为 s53n，实际为 ${g.origin}`);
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

  if (correspondenceOk) ok("ID 连续唯一且 ground_truth / manifest 一一对应 (origin=s53n, set=n)");
  if (jpgOk) ok("全部 600 张 .jpg 文件存在且非空");

  if (setCounts.n !== 600 || Object.keys(setCounts).length !== 1) {
    fail(`集合分布异常: ${JSON.stringify(setCounts)} (应全部为 n=600)`);
  } else {
    ok("集合数量校验通过: n=600");
  }

  for (const lang of logic.S53_LANGS) {
    const ls = langSetCounts[lang] || {};
    if (langCounts[lang] !== 150 || ls.n !== 150) {
      fail(`语言 ${lang} 分布异常: total=${langCounts[lang]}, n=${ls.n}`);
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

  const logicCode = fs.readFileSync(path.resolve(__dirname, "synth53n_logic.js"), "utf-8");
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
  const zhNameTitleSameLineCards = { "zh-CN": 0, "zh-TW": 0 };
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

      if (card.lang === "zh-CN" || card.lang === "zh-TW") {
        const targetTitles = (exp.title ? exp.title.split("\n") : [])
          .filter(t => /(?:站长|站長|队长|隊長|领队|領隊)$/.test(t))
          .map(normNoSpace);
        if (targetTitles.length > 0) {
          const nameNs = normNoSpace(r.name);
          const sameCall = drawnCalls.some(dc => {
            const dNs = normNoSpace(dc);
            return nameNs && dNs.includes(nameNs) && targetTitles.some(tt => dNs.includes(tt));
          });
          const nameBox = drawnBoxes.find(b => normNoSpace(b.text) === nameNs);
          const sameBaselineBox = Boolean(nameBox) && drawnBoxes.some(b => {
            const bNs = normNoSpace(b.text);
            if (b === nameBox || !targetTitles.some(tt => bNs.includes(tt))) return false;
            return Math.min(nameBox.bottom, b.bottom) - Math.max(nameBox.top, b.top) > 1;
          });
          if (sameCall || sameBaselineBox) {
            zhNameTitleSameLineCards[card.lang]++;
          }
        }
      }
    }

    if (forwardOk) ok("正向渲染审计通过（全部 600 张卡非空期望字段 100% 在 fillText 中出现）");
    if (reverseOk) ok("反向渲染审计通过（姓名/公司/部门/职位绘制文本均对应期望或明确装饰行）");
    if (heroOk) ok("company_hero 字号约束校验通过 (coFontSize > nameFontSize)");
    if (boundsOk) ok("包围盒画布越界审计通过（全部非竖排及竖排横排行均在画布范围内）");
    if (overlapOk) ok("包围盒重叠审计通过（同一张卡内任意两段文本无相交）");
    if (fontSizeOk) ok("最小字号审计通过（全部非竖排及竖排横排行字号均 >= 20px）");
  }

  // 4. 新库内 (姓名, 公司) 全局唯一 + 跨库（回归集 200 & 旧库 s53..s53m 共 4800）归一化零重复
  const s53nPairSet = new Set();
  let pairUniqueOk = true;
  for (const card of memCards) {
    const exp = card.expected;
    const keys = normalizeNameCompanyKey(exp.lastName, exp.firstName, exp.company);
    if (s53nPairSet.has(keys.k1) || s53nPairSet.has(keys.k2)) {
      fail(`[${card.id}] 新库内 (姓名, 公司) 重复: ${keys.k1}`);
      pairUniqueOk = false;
    }
    s53nPairSet.add(keys.k1);
    s53nPairSet.add(keys.k2);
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
  const oldS53jGt = loadOldGt("output/s53j/ground_truth.json", "s53j");
  const oldS53kGt = loadOldGt("output/s53k/ground_truth.json", "s53k");
  const oldS53lGt = loadOldGt("output/s53l/ground_truth.json", "s53l");
  const oldS53mGt = loadOldGt("output/s53m/ground_truth.json", "s53m");

  const reg200 = legacyEngine.ALL_200_CASES;
  if (!Array.isArray(reg200) || reg200.length !== 200) {
    fail(`回归集 ALL_200_CASES 条数异常: ${Array.isArray(reg200) ? reg200.length : "非数组"}`);
  }

  if (oldS53Gt && oldS53gGt && oldS53hGt && oldS53iGt && oldS53jGt && oldS53kGt && oldS53lGt && oldS53mGt) {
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
    indexOldEntries(oldS53jGt);
    indexOldEntries(oldS53kGt);
    indexOldEntries(oldS53lGt);
    indexOldEntries(oldS53mGt);

    let crossCollisions = 0;
    let exemptTitleLines = 0;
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
        const titleLines = e.title.split("\n");
        const titleClasses = (card._meta && card._meta.titleModClass) || [];
        const allLinesExempt =
          card.lang === "en" &&
          titleLines.length > 0 &&
          titleLines.every((_, idx) => P61_EXEMPT_TITLE_CLASSES.has(titleClasses[idx]));

        const cTitleFull = normLower(e.title);
        if (!allLinesExempt && oldTitles.has(cTitleFull)) {
          fail(`[${card.id}] 跨库职位归一化重复: "${e.title}"`);
          crossCollisions++;
        }
        for (let idx = 0; idx < titleLines.length; idx++) {
          const tp = titleLines[idx];
          const ntp = normLower(tp);
          if (!ntp) continue;
          const isExemptLine = card.lang === "en" && P61_EXEMPT_TITLE_CLASSES.has(titleClasses[idx]);
          if (oldTitles.has(ntp)) {
            if (isExemptLine) {
              exemptTitleLines++;
            } else {
              fail(`[${card.id}] 跨库职位行归一化重复: "${tp}"`);
              crossCollisions++;
            }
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

    console.log(`[INFO] 职位整串豁免行数=${exemptTitleLines}`);
    if (crossCollisions === 0) {
      ok("跨库（旧库 s53..s53m 共 4800 + 回归集 200，合计 5000）姓名/公司/职位(豁免plain/rank/dict)/部门/地址归一化零重复 (碰撞数=0)");
    }
  }

  // 5. 新池词条与旧池词条零交集检查（按第一节四类固定词表豁免）
  const newPoolTokens = collectS53VocabTokens(logic.S53_VOCAB);
  const checkPoolTokens = collectS53VocabTokens(logic.S53_VOCAB, { exemptP58Fixed: true });
  const oldPoolTokens = new Set([
    ...collectS53VocabTokens(oldLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldGLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldHLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldILogic.S53_VOCAB),
    ...collectS53VocabTokens(oldJLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldKLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldLLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldMLogic.S53_VOCAB),
    ...collectLegacyEngineVocabTokens(legacyEngine.VOCAB),
    ...collectLegacyFileTokens(path.resolve(__dirname, "legacy_cases.json"))
  ]);

  const exemptedTokens = new Set();
  for (const tok of unwrapBucket(logic.S53_VOCAB?.en?.titleHeads).map(normLower).filter(Boolean)) {
    if (P61_HEADS_ALL_ALLOWLIST.has(tok) && oldPoolTokens.has(tok)) exemptedTokens.add(tok);
  }
  for (const tok of unwrapBucket(logic.S53_VOCAB?.en?.titleModClasses?.rank).map(normLower).filter(Boolean)) {
    if (P61_RANK_LEADS_SET.has(tok) && oldPoolTokens.has(tok)) exemptedTokens.add(tok);
  }
  for (const tok of unwrapBucket(logic.S53_VOCAB?.en?.titleModClasses?.dict).map(normLower).filter(Boolean)) {
    if (P61_DICT_LEADS_SET.has(tok) && oldPoolTokens.has(tok)) exemptedTokens.add(tok);
  }
  for (const sLang of ["en", "zh-CN", "zh-TW"]) {
    for (const tok of unwrapBucket(logic.S53_VOCAB?.[sLang]?.deptSuffixes).map(normLower).filter(Boolean)) {
      if (P61_DEPT_SUFFIXES_ALLOWLIST[sLang].has(tok) && oldPoolTokens.has(tok)) exemptedTokens.add(tok);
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
    const fieldCounts = countVocabPoolOverlapByField(logic.S53_VOCAB, oldPoolTokens, true);
    fail(`新旧词池存在交集 (交集词条数=${poolOverlapCount}, 每字段条数: ${fieldCounts.join(", ") || "0"})`);
  } else {
    ok("新池词条与旧池词条（s53..s53m S53_VOCAB + synthesizer_logic.VOCAB + legacy_cases.json，按四类固定词表豁免后）零交集 (交集数=0)");
  }

  // 6. 特征下限、模板覆盖、邮箱 ASCII、电话前缀、扰动参数范围
  const summary = logic.computeSplitSummary(memCards);
  let featCountOk = true;
  for (const lang of logic.S53_LANGS) {
    const applicable = logic.S53_APPLICABLE_FEATURES[lang];
    for (const f of applicable) {
      const st = summary.byLangFeature[lang]?.[f] || { n: 0, total: 0 };
      if (st.n < 14 || st.total < 14) {
        fail(`特征计数不足 (${lang}/${f}): n=${st.n}, total=${st.total} (< 14)`);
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

  // 第七节第 1 条：一行式卡片下限与不含 title_before_dept 下限
  const oneLineTotals = { en: 0, "zh-CN": 0, "zh-TW": 0 };
  const oneLineDeptFirst = { en: 0, "zh-CN": 0, "zh-TW": 0 };
  for (const card of memCards) {
    if (card.lang === "ja") continue;
    if (card.features.includes("dept_title_one_line")) {
      oneLineTotals[card.lang]++;
      if (!card.features.includes("title_before_dept")) {
        oneLineDeptFirst[card.lang]++;
      }
    }
  }
  console.log(
    `[INFO] 一行式卡片数: en=${oneLineTotals.en} (deptFirst=${oneLineDeptFirst.en}), ` +
    `zh-CN=${oneLineTotals["zh-CN"]} (deptFirst=${oneLineDeptFirst["zh-CN"]}), ` +
    `zh-TW=${oneLineTotals["zh-TW"]} (deptFirst=${oneLineDeptFirst["zh-TW"]})`
  );
  if (
    oneLineTotals.en < 85 || oneLineTotals["zh-CN"] < 70 || oneLineTotals["zh-TW"] < 70 ||
    oneLineDeptFirst.en < 75 || oneLineDeptFirst["zh-CN"] < 60 || oneLineDeptFirst["zh-TW"] < 60
  ) {
    fail("一行式卡片下限不满足第七节第 1 条");
  } else {
    ok("一行式卡片及 deptFirst 下限校验通过 (en>=85/75, zh>=70/60)");
  }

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

  // 邮箱、电话前缀、电话最少位数、扰动参数
  const P61_MIN_PHONE_DIGITS = {
    en: 10,
    ja: 10,
    "zh-CN": 10,
    "zh-TW": 10
  };
  const P61_EN_PHONE_PRE_REGEX = /^\+1 [2-9]\d{2}-\d{3}-$/;

  const enAddrs = (logic.S53_VOCAB && logic.S53_VOCAB.en && logic.S53_VOCAB.en.addresses) || [];
  let enAddrPhonePreOk = Array.isArray(enAddrs) && enAddrs.length === 9;
  if (!enAddrPhonePreOk) {
    fail(`en.addresses 条数异常: ${Array.isArray(enAddrs) ? enAddrs.length : "非数组"} (应为 9)`);
  } else {
    for (let idx = 0; idx < enAddrs.length; idx++) {
      const addr = enAddrs[idx];
      if (
        !addr ||
        !P61_EN_PHONE_PRE_REGEX.test(String(addr.telPre || "")) ||
        !P61_EN_PHONE_PRE_REGEX.test(String(addr.mobPre || ""))
      ) {
        fail(`en.addresses[${idx}] telPre/mobPre 不符合正则 /^\\+1 [2-9]\\d{2}-\\d{3}-$/: telPre="${addr && addr.telPre}", mobPre="${addr && addr.mobPre}"`);
        enAddrPhonePreOk = false;
      } else if (String(addr.telPre).slice(0, 7) !== String(addr.mobPre).slice(0, 7)) {
        fail(`en.addresses[${idx}] telPre 与 mobPre 区号不一致: telPre="${addr.telPre}", mobPre="${addr.mobPre}"`);
        enAddrPhonePreOk = false;
      }
    }
    if (enAddrPhonePreOk) {
      ok(`en 词池 addresses telPre/mobPre 全部匹配 /^\\+1 [2-9]\\d{2}-\\d{3}-$/ 且区号一致 (${enAddrs.length}/${enAddrs.length})`);
    }
  }

  const asciiEmailRegex = /^[a-zA-Z0-9]+([._-][a-zA-Z0-9]+)*@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
  let contactFormatOk = true;
  let phoneDigitsOk = true;
  const phoneDigitStats = Object.fromEntries(
    logic.S53_LANGS.map(l => [l, { count: 0, min: Infinity, max: 0 }])
  );
  let distortOk = true;
  let cleanCount = 0;

  for (const card of memCards) {
    const e = card.expected;
    if (!e.email || !asciiEmailRegex.test(e.email) || /[^\x00-\x7F]/.test(e.email)) {
      fail(`[${card.id}] 邮箱非纯 ASCII 或格式非法: "${e.email}"`);
      contactFormatOk = false;
    }
    const allowedPres = logic.S53_ALLOWED_PHONE_PREFIXES[card.lang];
    const minDigitsReq = P61_MIN_PHONE_DIGITS[card.lang];
    for (const pf of ["phoneMain", "phoneDirect", "phoneMobile", "fax"]) {
      const val = e[pf];
      if (!val) continue;
      if (!allowedPres.some(pre => val.startsWith(pre))) {
        fail(`[${card.id}] ${pf}="${val}" 不符合 ${card.lang} 允许前缀表`);
        contactFormatOk = false;
      }
      const dLen = digitsOnly(val).length;
      const st = phoneDigitStats[card.lang];
      st.count++;
      if (dLen < st.min) st.min = dLen;
      if (dLen > st.max) st.max = dLen;
      if (dLen < minDigitsReq) {
        fail(`[${card.id}] ${pf}="${val}" 位数不足 (${card.lang} 需 >= ${minDigitsReq}，实际 ${dLen})`);
        phoneDigitsOk = false;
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
  for (const lang of logic.S53_LANGS) {
    const st = phoneDigitStats[lang];
    const minDisp = st.count > 0 ? st.min : 0;
    console.log(`[INFO] 电话位数统计 (${lang}): 字段数=${st.count}, 最小位数=${minDisp}, 最大位数=${st.max}`);
  }
  if (contactFormatOk) ok("全量邮箱纯 ASCII 与电话前缀校验通过");
  if (phoneDigitsOk) ok("全量各语言非空电话/传真字段最少位数校验通过 (en/ja/zh-CN/zh-TW 均 >= 10)");
  if (distortOk) ok(`扰动参数范围校验通过 (clean=${cleanCount}/${memCards.length}, 约 ${((cleanCount / memCards.length) * 100).toFixed(1)}%)`);

  // 6b. P61 第七节校验：en 七类职位、部门写法、分隔符分布、ST57 A/B 触发、_meta 一致性
  const enVocab = logic.S53_VOCAB && logic.S53_VOCAB.en;
  const allEnHeads = Array.isArray(enVocab && enVocab.titleHeads) ? enVocab.titleHeads : [];
  let fixedTableOk = true;
  if (!exactArrayMatch(allEnHeads, P61_HEADS_ALL)) {
    fail(`en.titleHeads 必须与固定 107 词完全一致，实际长度=${allEnHeads.length}`);
    fixedTableOk = false;
  }
  const enClassesObj = (enVocab && enVocab.titleModClasses) || {};
  if (!exactArrayMatch(enClassesObj.dict, P61_DICT_LEADS)) {
    fail(`en.titleModClasses.dict 必须为固定 6 词，实际长度=${Array.isArray(enClassesObj.dict) ? enClassesObj.dict.length : 0}`);
    fixedTableOk = false;
  }
  if (!exactArrayMatch(enClassesObj.rank, P61_RANK_LEADS)) {
    fail(`en.titleModClasses.rank 必须为固定 12 词，实际长度=${Array.isArray(enClassesObj.rank) ? enClassesObj.rank.length : 0}`);
    fixedTableOk = false;
  }
  const expectedEnTitleMods = [
    ...(Array.isArray(enClassesObj.lone) ? enClassesObj.lone : []),
    ...(Array.isArray(enClassesObj.func) ? enClassesObj.func : []),
    ...(Array.isArray(enClassesObj.level) ? enClassesObj.level : []),
    ...(Array.isArray(enClassesObj.rank) ? enClassesObj.rank : [])
  ];
  if (!exactArrayMatch(enVocab && enVocab.titleModifiers, expectedEnTitleMods)) {
    fail("en.titleModifiers 必须为 lone + func + level + rank 四表拼接");
    fixedTableOk = false;
  }
  for (const sLang of ["en", "zh-CN", "zh-TW"]) {
    const suf = logic.S53_VOCAB?.[sLang]?.deptSuffixes;
    if (!exactArrayMatch(suf, P61_DEPT_SUFFIXES[sLang])) {
      fail(`${sLang}.deptSuffixes 与固定 6 项不一致`);
      fixedTableOk = false;
    }
  }

  const classLeadSets = {
    lone: new Set(Array.isArray(enClassesObj.lone) ? enClassesObj.lone : []),
    dict: new Set(P61_DICT_LEADS),
    func: new Set(Array.isArray(enClassesObj.func) ? enClassesObj.func : []),
    level: new Set(Array.isArray(enClassesObj.level) ? enClassesObj.level : []),
    rank: new Set(P61_RANK_LEADS)
  };

  const enClassCounts = Object.fromEntries(P61_ALL_TITLE_CLASSES.map(k => [k, 0]));
  let enTitleLineTotal = 0;
  const enHeadsUsed = new Set();
  let consecutiveLeadRepeats = 0;
  let metaAllOk = true;
  let enTitleRuleErrs = 0;
  let deptRuleErrs = 0;

  let st57ATriggerCount = 0;
  let st57AControlCount = 0;
  let st57ARiskMidRankOneLineCount = 0;

  const deptClassCounts = {
    en: { plain: 0, midRank: 0, suffix: 0, none: 0 },
    "zh-CN": { plain: 0, suffix: 0, none: 0 },
    "zh-TW": { plain: 0, suffix: 0, none: 0 }
  };
  const sepKindCounts = {
    en: Object.fromEntries(P61_ALL_SEP_KINDS.map(k => [k, 0])),
    "zh-CN": Object.fromEntries(P61_ALL_SEP_KINDS.map(k => [k, 0])),
    "zh-TW": Object.fromEntries(P61_ALL_SEP_KINDS.map(k => [k, 0]))
  };
  const st57BTriggerCount = { "zh-CN": 0, "zh-TW": 0 };

  let prevEnLead = "";
  for (const card of memCards) {
    const meta = card._meta || {};
    const titles = (card.render && card.render.titles) || [];
    const expParts = card.expected && card.expected.title ? card.expected.title.split("\n") : [];
    const mods = meta.titleMods;
    const heads = meta.titleHeads;
    const classes = meta.titleModClass;
    const leads = meta.titleLead;
    const funcs = meta.titleFunc;

    if (
      !Array.isArray(mods) || !Array.isArray(heads) ||
      !Array.isArray(classes) || !Array.isArray(leads) || !Array.isArray(funcs) ||
      mods.length !== titles.length || heads.length !== titles.length ||
      classes.length !== titles.length || leads.length !== titles.length ||
      funcs.length !== titles.length || expParts.length !== titles.length
    ) {
      fail(`[${card.id}] _meta 职位数组长度与 expected.title/render.titles 不一致`);
      metaAllOk = false;
      continue;
    }

    const isOneLine = card.features.includes("dept_title_one_line");
    const isTitleOnly = card.features.includes("title_only");
    const isTitleBeforeDept = card.features.includes("title_before_dept");
    const dClass = meta.deptClass;
    const dSepKind = meta.deptSepKind;

    if (isOneLine) {
      if (!P61_ALL_SEP_KINDS.includes(dSepKind)) {
        fail(`[${card.id}] 一行式卡片 _meta.deptSepKind 非法: ${dSepKind}`);
        metaAllOk = false;
      }
    } else if (dSepKind !== "none") {
      fail(`[${card.id}] 非一行式卡片 _meta.deptSepKind 应为 none，实际=${dSepKind}`);
      metaAllOk = false;
    }

    if (isTitleOnly) {
      if (dClass !== "none" || card.expected.department !== "") {
        fail(`[${card.id}] title_only 卡片 deptClass 应为 none 且 department 为空`);
        deptRuleErrs++;
      }
    } else if (card.lang === "ja") {
      if (dClass !== "plain" || card.expected.department !== `${meta.deptMod}${meta.deptHead}`) {
        fail(`[${card.id}] ja 部门 _meta 与 expected.department 不一致`);
        deptRuleErrs++;
      }
    } else if (card.lang === "en") {
      if (!["plain", "midRank", "suffix"].includes(dClass)) {
        fail(`[${card.id}] 未知 en deptClass: ${dClass}`);
        deptRuleErrs++;
      } else {
        deptClassCounts.en[dClass]++;
        const expDept = card.expected.department;
        if (dClass === "plain") {
          if (expDept !== `${meta.deptMod} ${meta.deptHead}`) deptRuleErrs++;
        } else if (dClass === "midRank") {
          const prefix = `${meta.deptMod} `;
          const suffix = ` ${meta.deptHead}`;
          if (!expDept.startsWith(prefix) || !expDept.endsWith(suffix)) {
            deptRuleErrs++;
          } else {
            const mid = expDept.slice(prefix.length, expDept.length - suffix.length);
            if (!P61_EN_DEPT_MID_RANKS_SET.has(mid)) deptRuleErrs++;
          }
        } else if (dClass === "suffix") {
          const prefix = `${meta.deptMod} ${meta.deptHead} `;
          const suf = expDept.slice(prefix.length);
          if (!expDept.startsWith(prefix) || !P61_DEPT_SUFFIXES.en.includes(suf)) {
            deptRuleErrs++;
          }
          if (isOneLine && !isTitleBeforeDept && !P61_VISIBLE_SEP_KINDS.has(dSepKind)) {
            fail(`[${card.id}] en suffix 一行式部门在前禁用空格类分隔符: ${dSepKind}`);
            deptRuleErrs++;
          }
        }
      }
    } else if (card.lang === "zh-CN" || card.lang === "zh-TW") {
      if (!["plain", "suffix"].includes(dClass)) {
        fail(`[${card.id}] 未知 ${card.lang} deptClass: ${dClass}`);
        deptRuleErrs++;
      } else {
        deptClassCounts[card.lang][dClass]++;
        const expDept = card.expected.department;
        const base = `${meta.deptMod}${meta.deptHead}`;
        if (dClass === "plain") {
          if (expDept !== base) deptRuleErrs++;
        } else if (dClass === "suffix") {
          const suf = expDept.slice(base.length);
          if (!expDept.startsWith(base) || !P61_DEPT_SUFFIXES[card.lang].includes(suf)) {
            deptRuleErrs++;
          }
          if (isOneLine && !isTitleBeforeDept && !P61_VISIBLE_SEP_KINDS.has(dSepKind)) {
            fail(`[${card.id}] ${card.lang} suffix 一行式部门在前禁用空格类分隔符: ${dSepKind}`);
            deptRuleErrs++;
          }
        }
      }
    }

    if (isTitleOnly && deptClassCounts[card.lang]) {
      deptClassCounts[card.lang].none++;
    }
    if (isOneLine && sepKindCounts[card.lang]) {
      sepKindCounts[card.lang][dSepKind]++;
    }
    if ((card.lang === "zh-CN" || card.lang === "zh-TW") && isOneLine && !isTitleBeforeDept && dSepKind === "pipe") {
      st57BTriggerCount[card.lang]++;
    }

    if (card.lang !== "en") {
      for (let idx = 0; idx < titles.length; idx++) {
        if (titles[idx] !== expParts[idx] || `${mods[idx]}${heads[idx]}` !== expParts[idx]) {
          fail(`[${card.id}] 第 ${idx + 1} 行 _meta 与 expected.title 不一致`);
          metaAllOk = false;
        }
      }
      continue;
    }

    // en 职位检查
    prevEnLead = "";
    for (let idx = 0; idx < classes.length; idx++) {
      const cls = classes[idx];
      const mod = mods[idx];
      const hd = heads[idx];
      const lead = leads[idx];
      const fn = funcs[idx];
      const expLine = expParts[idx];
      const renderLine = titles[idx];

      if (!P61_ALL_TITLE_CLASSES.includes(cls)) {
        fail(`[${card.id}] 未知 en titleModClass: ${cls}`);
        metaAllOk = false;
        continue;
      }
      if (renderLine !== expLine || !P61_HEADS_ALL_ALLOWLIST.has(normLower(hd))) {
        fail(`[${card.id}] 第 ${idx + 1} 行 _meta 与 expected.title 不一致 (class=${cls})`);
        metaAllOk = false;
      }

      const words = String(expLine || "").trim().split(/\s+/).filter(Boolean);
      if (cls === "plain") {
        if (words.length !== 1 || lead !== "" || fn !== "" || mod !== "" || expLine !== hd) {
          enTitleRuleErrs++;
        }
      } else if (cls === "rank") {
        if (
          words.length !== 2 || !classLeadSets.rank.has(lead) || fn !== "" || mod !== lead ||
          expLine !== `${lead} ${hd}` || normLower(hd) === normLower(lead) ||
          P61_RANK_BANNED_HEADS_SET.has(normLower(hd))
        ) {
          enTitleRuleErrs++;
        }
      } else if (cls === "rankFunc") {
        if (
          words.length !== 3 || !classLeadSets.rank.has(lead) || !classLeadSets.func.has(fn) ||
          mod !== `${lead} ${fn}` || expLine !== `${lead} ${fn} ${hd}` ||
          normLower(hd) === normLower(lead) || P61_RANK_BANNED_HEADS_SET.has(normLower(hd))
        ) {
          enTitleRuleErrs++;
        }
      } else if (cls === "func") {
        if (
          words.length !== 2 || !classLeadSets.func.has(lead) || fn !== lead || mod !== lead ||
          expLine !== `${lead} ${hd}`
        ) {
          enTitleRuleErrs++;
        }
      } else if (cls === "level") {
        if (
          !classLeadSets.level.has(lead) || fn !== "" || mod !== lead ||
          expLine !== `${lead} ${hd}`
        ) {
          enTitleRuleErrs++;
        }
      } else if (cls === "lone") {
        if (
          words.length !== 2 || !classLeadSets.lone.has(lead) || fn !== "" || mod !== lead ||
          expLine !== `${lead} ${hd}` || P61_HEADS_HIGH_SET.has(normLower(hd)) ||
          P61_DICT_LEADS_SET.has(normLower(lead))
        ) {
          enTitleRuleErrs++;
        }
      } else if (cls === "dict") {
        if (
          hd !== "Manager" || !classLeadSets.dict.has(lead) || fn !== "" || mod !== lead ||
          expLine !== `${lead} Manager`
        ) {
          enTitleRuleErrs++;
        }
      }

      if (lead && prevEnLead && lead === prevEnLead) {
        consecutiveLeadRepeats++;
      }
      prevEnLead = lead;

      enClassCounts[cls]++;
      enTitleLineTotal++;
      enHeadsUsed.add(hd);
    }

    if (isOneLine && !isTitleBeforeDept) {
      if (dSepKind === "space" || dSepKind === "ideographic") {
        if (classes[0] === "rankFunc") st57ATriggerCount++;
        if (classes[0] === "rank") st57AControlCount++;
      }
      if (dClass === "midRank" && dSepKind === "space") {
        st57ARiskMidRankOneLineCount++;
      }
    }
  }

  if (enTitleLineTotal === 0) {
    fail("en 职位总行数为 0，无法校验七类占比与约束");
  } else {
    const pct = cls => (enClassCounts[cls] / enTitleLineTotal) * 100;
    console.log(
      `[INFO] en 职位七类分布 (总行数=${enTitleLineTotal}): ` +
      P61_ALL_TITLE_CLASSES.map(c => `${c}=${enClassCounts[c]} (${pct(c).toFixed(1)}%)`).join(", ")
    );
    console.log(`[INFO] deptClass 分布: en=${JSON.stringify(deptClassCounts.en)}, zh-CN=${JSON.stringify(deptClassCounts["zh-CN"])}, zh-TW=${JSON.stringify(deptClassCounts["zh-TW"])}`);
    console.log(`[INFO] deptSepKind 分布: en=${JSON.stringify(sepKindCounts.en)}, zh-CN=${JSON.stringify(sepKindCounts["zh-CN"])}, zh-TW=${JSON.stringify(sepKindCounts["zh-TW"])}`);
    console.log(
      `[INFO] ST57 计数: A_trigger=${st57ATriggerCount}, A_control=${st57AControlCount}, ` +
      `midRank_oneLine_space=${st57ARiskMidRankOneLineCount}, midRank_total=${deptClassCounts.en.midRank}, ` +
      `suffix_en=${deptClassCounts.en.suffix}, suffix_zhCN=${deptClassCounts["zh-CN"].suffix}, suffix_zhTW=${deptClassCounts["zh-TW"].suffix}, ` +
      `B_pipe_zhCN=${st57BTriggerCount["zh-CN"]}, B_pipe_zhTW=${st57BTriggerCount["zh-TW"]}, ` +
      `enHeadsUsed=${enHeadsUsed.size}/107, consecutiveLeadRepeats=${consecutiveLeadRepeats}`
    );

    const bands = {
      plain: [12, 26, 20],
      rank: [9, 20, 15],
      rankFunc: [16, 32, 30],
      func: [7, 17, 12],
      level: [5, 13, 8],
      lone: [10, 24, 15],
      dict: [4, 13, 8]
    };
    let classDistOk = true;
    for (const [cls, [minPct, maxPct, minCnt]] of Object.entries(bands)) {
      const p = pct(cls);
      const cnt = enClassCounts[cls];
      if (p < minPct || p > maxPct || cnt < minCnt) {
        fail(`en ${cls} 分布越界: count=${cnt} (>=${minCnt}), pct=${p.toFixed(1)}% (${minPct}-${maxPct}%)`);
        classDistOk = false;
      }
    }
    if (classDistOk) ok("en 职位七类占比与绝对数校验通过");

    if (st57ATriggerCount < 6 || st57AControlCount < 4) {
      fail(`ST57 A 触发/对照计数不足: trigger=${st57ATriggerCount} (>=6), control=${st57AControlCount} (>=4)`);
    } else {
      ok(`ST57 A 触发/对照校验通过 (trigger=${st57ATriggerCount}, control=${st57AControlCount})`);
    }

    if (st57ARiskMidRankOneLineCount < 3 || deptClassCounts.en.midRank < 15) {
      fail(`A 规则 midRank 计数不足: oneLine_space=${st57ARiskMidRankOneLineCount} (>=3), total=${deptClassCounts.en.midRank} (>=15)`);
    } else {
      ok(`A 规则 midRank 校验通过 (oneLine_space=${st57ARiskMidRankOneLineCount}, total=${deptClassCounts.en.midRank})`);
    }

    if (
      deptClassCounts.en.suffix < 15 ||
      deptClassCounts["zh-CN"].suffix < 15 ||
      deptClassCounts["zh-TW"].suffix < 15
    ) {
      fail(`部门 suffix 计数不足: en=${deptClassCounts.en.suffix}, zh-CN=${deptClassCounts["zh-CN"].suffix}, zh-TW=${deptClassCounts["zh-TW"].suffix} (均需>=15)`);
    } else {
      ok("部门 suffix 计数校验通过 (en/zh-CN/zh-TW 均 >= 15)");
    }

    if (st57BTriggerCount["zh-CN"] < 12 || st57BTriggerCount["zh-TW"] < 12) {
      fail(`ST57 B 触发计数不足: zh-CN=${st57BTriggerCount["zh-CN"]}, zh-TW=${st57BTriggerCount["zh-TW"]} (均需>=12)`);
    } else {
      ok(`ST57 B 触发校验通过 (zh-CN=${st57BTriggerCount["zh-CN"]}, zh-TW=${st57BTriggerCount["zh-TW"]})`);
    }

    let sepCoverOk = true;
    for (const sLang of ["en", "zh-CN", "zh-TW"]) {
      for (const sk of P61_ALL_SEP_KINDS) {
        if (sepKindCounts[sLang][sk] < 3) {
          fail(`分隔符覆盖不足: ${sLang}.${sk}=${sepKindCounts[sLang][sk]} (< 3)`);
          sepCoverOk = false;
        }
      }
    }
    if (sepCoverOk) ok("分隔符全类别覆盖校验通过 (en/zh-CN/zh-TW 各类 >= 3)");

    if (enHeadsUsed.size < 80) {
      fail(`en titleHeads 覆盖不足: ${enHeadsUsed.size}/107 (< 80)`);
    } else {
      ok(`en titleHeads 覆盖校验通过 (${enHeadsUsed.size}/107 >= 80)`);
    }

    if (enTitleRuleErrs > 0 || deptRuleErrs > 0 || consecutiveLeadRepeats > 0) {
      fail(`行规则校验失败: en职位规则错=${enTitleRuleErrs}, 部门规则错=${deptRuleErrs}, 同卡重复前导=${consecutiveLeadRepeats}`);
    } else {
      ok("en 七类职位行规则、部门写法与连续前导去重校验通过");
    }

    if (!metaAllOk || !fixedTableOk) {
      fail("_meta 或固定词表一致性校验失败");
    } else {
      ok("_meta (titleMods/titleHeads/titleModClass/titleLead/titleFunc/deptClass/deptSepKind) 与固定词表校验通过");
    }
  }

  // 6c. P61 第十一节：ST58 相关自然样本计数（只打印，不设阈值）
  for (const zhLang of ["zh-CN", "zh-TW"]) {
    let deptDuiZhanBan = 0;
    let deptKeshiBangongting = 0;
    let deptSuffix = 0;
    let coNoSuffixDuiZhanBan = 0;
    let titleZhanDuiLing = 0;
    for (const card of memCards) {
      if (card.lang !== zhLang) continue;
      const exp = card.expected || {};
      const dept = exp.department || "";
      const dClass = (card._meta && card._meta.deptClass) || "none";
      if (dept) {
        if (/[队隊站办辦]$/.test(dept)) deptDuiZhanBan++;
        if (/(?:科室|办公厅|辦公廳)$/.test(dept)) deptKeshiBangongting++;
        if (dClass === "suffix") deptSuffix++;
      }
      if (card.features.includes("company_no_suffix") && /[队隊站办辦]$/.test(exp.company || "")) {
        coNoSuffixDuiZhanBan++;
      }
      const titleLines = exp.title ? exp.title.split("\n") : [];
      for (const tl of titleLines) {
        if (/(?:站长|站長|队长|隊長|领队|領隊)$/.test(tl)) {
          titleZhanDuiLing++;
        }
      }
    }
    const nameTitleSameLine = zhNameTitleSameLineCards[zhLang] || 0;
    console.log(
      `[INFO] ST58 计数 (${zhLang}): 部门末字队/站/办=${deptDuiZhanBan}, ` +
      `部门末尾科室/办公厅=${deptKeshiBangongting}, 部门字母数字尾(suffix)=${deptSuffix}, ` +
      `公司无后缀末字队/站/办=${coNoSuffixDuiZhanBan}, ` +
      `职位末字站长/队长/领队=${titleZhanDuiLing}, 其中姓名职位同行卡片=${nameTitleSameLine}`
    );
  }

  // 7. 汇总打印
  console.log("\n--- 1) 语言 × 集合 计数 ---");
  console.table(summary.byLangSet);

  console.log("\n--- 2) 语言 × 模板 计数 ---");
  console.table(summary.byLangTemplate);

  console.log("\n--- 3) 语言 × 特征 计数 (n / total) ---");
  for (const lang of logic.S53_LANGS) {
    console.log(`[${lang}]`);
    console.table(summary.byLangFeature[lang]);
  }

  if (failCount > 0) {
    console.error(`\n[FAILED] 共发现 ${failCount} 项错误`);
    process.exit(1);
  }
  console.log("\n[ALL PASS] P53n 合成库全量校验通过！");
  process.exit(0);
}

main();
