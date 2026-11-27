#!/usr/bin/env node
// P61 候选词池过滤脚本：剔除与旧词池重叠的条目，只输出计数，不打印任何词条

const fs = require("fs");
const path = require("path");
const candidates = require("./p61_candidates.js");
const oldLogic = require("./synth53_logic.js");
const oldGLogic = require("./synth53g_logic.js");
const oldHLogic = require("./synth53h_logic.js");
const oldILogic = require("./synth53i_logic.js");
const oldJLogic = require("./synth53j_logic.js");
const oldKLogic = require("./synth53k_logic.js");
const oldLLogic = require("./synth53l_logic.js");
const oldMLogic = require("./synth53m_logic.js");
const legacyEngine = require("./synthesizer_logic.js");

const EN_PHONE_PRE_REGEX = /^\+1 [2-9]\d{2}-\d{3}-$/;

function isValidEnAddrPhonePre(item) {
  if (!item || typeof item.telPre !== "string" || typeof item.mobPre !== "string") {
    return false;
  }
  if (!EN_PHONE_PRE_REGEX.test(item.telPre) || !EN_PHONE_PRE_REGEX.test(item.mobPre)) {
    return false;
  }
  return item.telPre.slice(0, 7) === item.mobPre.slice(0, 7);
}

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
    if (v.titleModClasses && typeof v.titleModClasses === "object") {
      for (const clsArr of Object.values(v.titleModClasses)) {
        for (const s of unwrapBucket(clsArr)) add(s);
      }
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

// 四类固定豁免词表（写死在脚本里，原样采用，不经 dictExclusions / oldPoolTokens 过滤）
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

const P61_HEADS_HIGH = [
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
];
const P61_HEADS_HIGH_SET = new Set(P61_HEADS_HIGH.map(normLower));

const P61_DICT_LEADS = ["Centre", "Laboratory", "R&D", "HR", "IT", "Administration"];

const P61_RANK_LEADS = [
  "Senior", "Lead", "Associate", "Assistant", "Managing", "Executive",
  "Deputy", "Junior", "Staff", "Interim", "Acting", "Visiting"
];
const P61_RANK_LEADS_SET = new Set(P61_RANK_LEADS.map(normLower));

const P61_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman", "founder", "co-founder",
  "owner", "chairman", "chairwoman", "chairperson"
]);

const P61_DEPT_SUFFIXES = {
  en: ["2", "3", "4", "A", "B", "C"],
  "zh-CN": ["1", "2", "3", "A", "B", "I"],
  "zh-TW": ["1", "2", "3", "A", "B", "I"]
};

function filterField(lang, field, list, oldPoolTokens, extraForbiddenSets, crossKeepSet, allowlistSet, extraRejectFn) {
  const seenInField = new Set();
  const survivors = [];
  const forbiddenList = Array.isArray(extraForbiddenSets)
    ? extraForbiddenSets.filter(Boolean)
    : (extraForbiddenSets ? [extraForbiddenSets] : []);
  for (const item of list) {
    if (extraRejectFn && extraRejectFn(item)) continue;
    const toks = extractEntryTokens(lang, field, item);
    if (toks.length === 0) continue;
    let conflict = false;
    for (const tok of toks) {
      const isAllowlisted = allowlistSet && allowlistSet.has(tok);
      if ((!isAllowlisted && oldPoolTokens.has(tok)) || seenInField.has(tok)) {
        conflict = true;
        break;
      }
      for (const fsSet of forbiddenList) {
        if (fsSet.has(tok)) {
          conflict = true;
          break;
        }
      }
      if (conflict) break;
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
    "titleModClasses.lone": 20,
    "titleModClasses.func": 24,
    "titleModClasses.level": 12,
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
 * 消除单个语言下已采用修饰词/前导与中心词组合出的整串职位与旧职位集的碰撞。
 * - ja/zh-CN/zh-TW：优先替换中心词，其次替换修饰词。
 * - en：plain / rank / dict 三类整串豁免旧库整串比对（统计豁免行数并打印）；
 *   rankFunc / func / level / lone 四类仍严格零重复，冲突时优先替换 func/level/lone 词，不得修改 headsAll/rank/dict。
 */
function resolveLangTitleCombos(lang, langFiltered, langUnused, oldTitles) {
  if (lang === "en") {
    const headsAll = langFiltered.titleHeads;
    const headsNonHigh = headsAll.filter(h => !P61_HEADS_HIGH_SET.has(normLower(h)));
    const rankHeads = headsAll.filter(h => !P61_RANK_BANNED_HEADS_SET.has(normLower(h)));

    let exemptComboCount = 0;
    for (const h of headsAll) {
      if (oldTitles.has(normLower(h))) exemptComboCount++;
    }
    for (const r of langFiltered.titleModClasses.rank) {
      for (const h of rankHeads) {
        if (normLower(r) === normLower(h)) continue;
        if (oldTitles.has(normLower(`${r} ${h}`))) exemptComboCount++;
      }
    }
    for (const d of langFiltered.titleModClasses.dict) {
      if (oldTitles.has(normLower(`${d} Manager`))) exemptComboCount++;
    }

    const findModConflicts = () => {
      const out = [];
      const loneMods = langFiltered.titleModClasses.lone;
      for (let modIdx = 0; modIdx < loneMods.length; modIdx++) {
        for (let headIdx = 0; headIdx < headsNonHigh.length; headIdx++) {
          if (oldTitles.has(normLower(`${loneMods[modIdx]} ${headsNonHigh[headIdx]}`))) {
            out.push({ kind: "lone", modIdx });
          }
        }
      }
      const funcMods = langFiltered.titleModClasses.func;
      for (let modIdx = 0; modIdx < funcMods.length; modIdx++) {
        for (let headIdx = 0; headIdx < headsAll.length; headIdx++) {
          if (oldTitles.has(normLower(`${funcMods[modIdx]} ${headsAll[headIdx]}`))) {
            out.push({ kind: "func", modIdx });
          }
        }
        for (const r of langFiltered.titleModClasses.rank) {
          for (const h of rankHeads) {
            if (normLower(r) === normLower(h)) continue;
            if (oldTitles.has(normLower(`${r} ${funcMods[modIdx]} ${h}`))) {
              out.push({ kind: "func", modIdx });
            }
          }
        }
      }
      const levelMods = langFiltered.titleModClasses.level;
      for (let modIdx = 0; modIdx < levelMods.length; modIdx++) {
        for (let headIdx = 0; headIdx < headsAll.length; headIdx++) {
          if (oldTitles.has(normLower(`${levelMods[modIdx]} ${headsAll[headIdx]}`))) {
            out.push({ kind: "level", modIdx });
          }
        }
      }
      return out;
    };

    const initialConflicts = findModConflicts().length;
    let replacements = 0;

    while (true) {
      const conflicts = findModConflicts();
      if (conflicts.length === 0) break;
      let replaced = false;
      for (const c of conflicts) {
        const mods = langFiltered.titleModClasses[c.kind];
        const unusedMods = langUnused[`titleModClasses.${c.kind}`];
        if (unusedMods.length > 0) {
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
      remainingConflicts: findModConflicts().length,
      exemptComboCount
    };
  }

  const heads = langFiltered.titleHeads;
  const unusedHeads = langUnused.titleHeads;
  const mods = langFiltered.titleModifiers;
  const unusedMods = langUnused.titleModifiers;

  const findConflicts = () => {
    const out = [];
    for (let modIdx = 0; modIdx < mods.length; modIdx++) {
      for (let headIdx = 0; headIdx < heads.length; headIdx++) {
        if (oldTitles.has(normLower(`${mods[modIdx]}${heads[headIdx]}`))) {
          out.push({ kind: "cjk", modIdx, headIdx });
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
      if (unusedMods.length > 0) {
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
    remainingConflicts: findConflicts().length,
    exemptComboCount: 0
  };
}

function loadDictExclusions(exclPath) {
  if (!fs.existsSync(exclPath)) {
    console.error(`[FAIL] 缺少 p61_dict_exclusions.json: ${exclPath}`);
    process.exit(1);
  }
  const parsed = JSON.parse(fs.readFileSync(exclPath, "utf-8"));
  const set = new Set();
  for (const key of ["deptTokens", "titleModifiers", "functionWords", "titleHeads"]) {
    const arr = Array.isArray(parsed[key]) ? parsed[key] : [];
    for (const w of arr) {
      const n = normLower(w);
      if (n) set.add(n);
    }
  }
  return set;
}

function loadOptionalBannedLeads(bannedPath) {
  const set = new Set();
  if (!fs.existsSync(bannedPath)) return set;
  const parsed = JSON.parse(fs.readFileSync(bannedPath, "utf-8"));
  if (Array.isArray(parsed)) {
    for (const w of parsed) {
      const n = normLower(w);
      if (n) set.add(n);
    }
  }
  return set;
}

function exactArrayMatch(arr, expected) {
  return Array.isArray(arr) &&
    arr.length === expected.length &&
    arr.every((w, idx) => w === expected[idx]);
}

function main() {
  const legacyCasesPath = path.resolve(__dirname, "legacy_cases.json");
  if (!fs.existsSync(legacyCasesPath)) {
    console.error(`[FAIL] 缺少 legacy_cases.json: ${legacyCasesPath}`);
    process.exit(1);
  }

  const dictExclusionSet = loadDictExclusions(path.resolve(__dirname, "p61_dict_exclusions.json"));
  const bannedLeadsSet = loadOptionalBannedLeads(path.resolve(__dirname, "p61_banned_leads.json"));

  const reg200 = legacyEngine.ALL_200_CASES;
  if (!Array.isArray(reg200) || reg200.length !== 200) {
    console.error(`[FAIL] 回归集 ALL_200_CASES 条数异常: ${Array.isArray(reg200) ? reg200.length : "非数组"}`);
    process.exit(1);
  }
  const oldS53Gt = loadOldGt("output/s53/ground_truth.json", "s53");
  const oldS53gGt = loadOldGt("output/s53g/ground_truth.json", "s53g");
  const oldS53hGt = loadOldGt("output/s53h/ground_truth.json", "s53h");
  const oldS53iGt = loadOldGt("output/s53i/ground_truth.json", "s53i");
  const oldS53jGt = loadOldGt("output/s53j/ground_truth.json", "s53j");
  const oldS53kGt = loadOldGt("output/s53k/ground_truth.json", "s53k");
  const oldS53lGt = loadOldGt("output/s53l/ground_truth.json", "s53l");
  const oldS53mGt = loadOldGt("output/s53m/ground_truth.json", "s53m");
  const oldTitles = collectOldTitleSet([reg200, oldS53Gt, oldS53gGt, oldS53hGt, oldS53iGt, oldS53jGt, oldS53kGt, oldS53lGt, oldS53mGt]);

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
    ...collectLegacyFileTokens(legacyCasesPath)
  ]);

  const enFuncCandTokens = new Set(
    candidates.en.titleModClasses.func.map(normLower).filter(Boolean)
  );
  const enTitleHeadCandTokens = new Set(
    candidates.en.titleHeads.map(normLower).filter(Boolean)
  );
  const enDeptModCandTokens = new Set(
    candidates.en.deptModifiers.map(normLower).filter(Boolean)
  );
  const enDeptHeadCandTokens = new Set(
    candidates.en.deptHeads.map(normLower).filter(Boolean)
  );
  const enTitleCrossSet = new Set();

  const filtered = {};
  const unusedByLang = {};
  let hasShort = false;
  let exemptAdoptedCount = 0;

  console.log("=== P61 词池过滤计数报告（仅计数）===");

  // 四类固定豁免表之一/二/三：dict 6 词、rank 12 词、headsAll 107 词原样采用，不经 dictExclusions / oldPoolTokens 过滤
  const rawDict = candidates.en.titleModClasses.dict;
  const dictMatchesSpec = exactArrayMatch(rawDict, P61_DICT_LEADS);
  if (!dictMatchesSpec) hasShort = true;
  for (const w of P61_DICT_LEADS) {
    const tok = normLower(w);
    if (tok) enTitleCrossSet.add(tok);
  }
  exemptAdoptedCount += dictMatchesSpec ? P61_DICT_LEADS.length : 0;
  console.log(
    `[en] titleModClasses.dict (豁免固定): 候选=${Array.isArray(rawDict) ? rawDict.length : 0} / 目标=${P61_DICT_LEADS.length} / 采用=${dictMatchesSpec ? P61_DICT_LEADS.length : 0}${dictMatchesSpec ? "" : " SHORT"}`
  );

  const rawRank = candidates.en.titleModClasses.rank;
  const rankMatchesSpec = exactArrayMatch(rawRank, P61_RANK_LEADS);
  if (!rankMatchesSpec) hasShort = true;
  for (const w of P61_RANK_LEADS) {
    const tok = normLower(w);
    if (tok) enTitleCrossSet.add(tok);
  }
  exemptAdoptedCount += rankMatchesSpec ? P61_RANK_LEADS.length : 0;
  console.log(
    `[en] titleModClasses.rank (豁免固定): 候选=${Array.isArray(rawRank) ? rawRank.length : 0} / 目标=${P61_RANK_LEADS.length} / 采用=${rankMatchesSpec ? P61_RANK_LEADS.length : 0}${rankMatchesSpec ? "" : " SHORT"}`
  );

  const rawHeadsAll = candidates.en.titleHeads;
  const headsExactMatch = exactArrayMatch(rawHeadsAll, P61_HEADS_ALL);
  if (!headsExactMatch) hasShort = true;
  for (const w of P61_HEADS_ALL) {
    const tok = normLower(w);
    if (tok) enTitleCrossSet.add(tok);
  }
  exemptAdoptedCount += headsExactMatch ? P61_HEADS_ALL.length : 0;
  console.log(
    `[en] titleHeads (豁免固定): 候选=${Array.isArray(rawHeadsAll) ? rawHeadsAll.length : 0} / 目标=${P61_HEADS_ALL.length} / 采用=${headsExactMatch ? P61_HEADS_ALL.length : 0}${headsExactMatch ? "" : " SHORT"}`
  );

  for (const [lang, fieldTargets] of Object.entries(TARGETS)) {
    filtered[lang] = {};
    unusedByLang[lang] = {};
    if (lang === "en") {
      filtered.en.titleModClasses = {
        dict: P61_DICT_LEADS.slice(),
        rank: P61_RANK_LEADS.slice()
      };
      filtered.en.titleHeads = P61_HEADS_ALL.slice();
      filtered.en.titleModWeights = { ...candidates.en.titleModWeights };
    }

    if (P61_DEPT_SUFFIXES[lang]) {
      const rawSuffixes = candidates[lang].deptSuffixes;
      const suffixMatch = exactArrayMatch(rawSuffixes, P61_DEPT_SUFFIXES[lang]);
      if (!suffixMatch) hasShort = true;
      exemptAdoptedCount += suffixMatch ? P61_DEPT_SUFFIXES[lang].length : 0;
      filtered[lang].deptSuffixes = P61_DEPT_SUFFIXES[lang].slice();
      console.log(
        `[${lang}] deptSuffixes (豁免固定): 候选=${Array.isArray(rawSuffixes) ? rawSuffixes.length : 0} / 目标=${P61_DEPT_SUFFIXES[lang].length} / 采用=${suffixMatch ? P61_DEPT_SUFFIXES[lang].length : 0}${suffixMatch ? "" : " SHORT"}`
      );
    }

    for (const [fieldKey, target] of Object.entries(fieldTargets)) {
      let rawList;
      let extraForbidden = null;
      let crossSet = null;
      let extractField = fieldKey;
      let extraRejectFn = null;

      if (lang === "en" && fieldKey === "titleModClasses.lone") {
        rawList = candidates.en.titleModClasses.lone;
        extractField = "titleModifiers";
        extraForbidden = [enTitleHeadCandTokens, enDeptModCandTokens, enDeptHeadCandTokens, dictExclusionSet, bannedLeadsSet];
        crossSet = enTitleCrossSet;
        extraRejectFn = item => !/^[A-Z][a-z]{3,9}$/.test(String(item || ""));
      } else if (lang === "en" && fieldKey === "titleModClasses.func") {
        rawList = candidates.en.titleModClasses.func;
        extractField = "titleModifiers";
        extraForbidden = [enTitleHeadCandTokens, enDeptModCandTokens, enDeptHeadCandTokens, dictExclusionSet];
        crossSet = enTitleCrossSet;
        extraRejectFn = item => /\s/.test(String(item || "").trim());
      } else if (lang === "en" && fieldKey === "titleModClasses.level") {
        rawList = candidates.en.titleModClasses.level;
        extractField = "titleModifiers";
        extraForbidden = [enTitleHeadCandTokens, enFuncCandTokens, P61_RANK_LEADS_SET, dictExclusionSet];
        crossSet = enTitleCrossSet;
        extraRejectFn = item => {
          const parts = String(item || "").trim().split(/\s+/);
          return parts.some(p => {
            const np = normLower(p);
            return enTitleHeadCandTokens.has(np) || enFuncCandTokens.has(np) || P61_RANK_LEADS_SET.has(np);
          });
        };
      } else if (lang === "en" && (fieldKey === "deptModifiers" || fieldKey === "deptHeads")) {
        rawList = candidates.en[fieldKey];
        extraForbidden = enFuncCandTokens;
      } else if (lang === "en" && fieldKey === "addresses") {
        rawList = candidates.en.addresses;
        const phoneValidCount = rawList.filter(isValidEnAddrPhonePre).length;
        console.log(`en 地址电话前缀合格数 / 候选数: ${phoneValidCount} / ${rawList.length}`);
        extraRejectFn = item => !isValidEnAddrPhonePre(item);
      } else {
        rawList = candidates[lang][fieldKey];
      }

      const survivors = filterField(
        lang, extractField, rawList, oldPoolTokens, extraForbidden, crossSet, null, extraRejectFn
      );
      const adopted = survivors.slice(0, target);
      unusedByLang[lang][fieldKey] = survivors.slice(target);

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

      if (lang === "en" && fieldKey.startsWith("titleModClasses.")) {
        const cls = fieldKey.split(".")[1];
        filtered.en.titleModClasses[cls] = adopted;
      } else {
        filtered[lang][fieldKey] = adopted;
      }
    }
  }

  let totalTitleConflicts = 0;
  let totalTitleReplacements = 0;
  let totalTitleRemaining = 0;
  let totalExemptComboCount = 0;
  for (const lang of Object.keys(TARGETS)) {
    const res = resolveLangTitleCombos(lang, filtered[lang], unusedByLang[lang], oldTitles);
    totalTitleConflicts += res.initialConflicts;
    totalTitleReplacements += res.replacements;
    totalTitleRemaining += res.remainingConflicts;
    totalExemptComboCount += res.exemptComboCount || 0;
  }
  filtered.en.titleModifiers = [
    ...(filtered.en.titleModClasses.lone || []),
    ...(filtered.en.titleModClasses.func || []),
    ...(filtered.en.titleModClasses.level || []),
    ...(filtered.en.titleModClasses.rank || [])
  ];
  if (totalTitleRemaining > 0) hasShort = true;

  console.log(`豁免词采用数: ${exemptAdoptedCount}/143`);
  console.log(`职位整串豁免行数: ${totalExemptComboCount}`);
  console.log(
    `职位组合冲突 ${totalTitleConflicts} 对 / 替换词数 ${totalTitleReplacements} / 剩余冲突 ${totalTitleRemaining}${totalTitleRemaining > 0 ? " SHORT" : ""}`
  );

  if (hasShort) {
    console.error("[FAIL] 存在幸存数不足目标或固定表校验失败（SHORT），未写入输出文件");
    process.exit(1);
  }

  const outVocabPath = path.resolve(__dirname, "p61_vocab_filtered.json");
  const outEnClassesPath = path.resolve(__dirname, "p61_en_title_classes.json");
  fs.writeFileSync(outVocabPath, JSON.stringify(filtered, null, 2) + "\n", "utf-8");
  fs.writeFileSync(
    outEnClassesPath,
    JSON.stringify(
      {
        lone: filtered.en.titleModClasses.lone,
        dict: filtered.en.titleModClasses.dict,
        func: filtered.en.titleModClasses.func,
        level: filtered.en.titleModClasses.level,
        rank: filtered.en.titleModClasses.rank,
        headsAll: filtered.en.titleHeads,
        headsHigh: P61_HEADS_HIGH
      },
      null,
      2
    ) + "\n",
    "utf-8"
  );
  console.log("[PASS] 已写入 p61_vocab_filtered.json 与 p61_en_title_classes.json");
}

main();
