#!/usr/bin/env node
// P53j 候选词池过滤脚本：剔除与旧词池重叠的条目，只输出计数，不打印任何词条

const fs = require("fs");
const path = require("path");
const candidates = require("./p53j_candidates.js");
const oldLogic = require("./synth53_logic.js");
const oldGLogic = require("./synth53g_logic.js");
const oldHLogic = require("./synth53h_logic.js");
const legacyEngine = require("./synthesizer_logic.js");

// --- 以下 6 个函数从 validate53i.js 原样复制 ---

function normNoSpace(s) {
  return String(s || "").replace(/[\s\u3000]+/g, "");
}

function normLower(s) {
  return normNoSpace(s).toLowerCase();
}

function unwrapBucket(val) {
  if (Array.isArray(val)) return val;
  if (val && typeof val === "object" && (Array.isArray(val.shared) || Array.isArray(val.unseen))) {
    return [...(val.shared || []), ...(val.unseen || [])];
  }
  return [];
}

function collectS53VocabTokens(vocab) {
  const tokens = new Set();
  const add = s => {
    const n = normLower(s);
    if (n) tokens.add(n);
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
      for (const s of unwrapBucket(v[field])) add(s);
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

// --- 过滤逻辑 ---

function extractEntryTokens(lang, field, item) {
  const out = [];
  const push = s => {
    const n = normLower(s);
    if (n) out.push(n);
  };
  if (field === "lastNames" || field === "firstNames") {
    push(typeof item === "string" ? item : item.t);
  } else if (field === "companies") {
    push(item.base);
    push(item.en);
    push(item.domain);
    const fullCo = item.prefixSuffix
      ? `${item.suffix}${item.base}`
      : (lang === "en" ? `${item.base} ${item.suffix}` : `${item.base}${item.suffix}`);
    push(fullCo);
  } else if (field === "addresses") {
    push(item.line1);
    push(item.line2);
    push(`${item.line1 || ""} ${item.line2 || ""}`);
  } else {
    push(item);
  }
  return out;
}

const P53I_EIGHT_ALLOWLIST = new Set([
  "sales", "design", "account", "support", "training", "audit", "testing", "process"
]);

function filterField(lang, field, list, oldPoolTokens, extraForbiddenSet, crossKeepSet, allowlistSet) {
  const seenInField = new Set();
  const survivors = [];
  for (const item of list) {
    const toks = extractEntryTokens(lang, field, item);
    if (toks.length === 0) continue;
    let conflict = false;
    for (const tok of toks) {
      const isAllowlisted = allowlistSet && allowlistSet.has(tok);
      if ((!isAllowlisted && oldPoolTokens.has(tok)) || seenInField.has(tok)) {
        conflict = true;
        break;
      }
      if (extraForbiddenSet && extraForbiddenSet.has(tok)) {
        conflict = true;
        break;
      }
      if (crossKeepSet && crossKeepSet.has(tok)) {
        conflict = true;
        break;
      }
    }
    if (conflict) continue;
    for (const tok of toks) {
      seenInField.add(tok);
      if (crossKeepSet) crossKeepSet.add(tok);
    }
    survivors.push(item);
  }
  return survivors;
}

const TARGETS = {
  ja: {
    lastNames: 32,
    firstNames: 32,
    companies: 22,
    deptModifiers: 12,
    deptHeads: 7,
    titleModifiers: 8,
    titleHeads: 9,
    bilingualTitles: 10,
    slogans: 6,
    addresses: 9
  },
  en: {
    lastNames: 32,
    firstNames: 32,
    middleInitials: 13,
    companies: 22,
    deptModifiers: 12,
    deptHeads: 7,
    "titleModClasses.func": 16,
    "titleModClasses.level": 12,
    titleHeads: 14,
    slogans: 6,
    addresses: 9
  },
  "zh-CN": {
    lastNames: 32,
    firstNames: 32,
    enFirstNames: 14,
    companies: 22,
    deptModifiers: 12,
    deptHeads: 7,
    titleModifiers: 8,
    titleHeads: 9,
    bilingualTitles: 9,
    slogans: 6,
    addresses: 9
  },
  "zh-TW": {
    lastNames: 32,
    firstNames: 32,
    enFirstNames: 14,
    companies: 22,
    deptModifiers: 12,
    deptHeads: 7,
    titleModifiers: 8,
    titleHeads: 9,
    bilingualTitles: 9,
    slogans: 6,
    addresses: 9
  }
};

function loadOldGt(relPath, label) {
  const p = path.resolve(__dirname, relPath);
  if (!fs.existsSync(p)) {
    console.error(`[FAIL] 旧 ${label} ground_truth.json 不存在: ${p}`);
    process.exit(1);
  }
  try {
    const parsed = JSON.parse(fs.readFileSync(p, "utf-8"));
    if (!Array.isArray(parsed) || parsed.length !== 600) {
      console.error(
        `[FAIL] 旧 ${label} ground_truth.json 条数异常（应为 600）: ${Array.isArray(parsed) ? parsed.length : "非数组"}`
      );
      process.exit(1);
    }
    return parsed;
  } catch (err) {
    console.error(`[FAIL] 读取旧 ${label} ground_truth.json 失败: ${err.message}`);
    process.exit(1);
  }
}

function collectOldTitleSet(lists) {
  const oldTitles = new Set();
  for (const list of lists) {
    for (const item of list) {
      const e = item.expected || {};
      if (e.title) {
        oldTitles.add(normLower(e.title));
        for (const tp of e.title.split("\n")) {
          const ntp = normLower(tp);
          if (ntp) oldTitles.add(ntp);
        }
      }
    }
  }
  return oldTitles;
}

/**
 * 消除单个语言下已采用修饰词与中心词组合出的整串职位与旧职位集的碰撞。
 * 优先替换中心词；en 职能词中的 P53i 八词白名单不替换；幸存词耗尽仍冲突时保留剩余计数。
 */
function resolveLangTitleCombos(lang, langFiltered, langUnused, oldTitles) {
  const heads = langFiltered.titleHeads;
  const unusedHeads = langUnused.titleHeads;

  const findConflicts = () => {
    const out = [];
    if (lang === "en") {
      for (let headIdx = 0; headIdx < heads.length; headIdx++) {
        if (oldTitles.has(normLower(heads[headIdx]))) {
          out.push({ kind: "none", headIdx });
        }
      }
      for (const cls of ["func", "level"]) {
        const mods = langFiltered.titleModClasses[cls];
        for (let modIdx = 0; modIdx < mods.length; modIdx++) {
          for (let headIdx = 0; headIdx < heads.length; headIdx++) {
            if (oldTitles.has(normLower(`${mods[modIdx]} ${heads[headIdx]}`))) {
              out.push({ kind: cls, modIdx, headIdx });
            }
          }
        }
      }
    } else {
      const mods = langFiltered.titleModifiers;
      for (let modIdx = 0; modIdx < mods.length; modIdx++) {
        for (let headIdx = 0; headIdx < heads.length; headIdx++) {
          if (oldTitles.has(normLower(`${mods[modIdx]}${heads[headIdx]}`))) {
            out.push({ kind: "cjk", modIdx, headIdx });
          }
        }
      }
    }
    return out;
  };

  const initialConflicts = findConflicts().length;
  let replacements = 0;

  while (true) {
    const conflicts = findConflicts();
    if (conflicts.length === 0) break;
    let replaced = false;
    for (const c of conflicts) {
      if (unusedHeads.length > 0) {
        heads[c.headIdx] = unusedHeads.shift();
        replacements++;
        replaced = true;
        break;
      }
      if (c.kind === "none") continue;
      const mods = lang === "en" ? langFiltered.titleModClasses[c.kind] : langFiltered.titleModifiers;
      const unusedMods = lang === "en" ? langUnused[`titleModClasses.${c.kind}`] : langUnused.titleModifiers;
      const isAllowlisted =
        lang === "en" && c.kind === "func" && P53I_EIGHT_ALLOWLIST.has(normLower(mods[c.modIdx]));
      if (!isAllowlisted && unusedMods.length > 0) {
        mods[c.modIdx] = unusedMods.shift();
        replacements++;
        replaced = true;
        break;
      }
    }
    if (!replaced) break;
  }

  return {
    initialConflicts,
    replacements,
    remainingConflicts: findConflicts().length
  };
}

function main() {
  const legacyCasesPath = path.resolve(__dirname, "legacy_cases.json");
  if (!fs.existsSync(legacyCasesPath)) {
    console.error(`[FAIL] 缺少 legacy_cases.json: ${legacyCasesPath}`);
    process.exit(1);
  }

  const reg200 = legacyEngine.ALL_200_CASES;
  if (!Array.isArray(reg200) || reg200.length !== 200) {
    console.error(`[FAIL] 回归集 ALL_200_CASES 条数异常: ${Array.isArray(reg200) ? reg200.length : "非数组"}`);
    process.exit(1);
  }
  const oldS53Gt = loadOldGt("output/s53/ground_truth.json", "s53");
  const oldS53gGt = loadOldGt("output/s53g/ground_truth.json", "s53g");
  const oldS53hGt = loadOldGt("output/s53h/ground_truth.json", "s53h");
  const oldTitles = collectOldTitleSet([reg200, oldS53Gt, oldS53gGt, oldS53hGt]);

  const oldPoolTokens = new Set([
    ...collectS53VocabTokens(oldLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldGLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldHLogic.S53_VOCAB),
    ...collectLegacyEngineVocabTokens(legacyEngine.VOCAB),
    ...collectLegacyFileTokens(legacyCasesPath)
  ]);

  const enFuncCandTokens = new Set(
    candidates.en.titleModClasses.func.map(normLower).filter(Boolean)
  );
  const enTitleCrossSet = new Set();

  const filtered = {};
  const unusedByLang = {};
  let hasShort = false;
  let p53iAdoptedCount = 0;

  console.log("=== P53j 词池过滤计数报告（仅计数）===");

  for (const [lang, fieldTargets] of Object.entries(TARGETS)) {
    filtered[lang] = {};
    unusedByLang[lang] = {};
    for (const [fieldKey, target] of Object.entries(fieldTargets)) {
      let rawList;
      let extraForbidden = null;
      let crossSet = null;
      let allowlist = null;
      let extractField = fieldKey;

      if (lang === "en" && fieldKey === "titleModClasses.func") {
        rawList = candidates.en.titleModClasses.func;
        extractField = "titleModifiers";
        crossSet = enTitleCrossSet;
        allowlist = P53I_EIGHT_ALLOWLIST;
      } else if (lang === "en" && fieldKey === "titleModClasses.level") {
        rawList = candidates.en.titleModClasses.level;
        extractField = "titleModifiers";
        crossSet = enTitleCrossSet;
      } else if (lang === "en" && fieldKey === "titleHeads") {
        rawList = candidates.en.titleHeads;
        crossSet = enTitleCrossSet;
      } else if (lang === "en" && fieldKey === "deptModifiers") {
        rawList = candidates.en.deptModifiers;
        extraForbidden = enFuncCandTokens;
      } else {
        rawList = candidates[lang][fieldKey];
      }

      const survivors = filterField(lang, extractField, rawList, oldPoolTokens, extraForbidden, crossSet, allowlist);
      let orderedSurvivors = survivors;

      if (lang === "en" && fieldKey === "titleModClasses.func") {
        const allowlisted = survivors.filter(w => P53I_EIGHT_ALLOWLIST.has(normLower(w)));
        const others = survivors.filter(w => !P53I_EIGHT_ALLOWLIST.has(normLower(w)));
        orderedSurvivors = [...allowlisted, ...others];
      }

      let adopted = orderedSurvivors.slice(0, target);
      unusedByLang[lang][fieldKey] = orderedSurvivors.slice(target);
      if (lang === "en" && fieldKey === "titleModClasses.func") {
        p53iAdoptedCount = adopted.filter(w => P53I_EIGHT_ALLOWLIST.has(normLower(w))).length;
        if (p53iAdoptedCount < 8) hasShort = true;
      }
      if (lang === "ja" && fieldKey === "companies" && survivors.length >= target) {
        const hasTrue = adopted.some(c => Boolean(c.prefixSuffix));
        const hasFalse = adopted.some(c => !c.prefixSuffix);
        if (!hasTrue) {
          const alt = survivors.slice(target).find(c => Boolean(c.prefixSuffix));
          if (alt) adopted[target - 1] = alt;
        } else if (!hasFalse) {
          const alt = survivors.slice(target).find(c => !c.prefixSuffix);
          if (alt) adopted[target - 1] = alt;
        }
      }

      const shortFlag = survivors.length < target ? " SHORT" : "";
      if (survivors.length < target) hasShort = true;
      console.log(
        `[${lang}] ${fieldKey}: 候选=${rawList.length} / 幸存=${survivors.length} / 目标=${target} / 采用=${adopted.length}${shortFlag}`
      );

      if (lang === "en" && fieldKey === "titleModClasses.func") {
        filtered.en.titleModClasses = filtered.en.titleModClasses || {};
        filtered.en.titleModClasses.func = adopted;
      } else if (lang === "en" && fieldKey === "titleModClasses.level") {
        filtered.en.titleModClasses = filtered.en.titleModClasses || {};
        filtered.en.titleModClasses.level = adopted;
      } else {
        filtered[lang][fieldKey] = adopted;
      }
    }

    if (lang === "en") {
      filtered.en.titleModWeights = { ...candidates.en.titleModWeights };
    }
  }

  let totalTitleConflicts = 0;
  let totalTitleReplacements = 0;
  let totalTitleRemaining = 0;
  for (const lang of Object.keys(TARGETS)) {
    const res = resolveLangTitleCombos(lang, filtered[lang], unusedByLang[lang], oldTitles);
    totalTitleConflicts += res.initialConflicts;
    totalTitleReplacements += res.replacements;
    totalTitleRemaining += res.remainingConflicts;
  }
  filtered.en.titleModifiers = [
    ...(filtered.en.titleModClasses.func || []),
    ...(filtered.en.titleModClasses.level || [])
  ];
  if (totalTitleRemaining > 0) hasShort = true;

  console.log(`八词采用数: ${p53iAdoptedCount}/8`);
  console.log(
    `职位组合冲突 ${totalTitleConflicts} 对 / 替换词数 ${totalTitleReplacements} / 剩余冲突 ${totalTitleRemaining}${totalTitleRemaining > 0 ? " SHORT" : ""}`
  );

  if (hasShort) {
    console.error("[FAIL] 存在幸存数不足目标的字段（SHORT），未写入输出文件");
    process.exit(1);
  }

  const outVocabPath = path.resolve(__dirname, "p53j_vocab_filtered.json");
  const outEnClassesPath = path.resolve(__dirname, "p53j_en_title_classes.json");
  fs.writeFileSync(outVocabPath, JSON.stringify(filtered, null, 2) + "\n", "utf-8");
  fs.writeFileSync(
    outEnClassesPath,
    JSON.stringify(
      {
        func: filtered.en.titleModClasses.func,
        funcEight: filtered.en.titleModClasses.func.filter(w => P53I_EIGHT_ALLOWLIST.has(normLower(w))),
        funcNew: filtered.en.titleModClasses.func.filter(w => !P53I_EIGHT_ALLOWLIST.has(normLower(w))),
        level: filtered.en.titleModClasses.level,
        heads: filtered.en.titleHeads
      },
      null,
      2
    ) + "\n",
    "utf-8"
  );
  console.log("[PASS] 已写入 p53j_vocab_filtered.json 与 p53j_en_title_classes.json");
}

main();
