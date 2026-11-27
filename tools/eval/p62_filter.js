#!/usr/bin/env node
// P62 候选词池过滤脚本：剔除与旧词池重叠的条目，只输出计数，不打印任何词条

const fs = require("fs");
const path = require("path");
const candidates = require("./p62_candidates.js");
const oldLogic = require("./synth53_logic.js");
const oldGLogic = require("./synth53g_logic.js");
const oldHLogic = require("./synth53h_logic.js");
const oldILogic = require("./synth53i_logic.js");
const oldJLogic = require("./synth53j_logic.js");
const oldKLogic = require("./synth53k_logic.js");
const oldLLogic = require("./synth53l_logic.js");
const oldMLogic = require("./synth53m_logic.js");
const oldNLogic = require("./synth53n_logic.js");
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
const P62_HEADS_ALL = [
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

const P62_HEADS_HIGH = [
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
];
const P62_HEADS_HIGH_SET = new Set(P62_HEADS_HIGH.map(normLower));

const P62_DICT_LEADS = ["Centre", "Laboratory", "R&D", "HR", "IT", "Administration"];

const P62_RANK_LEADS = [
  "Senior", "Lead", "Associate", "Assistant", "Managing", "Executive",
  "Deputy", "Junior", "Staff", "Interim", "Acting", "Visiting"
];
const P62_RANK_LEADS_SET = new Set(P62_RANK_LEADS.map(normLower));

const P62_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman", "founder", "co-founder",
  "owner", "chairman", "chairwoman", "chairperson"
]);

const P62_DEPT_SUFFIXES = {
  en: ["2", "3", "4", "A", "B", "C"],
  "zh-CN": ["1", "2", "3", "A", "B", "I"],
  "zh-TW": ["1", "2", "3", "A", "B", "I"]
};

// P62 zh 固定表（闭类固定表豁免：全部原样采用，不过滤）
const P62_ZH_TITLE_HEAD_CLASSES = {
  "zh-CN": {
    mgmt: ["经理", "总监", "主管", "副经理", "副总监", "负责人"],
    exec: ["总经理", "副总经理", "总裁", "副总裁", "董事长", "执行董事", "合伙人", "首席执行官"],
    pro: ["工程师", "设计师", "顾问", "分析师", "专员", "会计师", "律师", "研究员", "架构师", "讲师"],
    rank: ["主任", "副主任", "科长", "处长", "部长", "组长", "所长", "院长", "副处长", "副科长"],
    st58: ["站长", "队长", "领队", "副站长", "副队长"]
  },
  "zh-TW": {
    mgmt: ["經理", "總監", "主管", "副理", "協理", "負責人"],
    exec: ["總經理", "副總經理", "總裁", "副總裁", "董事長", "執行董事", "合夥人", "執行長"],
    pro: ["工程師", "設計師", "顧問", "分析師", "專員", "會計師", "律師", "研究員", "架構師", "講師"],
    rank: ["主任", "副主任", "科長", "處長", "部長", "組長", "所長", "院長", "副處長", "課長"],
    st58: ["站長", "隊長", "領隊", "副站長", "副隊長"]
  }
};

const P62_ZH_DEPT_HEAD_CLASSES = {
  "zh-CN": {
    single: ["部", "处", "科", "室", "组", "队", "站", "办"],
    compound: ["中心", "事业部", "办公室", "研究院", "研究所", "工作室", "科室", "办公厅", "委员会", "项目组"]
  },
  "zh-TW": {
    single: ["部", "處", "科", "室", "組", "課", "隊", "站", "辦"],
    compound: ["中心", "事業部", "辦公室", "研究院", "研究所", "工作室", "科室", "辦公廳", "委員會", "專案組"]
  }
};

function buildZhLastNames(pairs) {
  return pairs.map(([t, r], idx) => ({ t, r, w: idx < 20 ? 3 : (idx < 60 ? 2 : 1) }));
}

const P62_ZH_LAST_NAMES = {
  "zh-CN": buildZhLastNames([
    ["王", "wang"], ["李", "li"], ["张", "zhang"], ["刘", "liu"], ["陈", "chen"],
    ["杨", "yang"], ["黄", "huang"], ["赵", "zhao"], ["吴", "wu"], ["周", "zhou"],
    ["徐", "xu"], ["孙", "sun"], ["马", "ma"], ["朱", "zhu"], ["胡", "hu"],
    ["郭", "guo"], ["何", "he"], ["林", "lin"], ["高", "gao"], ["罗", "luo"],
    ["郑", "zheng"], ["梁", "liang"], ["谢", "xie"], ["宋", "song"], ["唐", "tang"],
    ["许", "xu"], ["韩", "han"], ["邓", "deng"], ["冯", "feng"], ["曹", "cao"],
    ["彭", "peng"], ["曾", "zeng"], ["肖", "xiao"], ["田", "tian"], ["董", "dong"],
    ["潘", "pan"], ["袁", "yuan"], ["蔡", "cai"], ["蒋", "jiang"], ["余", "yu"],
    ["于", "yu"], ["杜", "du"], ["叶", "ye"], ["程", "cheng"], ["魏", "wei"],
    ["苏", "su"], ["吕", "lv"], ["丁", "ding"], ["任", "ren"], ["卢", "lu"],
    ["姚", "yao"], ["沈", "shen"], ["钟", "zhong"], ["姜", "jiang"], ["崔", "cui"],
    ["谭", "tan"], ["陆", "lu"], ["范", "fan"], ["汪", "wang"], ["廖", "liao"],
    ["石", "shi"], ["金", "jin"], ["韦", "wei"], ["贾", "jia"], ["夏", "xia"],
    ["付", "fu"], ["方", "fang"], ["邹", "zou"], ["熊", "xiong"], ["白", "bai"],
    ["孟", "meng"], ["秦", "qin"], ["邱", "qiu"], ["侯", "hou"], ["江", "jiang"],
    ["尹", "yin"], ["薛", "xue"], ["闫", "yan"], ["段", "duan"], ["雷", "lei"],
    ["龙", "long"], ["黎", "li"], ["史", "shi"], ["陶", "tao"], ["贺", "he"],
    ["毛", "mao"], ["郝", "hao"], ["顾", "gu"], ["龚", "gong"], ["邵", "shao"],
    ["万", "wan"], ["覃", "qin"], ["武", "wu"], ["钱", "qian"], ["戴", "dai"],
    ["严", "yan"], ["欧", "ou"], ["莫", "mo"], ["孔", "kong"], ["向", "xiang"]
  ]),
  "zh-TW": buildZhLastNames([
    ["陳", "chen"], ["林", "lin"], ["黃", "huang"], ["張", "zhang"], ["李", "li"],
    ["王", "wang"], ["吳", "wu"], ["劉", "liu"], ["蔡", "cai"], ["楊", "yang"],
    ["許", "xu"], ["鄭", "zheng"], ["謝", "xie"], ["洪", "hong"], ["郭", "guo"],
    ["邱", "qiu"], ["曾", "zeng"], ["廖", "liao"], ["賴", "lai"], ["徐", "xu"],
    ["周", "zhou"], ["葉", "ye"], ["蘇", "su"], ["莊", "zhuang"], ["呂", "lv"],
    ["江", "jiang"], ["何", "he"], ["蕭", "xiao"], ["羅", "luo"], ["高", "gao"],
    ["潘", "pan"], ["簡", "jian"], ["朱", "zhu"], ["鍾", "zhong"], ["游", "you"],
    ["彭", "peng"], ["詹", "zhan"], ["胡", "hu"], ["施", "shi"], ["沈", "shen"],
    ["余", "yu"], ["盧", "lu"], ["梁", "liang"], ["趙", "zhao"], ["顏", "yan"],
    ["柯", "ke"], ["翁", "weng"], ["魏", "wei"], ["孫", "sun"], ["戴", "dai"],
    ["范", "fan"], ["方", "fang"], ["宋", "song"], ["鄧", "deng"], ["杜", "du"],
    ["傅", "fu"], ["侯", "hou"], ["曹", "cao"], ["薛", "xue"], ["丁", "ding"],
    ["卓", "zhuo"], ["阮", "ruan"], ["馬", "ma"], ["董", "dong"], ["温", "wen"],
    ["唐", "tang"], ["藍", "lan"], ["石", "shi"], ["蔣", "jiang"], ["古", "gu"],
    ["紀", "ji"], ["姚", "yao"], ["連", "lian"], ["馮", "feng"], ["歐", "ou"],
    ["程", "cheng"], ["湯", "tang"], ["田", "tian"], ["康", "kang"], ["姜", "jiang"],
    ["白", "bai"], ["汪", "wang"], ["鄒", "zou"], ["尤", "you"], ["巫", "wu"],
    ["黎", "li"], ["涂", "tu"], ["龔", "gong"], ["嚴", "yan"], ["韓", "han"],
    ["袁", "yuan"], ["金", "jin"], ["童", "tong"], ["陸", "lu"], ["夏", "xia"],
    ["柳", "liu"], ["邵", "shao"], ["孔", "kong"], ["倪", "ni"], ["包", "bao"]
  ])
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
    firstNames: 32,
    enFirstNames: 14,
    companies: 22,
    deptModifiers: 16,
    titleModifiers: 12,
    bilingualTitles: 9,
    slogans: 6,
    addresses: 9
  },
  "zh-TW": {
    firstNames: 32,
    enFirstNames: 14,
    companies: 22,
    deptModifiers: 16,
    titleModifiers: 12,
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

function collectOldDeptSet(lists) {
  const oldDepts = new Set();
  for (const list of lists) {
    for (const item of list) {
      const e = item.expected || {};
      if (e.department) {
        const nd = normLower(e.department);
        if (nd) oldDepts.add(nd);
      }
    }
  }
  return oldDepts;
}

function collectOldNameSet(lists) {
  const oldNames = new Set();
  for (const list of lists) {
    for (const item of list) {
      const e = item.expected || {};
      const n1 = normLower(`${e.lastName || ""}${e.firstName || ""}`);
      const n2 = normLower(`${e.firstName || ""}${e.lastName || ""}`);
      if (n1) oldNames.add(n1);
      if (n2) oldNames.add(n2);
    }
  }
  return oldNames;
}

/**
 * 消除单个语言下已采用修饰词/前导与中心词组合出的整串职位与旧职位集的碰撞。
 * - ja：优先替换中心词，其次替换修饰词。
 * - zh-CN/zh-TW：exec 类整串豁免旧职位比对并计数；其余类固定词尾不替换，只替换修饰词。
 * - en：plain / rank / dict 三类整串豁免旧库整串比对（统计豁免行数并打印）；
 *   rankFunc / func / level / lone 四类仍严格零重复，冲突时优先替换 func/level/lone 词，不得修改 headsAll/rank/dict。
 */
function resolveLangTitleCombos(lang, langFiltered, langUnused, oldTitles) {
  if (lang === "en") {
    const headsAll = langFiltered.titleHeads;
    const headsNonHigh = headsAll.filter(h => !P62_HEADS_HIGH_SET.has(normLower(h)));
    const rankHeads = headsAll.filter(h => !P62_RANK_BANNED_HEADS_SET.has(normLower(h)));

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
      exemptComboCount,
      zhExemptComboCount: 0
    };
  }

  if (lang === "zh-CN" || lang === "zh-TW") {
    const execHeads = (langFiltered.titleHeadClasses && langFiltered.titleHeadClasses.exec) || [];
    const execSet = new Set(execHeads.map(normLower));
    let zhExemptComboCount = 0;
    for (const h of execHeads) {
      if (oldTitles.has(normLower(h))) zhExemptComboCount++;
    }

    const nonExecHeads = langFiltered.titleHeads.filter(h => !execSet.has(normLower(h)));
    const mods = langFiltered.titleModifiers;
    const unusedMods = langUnused.titleModifiers;

    const findConflicts = () => {
      const out = [];
      for (let modIdx = 0; modIdx < mods.length; modIdx++) {
        for (const head of nonExecHeads) {
          if (oldTitles.has(normLower(`${mods[modIdx]}${head}`))) {
            out.push({ modIdx });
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
      exemptComboCount: 0,
      zhExemptComboCount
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
    exemptComboCount: 0,
    zhExemptComboCount: 0
  };
}

function resolveZhDeptCombos(langFiltered, langUnused, oldDepts) {
  const heads = langFiltered.deptHeads || [];
  const suffixes = langFiltered.deptSuffixes || [];
  const mods = langFiltered.deptModifiers || [];
  const unusedMods = langUnused.deptModifiers || [];

  const findConflicts = () => {
    const out = [];
    for (let modIdx = 0; modIdx < mods.length; modIdx++) {
      for (const head of heads) {
        if (oldDepts.has(normLower(`${mods[modIdx]}${head}`))) {
          out.push({ modIdx });
          continue;
        }
        for (const suf of suffixes) {
          if (oldDepts.has(normLower(`${mods[modIdx]}${head}${suf}`))) {
            out.push({ modIdx });
            break;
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
    remainingConflicts: findConflicts().length
  };
}

function resolveZhNameCombos(langFiltered, langUnused, oldNames) {
  const lastNames = langFiltered.lastNames || [];
  const firstNames = langFiltered.firstNames || [];
  const unusedFirst = langUnused.firstNames || [];

  const findConflicts = () => {
    const out = [];
    for (let fnIdx = 0; fnIdx < firstNames.length; fnIdx++) {
      const fnText = typeof firstNames[fnIdx] === "string" ? firstNames[fnIdx] : firstNames[fnIdx].t;
      for (const ln of lastNames) {
        const lnText = typeof ln === "string" ? ln : ln.t;
        if (oldNames.has(normLower(`${lnText}${fnText}`)) || oldNames.has(normLower(`${fnText}${lnText}`))) {
          out.push({ fnIdx });
          break;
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
      if (unusedFirst.length > 0) {
        firstNames[c.fnIdx] = unusedFirst.shift();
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

function loadDictExclusions(exclPath) {
  if (!fs.existsSync(exclPath)) {
    console.error(`[FAIL] 缺少 p62_dict_exclusions.json: ${exclPath}`);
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

  const dictExclusionSet = loadDictExclusions(path.resolve(__dirname, "p62_dict_exclusions.json"));
  const bannedLeadsSet = loadOptionalBannedLeads(path.resolve(__dirname, "p62_banned_leads.json"));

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
  const oldS53nGt = loadOldGt("output/s53n/ground_truth.json", "s53n");
  const oldGtLists = [reg200, oldS53Gt, oldS53gGt, oldS53hGt, oldS53iGt, oldS53jGt, oldS53kGt, oldS53lGt, oldS53mGt, oldS53nGt];
  const oldTitles = collectOldTitleSet(oldGtLists);
  const oldDepts = collectOldDeptSet(oldGtLists);
  const oldNames = collectOldNameSet(oldGtLists);

  const oldPoolTokens = new Set([
    ...collectS53VocabTokens(oldLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldGLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldHLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldILogic.S53_VOCAB),
    ...collectS53VocabTokens(oldJLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldKLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldLLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldMLogic.S53_VOCAB),
    ...collectS53VocabTokens(oldNLogic.S53_VOCAB),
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

  console.log("=== P62 词池过滤计数报告（仅计数）===");

  // 四类固定豁免表之一/二/三：dict 6 词、rank 12 词、headsAll 107 词原样采用，不经 dictExclusions / oldPoolTokens 过滤
  const rawDict = candidates.en.titleModClasses.dict;
  const dictMatchesSpec = exactArrayMatch(rawDict, P62_DICT_LEADS);
  if (!dictMatchesSpec) hasShort = true;
  for (const w of P62_DICT_LEADS) {
    const tok = normLower(w);
    if (tok) enTitleCrossSet.add(tok);
  }
  exemptAdoptedCount += dictMatchesSpec ? P62_DICT_LEADS.length : 0;
  console.log(
    `[en] titleModClasses.dict (豁免固定): 候选=${Array.isArray(rawDict) ? rawDict.length : 0} / 目标=${P62_DICT_LEADS.length} / 采用=${dictMatchesSpec ? P62_DICT_LEADS.length : 0}${dictMatchesSpec ? "" : " SHORT"}`
  );

  const rawRank = candidates.en.titleModClasses.rank;
  const rankMatchesSpec = exactArrayMatch(rawRank, P62_RANK_LEADS);
  if (!rankMatchesSpec) hasShort = true;
  for (const w of P62_RANK_LEADS) {
    const tok = normLower(w);
    if (tok) enTitleCrossSet.add(tok);
  }
  exemptAdoptedCount += rankMatchesSpec ? P62_RANK_LEADS.length : 0;
  console.log(
    `[en] titleModClasses.rank (豁免固定): 候选=${Array.isArray(rawRank) ? rawRank.length : 0} / 目标=${P62_RANK_LEADS.length} / 采用=${rankMatchesSpec ? P62_RANK_LEADS.length : 0}${rankMatchesSpec ? "" : " SHORT"}`
  );

  const rawHeadsAll = candidates.en.titleHeads;
  const headsExactMatch = exactArrayMatch(rawHeadsAll, P62_HEADS_ALL);
  if (!headsExactMatch) hasShort = true;
  for (const w of P62_HEADS_ALL) {
    const tok = normLower(w);
    if (tok) enTitleCrossSet.add(tok);
  }
  exemptAdoptedCount += headsExactMatch ? P62_HEADS_ALL.length : 0;
  console.log(
    `[en] titleHeads (豁免固定): 候选=${Array.isArray(rawHeadsAll) ? rawHeadsAll.length : 0} / 目标=${P62_HEADS_ALL.length} / 采用=${headsExactMatch ? P62_HEADS_ALL.length : 0}${headsExactMatch ? "" : " SHORT"}`
  );

  for (const [lang, fieldTargets] of Object.entries(TARGETS)) {
    filtered[lang] = {};
    unusedByLang[lang] = {};
    if (lang === "en") {
      filtered.en.titleModClasses = {
        dict: P62_DICT_LEADS.slice(),
        rank: P62_RANK_LEADS.slice()
      };
      filtered.en.titleHeads = P62_HEADS_ALL.slice();
      filtered.en.titleModWeights = { ...candidates.en.titleModWeights };
    }

    if (lang === "zh-CN" || lang === "zh-TW") {
      const thClasses = P62_ZH_TITLE_HEAD_CLASSES[lang];
      const dhClasses = P62_ZH_DEPT_HEAD_CLASSES[lang];
      const zhTitleHeadClasses = {
        mgmt: thClasses.mgmt.slice(),
        exec: thClasses.exec.slice(),
        pro: thClasses.pro.slice(),
        rank: thClasses.rank.slice(),
        st58: thClasses.st58.slice()
      };
      const zhTitleHeads = [
        ...zhTitleHeadClasses.mgmt,
        ...zhTitleHeadClasses.exec,
        ...zhTitleHeadClasses.pro,
        ...zhTitleHeadClasses.rank,
        ...zhTitleHeadClasses.st58
      ];
      const zhDeptHeadClasses = {
        single: dhClasses.single.slice(),
        compound: dhClasses.compound.slice()
      };
      const zhDeptHeads = [
        ...zhDeptHeadClasses.single,
        ...zhDeptHeadClasses.compound
      ];
      const zhLastNames = P62_ZH_LAST_NAMES[lang].map(item => ({ ...item }));

      const seenTitleHeads = zhTitleHeads.filter(h => oldPoolTokens.has(normLower(h)));
      const seenDeptHeads = zhDeptHeads.filter(h => oldPoolTokens.has(normLower(h)));
      const seenLastNames = zhLastNames
        .map(item => item.t)
        .filter(t => oldPoolTokens.has(normLower(t)));

      filtered[lang].titleHeadClasses = zhTitleHeadClasses;
      filtered[lang].titleHeads = zhTitleHeads;
      filtered[lang].deptHeadClasses = zhDeptHeadClasses;
      filtered[lang].deptHeads = zhDeptHeads;
      filtered[lang].lastNames = zhLastNames;
      filtered[lang].seenHeads = [...new Set([...seenTitleHeads, ...seenDeptHeads])];
      filtered[lang].seenLastNames = seenLastNames;

      console.log(
        `[${lang}] 固定表采用 职位词尾=${zhTitleHeads.length} 部门词尾=${zhDeptHeads.length} 姓=${zhLastNames.length}`
      );
      console.log(
        `[${lang}] 固定表旧池重合计数: 职位词尾 旧见=${seenTitleHeads.length}/新见=${zhTitleHeads.length - seenTitleHeads.length}, ` +
        `部门词尾 旧见=${seenDeptHeads.length}/新见=${zhDeptHeads.length - seenDeptHeads.length}, ` +
        `姓 旧见=${seenLastNames.length}/新见=${zhLastNames.length - seenLastNames.length}`
      );
    }

    if (P62_DEPT_SUFFIXES[lang]) {
      const rawSuffixes = candidates[lang].deptSuffixes;
      const suffixMatch = exactArrayMatch(rawSuffixes, P62_DEPT_SUFFIXES[lang]);
      if (!suffixMatch) hasShort = true;
      exemptAdoptedCount += suffixMatch ? P62_DEPT_SUFFIXES[lang].length : 0;
      filtered[lang].deptSuffixes = P62_DEPT_SUFFIXES[lang].slice();
      console.log(
        `[${lang}] deptSuffixes (豁免固定): 候选=${Array.isArray(rawSuffixes) ? rawSuffixes.length : 0} / 目标=${P62_DEPT_SUFFIXES[lang].length} / 采用=${suffixMatch ? P62_DEPT_SUFFIXES[lang].length : 0}${suffixMatch ? "" : " SHORT"}`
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
        extraForbidden = [enTitleHeadCandTokens, enFuncCandTokens, P62_RANK_LEADS_SET, dictExclusionSet];
        crossSet = enTitleCrossSet;
        extraRejectFn = item => {
          const parts = String(item || "").trim().split(/\s+/);
          return parts.some(p => {
            const np = normLower(p);
            return enTitleHeadCandTokens.has(np) || enFuncCandTokens.has(np) || P62_RANK_LEADS_SET.has(np);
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
  let totalZhExemptComboCount = 0;
  for (const lang of Object.keys(TARGETS)) {
    const res = resolveLangTitleCombos(lang, filtered[lang], unusedByLang[lang], oldTitles);
    totalTitleConflicts += res.initialConflicts;
    totalTitleReplacements += res.replacements;
    totalTitleRemaining += res.remainingConflicts;
    totalExemptComboCount += res.exemptComboCount || 0;
    totalZhExemptComboCount += res.zhExemptComboCount || 0;
  }

  let totalDeptConflicts = 0;
  let totalDeptReplacements = 0;
  let totalDeptRemaining = 0;
  let totalNameConflicts = 0;
  let totalNameReplacements = 0;
  let totalNameRemaining = 0;
  for (const zhLang of ["zh-CN", "zh-TW"]) {
    const deptRes = resolveZhDeptCombos(filtered[zhLang], unusedByLang[zhLang], oldDepts);
    totalDeptConflicts += deptRes.initialConflicts;
    totalDeptReplacements += deptRes.replacements;
    totalDeptRemaining += deptRes.remainingConflicts;

    const nameRes = resolveZhNameCombos(filtered[zhLang], unusedByLang[zhLang], oldNames);
    totalNameConflicts += nameRes.initialConflicts;
    totalNameReplacements += nameRes.replacements;
    totalNameRemaining += nameRes.remainingConflicts;
  }

  filtered.en.titleModifiers = [
    ...(filtered.en.titleModClasses.lone || []),
    ...(filtered.en.titleModClasses.func || []),
    ...(filtered.en.titleModClasses.level || []),
    ...(filtered.en.titleModClasses.rank || [])
  ];
  if (totalTitleRemaining > 0 || totalDeptRemaining > 0 || totalNameRemaining > 0) hasShort = true;

  console.log(`豁免词采用数: ${exemptAdoptedCount}/143`);
  console.log(`职位整串豁免行数: ${totalExemptComboCount}`);
  console.log(`zh 职位整串豁免行数: ${totalZhExemptComboCount}`);
  console.log(
    `职位组合冲突 ${totalTitleConflicts} 对 / 替换词数 ${totalTitleReplacements} / 剩余冲突 ${totalTitleRemaining}${totalTitleRemaining > 0 ? " SHORT" : ""}`
  );
  console.log(
    `zh 部门组合冲突 ${totalDeptConflicts} 对 / 替换词数 ${totalDeptReplacements} / 剩余冲突 ${totalDeptRemaining}${totalDeptRemaining > 0 ? " SHORT" : ""}`
  );
  console.log(
    `zh 姓名组合冲突 ${totalNameConflicts} 对 / 替换词数 ${totalNameReplacements} / 剩余冲突 ${totalNameRemaining}${totalNameRemaining > 0 ? " SHORT" : ""}`
  );

  if (hasShort) {
    console.error("[FAIL] 存在幸存数不足目标或固定表校验失败（SHORT），未写入输出文件");
    process.exit(1);
  }

  const outVocabPath = path.resolve(__dirname, "p62_vocab_filtered.json");
  const outEnClassesPath = path.resolve(__dirname, "p62_en_title_classes.json");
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
        headsHigh: P62_HEADS_HIGH
      },
      null,
      2
    ) + "\n",
    "utf-8"
  );
  console.log("[PASS] 已写入 p62_vocab_filtered.json 与 p62_en_title_classes.json");
}

main();
