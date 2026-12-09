// P53l 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53l.js tools/eval/output/s53l
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53l.js tools/eval/output/s53l

const S53_SEEDS = {
  l: 5365,
  shuffle: 5366
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["l"];
const S53_SET_QUOTAS = { l: 150 }; // 每语言 150，合计 600

const S53_SEEN_TEMPLATES_COMMON = [
  "S53_T1_LEFT_BAR",
  "S53_T2_TOP_BAND",
  "S53_T3_CENTER_CLEAN",
  "S53_T4_RIGHT_ACCENT",
  "S53_T5_SPLIT_PANEL",
  "S53_T6_HERO_HEADER"
];
const S53_UNSEEN_TEMPLATE = "S53_T7_UNSEEN_CORNER";
const S53_JA_VERTICAL_TEMPLATE = "S53_T8_JA_VERTICAL";
const S53_ALL_TEMPLATES = [
  ...S53_SEEN_TEMPLATES_COMMON,
  S53_UNSEEN_TEMPLATE,
  S53_JA_VERTICAL_TEMPLATE
];

const S53_ALL_FEATURES = [
  "bilingual",
  "dept_title_one_line",
  "title_only",
  "title_before_dept",
  "multi_title",
  "name_middle_initial",
  "name_all_caps",
  "zh_with_en_name",
  "company_no_suffix",
  "company_hero",
  "multi_phone",
  "addr_two_lines",
  "with_url"
];

const S53_APPLICABLE_FEATURES = {
  ja: [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  en: [
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "name_middle_initial",
    "name_all_caps",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  "zh-CN": [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "zh_with_en_name",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  "zh-TW": [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "zh_with_en_name",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ]
};

const S53_ALLOWED_PHONE_PREFIXES = {
  ja: ["03-", "06-", "052-", "092-", "045-", "011-", "090-", "080-", "070-", "+81 "],
  "zh-CN": ["010-", "021-", "0755-", "0571-", "028-", "020-", "025-", "+86 "],
  "zh-TW": ["+886 2 ", "+886 3 ", "+886 4 ", "+886 7 ", "+886 9", "+852 "],
  en: ["+1 ", "+44 ", "+65 "]
};

function createRng(seed) {
  let s = seed >>> 0;
  return function rng() {
    let t = (s += 0x6d2b79f5);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function pickFrom(rng, arr) {
  return arr[Math.floor(rng() * arr.length)];
}

function shuffleWithRng(rng, arr) {
  const copy = arr.slice();
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    const tmp = copy[i];
    copy[i] = copy[j];
    copy[j] = tmp;
  }
  return copy;
}

const S53_PALETTES = [
  { bg: "#ffffff", primary: "#172536", secondary: "#475569", accent: "#1d4ed8", brandBg: "#f1f5f9", brandText: "#0f172a" },
  { bg: "#fcfcfb", primary: "#1f2937", secondary: "#4b5563", accent: "#0f766e", brandBg: "#e2e8f0", brandText: "#111827" },
  { bg: "#ffffff", primary: "#0f172a", secondary: "#334155", accent: "#b45309", brandBg: "#1e293b", brandText: "#f8fafc" },
  { bg: "#f8fafc", primary: "#0c4a6e", secondary: "#334155", accent: "#0284c7", brandBg: "#e0f2fe", brandText: "#0c4a6e" },
  { bg: "#ffffff", primary: "#1e1b4b", secondary: "#3730a3", accent: "#4338ca", brandBg: "#312e81", brandText: "#ffffff" },
  { bg: "#faf9f6", primary: "#27272a", secondary: "#52525b", accent: "#be123c", brandBg: "#f4f4f5", brandText: "#18181b" }
];

// 全新封存词库（与 s53、synthesizer_logic、legacy_cases 零交集，不分 shared/unseen）
const S53_VOCAB = /*P58_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "徳永",
        "r": "tokunaga"
      },
      {
        "t": "菊池",
        "r": "kikuchi"
      },
      {
        "t": "吉岡",
        "r": "yoshioka"
      },
      {
        "t": "樋口",
        "r": "higuchi"
      },
      {
        "t": "宇佐美",
        "r": "usami"
      },
      {
        "t": "小笠原",
        "r": "ogasawara"
      },
      {
        "t": "岩田",
        "r": "iwata"
      },
      {
        "t": "松下",
        "r": "matsushita"
      },
      {
        "t": "安達",
        "r": "adachi"
      },
      {
        "t": "山内",
        "r": "yamauchi"
      },
      {
        "t": "野田",
        "r": "noda"
      },
      {
        "t": "高野",
        "r": "takano"
      },
      {
        "t": "関根",
        "r": "sekine"
      },
      {
        "t": "本間",
        "r": "honma"
      },
      {
        "t": "岩本",
        "r": "iwamoto"
      },
      {
        "t": "萩原",
        "r": "hagiwara"
      },
      {
        "t": "津田",
        "r": "tsuda"
      },
      {
        "t": "細川",
        "r": "hosokawa"
      },
      {
        "t": "奥田",
        "r": "okuda"
      },
      {
        "t": "森本",
        "r": "morimoto"
      },
      {
        "t": "児玉",
        "r": "kodama"
      },
      {
        "t": "角田",
        "r": "tsunoda"
      },
      {
        "t": "水谷",
        "r": "mizutani"
      },
      {
        "t": "竹田",
        "r": "takeda"
      },
      {
        "t": "笠原",
        "r": "kasahara"
      },
      {
        "t": "植村",
        "r": "uemura"
      },
      {
        "t": "堀田",
        "r": "hotta"
      },
      {
        "t": "平井",
        "r": "hirai"
      },
      {
        "t": "根本",
        "r": "nemoto"
      },
      {
        "t": "小倉",
        "r": "ogura"
      },
      {
        "t": "堤",
        "r": "tsutsumi"
      },
      {
        "t": "大城",
        "r": "oshiro"
      }
    ],
    "firstNames": [
      {
        "t": "隆志",
        "r": "takashi"
      },
      {
        "t": "康弘",
        "r": "yasuhiro"
      },
      {
        "t": "敏雄",
        "r": "toshio"
      },
      {
        "t": "光男",
        "r": "mitsuo"
      },
      {
        "t": "重雄",
        "r": "shigeo"
      },
      {
        "t": "清志",
        "r": "kiyoshi"
      },
      {
        "t": "義雄",
        "r": "yoshio"
      },
      {
        "t": "昭彦",
        "r": "akihiko"
      },
      {
        "t": "忠男",
        "r": "tadao"
      },
      {
        "t": "信夫",
        "r": "nobuo"
      },
      {
        "t": "幸男",
        "r": "yukio"
      },
      {
        "t": "邦彦",
        "r": "kunihiko"
      },
      {
        "t": "文男",
        "r": "fumio"
      },
      {
        "t": "治郎",
        "r": "jiro"
      },
      {
        "t": "栄一",
        "r": "eiichi"
      },
      {
        "t": "芳雄",
        "r": "yoshio"
      },
      {
        "t": "久夫",
        "r": "hisao"
      },
      {
        "t": "春男",
        "r": "haruo"
      },
      {
        "t": "秋夫",
        "r": "akio"
      },
      {
        "t": "夏樹",
        "r": "natsuki"
      },
      {
        "t": "冬彦",
        "r": "fuyuhiko"
      },
      {
        "t": "和弘",
        "r": "kazuhiro"
      },
      {
        "t": "裕二",
        "r": "yuji"
      },
      {
        "t": "達郎",
        "r": "tatsuro"
      },
      {
        "t": "浩史",
        "r": "hiroshi"
      },
      {
        "t": "伸二",
        "r": "shinji"
      },
      {
        "t": "翔平",
        "r": "shohei"
      },
      {
        "t": "聡史",
        "r": "satoshi"
      },
      {
        "t": "孝行",
        "r": "takayuki"
      },
      {
        "t": "道夫",
        "r": "michio"
      },
      {
        "t": "正明",
        "r": "masaaki"
      },
      {
        "t": "博明",
        "r": "hiroaki"
      }
    ],
    "companies": [
      {
        "base": "桜丘精工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Sakuragaoka Precision Co., Ltd.",
        "domain": "sakuragaoka-prec.jp"
      },
      {
        "base": "白峰工業",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shiramine Industries Inc.",
        "domain": "shiramine-ind.jp"
      },
      {
        "base": "暁計測機器",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Akatsuki Instruments Corp.",
        "domain": "akatsuki-inst.jp"
      },
      {
        "base": "翠風電設",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Suifu Electrical Works Ltd.",
        "domain": "suifu-elec.jp"
      },
      {
        "base": "常盤合成化学",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Tokiwa Synthetic Chemical Inc.",
        "domain": "tokiwa-chem.jp"
      },
      {
        "base": "若葉輸送機",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Wakaba Transport Systems Ltd.",
        "domain": "wakaba-trans.jp"
      },
      {
        "base": "清流光学",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Seiryu Optics Co., Ltd.",
        "domain": "seiryu-opt.jp"
      },
      {
        "base": "高嶺情報技研",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Takamine Info Tech Lab Inc.",
        "domain": "takamine-it.jp"
      },
      {
        "base": "富士見建材",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Fujimi Building Materials Ltd.",
        "domain": "fujimi-bm.jp"
      },
      {
        "base": "青葉電子部品",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Aoba Electronics Parts Corp.",
        "domain": "aoba-ep.jp"
      },
      {
        "base": "松風製作所",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Matsukaze Mfg. Works Ltd.",
        "domain": "matsukaze-mfg.jp"
      },
      {
        "base": "朝霧バイオ",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Asagiri Bio Solutions Inc.",
        "domain": "asagiri-bio.jp"
      },
      {
        "base": "武蔵野空調",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Musashino HVAC Systems Ltd.",
        "domain": "musashino-hvac.jp"
      },
      {
        "base": "春野繊維",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Haruno Textile Co., Ltd.",
        "domain": "haruno-tex.jp"
      },
      {
        "base": "新星金属",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shinsei Metals Corp.",
        "domain": "shinsei-metals.jp"
      },
      {
        "base": "東雲エンジニアリング",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Shinonome Engineering Inc.",
        "domain": "shinonome-eng.jp"
      },
      {
        "base": "瑞穂物流",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Mizuho Logistics Co., Ltd.",
        "domain": "mizuho-logi.jp"
      },
      {
        "base": "千歳環境設備",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Chitose Eco Equipment Corp.",
        "domain": "chitose-eco.jp"
      },
      {
        "base": "桔梗包装資材",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kikyo Packaging Co., Ltd.",
        "domain": "kikyo-pack.jp"
      },
      {
        "base": "萩原鉄工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Hagiwara Ironworks Inc.",
        "domain": "hagiwara-iron.jp"
      },
      {
        "base": "鳴門水産加工",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Naruto Marine Foods Ltd.",
        "domain": "naruto-foods.jp"
      },
      {
        "base": "筑波計測",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Tsukuba Metrology Corp.",
        "domain": "tsukuba-met.jp"
      }
    ],
    "deptModifiers": [
      "広域営業",
      "首都圏",
      "関西支社",
      "中部統括",
      "九州支社",
      "東北支社",
      "北海道",
      "北陸",
      "中国四国",
      "代理店",
      "特約店",
      "直販"
    ],
    "deptHeads": [
      "統括室",
      "第一課",
      "第二課",
      "開発室",
      "管理課",
      "支援センター",
      "技術課"
    ],
    "titleModifiers": [
      "客員",
      "嘱託",
      "兼任",
      "マスター",
      "シニアマネージャー",
      "エリア",
      "ブロック",
      "グローバル"
    ],
    "titleHeads": [
      "調査役",
      "副理事",
      "専門職",
      "指導員",
      "デベロッパー",
      "トレーナー",
      "エバンジェリスト",
      "ファシリテーター",
      "ネゴシエーター"
    ],
    "bilingualTitles": [
      "Senior Technical Fellow",
      "Lead Systems Consultant",
      "Principal Field Advisor",
      "Deputy Plant Director",
      "Associate Research Analyst",
      "Executive Account Liaison",
      "Staff Reliability Specialist",
      "Managing Project Planner",
      "Senior Procurement Lead",
      "Director of Plant Engineering"
    ],
    "slogans": [
      "現場に寄り添う精密品質",
      "地域とともに歩むものづくり",
      "安全と信頼のモノづくり基盤",
      "次世代の産業インフラを支える",
      "誠実な対話と確実な実装",
      "明日を創る確かな計測技術"
    ],
    "addresses": [
      {
        "line1": "〒105-0001 東京都港区虎ノ門1-17-1",
        "line2": "虎ノ門ヒルズビジネスタワー15F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒100-0005 東京都千代田区丸の内2-7-2",
        "line2": "JPタワー21F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒160-0023 東京都新宿区西新宿2-6-1",
        "line2": "新宿住友ビル32F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒141-0032 東京都品川区大崎1-11-1",
        "line2": "ゲートシティ大崎ウエストタワー14F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒104-0061 東京都中央区銀座6-10-1",
        "line2": "GINZA SIX 12F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒107-0052 東京都港区赤坂9-7-1",
        "line2": "ミッドタウン・タワー29F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒106-6101 東京都港区六本木6-10-1",
        "line2": "六本木ヒルズ森タワー34F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒170-6001 東京都豊島区東池袋3-1-1",
        "line2": "サンシャイン60 40F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒153-0061 東京都目黒区中目黒2-10-15",
        "line2": "フロンティア中目黒8F",
        "telPre": "03-",
        "mobPre": "080-"
      }
    ]
  },
  "en": {
    "titleModClasses": {
      "dict": [
        "Centre",
        "Laboratory",
        "R&D",
        "HR",
        "IT",
        "Administration"
      ],
      "rank": [
        "Senior",
        "Lead",
        "Associate",
        "Assistant",
        "Managing",
        "Executive",
        "Deputy",
        "Junior",
        "Staff",
        "Interim",
        "Acting",
        "Visiting"
      ],
      "lone": [
        "Azure",
        "Blaze",
        "Bloom",
        "Bright",
        "Brisk",
        "Bronze",
        "Calico",
        "Camber",
        "Candid",
        "Canyon",
        "Cardinal",
        "Caribou",
        "Caramel",
        "Cedar",
        "Chalk",
        "Chamfer",
        "Cherry",
        "Chestnut",
        "Chime",
        "Cinder"
      ],
      "func": [
        "Advocacy",
        "Alliances",
        "Animation",
        "Antenna",
        "Antitrust",
        "Arbitration",
        "Assessment",
        "Backup",
        "Blockchain",
        "Bottling",
        "Brewing",
        "Capacity",
        "Cartography",
        "Catalysis",
        "Catering",
        "Certification",
        "Chartering",
        "Circulation",
        "Clearing",
        "CloudOps",
        "Coldchain",
        "Commissioning",
        "Commodities",
        "Continuity"
      ],
      "level": [
        "Accredited",
        "Appointed",
        "Centralized",
        "Certified",
        "Chartered",
        "Commanding",
        "Commissioned",
        "Contingent",
        "Contract",
        "Coordinating",
        "Core",
        "Credentialed"
      ]
    },
    "titleHeads": [
      "Officer",
      "Director",
      "Manager",
      "Engineer",
      "Architect",
      "President",
      "Consultant",
      "Analyst",
      "Specialist",
      "Counsel",
      "Lead",
      "Advisor",
      "Partner",
      "Associate",
      "Executive",
      "Coordinator",
      "Supervisor",
      "Representative",
      "Developer",
      "Designer",
      "Scientist",
      "Researcher",
      "Accountant",
      "Administrator",
      "Controller",
      "Strategist",
      "Planner",
      "Producer",
      "Editor",
      "Attorney",
      "Auditor",
      "Recruiter",
      "Technician",
      "Programmer",
      "Secretary",
      "Assistant",
      "Chairman",
      "Chairwoman",
      "Chairperson",
      "Principal",
      "Owner",
      "Founder",
      "Co-Founder",
      "Instructor",
      "Professor",
      "Lecturer",
      "Physician",
      "Treasurer",
      "Superintendent",
      "Liaison",
      "Practitioner",
      "Facilitator",
      "Estimator",
      "Inspector",
      "Investigator",
      "Curator",
      "Mediator",
      "Moderator",
      "Translator",
      "Evaluator",
      "Examiner",
      "Educator",
      "Negotiator",
      "Mentor",
      "Registrar",
      "Archivist",
      "Economist",
      "Therapist",
      "Pharmacist",
      "Psychologist",
      "Receptionist",
      "Journalist",
      "Technologist",
      "Publicist",
      "Chemist",
      "Biologist",
      "Geologist",
      "Trainer",
      "Buyer",
      "Dispatcher",
      "Reporter",
      "Writer",
      "Organizer",
      "Scheduler",
      "Surveyor",
      "Appraiser",
      "Underwriter",
      "Adjuster",
      "Photographer",
      "Teacher",
      "Lawyer",
      "Merchandiser",
      "Copywriter",
      "Statistician",
      "Clinician",
      "Librarian",
      "Electrician",
      "Attendant",
      "Agent",
      "Intern",
      "Clerk",
      "Trainee",
      "Notary",
      "Actuary",
      "Detective",
      "Nurse",
      "Foreman"
    ],
    "titleModWeights": {
      "plain": 0.18,
      "rank": 0.14,
      "rankFunc": 0.24,
      "func": 0.11,
      "level": 0.08,
      "lone": 0.17,
      "dict": 0.08
    },
    "deptSuffixes": [
      "2",
      "3",
      "4",
      "A",
      "B",
      "C"
    ],
    "lastNames": [
      "Calder",
      "Darrow",
      "Eaton",
      "Farley",
      "Galloway",
      "Haddon",
      "Jarvis",
      "Keaton",
      "Maddox",
      "Osborn",
      "Paxton",
      "Ralston",
      "Sawyer",
      "Talbot",
      "Warden",
      "Yates",
      "Zimmer",
      "Carver",
      "Dalton",
      "Fulton",
      "Garner",
      "Hampton",
      "Irving",
      "Keller",
      "Lawson",
      "Mercer",
      "Newton",
      "Ogden",
      "Prentice",
      "Ramsey",
      "Sanford",
      "Tanner"
    ],
    "firstNames": [
      "Octavia",
      "Percival",
      "Xander",
      "Geoffrey",
      "Neville",
      "Ophelia",
      "Phineas",
      "Silas",
      "Winifred",
      "Bernice",
      "Cornelius",
      "Francesca",
      "Godwin",
      "Henrietta",
      "Isidore",
      "Laurence",
      "Marjorie",
      "Odette",
      "Thaddeus",
      "Wilfred",
      "Bartholomew",
      "Camilla",
      "Estelle",
      "Ferdinand",
      "Genevieve",
      "Horace",
      "Imogen",
      "Katrina",
      "Leopold",
      "Matilda",
      "Nigel",
      "Roderick"
    ],
    "middleInitials": [
      "C.R.",
      "D.H.",
      "E.N.",
      "F.J.",
      "G.M.",
      "H.W.",
      "K.L.",
      "L.P.",
      "R.F.",
      "S.G.",
      "T.V.",
      "W.A.",
      "C.W."
    ],
    "companies": [
      {
        "base": "Alderbridge",
        "suffix": "Corp.",
        "domain": "alderbridge.io"
      },
      {
        "base": "Barrowfield",
        "suffix": "Inc.",
        "domain": "barrowfield.com"
      },
      {
        "base": "Cairnstone",
        "suffix": "LLC",
        "domain": "cairnstone.co"
      },
      {
        "base": "Dunmore",
        "suffix": "Ltd.",
        "domain": "dunmore-tech.com"
      },
      {
        "base": "Eastwick",
        "suffix": "Group",
        "domain": "eastwickgrp.com"
      },
      {
        "base": "Falkenridge",
        "suffix": "Systems",
        "domain": "falkenridge.io"
      },
      {
        "base": "Glenmoor",
        "suffix": "Partners",
        "domain": "glenmoor.co"
      },
      {
        "base": "Hearthstone",
        "suffix": "Holdings",
        "domain": "hearthstone-hld.com"
      },
      {
        "base": "Ironbrook",
        "suffix": "Labs",
        "domain": "ironbrook.io"
      },
      {
        "base": "Jarrow",
        "suffix": "Industries",
        "domain": "jarrow-ind.com"
      },
      {
        "base": "Kelso",
        "suffix": "Ventures",
        "domain": "kelso-ventures.com"
      },
      {
        "base": "Larkwood",
        "suffix": "Associates",
        "domain": "larkwood-assoc.com"
      },
      {
        "base": "Marrowstone",
        "suffix": "Corp.",
        "domain": "marrowstone.com"
      },
      {
        "base": "Northvale",
        "suffix": "Inc.",
        "domain": "northvale.io"
      },
      {
        "base": "Oakridge",
        "suffix": "LLC",
        "domain": "oakridge-ops.com"
      },
      {
        "base": "Pennwood",
        "suffix": "Ltd.",
        "domain": "pennwood-uk.co"
      },
      {
        "base": "Quarryhill",
        "suffix": "Group",
        "domain": "quarryhill.com"
      },
      {
        "base": "Redfern",
        "suffix": "Technologies",
        "domain": "redfern-tech.io"
      },
      {
        "base": "Saltmarsh",
        "suffix": "Partners",
        "domain": "saltmarsh.co"
      },
      {
        "base": "Thornhill",
        "suffix": "Holdings",
        "domain": "thornhill-hld.com"
      },
      {
        "base": "Upland",
        "suffix": "Labs",
        "domain": "upland-labs.io"
      },
      {
        "base": "Valebridge",
        "suffix": "Industries",
        "domain": "valebridge.com"
      }
    ],
    "deptModifiers": [
      "Adriatic",
      "Aegean",
      "Aftermarket",
      "Alpine",
      "Andean",
      "Archipelago",
      "Arctic",
      "Atlantic",
      "Backoffice",
      "Baltic",
      "Boreal",
      "Caspian"
    ],
    "deptHeads": [
      "Annex",
      "Armory",
      "Atelier",
      "Bench",
      "Brigade",
      "Chancery",
      "Chapter"
    ],
    "slogans": [
      "Precision built for lasting trust",
      "Steady engineering across every mile",
      "Clarity in complex industrial work",
      "Crafted for resilient global supply",
      "Reliable hardware from lab to field",
      "Measured progress with honest craft"
    ],
    "addresses": [
      {
        "line1": "1450 Market Street, Suite 600",
        "line2": "San Francisco, CA 94102",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "400 Dexter Avenue North, Ste 800",
        "line2": "Seattle, WA 98109",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "1155 Peachtree Street NE, Fl 9",
        "line2": "Atlanta, GA 30309",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "725 Boylston Street, Suite 410",
        "line2": "Boston, MA 02116",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "310 South Michigan Avenue, Fl 15",
        "line2": "Chicago, IL 60604",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "101 West Broadway, Suite 1100",
        "line2": "San Diego, CA 92101",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "250 East Broad Street, Fl 11",
        "line2": "Columbus, OH 43215",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "420 Fifth Avenue, Floor 22",
        "line2": "New York, NY 10018",
        "telPre": "+1 ",
        "mobPre": "+1 "
      },
      {
        "line1": "1650 Arch Street, Suite 1400",
        "line2": "Philadelphia, PA 19103",
        "telPre": "+1 ",
        "mobPre": "+1 "
      }
    ],
    "titleModifiers": [
      "Azure",
      "Blaze",
      "Bloom",
      "Bright",
      "Brisk",
      "Bronze",
      "Calico",
      "Camber",
      "Candid",
      "Canyon",
      "Cardinal",
      "Caribou",
      "Caramel",
      "Cedar",
      "Chalk",
      "Chamfer",
      "Cherry",
      "Chestnut",
      "Chime",
      "Cinder",
      "Advocacy",
      "Alliances",
      "Animation",
      "Antenna",
      "Antitrust",
      "Arbitration",
      "Assessment",
      "Backup",
      "Blockchain",
      "Bottling",
      "Brewing",
      "Capacity",
      "Cartography",
      "Catalysis",
      "Catering",
      "Certification",
      "Chartering",
      "Circulation",
      "Clearing",
      "CloudOps",
      "Coldchain",
      "Commissioning",
      "Commodities",
      "Continuity",
      "Accredited",
      "Appointed",
      "Centralized",
      "Certified",
      "Chartered",
      "Commanding",
      "Commissioned",
      "Contingent",
      "Contract",
      "Coordinating",
      "Core",
      "Credentialed",
      "Senior",
      "Lead",
      "Associate",
      "Assistant",
      "Managing",
      "Executive",
      "Deputy",
      "Junior",
      "Staff",
      "Interim",
      "Acting",
      "Visiting"
    ]
  },
  "zh-CN": {
    "deptSuffixes": [
      "1",
      "2",
      "3",
      "A",
      "B",
      "I"
    ],
    "lastNames": [
      {
        "t": "云",
        "r": "yun"
      },
      {
        "t": "花",
        "r": "hua"
      },
      {
        "t": "邬",
        "r": "wu"
      },
      {
        "t": "禹",
        "r": "yu"
      },
      {
        "t": "狄",
        "r": "di"
      },
      {
        "t": "贝",
        "r": "bei"
      },
      {
        "t": "茅",
        "r": "mao"
      },
      {
        "t": "麻",
        "r": "ma"
      },
      {
        "t": "危",
        "r": "wei"
      },
      {
        "t": "刁",
        "r": "diao"
      },
      {
        "t": "支",
        "r": "zhi"
      },
      {
        "t": "经",
        "r": "jing"
      },
      {
        "t": "解",
        "r": "xie"
      },
      {
        "t": "宗",
        "r": "zong"
      },
      {
        "t": "宣",
        "r": "xuan"
      },
      {
        "t": "杭",
        "r": "hang"
      },
      {
        "t": "吉",
        "r": "ji"
      },
      {
        "t": "钮",
        "r": "niu"
      },
      {
        "t": "滑",
        "r": "hua"
      },
      {
        "t": "惠",
        "r": "hui"
      },
      {
        "t": "储",
        "r": "chu"
      },
      {
        "t": "富",
        "r": "fu"
      },
      {
        "t": "乌",
        "r": "wu"
      },
      {
        "t": "仰",
        "r": "yang"
      },
      {
        "t": "秋",
        "r": "qiu"
      },
      {
        "t": "仲",
        "r": "zhong"
      },
      {
        "t": "伊",
        "r": "yi"
      },
      {
        "t": "宫",
        "r": "gong"
      },
      {
        "t": "仇",
        "r": "qiu"
      },
      {
        "t": "栾",
        "r": "luan"
      },
      {
        "t": "暴",
        "r": "bao"
      },
      {
        "t": "厉",
        "r": "li"
      }
    ],
    "firstNames": [
      {
        "t": "振宇",
        "r": "zhenyu"
      },
      {
        "t": "丽娟",
        "r": "lijuan"
      },
      {
        "t": "宇轩",
        "r": "yuxuan"
      },
      {
        "t": "俊杰",
        "r": "junjie"
      },
      {
        "t": "天翔",
        "r": "tianxiang"
      },
      {
        "t": "鹏飞",
        "r": "pengfei"
      },
      {
        "t": "晓丽",
        "r": "xiaoli"
      },
      {
        "t": "静怡",
        "r": "jingyi"
      },
      {
        "t": "睿渊",
        "r": "ruiyuan"
      },
      {
        "t": "哲瀚",
        "r": "zhehan"
      },
      {
        "t": "楷瑞",
        "r": "kairui"
      },
      {
        "t": "建辉",
        "r": "jianhui"
      },
      {
        "t": "俊驰",
        "r": "junchi"
      },
      {
        "t": "雨泽",
        "r": "yuze"
      },
      {
        "t": "烨磊",
        "r": "yelei"
      },
      {
        "t": "晟睿",
        "r": "chengrui"
      },
      {
        "t": "昊强",
        "r": "haoqiang"
      },
      {
        "t": "伟诚",
        "r": "weicheng"
      },
      {
        "t": "明轩",
        "r": "mingxuan"
      },
      {
        "t": "健柏",
        "r": "jianbo"
      },
      {
        "t": "哲彦",
        "r": "zheyan"
      },
      {
        "t": "鑫磊",
        "r": "xinlei"
      },
      {
        "t": "鹏涛",
        "r": "pengtao"
      },
      {
        "t": "炎彬",
        "r": "yanbin"
      },
      {
        "t": "鹤轩",
        "r": "hexuan"
      },
      {
        "t": "越彬",
        "r": "yuebin"
      },
      {
        "t": "靖琪",
        "r": "jingqi"
      },
      {
        "t": "明辉",
        "r": "minghui"
      },
      {
        "t": "伟宸",
        "r": "weichen"
      },
      {
        "t": "志泽",
        "r": "zhize"
      },
      {
        "t": "弘昌",
        "r": "hongchang"
      },
      {
        "t": "峻熙",
        "r": "junxi"
      }
    ],
    "enFirstNames": [
      "Clark",
      "Dale",
      "Duane",
      "Dwight",
      "Earl",
      "Floyd",
      "Gilbert",
      "Glen",
      "Herbert",
      "Hugh",
      "Jerome",
      "Joel",
      "Jordan",
      "Joshua"
    ],
    "companies": [
      {
        "base": "云岭精密",
        "suffix": "有限公司",
        "en": "Yunling Precision Co., Ltd.",
        "domain": "yunling-prec.cn"
      },
      {
        "base": "锦江智控",
        "suffix": "股份有限公司",
        "en": "Jinjiang Smart Control Co., Ltd.",
        "domain": "jinjiang-ctrl.cn"
      },
      {
        "base": "南山新材",
        "suffix": "科技有限公司",
        "en": "Nanshan Advanced Materials Ltd.",
        "domain": "nanshan-mat.cn"
      },
      {
        "base": "东湖光电",
        "suffix": "有限公司",
        "en": "Donghu Optoelectronics Co., Ltd.",
        "domain": "donghu-opto.cn"
      },
      {
        "base": "秦岭生态",
        "suffix": "环保有限公司",
        "en": "Qinling Eco Tech Co., Ltd.",
        "domain": "qinling-eco.cn"
      },
      {
        "base": "松花江机电",
        "suffix": "有限公司",
        "en": "Songhuajiang Electromechanical Ltd.",
        "domain": "shj-mech.cn"
      },
      {
        "base": "黄山林化",
        "suffix": "股份有限公司",
        "en": "Huangshan Forestry Chemical Ltd.",
        "domain": "hs-chem.cn"
      },
      {
        "base": "天山矿业",
        "suffix": "集团有限公司",
        "en": "Tianshan Mining Group Co., Ltd.",
        "domain": "tianshan-mine.cn"
      },
      {
        "base": "漓江水务",
        "suffix": "有限公司",
        "en": "Lijiang Water Services Co., Ltd.",
        "domain": "lijiang-water.cn"
      },
      {
        "base": "雁荡电气",
        "suffix": "科技有限公司",
        "en": "Yandang Electrical Tech Ltd.",
        "domain": "yandang-elec.cn"
      },
      {
        "base": "井冈农机",
        "suffix": "制造有限公司",
        "en": "Jinggang Agri-Machinery Ltd.",
        "domain": "jg-agri.cn"
      },
      {
        "base": "庐山仪器",
        "suffix": "股份有限公司",
        "en": "Lushan Instruments Co., Ltd.",
        "domain": "lushan-inst.cn"
      },
      {
        "base": "嵩山物流",
        "suffix": "供应链有限公司",
        "en": "Songshan Supply Chain Co., Ltd.",
        "domain": "songshan-logi.cn"
      },
      {
        "base": "恒山储能",
        "suffix": "科技有限公司",
        "en": "Hengshan Energy Storage Ltd.",
        "domain": "hengshan-es.cn"
      },
      {
        "base": "华山建筑",
        "suffix": "工程有限公司",
        "en": "Huashan Construction Eng. Ltd.",
        "domain": "huashan-eng.cn"
      },
      {
        "base": "泰山轴承",
        "suffix": "股份有限公司",
        "en": "Taishan Bearing Co., Ltd.",
        "domain": "taishan-brg.cn"
      },
      {
        "base": "峨眉医药",
        "suffix": "集团有限公司",
        "en": "Emei Pharma Group Co., Ltd.",
        "domain": "emei-pharma.cn"
      },
      {
        "base": "九华生物",
        "suffix": "科技有限公司",
        "en": "Jiuhua Biotech Co., Ltd.",
        "domain": "jiuhua-bio.cn"
      },
      {
        "base": "武当光学",
        "suffix": "有限公司",
        "en": "Wudang Optical Co., Ltd.",
        "domain": "wudang-opt.cn"
      },
      {
        "base": "青城自动化",
        "suffix": "股份有限公司",
        "en": "Qingcheng Automation Co., Ltd.",
        "domain": "qingcheng-auto.cn"
      },
      {
        "base": "神农本草",
        "suffix": "制药有限公司",
        "en": "Shennong Herbal Pharma Ltd.",
        "domain": "shennong-herb.cn"
      },
      {
        "base": "巴山轨道",
        "suffix": "交通有限公司",
        "en": "Bashan Rail Transit Co., Ltd.",
        "domain": "bashan-rail.cn"
      }
    ],
    "deptModifiers": [
      "华北片区",
      "华南片区",
      "西南片区",
      "西北片区",
      "东北片区",
      "华中片区",
      "政企客户",
      "行业大客",
      "渠道伙伴",
      "生态合作",
      "跨境贸易",
      "关务合规"
    ],
    "deptHeads": [
      "推进组",
      "统筹办",
      "一处",
      "二处",
      "三处",
      "支队",
      "检测站"
    ],
    "titleModifiers": [
      "中级",
      "兼职",
      "候补",
      "轮值",
      "全球",
      "驻外",
      "现场",
      "一线"
    ],
    "titleHeads": [
      "工艺师",
      "质检员",
      "精算师",
      "法务官",
      "合规官",
      "风控官",
      "安全官",
      "信息官",
      "数据官"
    ],
    "bilingualTitles": [
      "Principal Process Specialist",
      "Senior Field Consultant",
      "Regional Supply Planner",
      "Associate Audit Analyst",
      "Lead Automation Designer",
      "Deputy Plant Controller",
      "Staff Compliance Advisor",
      "Executive Channel Liaison",
      "Chief Metrology Inspector"
    ],
    "slogans": [
      "精益求精筑就工业品质",
      "以实干精神守护每一次交付",
      "专注基础制造与工艺创新",
      "让精密技术服务千行百业",
      "稳健经营连接产业上下游",
      "用心打磨每一处工程细节"
    ],
    "addresses": [
      {
        "line1": "北京市海淀区中关村南大街2号",
        "line2": "数码大厦A座19层",
        "telPre": "010-",
        "mobPre": "+86 "
      },
      {
        "line1": "北京市大兴区荣华南路2号",
        "line2": "大族广场T1号楼15层",
        "telPre": "010-",
        "mobPre": "+86 "
      },
      {
        "line1": "北京市顺义区天竺空港工业区",
        "line2": "天柱路28号蓝天大厦6层",
        "telPre": "010-",
        "mobPre": "+86 "
      },
      {
        "line1": "北京市昌平区回龙观西大街",
        "line2": "龙冠置业大厦B座9层",
        "telPre": "010-",
        "mobPre": "+86 "
      },
      {
        "line1": "北京市石景山区石景山路乙18号",
        "line2": "万达广场A座14层",
        "telPre": "010-",
        "mobPre": "+86 "
      },
      {
        "line1": "上海市徐汇区虹桥路1号",
        "line2": "港汇恒隆广场一座24层",
        "telPre": "021-",
        "mobPre": "+86 "
      },
      {
        "line1": "上海市闵行区申长路688号",
        "line2": "虹桥天地2号楼11层",
        "telPre": "021-",
        "mobPre": "+86 "
      },
      {
        "line1": "上海市普陀区中山北路3300号",
        "line2": "环球港A座21层",
        "telPre": "021-",
        "mobPre": "+86 "
      },
      {
        "line1": "深圳市福田区益田路5033号",
        "line2": "平安金融中心42层",
        "telPre": "0755-",
        "mobPre": "+86 "
      }
    ]
  },
  "zh-TW": {
    "deptSuffixes": [
      "1",
      "2",
      "3",
      "A",
      "B",
      "I"
    ],
    "lastNames": [
      {
        "t": "水",
        "r": "shui"
      },
      {
        "t": "樂",
        "r": "le"
      },
      {
        "t": "元",
        "r": "yuan"
      },
      {
        "t": "和",
        "r": "he"
      },
      {
        "t": "計",
        "r": "ji"
      },
      {
        "t": "強",
        "r": "qiang"
      },
      {
        "t": "昝",
        "r": "zan"
      },
      {
        "t": "干",
        "r": "gan"
      },
      {
        "t": "賁",
        "r": "ben"
      },
      {
        "t": "諸",
        "r": "zhu"
      },
      {
        "t": "家",
        "r": "jia"
      },
      {
        "t": "隗",
        "r": "wei"
      },
      {
        "t": "山",
        "r": "shan"
      },
      {
        "t": "宓",
        "r": "mi"
      },
      {
        "t": "蓬",
        "r": "peng"
      },
      {
        "t": "郗",
        "r": "xi"
      },
      {
        "t": "郜",
        "r": "gao"
      },
      {
        "t": "邰",
        "r": "tai"
      },
      {
        "t": "從",
        "r": "cong"
      },
      {
        "t": "陰",
        "r": "yin"
      },
      {
        "t": "能",
        "r": "nai"
      },
      {
        "t": "雙",
        "r": "shuang"
      },
      {
        "t": "逄",
        "r": "pang"
      },
      {
        "t": "酈",
        "r": "li"
      },
      {
        "t": "郤",
        "r": "xi"
      },
      {
        "t": "璩",
        "r": "qu"
      },
      {
        "t": "魚",
        "r": "yu"
      },
      {
        "t": "終",
        "r": "zhong"
      },
      {
        "t": "暨",
        "r": "ji"
      },
      {
        "t": "國",
        "r": "guo"
      },
      {
        "t": "廣",
        "r": "guang"
      },
      {
        "t": "東",
        "r": "dong"
      }
    ],
    "firstNames": [
      {
        "t": "柏均",
        "r": "pochun"
      },
      {
        "t": "書瑋",
        "r": "shuwei"
      },
      {
        "t": "志偉",
        "r": "chihwei"
      },
      {
        "t": "博宇",
        "r": "poyu"
      },
      {
        "t": "景翔",
        "r": "chinghsiang"
      },
      {
        "t": "智翔",
        "r": "chihhsiang"
      },
      {
        "t": "育瑋",
        "r": "yuwei"
      },
      {
        "t": "偉哲",
        "r": "weiche"
      },
      {
        "t": "國豪",
        "r": "kuohao"
      },
      {
        "t": "銘哲",
        "r": "mingche"
      },
      {
        "t": "慶華",
        "r": "chinghua"
      },
      {
        "t": "永昌",
        "r": "yungchang"
      },
      {
        "t": "文龍",
        "r": "wenlung"
      },
      {
        "t": "國棟",
        "r": "kuotung"
      },
      {
        "t": "正義",
        "r": "chengi"
      },
      {
        "t": "清泉",
        "r": "chingchuan"
      },
      {
        "t": "瑞豐",
        "r": "juifeng"
      },
      {
        "t": "文雄",
        "r": "wenhsiung"
      },
      {
        "t": "沛晴",
        "r": "peiching"
      },
      {
        "t": "惠雯",
        "r": "huiwen"
      },
      {
        "t": "玉蘭",
        "r": "yulan"
      },
      {
        "t": "素貞",
        "r": "suchen"
      },
      {
        "t": "秋月",
        "r": "chiuyueh"
      },
      {
        "t": "春花",
        "r": "chunhua"
      },
      {
        "t": "碧玉",
        "r": "piyu"
      },
      {
        "t": "金枝",
        "r": "chinchih"
      },
      {
        "t": "玉梅",
        "r": "yumei"
      },
      {
        "t": "婉君",
        "r": "wanchun"
      },
      {
        "t": "珮瑜",
        "r": "peiyu"
      },
      {
        "t": "芳儀",
        "r": "fangi"
      },
      {
        "t": "宛儒",
        "r": "wanju"
      },
      {
        "t": "依潔",
        "r": "ichieh"
      }
    ],
    "enFirstNames": [
      "Ben",
      "Bill",
      "Billy",
      "Bob",
      "Bobby",
      "Bonnie",
      "Cathy",
      "Cindy",
      "Crystal",
      "Dan",
      "Danny",
      "Dave",
      "Debra",
      "Don"
    ],
    "companies": [
      {
        "base": "阿里山精密",
        "suffix": "工業股份有限公司",
        "en": "Alishan Precision Ind. Co., Ltd.",
        "domain": "alishan-prec.tw"
      },
      {
        "base": "雪山電氣",
        "suffix": "股份有限公司",
        "en": "Xueshan Electric Co., Ltd.",
        "domain": "xueshan-elec.tw"
      },
      {
        "base": "秀姑巒水工",
        "suffix": "有限公司",
        "en": "Xiuguluan Hydro Works Ltd.",
        "domain": "xgl-hydro.tw"
      },
      {
        "base": "蘭陽自動化",
        "suffix": "股份有限公司",
        "en": "Lanyang Automation Corp.",
        "domain": "lanyang-auto.tw"
      },
      {
        "base": "澎湖海運",
        "suffix": "物流股份有限公司",
        "en": "Penghu Marine Logistics Ltd.",
        "domain": "penghu-logi.tw"
      },
      {
        "base": "日月潭茶業",
        "suffix": "有限公司",
        "en": "SunMoon Tea Industries Ltd.",
        "domain": "sunmoon-tea.tw"
      },
      {
        "base": "合歡感測",
        "suffix": "科技有限公司",
        "en": "Hehuan Sensor Tech Co., Ltd.",
        "domain": "hehuan-sens.tw"
      },
      {
        "base": "淡水航太",
        "suffix": "零組件股份有限公司",
        "en": "Danshui Aero Parts Co., Ltd.",
        "domain": "danshui-aero.tw"
      },
      {
        "base": "大屯地熱",
        "suffix": "能源股份有限公司",
        "en": "Datun Geothermal Energy Ltd.",
        "domain": "datun-geo.tw"
      },
      {
        "base": "基隆港務",
        "suffix": "機電有限公司",
        "en": "Keelung Port E&M Co., Ltd.",
        "domain": "keelung-em.tw"
      },
      {
        "base": "新竹風力",
        "suffix": "發電股份有限公司",
        "en": "Hsinchu Wind Power Corp.",
        "domain": "hsinchu-wind.tw"
      },
      {
        "base": "苗栗陶瓷",
        "suffix": "工業有限公司",
        "en": "Miaoli Ceramic Works Co., Ltd.",
        "domain": "miaoli-cer.tw"
      },
      {
        "base": "鹿港五金",
        "suffix": "精密有限公司",
        "en": "Lukang Hardware Precision Ltd.",
        "domain": "lukang-hw.tw"
      },
      {
        "base": "濁水溪農機",
        "suffix": "股份有限公司",
        "en": "Zhuoshui Agri-Machinery Ltd.",
        "domain": "zs-agri.tw"
      },
      {
        "base": "嘉南水利",
        "suffix": "工程有限公司",
        "en": "Chianan Water Engineering Ltd.",
        "domain": "chianan-eng.tw"
      },
      {
        "base": "曾文光學",
        "suffix": "鏡片股份有限公司",
        "en": "Zengwen Optical Lens Corp.",
        "domain": "zengwen-opt.tw"
      },
      {
        "base": "安平造船",
        "suffix": "修造有限公司",
        "en": "Anping Shipbuilding Co., Ltd.",
        "domain": "anping-ship.tw"
      },
      {
        "base": "旗津冷鏈",
        "suffix": "倉儲股份有限公司",
        "en": "Qijin Cold Storage Co., Ltd.",
        "domain": "qijin-cold.tw"
      },
      {
        "base": "恆春綠能",
        "suffix": "儲能股份有限公司",
        "en": "Hengchun Green Storage Corp.",
        "domain": "hc-green.tw"
      },
      {
        "base": "花蓮大理石",
        "suffix": "建材有限公司",
        "en": "Hualien Marble Materials Ltd.",
        "domain": "hl-marble.tw"
      },
      {
        "base": "台東釋迦",
        "suffix": "生技股份有限公司",
        "en": "Taitung Agro-Biotech Corp.",
        "domain": "tt-biotech.tw"
      },
      {
        "base": "龜山島漁業",
        "suffix": "資源有限公司",
        "en": "Guishan Fishery Resources Ltd.",
        "domain": "gs-fish.tw"
      }
    ],
    "deptModifiers": [
      "東區業務",
      "離島服務",
      "政商關係",
      "企業大客",
      "經銷通路",
      "跨國貿易",
      "報關保稅",
      "標案管理",
      "售前架構",
      "專案導入",
      "現場駐點",
      "設備維運"
    ],
    "deptHeads": [
      "推進組",
      "統籌處",
      "一科",
      "二科",
      "三科",
      "專案辦",
      "分遣隊"
    ],
    "titleModifiers": [
      "中階",
      "初階",
      "兼任",
      "候補",
      "副總",
      "輪值",
      "全台",
      "全球"
    ],
    "titleHeads": [
      "實驗員",
      "製程師",
      "品檢員",
      "精算師",
      "法遵官",
      "風控官",
      "資安官",
      "資訊長",
      "數據官"
    ],
    "bilingualTitles": [
      "Principal Process Specialist",
      "Senior Field Consultant",
      "Regional Supply Planner",
      "Associate Audit Analyst",
      "Lead Automation Designer",
      "Deputy Plant Controller",
      "Staff Compliance Advisor",
      "Executive Channel Liaison",
      "Chief Metrology Inspector"
    ],
    "slogans": [
      "精益求精築就工業品質",
      "以實幹精神守護每一次交付",
      "專注基礎製造與工藝創新",
      "讓精密技術服務千行百業",
      "穩健經營連接產業上下游",
      "用心打磨每一處工程細節"
    ],
    "addresses": [
      {
        "line1": "台北市大安區敦化南路二段97號",
        "line2": "敦南摩天大樓18樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "台北市中山區南京東路三段219號",
        "line2": "華航大樓9樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "台北市內湖區瑞光路358號",
        "line2": "宏匯瑞光廣場A棟7樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "台北市南港區經貿二路166號",
        "line2": "中國信託金融園區B棟14樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "台北市大同區承德路一段1號",
        "line2": "京站廣場辦公大樓11樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "台北市士林區中山北路五段687號",
        "line2": "士林商業大樓6樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "台北市北投區立德路150號",
        "line2": "關渡科技園區C棟8樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "新北市中和區中正路736號",
        "line2": "遠東世紀廣場F棟9樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      },
      {
        "line1": "新北市三重區重新路五段609巷12號",
        "line2": "湯城園區7樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 9"
      }
    ]
  }
} /*P58_VOCAB_END*/;
const PHONE_LABELS = {
  ja: {
    main: ["TEL ", "Tel. ", "T: ", "電話 "],
    direct: ["直通 ", "Direct ", "直通: "],
    mobile: ["携帯 ", "Mobile ", "携帯: "],
    fax: ["FAX ", "F: ", "Fax. "]
  },
  "zh-CN": {
    main: ["TEL ", "Tel. ", "T: ", "电话 "],
    direct: ["直通 ", "Direct ", "直线 "],
    mobile: ["手机 ", "Mobile ", "M: "],
    fax: ["FAX ", "F: ", "传真 "]
  },
  "zh-TW": {
    main: ["TEL ", "Tel. ", "T: ", "電話 "],
    direct: ["直通 ", "Direct ", "直通: "],
    mobile: ["手機 ", "Mobile ", "M: "],
    fax: ["FAX ", "F: ", "傳真 "]
  },
  en: {
    main: ["TEL ", "Tel. ", "T: ", "T. "],
    direct: ["Direct: ", "DID: ", "D.L. "],
    mobile: ["Mobile: ", "Cell: ", "M: "],
    fax: ["FAX ", "F: ", "Fax. "]
  }
};

const DEPT_TITLE_SEPS = [" ", "\u3000", " | ", " / ", "・", "／"];
const DEPT_SEP_KIND_MAP = {
  " ": "space",
  "\u3000": "ideographic",
  " | ": "pipe",
  " / ": "slash",
  "・": "dot",
  "／": "fullwidthSlash"
};
const EN_DEPT_SEP_WEIGHTS = [
  [" ", 0.40],
  ["\u3000", 0.10],
  [" | ", 0.18],
  [" / ", 0.14],
  ["・", 0.09],
  ["／", 0.09]
];
const ZH_DEPT_SEP_WEIGHTS = [
  [" | ", 0.30],
  [" ", 0.18],
  ["\u3000", 0.12],
  [" / ", 0.14],
  ["・", 0.13],
  ["／", 0.13]
];
const P58_EN_DEPT_MID_RANKS = ["Staff", "Lead", "Assistant", "Associate", "Deputy", "Junior"];
const URL_LABELS = ["", "URL: ", "Web: ", "HP: "];

function pickWeighted(rng, entries) {
  let total = 0;
  for (let i = 0; i < entries.length; i++) total += entries[i][1];
  let r = rng() * total;
  for (let i = 0; i < entries.length - 1; i++) {
    if (r < entries[i][1]) return entries[i][0];
    r -= entries[i][1];
  }
  return entries[entries.length - 1][0];
}

function pickDeptTitleSep(rng, lang, deptClass, isOneLine, isTitleBeforeDept) {
  if (lang === "ja") {
    return pickFrom(rng, DEPT_TITLE_SEPS);
  }
  let entries = lang === "en" ? EN_DEPT_SEP_WEIGHTS : ZH_DEPT_SEP_WEIGHTS;
  if (deptClass === "suffix" && isOneLine && !isTitleBeforeDept) {
    entries = entries.filter(([sep]) => sep !== " " && sep !== "\u3000");
  }
  return pickWeighted(rng, entries);
}

function formatPhone(rng, lang, pre) {
  const d4 = () => String(1000 + Math.floor(rng() * 9000));
  const d3 = () => String(100 + Math.floor(rng() * 900));
  if (lang === "ja") {
    if (pre === "090-" || pre === "080-" || pre === "070-") {
      return `${pre}${d4()}-${d4()}`;
    }
    return `${pre}${d4()}-${d4()}`;
  }
  if (lang === "zh-CN") {
    if (pre.startsWith("+86 ")) {
      return `${pre}${d4()} ${d4()}`;
    }
    return `${pre}${d4()}${d4()}`;
  }
  if (lang === "zh-TW") {
    if (pre.startsWith("+886 9")) {
      return `${pre}${d3()} ${d3()}`;
    }
    return `${pre}${d4()} ${d4()}`;
  }
  // en
  if (pre.startsWith("+44 7700 ")) {
    return `${pre}${d4()}`;
  }
  return `${pre}${d4()}`;
}

function buildDepartment(rng, lang) {
  const v = S53_VOCAB[lang];
  const mod = pickFrom(rng, v.deptModifiers);
  const head = pickFrom(rng, v.deptHeads);
  if (lang === "en") {
    const clsRoll = rng();
    const midRank = pickFrom(rng, P58_EN_DEPT_MID_RANKS);
    const suffix = pickFrom(rng, v.deptSuffixes);
    if (clsRoll < 0.66) {
      return { text: `${mod} ${head}`, mod, head, deptClass: "plain" };
    }
    if (clsRoll < 0.83) {
      return { text: `${mod} ${midRank} ${head}`, mod, head, deptClass: "midRank" };
    }
    return { text: `${mod} ${head} ${suffix}`, mod, head, deptClass: "suffix" };
  }
  if (lang === "zh-CN" || lang === "zh-TW") {
    const clsRoll = rng();
    const suffix = pickFrom(rng, v.deptSuffixes);
    if (clsRoll < 0.78) {
      return { text: `${mod}${head}`, mod, head, deptClass: "plain" };
    }
    return { text: `${mod}${head}${suffix}`, mod, head, deptClass: "suffix" };
  }
  return { text: `${mod}${head}`, mod, head, deptClass: "plain" };
}

function createDrawBag(rng, items) {
  let bag = [];
  let idx = 0;
  return function drawNext() {
    if (idx >= bag.length) {
      bag = shuffleWithRng(rng, items);
      idx = 0;
    }
    return bag[idx++];
  };
}

const P58_HEADS_HIGH_SET = new Set([
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
]);

const P58_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman",
  "founder", "co-founder", "owner", "chairman", "chairwoman", "chairperson"
]);

function createEnTitleContext(rng, v) {
  const headsNonHigh = v.titleHeads.filter(h => !P58_HEADS_HIGH_SET.has(String(h).toLowerCase()));
  const rankHeads = v.titleHeads.filter(h => !P58_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
  return {
    headsNonHigh,
    rankHeads,
    headAllDraw: createDrawBag(rng, v.titleHeads),
    rankHeadDraw: createDrawBag(rng, rankHeads),
    headNonHighDraw: createDrawBag(rng, headsNonHigh),
    leadDraws: {
      rank: createDrawBag(rng, v.titleModClasses.rank),
      func: createDrawBag(rng, v.titleModClasses.func),
      level: createDrawBag(rng, v.titleModClasses.level),
      lone: createDrawBag(rng, v.titleModClasses.lone),
      dict: createDrawBag(rng, v.titleModClasses.dict)
    },
    lastLead: ""
  };
}

function pickEnTitleClass(rng, weights) {
  return pickWeighted(rng, [
    ["plain", weights.plain],
    ["rank", weights.rank],
    ["rankFunc", weights.rankFunc],
    ["func", weights.func],
    ["level", weights.level],
    ["lone", weights.lone],
    ["dict", weights.dict]
  ]);
}

function buildSingleTitle(rng, lang, excludeText, enTitleCtx) {
  const v = S53_VOCAB[lang];
  if (lang === "en") {
    const headsNonHigh = enTitleCtx
      ? enTitleCtx.headsNonHigh
      : v.titleHeads.filter(h => !P58_HEADS_HIGH_SET.has(String(h).toLowerCase()));
    const rankHeads = enTitleCtx
      ? enTitleCtx.rankHeads
      : v.titleHeads.filter(h => !P58_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
    const lastLead = enTitleCtx ? enTitleCtx.lastLead : "";

    for (let tries = 0; tries < 30; tries++) {
      const modClass = pickEnTitleClass(rng, v.titleModWeights);
      let head = "";
      let lead = "";
      let func = "";
      let mod = "";
      let text = "";

      if (modClass === "plain") {
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
        text = head;
      } else if (modClass === "rank") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.rank() : pickFrom(rng, v.titleModClasses.rank);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.rank.length > 1) {
          lead = enTitleCtx.leadDraws.rank();
        }
        head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        if (head.toLowerCase() === lead.toLowerCase()) {
          head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        }
        if (head.toLowerCase() === lead.toLowerCase()) continue;
        mod = lead;
        text = `${lead} ${head}`;
      } else if (modClass === "rankFunc") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.rank() : pickFrom(rng, v.titleModClasses.rank);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.rank.length > 1) {
          lead = enTitleCtx.leadDraws.rank();
        }
        func = enTitleCtx ? enTitleCtx.leadDraws.func() : pickFrom(rng, v.titleModClasses.func);
        head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        if (head.toLowerCase() === lead.toLowerCase()) {
          head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        }
        if (head.toLowerCase() === lead.toLowerCase()) continue;
        mod = `${lead} ${func}`;
        text = `${lead} ${func} ${head}`;
      } else if (modClass === "func") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.func() : pickFrom(rng, v.titleModClasses.func);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.func.length > 1) {
          lead = enTitleCtx.leadDraws.func();
        }
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
        func = lead;
        mod = lead;
        text = `${lead} ${head}`;
      } else if (modClass === "level") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.level() : pickFrom(rng, v.titleModClasses.level);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.level.length > 1) {
          lead = enTitleCtx.leadDraws.level();
        }
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
        mod = lead;
        text = `${lead} ${head}`;
      } else if (modClass === "lone") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.lone() : pickFrom(rng, v.titleModClasses.lone);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.lone.length > 1) {
          lead = enTitleCtx.leadDraws.lone();
        }
        head = enTitleCtx ? enTitleCtx.headNonHighDraw() : pickFrom(rng, headsNonHigh);
        mod = lead;
        text = `${lead} ${head}`;
      } else {
        lead = enTitleCtx ? enTitleCtx.leadDraws.dict() : pickFrom(rng, v.titleModClasses.dict);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.dict.length > 1) {
          lead = enTitleCtx.leadDraws.dict();
        }
        head = "Manager";
        mod = lead;
        text = `${lead} Manager`;
      }

      if (text !== excludeText && (!lead || lead !== lastLead)) {
        if (enTitleCtx) enTitleCtx.lastLead = lead;
        return { text, mod, head, modClass, lead, func };
      }
    }

    const fallbackOrder = ["lone", "func", "level", "rank", "rankFunc", "dict", "plain"];
    for (const avoidRepeat of [true, false]) {
      for (const modClass of fallbackOrder) {
        if (modClass === "plain") {
          for (const head of v.titleHeads) {
            if (head !== excludeText) {
              if (enTitleCtx) enTitleCtx.lastLead = "";
              return { text: head, mod: "", head, modClass: "plain", lead: "", func: "" };
            }
          }
          continue;
        }
        if (modClass === "rankFunc") {
          for (const lead of v.titleModClasses.rank) {
            if (avoidRepeat && lead === lastLead) continue;
            for (const func of v.titleModClasses.func) {
              for (const head of rankHeads) {
                if (head.toLowerCase() === lead.toLowerCase()) continue;
                const text = `${lead} ${func} ${head}`;
                if (text !== excludeText) {
                  if (enTitleCtx) enTitleCtx.lastLead = lead;
                  return { text, mod: `${lead} ${func}`, head, modClass: "rankFunc", lead, func };
                }
              }
            }
          }
          continue;
        }
        const mods = v.titleModClasses[modClass];
        const headPool = modClass === "dict"
          ? ["Manager"]
          : (modClass === "lone" ? headsNonHigh : (modClass === "rank" ? rankHeads : v.titleHeads));
        for (const lead of mods) {
          if (avoidRepeat && lead === lastLead) continue;
          for (const head of headPool) {
            if (modClass === "rank" && head.toLowerCase() === lead.toLowerCase()) continue;
            const text = `${lead} ${head}`;
            if (text !== excludeText) {
              const func = modClass === "func" ? lead : "";
              if (enTitleCtx) enTitleCtx.lastLead = lead;
              return { text, mod: lead, head, modClass, lead, func };
            }
          }
        }
      }
    }
    throw new Error("en buildSingleTitle 无法避开 excludeText");
  }
  for (let tries = 0; tries < 20; tries++) {
    const mod = pickFrom(rng, v.titleModifiers);
    const head = pickFrom(rng, v.titleHeads);
    const text = `${mod}${head}`;
    if (text !== excludeText) {
      return { text, mod, head };
    }
  }
  for (const mod of v.titleModifiers) {
    for (const head of v.titleHeads) {
      const text = `${mod}${head}`;
      if (text !== excludeText) {
        return { text, mod, head };
      }
    }
  }
  throw new Error(`${lang} buildSingleTitle 无法避开 excludeText`);
}

function assignBucketTemplates(rng, lang, count) {
  const pool = lang === "ja"
    ? [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE, S53_JA_VERTICAL_TEMPLATE]
    : [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE];
  const templates = [];
  for (let i = 0; i < count; i++) {
    templates.push(pool[i % pool.length]);
  }
  return shuffleWithRng(rng, templates);
}

function isFeatureCompatible(featList, cand) {
  if (featList.includes(cand)) return false;
  if (cand === "title_only" && (featList.includes("dept_title_one_line") || featList.includes("title_before_dept"))) {
    return false;
  }
  if ((cand === "dept_title_one_line" || cand === "title_before_dept") && featList.includes("title_only")) {
    return false;
  }
  return true;
}

function assignBucketFeatures(rng, lang, count) {
  const applicable = S53_APPLICABLE_FEATURES[lang];
  const minCount = 14;
  const featureSets = Array.from({ length: count }, () => []);

  if (lang === "ja") {
    const order = shuffleWithRng(rng, applicable);
    for (const feat of order) {
      let assigned = 0;
      const indices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
      indices.sort((a, b) => featureSets[a].length - featureSets[b].length);
      for (const idx of indices) {
        if (assigned >= minCount) break;
        if (featureSets[idx].length >= 3) continue;
        if (!isFeatureCompatible(featureSets[idx], feat)) continue;
        featureSets[idx].push(feat);
        assigned++;
      }
      if (assigned < minCount) {
        throw new Error(`特征下限无法满足: l/${lang}/${feat}`);
      }
    }

    for (let i = 0; i < count; i++) {
      const targetLen = Math.max(featureSets[i].length, 1 + Math.floor(rng() * 3));
      const shuffledPool = shuffleWithRng(rng, applicable);
      for (const cand of shuffledPool) {
        if (featureSets[i].length >= targetLen) break;
        if (isFeatureCompatible(featureSets[i], cand)) {
          featureSets[i].push(cand);
        }
      }
      featureSets[i].sort();
    }

    return shuffleWithRng(rng, featureSets);
  }

  // en 约 90、zh-CN / zh-TW 各约 75 张一行式卡片，同时保证不含 title_before_dept 下限与其余特征 >= 14
  const oneLineTarget = lang === "en" ? 90 : 75;
  const deptFirstFloor = lang === "en" ? 80 : 65;

  const oneLineIndices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
  for (let k = 0; k < oneLineTarget; k++) {
    featureSets[oneLineIndices[k]].push("dept_title_one_line");
  }

  const remainingFeats = shuffleWithRng(rng, applicable.filter(f => f !== "dept_title_one_line"));
  for (const feat of remainingFeats) {
    let assigned = 0;
    const indices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
    indices.sort((a, b) => {
      if (feat === "title_before_dept") {
        const aOne = featureSets[a].includes("dept_title_one_line") ? 1 : 0;
        const bOne = featureSets[b].includes("dept_title_one_line") ? 1 : 0;
        if (aOne !== bOne) return aOne - bOne;
      }
      return featureSets[a].length - featureSets[b].length;
    });
    for (const idx of indices) {
      if (assigned >= minCount) break;
      if (featureSets[idx].length >= 3) continue;
      if (!isFeatureCompatible(featureSets[idx], feat)) continue;
      featureSets[idx].push(feat);
      assigned++;
    }
    if (assigned < minCount) {
      throw new Error(`特征下限无法满足: l/${lang}/${feat}`);
    }
  }

  let oneLineDeptFirstCount = featureSets.filter(
    fs => fs.includes("dept_title_one_line") && !fs.includes("title_before_dept")
  ).length;

  for (let i = 0; i < count; i++) {
    const targetLen = Math.max(featureSets[i].length, 1 + Math.floor(rng() * 3));
    const shuffledPool = shuffleWithRng(rng, applicable);
    for (const cand of shuffledPool) {
      if (featureSets[i].length >= targetLen) break;
      if (cand === "dept_title_one_line") continue;
      if (!isFeatureCompatible(featureSets[i], cand)) continue;
      if (cand === "title_before_dept" && featureSets[i].includes("dept_title_one_line")) {
        if (oneLineDeptFirstCount <= deptFirstFloor) continue;
        oneLineDeptFirstCount--;
      }
      featureSets[i].push(cand);
    }
    featureSets[i].sort();
  }

  return shuffleWithRng(rng, featureSets);
}

function buildSplitCases(setName, seed, usedPairs) {
  const rng = createRng(seed);
  const splitList = [];

  for (const lang of S53_LANGS) {
    const count = S53_SET_QUOTAS[setName];
    const templates = assignBucketTemplates(rng, lang, count);
    const featAssignments = assignBucketFeatures(rng, lang, count);
    const v = S53_VOCAB[lang];
    const enTitleCtx = lang === "en" ? createEnTitleContext(rng, v) : null;

    for (let i = 0; i < count; i++) {
      const template_id = templates[i];
      const features = featAssignments[i];
      const pal = S53_PALETTES[Math.floor(rng() * S53_PALETTES.length)];

      // 姓名与公司选择（确保与基础公司名组合全局唯一）
      let lnObj, fnObj, coObj, fullNameStr, lastName, firstName, middleInitial = "", emailUser = "";
      let coDisplay = "";
      let enNameStr = "";

      for (let attempt = 0; attempt < 200; attempt++) {
        lnObj = pickFrom(rng, v.lastNames);
        fnObj = pickFrom(rng, v.firstNames);
        coObj = pickFrom(rng, v.companies);

        if (lang === "en") {
          const fnBase = fnObj;
          const lnBase = lnObj;
          middleInitial = features.includes("name_middle_initial") ? pickFrom(rng, v.middleInitials) : "";
          const rawFirst = middleInitial ? `${fnBase} ${middleInitial}` : fnBase;
          const rawLast = lnBase;
          if (features.includes("name_all_caps")) {
            firstName = rawFirst.toUpperCase();
            lastName = rawLast.toUpperCase();
          } else {
            firstName = rawFirst;
            lastName = rawLast;
          }
          fullNameStr = `${firstName} ${lastName}`;
          emailUser = `${fnBase.toLowerCase()}.${lnBase.toLowerCase()}`;
        } else {
          lastName = lnObj.t;
          firstName = fnObj.t;
          fullNameStr = lang === "ja" ? `${lastName} ${firstName}` : `${lastName}${firstName}`;
          emailUser = `${fnObj.r}.${lnObj.r}`;
          if (lang === "ja") {
            enNameStr = `${fnObj.r.charAt(0).toUpperCase() + fnObj.r.slice(1)} ${lnObj.r.charAt(0).toUpperCase() + lnObj.r.slice(1)}`;
          } else {
            const enFn = pickFrom(rng, v.enFirstNames);
            const enLn = lnObj.r.charAt(0).toUpperCase() + lnObj.r.slice(1);
            enNameStr = `${enFn} ${enLn}`;
          }
        }

        const pairKey = `${lang}|${fullNameStr.toLowerCase()}|${coObj.base}`;
        if (!usedPairs.has(pairKey)) {
          usedPairs.add(pairKey);
          break;
        }
        if (attempt === 199) {
          throw new Error(`无法找到不重复的 (姓名, 公司) 组合: ${setName}/${lang}/${i}`);
        }
      }

      if (features.includes("company_no_suffix")) {
        coDisplay = coObj.base;
      } else if (coObj.prefixSuffix) {
        coDisplay = `${coObj.suffix}${coObj.base}`;
      } else {
        coDisplay = lang === "en" ? `${coObj.base} ${coObj.suffix}` : `${coObj.base}${coObj.suffix}`;
      }

      // 部门与职位
      let deptStr = "";
      let deptMeta = null;
      if (!features.includes("title_only")) {
        deptMeta = buildDepartment(rng, lang);
        deptStr = deptMeta.text;
      }

      const isOneLine = features.includes("dept_title_one_line");
      const isTitleBeforeDept = features.includes("title_before_dept");
      const deptClass = deptMeta ? deptMeta.deptClass : "none";

      const ti1 = buildSingleTitle(rng, lang, "", enTitleCtx);
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text, enTitleCtx);
      }
      const titleExpected = ti2 ? `${ti1.text}\n${ti2.text}` : ti1.text;
      const multiTitleInline = ti2 && (rng() < 0.45);
      const multiTitleSep = lang === "ja" || lang === "zh-CN" || lang === "zh-TW"
        ? pickFrom(rng, ["・", " / ", "、"])
        : pickFrom(rng, [" / ", " | ", ", "]);
      const deptTitleSep = pickDeptTitleSep(rng, lang, deptClass, isOneLine, isTitleBeforeDept);
      const deptSepKind = isOneLine ? DEPT_SEP_KIND_MAP[deptTitleSep] : "none";

      // 双语副行（ja, zh-CN, zh-TW）
      let bilingualCo = "";
      let bilingualTitle = "";
      let bilingualName = "";
      if (features.includes("zh_with_en_name")) {
        bilingualName = enNameStr;
      }
      if (features.includes("bilingual")) {
        const mode = Math.floor(rng() * 3);
        if (mode === 0) {
          bilingualCo = coObj.en;
        } else if (mode === 1) {
          bilingualTitle = pickFrom(rng, v.bilingualTitles);
        } else {
          bilingualCo = coObj.en;
          if (!bilingualName) bilingualName = enNameStr;
        }
      }

      // 口号（装饰文本，不进 expected）
      let sloganStr = "";
      if (rng() < 0.35) {
        sloganStr = pickFrom(rng, v.slogans);
      }

      // 地址
      const addrObj = pickFrom(rng, v.addresses);
      const isTwoLineAddr = features.includes("addr_two_lines");
      const addrLine1 = addrObj.line1;
      const addrLine2 = addrObj.line2;
      const addrExpected = `${addrLine1} ${addrLine2}`;

      // 电话 / 直通 / 手机 / 传真
      const labels = PHONE_LABELS[lang];
      const mainNum = formatPhone(rng, lang, addrObj.telPre);
      let directNum = "";
      let mobileNum = "";
      let faxNum = "";
      if (features.includes("multi_phone")) {
        const extras = shuffleWithRng(rng, ["direct", "mobile", "fax"]);
        const extraCount = 1 + Math.floor(rng() * 3); // 含 main 共 2-4 个号码
        for (let k = 0; k < extraCount; k++) {
          const kind = extras[k];
          if (kind === "direct") directNum = formatPhone(rng, lang, addrObj.telPre);
          else if (kind === "mobile") mobileNum = formatPhone(rng, lang, addrObj.mobPre);
          else if (kind === "fax") faxNum = formatPhone(rng, lang, addrObj.telPre);
        }
      }

      const mainLabel = pickFrom(rng, labels.main);
      const directLabel = directNum ? pickFrom(rng, labels.direct) : "";
      const mobileLabel = mobileNum ? pickFrom(rng, labels.mobile) : "";
      const faxLabel = faxNum ? pickFrom(rng, labels.fax) : "";

      // 邮箱与网址
      const emailStr = `${emailUser}@${coObj.domain}`;
      let webStr = "";
      let webLabel = "";
      if (features.includes("with_url")) {
        webStr = rng() < 0.5 ? `https://www.${coObj.domain}` : `www.${coObj.domain}`;
        webLabel = pickFrom(rng, URL_LABELS);
      }

      // 字体尺寸（确保 company_hero 严格满足 coFontSize > nameFontSize）
      const isHeroCo = features.includes("company_hero");
      const nameFontSize = isHeroCo ? 50 : 72;
      const coFontSize = isHeroCo ? 68 : 44;

      // 物理拍摄扰动参数（clean 约 20%，其余 80% 启用完整重度扰动）
      const isClean = rng() < 0.2;
      let distortion;
      if (isClean) {
        distortion = {
          type: "clean",
          jpeg_quality: Number((0.86 + rng() * 0.04).toFixed(2))
        };
      } else {
        const sign = rng() < 0.5 ? -1 : 1;
        const rotDeg = Number((sign * (1.5 + rng() * 2.5)).toFixed(2)); // ±1.5..4.0°
        const blurPx = Number((0.6 + rng() * 0.8).toFixed(2)); // 0.6..1.4px
        const noiseLevel = Number((0.04 + rng() * 0.05).toFixed(3));
        const bgTones = ["#d6d3cd", "#cbd5e1", "#d4c9b8", "#cbd0d6", "#e2ddd5"];
        const cornerPct = () => [
          Number(((rng() - 0.5) * 0.036).toFixed(4)), // <= ±1.8% (< 2%)
          Number(((rng() - 0.5) * 0.036).toFixed(4))
        ];
        distortion = {
          type: "photo",
          rotation_deg: rotDeg,
          blur_px: blurPx,
          noise_level: noiseLevel,
          shadow_type: rng() < 0.5 ? "radial" : "linear",
          perspective_pct: {
            tl: cornerPct(),
            tr: cornerPct(),
            br: cornerPct(),
            bl: cornerPct()
          },
          margin_px: Math.round(96 + rng() * 32), // 96..128px 留边
          bg_tone: pickFrom(rng, bgTones),
          jpeg_quality: Number((0.80 + rng() * 0.10).toFixed(2))
        };
      }

      const expected = {
        lastName,
        firstName,
        lastNameKana: "", // ja 不印假名行，全部置空
        firstNameKana: "",
        company: coDisplay,
        department: deptStr,
        title: titleExpected,
        phoneMain: mainNum,
        phoneDirect: directNum,
        phoneMobile: mobileNum,
        fax: faxNum,
        email: emailStr,
        website: webStr,
        address: addrExpected,
        extraNotes: ""
      };

      const render = {
        co: coDisplay,
        bilingualCo,
        slogan: sloganStr,
        dept: deptStr,
        titles: ti2 ? [ti1.text, ti2.text] : [ti1.text],
        multiTitleInline,
        multiTitleSep,
        deptTitleSep,
        bilingualTitle,
        name: fullNameStr,
        bilingualName,
        addrLine1,
        addrLine2,
        isTwoLineAddr,
        addrSingle: addrExpected,
        mainLine: `${mainLabel}${mainNum}`,
        directLine: directNum ? `${directLabel}${directNum}` : "",
        mobileLine: mobileNum ? `${mobileLabel}${mobileNum}` : "",
        faxLine: faxNum ? `${faxLabel}${faxNum}` : "",
        emailLine: `E-mail: ${emailStr}`,
        webLine: webStr ? `${webLabel}${webStr}` : "",
        nameFontSize,
        coFontSize,
        decorativeTexts: [sloganStr, bilingualCo, bilingualTitle, bilingualName].filter(Boolean)
      };

      splitList.push({
        set: setName,
        lang,
        template_id,
        features,
        palette: pal,
        distortion,
        origin: "s53l",
        expected,
        render,
        _meta: {
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          deptClass,
          deptSepKind,
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head],
          titleModClass: ti2 ? [ti1.modClass || "", ti2.modClass || ""] : [ti1.modClass || ""],
          titleLead: ti2 ? [ti1.lead || "", ti2.lead || ""] : [ti1.lead || ""],
          titleFunc: ti2 ? [ti1.func || "", ti2.func || ""] : [ti1.func || ""]
        }
      });
    }
  }
  return splitList;
}

function build600Cases() {
  const usedPairs = new Set();
  const lCases = buildSplitCases("l", S53_SEEDS.l, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, lCases);

  return shuffled.map((item, idx) => {
    const id = "s53l_" + String(idx + 1).padStart(4, "0");
    return {
      id,
      image_filename: `${id}.jpg`,
      ...item
    };
  });
}

// --- 渲染辅助（纯 Canvas 2D 接口，不依赖具体 canvas 库）---

function resolveFont(fontResolver, isBold) {
  if (typeof fontResolver === "function") return fontResolver(isBold);
  return isBold ? "bold sans-serif" : "sans-serif";
}

function setCanvasFont(ctx, fontSize, isBold, fontResolver) {
  const family = resolveFont(fontResolver, isBold);
  const weightPrefix = typeof fontResolver === "function" ? "" : (isBold ? "bold " : "");
  ctx.font = `${weightPrefix}${fontSize}px ${family}`;
}

function drawFittedText(ctx, text, x, y, maxWidth, fontSize, isBold, color, fontResolver, align = "left") {
  if (!text) return 0;
  let fs = Math.max(20, fontSize);
  setCanvasFont(ctx, fs, isBold, fontResolver);
  let w = ctx.measureText(text).width;
  while (w > maxWidth && fs > 20) {
    fs = Math.max(20, fs - 2);
    setCanvasFont(ctx, fs, isBold, fontResolver);
    w = ctx.measureText(text).width;
  }
  ctx.fillStyle = color;
  ctx.textAlign = align;
  ctx.fillText(text, x, y);
  ctx.textAlign = "left";
  return fs;
}

function drawVerticalColumn(ctx, text, x, startY, maxH, fontSize, isBold, color, fontResolver) {
  if (!text) return;
  const chars = Array.from(text);
  let fs = fontSize;
  let step = fs * 1.15;
  while (chars.length * step > maxH && fs > 18) {
    fs -= 2;
    step = fs * 1.15;
  }
  const family = resolveFont(fontResolver, isBold);
  const weightPrefix = typeof fontResolver === "function" ? "" : (isBold ? "bold " : "");
  ctx.font = `${weightPrefix}${fs}px ${family}`;
  ctx.fillStyle = color;
  ctx.textAlign = "center";
  let y = startY;
  for (const ch of chars) {
    if (ch === " " || ch === "\u3000") {
      y += fs * 0.65;
      continue;
    }
    if (ch === "ー" || ch === "―" || ch === "－") {
      ctx.save();
      ctx.translate(x, y - fs * 0.32);
      ctx.rotate(Math.PI / 2);
      ctx.fillText(ch, 0, fs * 0.32);
      ctx.restore();
    } else {
      ctx.fillText(ch, x, y);
    }
    y += step;
  }
  ctx.textAlign = "left";
}

function buildRoleLines(card) {
  const r = card.render;
  const feats = card.features;
  const lines = [];
  const titleText = r.titles.length > 1 && r.multiTitleInline
    ? r.titles.join(r.multiTitleSep)
    : null;

  if (feats.includes("title_only")) {
    if (titleText) {
      lines.push({ text: titleText, bold: true, role: "title" });
    } else {
      for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
    }
  } else if (feats.includes("dept_title_one_line")) {
    const tStr = r.titles.join(r.multiTitleSep);
    const combined = feats.includes("title_before_dept")
      ? `${tStr}${r.deptTitleSep}${r.dept}`
      : `${r.dept}${r.deptTitleSep}${tStr}`;
    lines.push({ text: combined, bold: false, role: "dept_title" });
  } else if (feats.includes("title_before_dept")) {
    if (titleText) lines.push({ text: titleText, bold: true, role: "title" });
    else for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
  } else {
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
    if (titleText) lines.push({ text: titleText, bold: true, role: "title" });
    else for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
  }

  if (r.bilingualTitle) {
    lines.push({ text: r.bilingualTitle, bold: false, role: "bilingual_title" });
  }
  return lines;
}

function resolveContactGroups(ctx, card, fontResolver, maxW) {
  const r = card.render;
  const left = [r.mainLine, r.directLine, r.mobileLine, r.faxLine].filter(Boolean);
  const right = [r.emailLine, r.webLine].filter(Boolean);
  if (r.isTwoLineAddr) {
    if (r.addrLine1) right.push(r.addrLine1);
    if (r.addrLine2) right.push(r.addrLine2);
  } else if (r.addrSingle) {
    setCanvasFont(ctx, 20, false, fontResolver);
    if (ctx.measureText(r.addrSingle).width > maxW && r.addrLine1 && r.addrLine2) {
      right.push(r.addrLine1, r.addrLine2);
    } else {
      right.push(r.addrSingle);
    }
  }
  return { left, right };
}

function drawContactBlockTwoCol(ctx, card, pal, fontResolver, leftX, rightX, startY, maxH, colW) {
  const { left, right } = resolveContactGroups(ctx, card, fontResolver, colW);
  const maxRows = Math.max(left.length, right.length, 1);
  const step = Math.min(38, Math.floor(maxH / maxRows));
  const fs = Math.min(24, Math.max(20, step - 10));
  for (let i = 0; i < left.length; i++) {
    drawFittedText(ctx, left[i], leftX, startY + i * step, colW, fs, false, pal.secondary, fontResolver, "left");
  }
  for (let i = 0; i < right.length; i++) {
    drawFittedText(ctx, right[i], rightX, startY + i * step, colW, fs, false, pal.secondary, fontResolver, "left");
  }
}

function drawContactBlockSingleCol(ctx, card, pal, fontResolver, x, startY, maxH, maxW, align = "left") {
  const { left, right } = resolveContactGroups(ctx, card, fontResolver, maxW);
  const all = [...left, ...right];
  const step = Math.min(38, Math.floor(maxH / Math.max(all.length, 1)));
  const fs = Math.min(25, Math.max(20, step - 10));
  for (let i = 0; i < all.length; i++) {
    drawFittedText(ctx, all[i], x, startY + i * step, maxW, fs, false, pal.secondary, fontResolver, align);
  }
}

function drawIdentityBlock(ctx, card, pal, fontResolver, x, startY, maxW, align = "left") {
  const r = card.render;
  const roleLines = buildRoleLines(card);
  let y = startY;
  const isHeroCo = card.features.includes("company_hero");
  const nameFs = r.nameFontSize;
  const roleFs = isHeroCo ? 26 : 28;
  const roleStep = 36;

  for (const rl of roleLines) {
    drawFittedText(ctx, rl.text, x, y, maxW, rl.role === "bilingual_title" ? 22 : roleFs, rl.bold, pal.secondary, fontResolver, align);
    y += roleStep;
  }
  y += 14 + Math.round(nameFs * 0.85);
  drawFittedText(ctx, r.name, x, y, maxW, nameFs, true, pal.primary, fontResolver, align);
  if (r.bilingualName) {
    y += 44;
    drawFittedText(ctx, r.bilingualName, x, y, maxW, 25, false, pal.secondary, fontResolver, align);
  }
  return y;
}

const S53_TEMPLATES = {
  S53_T1_LEFT_BAR(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(88, 74, 10, 120);

    drawFittedText(ctx, r.co, 124, 134, w - 220, r.coFontSize, true, pal.primary, fontResolver);
    let topY = 178;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 124, topY, w - 220, 24, false, pal.secondary, fontResolver);
      topY += 34;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 124, topY, w - 220, 22, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 124, 285, w - 220, "left");
    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(124, 580, w - 248, 2);
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 124, 780, 635, 230, 620);
  },

  S53_T2_TOP_BAND(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    const bandH = 228;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, w, bandH);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, bandH - 6, w, 6);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, bandH, w, h - bandH);

    const bandTextColor = pal.brandText || pal.primary;
    drawFittedText(ctx, r.co, 110, 115, w - 220, r.coFontSize, true, bandTextColor, fontResolver);
    let subY = 165;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 110, subY, w - 220, 24, false, bandTextColor, fontResolver);
      subY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 110, subY, w - 220, 22, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 110, 315, w - 220, "left");
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 625, 240, 630);
  },

  S53_T3_CENTER_CLEAN(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 14);

    drawFittedText(ctx, r.co, w / 2, 115, w - 200, r.coFontSize, true, pal.primary, fontResolver, "center");
    let topY = 158;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, w / 2, topY, w - 220, 23, false, pal.secondary, fontResolver, "center");
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, w / 2, topY, w - 220, 22, false, pal.accent, fontResolver, "center");
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, w / 2, 260, w - 220, "center");
    ctx.fillStyle = "#e2e8f0";
    ctx.fillRect(180, 565, w - 360, 2);
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 130, 780, 620, 245, 620);
  },

  S53_T4_RIGHT_ACCENT(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(w - 28, 0, 28, h);

    const rx = w - 105;
    drawFittedText(ctx, r.co, rx, 120, w - 220, r.coFontSize, true, pal.primary, fontResolver, "right");
    let topY = 165;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, rx, topY, w - 220, 23, false, pal.secondary, fontResolver, "right");
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, rx, topY, w - 220, 22, false, pal.accent, fontResolver, "right");
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, rx, 265, w - 220, "right");
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, rx, 580, 285, w - 220, "right");
  },

  S53_T5_SPLIT_PANEL(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    const colW = 520;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, colW, h);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(colW, 0, w - colW, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(colW - 8, 0, 8, h);

    const bandTextColor = pal.brandText || pal.primary;
    drawFittedText(ctx, r.co, 64, 170, colW - 110, Math.min(r.coFontSize, 52), true, bandTextColor, fontResolver);
    let sideY = 225;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 64, sideY, colW - 110, 22, false, bandTextColor, fontResolver);
      sideY += 38;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 64, sideY, colW - 110, 21, false, pal.accent, fontResolver);
    }

    const rx = colW + 76;
    const rightW = w - rx - 76;
    drawIdentityBlock(ctx, card, pal, fontResolver, rx, 155, rightW, "left");
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, rx, 495, 360, rightW, "left");
  },

  S53_T6_HERO_HEADER(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);

    if (card.features.includes("company_hero")) {
      // company_hero：公司大号标题置顶
      drawFittedText(ctx, r.co, 110, 140, w - 220, r.coFontSize, true, pal.primary, fontResolver);
      let y = 185;
      if (r.bilingualCo) {
        drawFittedText(ctx, r.bilingualCo, 110, y, w - 220, 24, false, pal.secondary, fontResolver);
        y += 32;
      }
      if (r.slogan) {
        drawFittedText(ctx, r.slogan, 110, y, w - 220, 22, false, pal.accent, fontResolver);
      }
      ctx.fillStyle = pal.accent;
      ctx.fillRect(110, 245, w - 220, 4);
      drawIdentityBlock(ctx, card, pal, fontResolver, 110, 310, w - 220, "left");
      drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 610, 245, 630);
    } else {
      // 标准顶部姓名大标题
      drawFittedText(ctx, r.name, 110, 155, w - 220, r.nameFontSize, true, pal.primary, fontResolver);
      let y = 205;
      if (r.bilingualName) {
        drawFittedText(ctx, r.bilingualName, 110, y, w - 220, 26, false, pal.secondary, fontResolver);
        y += 38;
      }
      const roleLines = buildRoleLines(card);
      for (const rl of roleLines) {
        drawFittedText(ctx, rl.text, 110, y, w - 220, 28, rl.bold, pal.accent, fontResolver);
        y += 36;
      }
      ctx.fillStyle = "#cbd5e1";
      ctx.fillRect(110, 390, w - 220, 3);
      drawFittedText(ctx, r.co, 110, 465, w - 220, r.coFontSize, true, pal.primary, fontResolver);
      let cy = 505;
      if (r.bilingualCo) {
        drawFittedText(ctx, r.bilingualCo, 110, cy, w - 220, 22, false, pal.secondary, fontResolver);
        cy += 30;
      }
      if (r.slogan) {
        drawFittedText(ctx, r.slogan, 110, cy, w - 220, 21, false, pal.secondary, fontResolver);
      }
      drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 605, 250, 630);
    }
  },

  S53_T7_UNSEEN_CORNER(ctx, w, h, card, pal, fontResolver) {
    // 双角斜切几何装饰 + 内框 + 底栏（s53l 中全库照常参与轮转）
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);

    ctx.fillStyle = pal.accent;
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.lineTo(240, 0);
    ctx.lineTo(0, 180);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = pal.brandBg;
    ctx.beginPath();
    ctx.moveTo(w, h);
    ctx.lineTo(w - 320, h);
    ctx.lineTo(w, h - 220);
    ctx.closePath();
    ctx.fill();

    ctx.strokeStyle = "#cbd5e1";
    ctx.lineWidth = 3;
    ctx.strokeRect(48, 48, w - 96, h - 96);

    drawFittedText(ctx, r.co, 160, 130, w - 280, r.coFontSize, true, pal.primary, fontResolver);
    let topY = 172;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 160, topY, w - 280, 23, false, pal.secondary, fontResolver);
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 160, topY, w - 280, 21, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 160, 275, w - 300, "left");
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 160, 780, 580, 240, 580);
  },

  S53_T8_JA_VERTICAL(ctx, w, h, card, pal, fontResolver) {
    // 日文竖排模板 (914 x 1600)
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 16);

    const maxVertH = 770;
    const isHeroCo = card.features.includes("company_hero");
    drawVerticalColumn(ctx, r.co, w - 125, 110, maxVertH, isHeroCo ? 52 : 42, true, pal.primary, fontResolver);

    let colX = w - 225;
    const feats = card.features;
    if (feats.includes("dept_title_one_line")) {
      const tStr = r.titles.join(r.multiTitleSep);
      const combined = feats.includes("title_before_dept")
        ? `${tStr}${r.deptTitleSep}${r.dept}`
        : `${r.dept}${r.deptTitleSep}${tStr}`;
      drawVerticalColumn(ctx, combined, colX, 150, maxVertH - 40, 28, false, pal.secondary, fontResolver);
      colX -= 80;
    } else if (feats.includes("title_before_dept")) {
      for (const t of r.titles) {
        drawVerticalColumn(ctx, t, colX, 150, maxVertH - 40, 28, true, pal.accent, fontResolver);
        colX -= 65;
      }
      if (r.dept) {
        drawVerticalColumn(ctx, r.dept, colX, 150, maxVertH - 40, 26, false, pal.secondary, fontResolver);
        colX -= 70;
      }
    } else {
      if (r.dept) {
        drawVerticalColumn(ctx, r.dept, colX, 150, maxVertH - 40, 26, false, pal.secondary, fontResolver);
        colX -= 70;
      }
      for (const t of r.titles) {
        drawVerticalColumn(ctx, t, colX, 150, maxVertH - 40, 28, true, pal.accent, fontResolver);
        colX -= 65;
      }
    }

    const nameX = Math.min(colX - 45, w - 470);
    drawVerticalColumn(ctx, r.name, nameX, 170, maxVertH - 60, isHeroCo ? 46 : 74, true, pal.primary, fontResolver);

    // 英文副行与口号横向放在中段，保证英文字母易读
    let midY = 935;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.bilingualTitle) {
      drawFittedText(ctx, r.bilingualTitle, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.bilingualName) {
      drawFittedText(ctx, r.bilingualName, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 80, midY, w - 160, 22, false, pal.accent, fontResolver);
      midY += 36;
    }

    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(80, Math.max(midY + 6, 1020), w - 160, 2);
    const contactStartY = Math.max(midY + 48, 1065);
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, 80, contactStartY, h - contactStartY - 50, w - 160, "left");
  }
};

function renderCardContent(ctx, w, h, card, fontResolver) {
  const fn = S53_TEMPLATES[card.template_id];
  if (!fn) {
    throw new Error(`未知模板: ${card.template_id}`);
  }
  fn(ctx, w, h, card, card.palette, fontResolver);
}

function getCardDimensions(templateId) {
  if (templateId === S53_JA_VERTICAL_TEMPLATE) {
    return { w: 914, h: 1600 };
  }
  return { w: 1600, h: 914 };
}

function formatForGroundTruth(card) {
  return {
    id: card.id,
    set: card.set,
    features: card.features,
    image_filename: card.image_filename,
    lang: card.lang,
    template_id: card.template_id,
    distortion: card.distortion,
    origin: card.origin,
    expected: card.expected
  };
}

function formatForManifest(card) {
  return {
    id: card.id,
    lang: card.lang,
    set: card.set,
    template_id: card.template_id,
    features: card.features
  };
}

function computeSplitSummary(cards) {
  const bySet = {};
  const byLangSet = {};
  const byLangTemplate = {};
  const byLangFeature = {};
  for (const c of cards) {
    bySet[c.set] = (bySet[c.set] || 0) + 1;
    byLangSet[c.lang] = byLangSet[c.lang] || { l: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { l: 0, total: 0 };
      byLangFeature[c.lang][f][c.set]++;
      byLangFeature[c.lang][f].total++;
    }
  }
  return {
    seeds: S53_SEEDS,
    total: cards.length,
    bySet,
    byLangSet,
    byLangTemplate,
    byLangFeature
  };
}

const exported53 = {
  S53_SEEDS,
  S53_LANGS,
  S53_SETS,
  S53_SET_QUOTAS,
  S53_SEEN_TEMPLATES_COMMON,
  S53_UNSEEN_TEMPLATE,
  S53_JA_VERTICAL_TEMPLATE,
  S53_ALL_TEMPLATES,
  S53_ALL_FEATURES,
  S53_APPLICABLE_FEATURES,
  S53_ALLOWED_PHONE_PREFIXES,
  S53_PALETTES,
  S53_VOCAB,
  S53_TEMPLATES,
  createRng,
  build600Cases,
  renderCardContent,
  getCardDimensions,
  formatForGroundTruth,
  formatForManifest,
  computeSplitSummary
};

if (typeof module !== "undefined" && module.exports) {
  module.exports = exported53;
}
if (typeof window !== "undefined") {
  Object.assign(window, exported53);
}
