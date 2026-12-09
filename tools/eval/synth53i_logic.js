// P53i 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53i.js tools/eval/output/s53i
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53i.js tools/eval/output/s53i

const S53_SEEDS = {
  i: 5331,
  shuffle: 5332
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["i"];
const S53_SET_QUOTAS = { i: 150 }; // 每语言 150，合计 600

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
const S53_VOCAB = /*P53J_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "梶原",
        "r": "kajiwara"
      },
      {
        "t": "篠原",
        "r": "shinohara"
      },
      {
        "t": "柳沢",
        "r": "yanagisawa"
      },
      {
        "t": "荻原",
        "r": "ogiwara"
      },
      {
        "t": "荒川",
        "r": "arakawa"
      },
      {
        "t": "杉浦",
        "r": "sugiura"
      },
      {
        "t": "堀内",
        "r": "horiuchi"
      },
      {
        "t": "永田",
        "r": "nagata"
      },
      {
        "t": "片岡",
        "r": "kataoka"
      },
      {
        "t": "梅原",
        "r": "umehara"
      },
      {
        "t": "三宅",
        "r": "miyake"
      },
      {
        "t": "稲葉",
        "r": "inaba"
      },
      {
        "t": "滝沢",
        "r": "takizawa"
      },
      {
        "t": "熊谷",
        "r": "kumagai"
      },
      {
        "t": "川端",
        "r": "kawabata"
      },
      {
        "t": "戸田",
        "r": "toda"
      },
      {
        "t": "小沢",
        "r": "ozawa"
      },
      {
        "t": "本多",
        "r": "honda"
      },
      {
        "t": "相沢",
        "r": "aizawa"
      },
      {
        "t": "堀江",
        "r": "horie"
      },
      {
        "t": "西川",
        "r": "nishikawa"
      },
      {
        "t": "白井",
        "r": "shirai"
      },
      {
        "t": "神谷",
        "r": "kamiya"
      },
      {
        "t": "村田",
        "r": "murata"
      },
      {
        "t": "亀井",
        "r": "kamei"
      },
      {
        "t": "瀬戸",
        "r": "seto"
      },
      {
        "t": "桑原",
        "r": "kuwahara"
      },
      {
        "t": "金井",
        "r": "kanai"
      },
      {
        "t": "広瀬",
        "r": "hirose"
      },
      {
        "t": "富田",
        "r": "tomita"
      },
      {
        "t": "若林",
        "r": "wakabayashi"
      },
      {
        "t": "土屋",
        "r": "tsuchiya"
      }
    ],
    "firstNames": [
      {
        "t": "圭介",
        "r": "keisuke"
      },
      {
        "t": "亮太",
        "r": "ryota"
      },
      {
        "t": "雅俊",
        "r": "masatoshi"
      },
      {
        "t": "慶太",
        "r": "keita"
      },
      {
        "t": "崇史",
        "r": "takashi"
      },
      {
        "t": "剛志",
        "r": "tsuyoshi"
      },
      {
        "t": "聡",
        "r": "satoshi"
      },
      {
        "t": "拓海",
        "r": "takumi"
      },
      {
        "t": "雄一",
        "r": "yuichi"
      },
      {
        "t": "昇",
        "r": "noboru"
      },
      {
        "t": "健吾",
        "r": "kengo"
      },
      {
        "t": "誠治",
        "r": "seiji"
      },
      {
        "t": "政明",
        "r": "masaaki"
      },
      {
        "t": "泰宏",
        "r": "yasuhiro"
      },
      {
        "t": "忠夫",
        "r": "tadao"
      },
      {
        "t": "憲一",
        "r": "kenichi"
      },
      {
        "t": "義男",
        "r": "yoshio"
      },
      {
        "t": "勝彦",
        "r": "katsuhiko"
      },
      {
        "t": "弘明",
        "r": "hiroaki"
      },
      {
        "t": "達朗",
        "r": "tatsuro"
      },
      {
        "t": "恭平",
        "r": "kyohei"
      },
      {
        "t": "晃一",
        "r": "koichi"
      },
      {
        "t": "敦史",
        "r": "atsushi"
      },
      {
        "t": "琢磨",
        "r": "takuma"
      },
      {
        "t": "瑛太",
        "r": "eita"
      },
      {
        "t": "彩夏",
        "r": "ayaka"
      },
      {
        "t": "奈緒",
        "r": "nao"
      },
      {
        "t": "由美子",
        "r": "yumiko"
      },
      {
        "t": "恵里",
        "r": "eri"
      },
      {
        "t": "梨沙",
        "r": "risa"
      },
      {
        "t": "瑞穂",
        "r": "mizuho"
      },
      {
        "t": "遥香",
        "r": "haruka"
      }
    ],
    "companies": [
      {
        "base": "白峰精機",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shiramine Precision Co., Ltd.",
        "domain": "shiramine-seiki.jp"
      },
      {
        "base": "翠光電子",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Suiko Electronics Inc.",
        "domain": "suiko-elec.co.jp"
      },
      {
        "base": "黒潮物流",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kuroshio Logistics Corp.",
        "domain": "kuroshio-logi.jp"
      },
      {
        "base": "桜川化成",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Sakuragawa Chemical Co.",
        "domain": "sakuragawa-chem.jp"
      },
      {
        "base": "北辰光学",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Hokushin Optics Ltd.",
        "domain": "hokushin-opt.jp"
      },
      {
        "base": "浅間建材",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Asama Materials Corp.",
        "domain": "asama-mat.co.jp"
      },
      {
        "base": "千歳製薬",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Chitose Pharma Inc.",
        "domain": "chitose-pharma.jp"
      },
      {
        "base": "桂木重工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Katsuragi Heavy Ind.",
        "domain": "katsuragi-hi.jp"
      },
      {
        "base": "瑞穂計測",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Mizuho Instruments Co.",
        "domain": "mizuho-inst.jp"
      },
      {
        "base": "筑波情報",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Tsukuba Info Systems",
        "domain": "tsukuba-sys.jp"
      },
      {
        "base": "常盤電機",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Tokiwa Electric Corp.",
        "domain": "tokiwa-elec.jp"
      },
      {
        "base": "富士見設計",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Fujimi Design Associates",
        "domain": "fujimi-arch.jp"
      },
      {
        "base": "大和紡績",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Yamato Textiles Co.",
        "domain": "yamato-tex.jp"
      },
      {
        "base": "明石窯業",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Akashi Ceramics Inc.",
        "domain": "akashi-ceram.jp"
      },
      {
        "base": "信濃環境",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shinano Ecology Corp.",
        "domain": "shinano-eco.jp"
      },
      {
        "base": "橘食品",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Tachibana Foods Ltd.",
        "domain": "tachibana-fd.jp"
      },
      {
        "base": "紀伊海運",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kii Marine Transport",
        "domain": "kii-marine.jp"
      },
      {
        "base": "越後鉄工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Echigo Ironworks Co.",
        "domain": "echigo-iron.jp"
      },
      {
        "base": "青葉印刷",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Aoba Printing Inc.",
        "domain": "aoba-print.jp"
      },
      {
        "base": "鶴見金属",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Tsurumi Metals Corp.",
        "domain": "tsurumi-met.jp"
      },
      {
        "base": "榛名エネルギー",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Haruna Energy Co., Ltd.",
        "domain": "haruna-ene.jp"
      },
      {
        "base": "天城ロボット",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Amagi Robotics Inc.",
        "domain": "amagi-robo.jp"
      }
    ],
    "deptModifiers": [
      "品質保証",
      "資材調達",
      "法務審査",
      "海外営業",
      "国内販売",
      "経営企画",
      "物流管理",
      "環境保全",
      "財務経理",
      "技術研究",
      "購買管理",
      "総務人事"
    ],
    "deptHeads": [
      "推進部",
      "管理部",
      "開発部",
      "推進室",
      "セクション",
      "支店",
      "工場"
    ],
    "titleModifiers": [
      "主席",
      "上席",
      "専任",
      "統轄",
      "担当",
      "代理",
      "補佐",
      "次席"
    ],
    "titleHeads": [
      "相談役",
      "参与",
      "理事",
      "監査役",
      "マネージャー",
      "エンジニア",
      "デザイナー",
      "フェロー",
      "マイスター"
    ],
    "bilingualTitles": [
      "Chief Quality Specialist",
      "Senior Systems Architect",
      "Corporate Planning Lead",
      "Production Engineering Head",
      "Global Logistics Coordinator",
      "Principal Research Fellow",
      "Intellectual Property Advisor",
      "Supply Chain Supervisor",
      "Business Strategy Planner",
      "Technical Support Manager"
    ],
    "slogans": [
      "確かな技術で未来を拓く",
      "品質第一のものづくり",
      "地域とともに歩む革新",
      "信頼と誠実のパートナー",
      "持続可能な社会を創る",
      "精密技術で世界をつなぐ"
    ],
    "addresses": [
      {
        "line1": "〒103-0027 東京都中央区日本橋2-7-1",
        "line2": "日本橋フロントタワー 14F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒108-0075 東京都港区港南2-16-4",
        "line2": "品川グランドセントラル 9F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒163-0622 東京都新宿区西新宿1-25-1",
        "line2": "新宿センタービル 22F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒150-0002 東京都渋谷区渋谷2-21-1",
        "line2": "渋谷ヒカリエ 18F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒101-0041 東京都千代田区神田須田町1-3",
        "line2": "神田スクエア 11F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒170-6012 東京都豊島区東池袋3-1-1",
        "line2": "サンシャイン60ビル 12F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒135-0061 東京都江東区豊洲3-2-24",
        "line2": "豊洲フォレシア 7F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒530-0011 大阪府大阪市北区大深町4-20",
        "line2": "グランフロント大阪 19F",
        "telPre": "06-",
        "mobPre": "090-"
      },
      {
        "line1": "〒550-0002 大阪府大阪市西区江戸堀1-9-1",
        "line2": "肥後橋センター 6F",
        "telPre": "06-",
        "mobPre": "070-"
      }
    ]
  },
  "en": {
    "lastNames": [
      "Whitaker",
      "Kensington",
      "Ashford",
      "Bramwell",
      "Davenport",
      "Ellington",
      "Fairfax",
      "Gallagher",
      "Harrington",
      "Ingram",
      "Jennings",
      "Kerrigan",
      "Lancaster",
      "MacLeod",
      "Needham",
      "Oakhurst",
      "Pendleton",
      "Quimby",
      "Redmond",
      "Sutherland",
      "Thornton",
      "Underwood",
      "Vance",
      "Waverly",
      "Yarborough",
      "Zimmerman",
      "Aldridge",
      "Beaumont",
      "Chadwick",
      "Donovan",
      "Emerson",
      "Grayson"
    ],
    "firstNames": [
      "Nolan",
      "Preston",
      "Cedric",
      "Brendan",
      "Callum",
      "Declan",
      "Gideon",
      "Kieran",
      "Landon",
      "Miles",
      "Nathaniel",
      "Quentin",
      "Rowan",
      "Tristan",
      "Wyatt",
      "Alistair",
      "Damian",
      "Elliot",
      "Holden",
      "Jasper",
      "Keith",
      "Neil",
      "Oscar",
      "Phillip",
      "Sebastian",
      "Toby",
      "Walter",
      "Xavier",
      "Zachary",
      "Gabrielle",
      "Helena",
      "Josephine"
    ],
    "middleInitials": [
      "B.K.",
      "C.M.",
      "D.R.",
      "E.L.",
      "F.W.",
      "G.H.",
      "H.P.",
      "J.T.",
      "K.S.",
      "L.N.",
      "M.C.",
      "N.B.",
      "P.D."
    ],
    "companies": [
      {
        "base": "Crestview Photonics",
        "suffix": "Inc.",
        "domain": "crestview-photonics.com"
      },
      {
        "base": "Harborstone Maritime",
        "suffix": "LLC",
        "domain": "harborstone-mar.com"
      },
      {
        "base": "Oakridge Timber",
        "suffix": "Corp.",
        "domain": "oakridge-timber.com"
      },
      {
        "base": "Silverline Rail",
        "suffix": "Ltd.",
        "domain": "silverline-rail.co.uk"
      },
      {
        "base": "Northgate Alloys",
        "suffix": "Inc.",
        "domain": "northgate-alloys.com"
      },
      {
        "base": "Clearwater Filtration",
        "suffix": "LLC",
        "domain": "clearwater-filt.com"
      },
      {
        "base": "Ironbridge Hydraulics",
        "suffix": "Corp.",
        "domain": "ironbridge-hyd.com"
      },
      {
        "base": "Meadowbrook Foods",
        "suffix": "Inc.",
        "domain": "meadowbrook-fd.com"
      },
      {
        "base": "Sunridge Solar",
        "suffix": "LLC",
        "domain": "sunridge-solar.com"
      },
      {
        "base": "Brampton Precision",
        "suffix": "Ltd.",
        "domain": "brampton-prec.co.uk"
      },
      {
        "base": "Keystone Packaging",
        "suffix": "Corp.",
        "domain": "keystone-pack.com"
      },
      {
        "base": "Windward Marine",
        "suffix": "Inc.",
        "domain": "windward-mar.com"
      },
      {
        "base": "Redcliff Minerals",
        "suffix": "LLC",
        "domain": "redcliff-min.com"
      },
      {
        "base": "Lakeside Acoustics",
        "suffix": "Ltd.",
        "domain": "lakeside-aco.com"
      },
      {
        "base": "Stonegate Builders",
        "suffix": "Inc.",
        "domain": "stonegate-bld.com"
      },
      {
        "base": "Broadleaf Paper",
        "suffix": "Corp.",
        "domain": "broadleaf-pap.com"
      },
      {
        "base": "Coldspring Biotech",
        "suffix": "Inc.",
        "domain": "coldspring-bio.com"
      },
      {
        "base": "Highland Textiles",
        "suffix": "Ltd.",
        "domain": "highland-tex.co.uk"
      },
      {
        "base": "Riverbend Milling",
        "suffix": "LLC",
        "domain": "riverbend-mill.com"
      },
      {
        "base": "Westfield Coatings",
        "suffix": "Inc.",
        "domain": "westfield-coat.com"
      },
      {
        "base": "Pinehurst Optics",
        "suffix": "Corp.",
        "domain": "pinehurst-opt.com"
      },
      {
        "base": "Alderbrook Plastics",
        "suffix": "LLC",
        "domain": "alderbrook-pl.com"
      }
    ],
    "deptModifiers": [
      "Purchasing",
      "Distribution",
      "Treasury",
      "Accounting",
      "Regulatory",
      "Environmental",
      "Innovation",
      "Architecture",
      "Automation",
      "Robotics",
      "Communications",
      "Publicity"
    ],
    "deptHeads": [
      "Section",
      "Studio",
      "Lab",
      "Works",
      "Facility",
      "Hub",
      "Wing"
    ],
    "titleModClasses": {
      "func": [
        "Sales",
        "Design",
        "Account",
        "Support",
        "Training",
        "Audit",
        "Testing",
        "Process",
        "Finance",
        "Planning",
        "Project",
        "Program",
        "Client",
        "Content",
        "Brand",
        "Payroll"
      ],
      "level": [
        "Area",
        "Divisional",
        "Trainee",
        "Master",
        "Senior Associate",
        "Junior Associate",
        "Associate Principal",
        "Assistant Deputy",
        "Senior Principal",
        "Interim",
        "Resident",
        "Visiting"
      ]
    },
    "titleHeads": [
      "Designer",
      "Researcher",
      "Editor",
      "Producer",
      "President",
      "Head",
      "Facilitator",
      "Curator",
      "Liaison",
      "Dispatcher",
      "Estimator",
      "Archivist",
      "Registrar",
      "Surveyor"
    ],
    "slogans": [
      "Precision Crafted for Tomorrow",
      "Built on Integrity and Craft",
      "Powering Industry Forward",
      "Reliable Solutions Every Day",
      "Engineering a Cleaner World",
      "Measured Quality Since Day One"
    ],
    "addresses": [
      {
        "line1": "240 Madison Ave",
        "line2": "Suite 1400, New York, NY 10016",
        "telPre": "+1 212-555-",
        "mobPre": "+1 917-555-"
      },
      {
        "line1": "550 California St",
        "line2": "Floor 9, San Francisco, CA 94104",
        "telPre": "+1 415-555-",
        "mobPre": "+1 650-555-"
      },
      {
        "line1": "300 N LaSalle Dr",
        "line2": "Suite 2100, Chicago, IL 60654",
        "telPre": "+1 312-555-",
        "mobPre": "+1 773-555-"
      },
      {
        "line1": "1201 Third Ave",
        "line2": "Suite 1800, Seattle, WA 98101",
        "telPre": "+1 206-555-",
        "mobPre": "+1 425-555-"
      },
      {
        "line1": "100 Federal St",
        "line2": "Floor 12, Boston, MA 02110",
        "telPre": "+1 617-555-",
        "mobPre": "+1 857-555-"
      },
      {
        "line1": "400 Congress Ave",
        "line2": "Suite 1100, Austin, TX 78701",
        "telPre": "+1 512-555-",
        "mobPre": "+1 737-555-"
      },
      {
        "line1": "1801 California St",
        "line2": "Suite 2400, Denver, CO 80202",
        "telPre": "+1 303-555-",
        "mobPre": "+1 720-555-"
      },
      {
        "line1": "191 Peachtree St NE",
        "line2": "Suite 1600, Atlanta, GA 30303",
        "telPre": "+1 404-555-",
        "mobPre": "+1 678-555-"
      },
      {
        "line1": "1700 Market St",
        "line2": "Suite 1500, Philadelphia, PA",
        "telPre": "+1 215-555-",
        "mobPre": "+1 267-555-"
      }
    ],
    "titleModWeights": {
      "func": 0.34,
      "level": 0.33,
      "none": 0.33
    },
    "titleModifiers": [
      "Sales",
      "Design",
      "Account",
      "Support",
      "Training",
      "Audit",
      "Testing",
      "Process",
      "Finance",
      "Planning",
      "Project",
      "Program",
      "Client",
      "Content",
      "Brand",
      "Payroll",
      "Area",
      "Divisional",
      "Trainee",
      "Master",
      "Senior Associate",
      "Junior Associate",
      "Associate Principal",
      "Assistant Deputy",
      "Senior Principal",
      "Interim",
      "Resident",
      "Visiting"
    ]
  },
  "zh-CN": {
    "lastNames": [
      {
        "t": "蒋",
        "r": "jiang"
      },
      {
        "t": "黎",
        "r": "li"
      },
      {
        "t": "易",
        "r": "yi"
      },
      {
        "t": "翟",
        "r": "zhai"
      },
      {
        "t": "安",
        "r": "an"
      },
      {
        "t": "严",
        "r": "yan"
      },
      {
        "t": "牛",
        "r": "niu"
      },
      {
        "t": "温",
        "r": "wen"
      },
      {
        "t": "芦",
        "r": "lu"
      },
      {
        "t": "伍",
        "r": "wu"
      },
      {
        "t": "韦",
        "r": "wei"
      },
      {
        "t": "申",
        "r": "shen"
      },
      {
        "t": "毕",
        "r": "bi"
      },
      {
        "t": "聂",
        "r": "nie"
      },
      {
        "t": "柴",
        "r": "chai"
      },
      {
        "t": "向",
        "r": "xiang"
      },
      {
        "t": "岳",
        "r": "yue"
      },
      {
        "t": "齐",
        "r": "qi"
      },
      {
        "t": "庄",
        "r": "zhuang"
      },
      {
        "t": "辛",
        "r": "xin"
      },
      {
        "t": "管",
        "r": "guan"
      },
      {
        "t": "祁",
        "r": "qi"
      },
      {
        "t": "路",
        "r": "lu"
      },
      {
        "t": "蓝",
        "r": "lan"
      },
      {
        "t": "虞",
        "r": "yu"
      },
      {
        "t": "鲍",
        "r": "bao"
      },
      {
        "t": "裴",
        "r": "pei"
      },
      {
        "t": "荣",
        "r": "rong"
      },
      {
        "t": "荀",
        "r": "xun"
      },
      {
        "t": "羊",
        "r": "yang"
      },
      {
        "t": "甄",
        "r": "zhen"
      },
      {
        "t": "曲",
        "r": "qu"
      }
    ],
    "firstNames": [
      {
        "t": "文韬",
        "r": "wentao"
      },
      {
        "t": "清扬",
        "r": "qingyang"
      },
      {
        "t": "知行",
        "r": "zhixing"
      },
      {
        "t": "承泽",
        "r": "chengze"
      },
      {
        "t": "秉文",
        "r": "bingwen"
      },
      {
        "t": "瑞峰",
        "r": "ruifeng"
      },
      {
        "t": "翰林",
        "r": "hanlin"
      },
      {
        "t": "志成",
        "r": "zhicheng"
      },
      {
        "t": "天翼",
        "r": "tianyi"
      },
      {
        "t": "宏达",
        "r": "hongda"
      },
      {
        "t": "彦博",
        "r": "yanbo"
      },
      {
        "t": "俊熙",
        "r": "junxi"
      },
      {
        "t": "子昂",
        "r": "ziang"
      },
      {
        "t": "卓然",
        "r": "zhuoran"
      },
      {
        "t": "崇明",
        "r": "chongming"
      },
      {
        "t": "延年",
        "r": "yannian"
      },
      {
        "t": "维新",
        "r": "weixin"
      },
      {
        "t": "建业",
        "r": "jianye"
      },
      {
        "t": "德华",
        "r": "dehua"
      },
      {
        "t": "映雪",
        "r": "yingxue"
      },
      {
        "t": "佩瑶",
        "r": "peiyao"
      },
      {
        "t": "采薇",
        "r": "caiwei"
      },
      {
        "t": "静雯",
        "r": "jingwen"
      },
      {
        "t": "梦琪",
        "r": "mengqi"
      },
      {
        "t": "晴朗",
        "r": "qinglang"
      },
      {
        "t": "书瑶",
        "r": "shuyao"
      },
      {
        "t": "念慈",
        "r": "nianci"
      },
      {
        "t": "乐萱",
        "r": "lexuan"
      },
      {
        "t": "安澜",
        "r": "anlan"
      },
      {
        "t": "嘉怡",
        "r": "jiayi"
      },
      {
        "t": "芸熙",
        "r": "yunxi"
      },
      {
        "t": "妙晴",
        "r": "miaoqing"
      }
    ],
    "enFirstNames": [
      "Irwin",
      "Norman",
      "Quincy",
      "Richard",
      "Stanley",
      "Ulysses",
      "Vernon",
      "Xavier",
      "Dorothy",
      "Gloria",
      "Harriet",
      "Josephine",
      "Kathleen",
      "Lillian"
    ],
    "companies": [
      {
        "base": "景山光电",
        "suffix": "科技有限公司",
        "en": "Jingshan Optoelectronics",
        "domain": "jingshan-oe.cn"
      },
      {
        "base": "澜沧江物流",
        "suffix": "有限公司",
        "en": "Lancang Logistics Co.",
        "domain": "lancang-logi.cn"
      },
      {
        "base": "雁荡新材",
        "suffix": "股份有限公司",
        "en": "Yandang New Materials",
        "domain": "yandang-mat.cn"
      },
      {
        "base": "太行重工",
        "suffix": "集团有限公司",
        "en": "Taihang Heavy Industry",
        "domain": "taihang-hi.cn"
      },
      {
        "base": "翠微生物",
        "suffix": "医药有限公司",
        "en": "Cuiwei Biopharma Ltd.",
        "domain": "cuiwei-bio.cn"
      },
      {
        "base": "九华精密",
        "suffix": "制造有限公司",
        "en": "Jiuhua Precision Mfg.",
        "domain": "jiuhua-mfg.cn"
      },
      {
        "base": "漓江测控",
        "suffix": "仪器有限公司",
        "en": "Lijiang Instruments Co.",
        "domain": "lijiang-inst.cn"
      },
      {
        "base": "青城建筑",
        "suffix": "设计有限公司",
        "en": "Qingcheng Architecture",
        "domain": "qingcheng-arch.cn"
      },
      {
        "base": "武夷茶业",
        "suffix": "发展有限公司",
        "en": "Wuyi Tea Development",
        "domain": "wuyi-tea.cn"
      },
      {
        "base": "天目智能",
        "suffix": "装备有限公司",
        "en": "Tianmu Smart Equipment",
        "domain": "tianmu-eq.cn"
      },
      {
        "base": "松花江农业",
        "suffix": "科技有限公司",
        "en": "Songhua Agri-Tech Co.",
        "domain": "songhua-ag.cn"
      },
      {
        "base": "嵩山矿业",
        "suffix": "股份有限公司",
        "en": "Songshan Mining Corp.",
        "domain": "songshan-min.cn"
      },
      {
        "base": "普陀海洋",
        "suffix": "工程有限公司",
        "en": "Putuo Marine Eng.",
        "domain": "putuo-mar.cn"
      },
      {
        "base": "终南山储能",
        "suffix": "科技有限公司",
        "en": "Zhongnan Energy Storage",
        "domain": "zhongnan-es.cn"
      },
      {
        "base": "衡山陶瓷",
        "suffix": "工业有限公司",
        "en": "Hengshan Ceramics Ind.",
        "domain": "hengshan-cer.cn"
      },
      {
        "base": "井冈生态",
        "suffix": "环保有限公司",
        "en": "Jinggang Ecology Co.",
        "domain": "jinggang-eco.cn"
      },
      {
        "base": "秦岭传感",
        "suffix": "技术有限公司",
        "en": "Qinling Sensors Tech",
        "domain": "qinling-sns.cn"
      },
      {
        "base": "大别山纺织",
        "suffix": "集团有限公司",
        "en": "Dabie Textiles Group",
        "domain": "dabie-tex.cn"
      },
      {
        "base": "莫干山家居",
        "suffix": "有限公司",
        "en": "Moganshan Home Furnishings",
        "domain": "moganshan-hm.cn"
      },
      {
        "base": "罗浮山中药",
        "suffix": "科技有限公司",
        "en": "Luofu Herbal Tech",
        "domain": "luofu-herb.cn"
      },
      {
        "base": "天山风电",
        "suffix": "设备有限公司",
        "en": "Tianshan Wind Power",
        "domain": "tianshan-wp.cn"
      },
      {
        "base": "长白山食品",
        "suffix": "股份有限公司",
        "en": "Changbai Foods Corp.",
        "domain": "changbai-fd.cn"
      }
    ],
    "deptModifiers": [
      "质量保证",
      "知识产权",
      "物资采购",
      "法务合规",
      "海外业务",
      "国内营销",
      "战略规划",
      "软件研发",
      "客户服务",
      "仓储物流",
      "安全生产",
      "环保节能"
    ],
    "deptHeads": [
      "办公厅",
      "基地",
      "园区",
      "工厂",
      "车间",
      "网点",
      "营业部"
    ],
    "titleModifiers": [
      "执行",
      "常务",
      "代理",
      "见习",
      "总",
      "联席",
      "大区",
      "全国"
    ],
    "titleHeads": [
      "副总裁",
      "总裁",
      "领队",
      "合伙人",
      "设计师",
      "开发员",
      "审计师",
      "会计师",
      "协调员"
    ],
    "bilingualTitles": [
      "Principal Systems Engineer",
      "Quality Assurance Director",
      "Corporate Strategy Lead",
      "Supply Chain Coordinator",
      "Senior Research Analyst",
      "Regional Operations Head",
      "Intellectual Property Counsel",
      "Manufacturing Process Lead",
      "Financial Control Officer"
    ],
    "slogans": [
      "精工智造服务全球",
      "以品质赢得长久信赖",
      "创新驱动产业升级",
      "专注细节追求卓越",
      "绿色科技赋能未来",
      "诚信合作共创价值"
    ],
    "addresses": [
      {
        "line1": "北京市海淀区中关村大街27号",
        "line2": "中关村大厦 11层",
        "telPre": "010-",
        "mobPre": "+86 139 "
      },
      {
        "line1": "北京市西城区金融大街7号",
        "line2": "英蓝国际中心 9层",
        "telPre": "010-",
        "mobPre": "+86 136 "
      },
      {
        "line1": "北京市丰台区南四环西路188号",
        "line2": "总部基地五区 8号楼",
        "telPre": "010-",
        "mobPre": "+86 186 "
      },
      {
        "line1": "上海市浦东新区世纪大道88号",
        "line2": "金茂大厦 24层",
        "telPre": "021-",
        "mobPre": "+86 158 "
      },
      {
        "line1": "上海市徐汇区漕溪北路398号",
        "line2": "汇智大厦 12层",
        "telPre": "021-",
        "mobPre": "+86 139 "
      },
      {
        "line1": "上海市长宁区延安西路2299号",
        "line2": "世贸商城 7层",
        "telPre": "021-",
        "mobPre": "+86 136 "
      },
      {
        "line1": "深圳市南山区深南大道9668号",
        "line2": "华润置地大厦 19层",
        "telPre": "0755-",
        "mobPre": "+86 186 "
      },
      {
        "line1": "深圳市福田区益田路6009号",
        "line2": "新世界中心 15层",
        "telPre": "0755-",
        "mobPre": "+86 158 "
      },
      {
        "line1": "深圳市宝安区新安街道兴华一路",
        "line2": "前海人寿金融中心 10层",
        "telPre": "0755-",
        "mobPre": "+86 138 "
      }
    ]
  },
  "zh-TW": {
    "lastNames": [
      {
        "t": "詹",
        "r": "chan"
      },
      {
        "t": "顏",
        "r": "yen"
      },
      {
        "t": "藍",
        "r": "lan"
      },
      {
        "t": "紀",
        "r": "chi"
      },
      {
        "t": "歐",
        "r": "ou"
      },
      {
        "t": "古",
        "r": "ku"
      },
      {
        "t": "涂",
        "r": "tu"
      },
      {
        "t": "鐘",
        "r": "chung"
      },
      {
        "t": "黎",
        "r": "li"
      },
      {
        "t": "伍",
        "r": "wu"
      },
      {
        "t": "易",
        "r": "yi"
      },
      {
        "t": "路",
        "r": "lu"
      },
      {
        "t": "項",
        "r": "hsiang"
      },
      {
        "t": "虞",
        "r": "yu"
      },
      {
        "t": "裴",
        "r": "pei"
      },
      {
        "t": "榮",
        "r": "jung"
      },
      {
        "t": "荀",
        "r": "hsun"
      },
      {
        "t": "羊",
        "r": "yang"
      },
      {
        "t": "甄",
        "r": "chen"
      },
      {
        "t": "曲",
        "r": "chu"
      },
      {
        "t": "封",
        "r": "feng"
      },
      {
        "t": "芮",
        "r": "jui"
      },
      {
        "t": "羿",
        "r": "yi"
      },
      {
        "t": "汲",
        "r": "chi"
      },
      {
        "t": "邴",
        "r": "ping"
      },
      {
        "t": "糜",
        "r": "mi"
      },
      {
        "t": "松",
        "r": "sung"
      },
      {
        "t": "井",
        "r": "ching"
      },
      {
        "t": "烏",
        "r": "wu"
      },
      {
        "t": "巴",
        "r": "pa"
      },
      {
        "t": "弓",
        "r": "kung"
      },
      {
        "t": "牧",
        "r": "mu"
      }
    ],
    "firstNames": [
      {
        "t": "柏翰",
        "r": "pohan"
      },
      {
        "t": "子軒",
        "r": "tzuhsuan"
      },
      {
        "t": "榮輝",
        "r": "junghui"
      },
      {
        "t": "啟明",
        "r": "chiming"
      },
      {
        "t": "正雄",
        "r": "chenghsiung"
      },
      {
        "t": "清標",
        "r": "chingpiao"
      },
      {
        "t": "仁傑",
        "r": "jenchieh"
      },
      {
        "t": "智偉",
        "r": "chihwei"
      },
      {
        "t": "豪傑",
        "r": "haochieh"
      },
      {
        "t": "文彬",
        "r": "wenpin"
      },
      {
        "t": "豪廷",
        "r": "haoting"
      },
      {
        "t": "惠君",
        "r": "huichun"
      },
      {
        "t": "麗華",
        "r": "lihua"
      },
      {
        "t": "玉珍",
        "r": "yuchen"
      },
      {
        "t": "淑華",
        "r": "shuhua"
      },
      {
        "t": "瑋婷",
        "r": "weiting"
      },
      {
        "t": "婷婷",
        "r": "tingting"
      },
      {
        "t": "敏惠",
        "r": "minhui"
      },
      {
        "t": "慧如",
        "r": "huiju"
      },
      {
        "t": "凱文",
        "r": "kaiwen"
      },
      {
        "t": "昱廷",
        "r": "yuting"
      },
      {
        "t": "奕翔",
        "r": "ihsiang"
      },
      {
        "t": "峻豪",
        "r": "chunhao"
      },
      {
        "t": "睿哲",
        "r": "juiche"
      },
      {
        "t": "恩碩",
        "r": "enshuo"
      },
      {
        "t": "楷翔",
        "r": "kaihsiang"
      },
      {
        "t": "聖傑",
        "r": "shengchieh"
      },
      {
        "t": "宏達",
        "r": "hungta"
      },
      {
        "t": "志遠",
        "r": "chihyun"
      },
      {
        "t": "永康",
        "r": "yungkang"
      },
      {
        "t": "建國",
        "r": "chienkuo"
      },
      {
        "t": "嘉慧",
        "r": "chiahui"
      }
    ],
    "enFirstNames": [
      "Frederick",
      "Oscar",
      "Terrence",
      "Debbie",
      "Felicia",
      "Lydia",
      "Peggy",
      "Joanna",
      "Austin",
      "Bryan",
      "Christian",
      "Desmond",
      "Elliot",
      "Ernest"
    ],
    "companies": [
      {
        "base": "玉山光學",
        "suffix": "股份有限公司",
        "en": "Yushan Optics Corp.",
        "domain": "yushan-opt.com.tw"
      },
      {
        "base": "淡水航運",
        "suffix": "有限公司",
        "en": "Danshui Shipping Ltd.",
        "domain": "danshui-shp.com.tw"
      },
      {
        "base": "阿里山林業",
        "suffix": "股份有限公司",
        "en": "Alishan Forestry Co.",
        "domain": "alishan-for.com.tw"
      },
      {
        "base": "大屯精密",
        "suffix": "工業股份有限公司",
        "en": "Datun Precision Ind.",
        "domain": "datun-prec.com.tw"
      },
      {
        "base": "雪山能源",
        "suffix": "科技有限公司",
        "en": "Xueshan Energy Tech",
        "domain": "xueshan-ene.com.tw"
      },
      {
        "base": "日月潭生醫",
        "suffix": "股份有限公司",
        "en": "Sunmoon Biotech Corp.",
        "domain": "sunmoon-bio.com.tw"
      },
      {
        "base": "太魯閣石材",
        "suffix": "企業有限公司",
        "en": "Taroko Stone Enterprise",
        "domain": "taroko-stn.com.tw"
      },
      {
        "base": "鹿港工藝",
        "suffix": "開發有限公司",
        "en": "Lukang Crafts Dev.",
        "domain": "lukang-crf.com.tw"
      },
      {
        "base": "澎湖海洋",
        "suffix": "食品股份有限公司",
        "en": "Penghu Marine Foods",
        "domain": "penghu-fd.com.tw"
      },
      {
        "base": "蘭陽農業",
        "suffix": "科技股份有限公司",
        "en": "Lanyang Agri-Tech Co.",
        "domain": "lanyang-ag.com.tw"
      },
      {
        "base": "墾丁綠能",
        "suffix": "工程有限公司",
        "en": "Kenting Green Power",
        "domain": "kenting-gp.com.tw"
      },
      {
        "base": "花東礦業",
        "suffix": "股份有限公司",
        "en": "Huadong Minerals Co.",
        "domain": "huadong-mn.com.tw"
      },
      {
        "base": "竹塹半導體",
        "suffix": "股份有限公司",
        "en": "Zhuqian Semiconductor",
        "domain": "zhuqian-sm.com.tw"
      },
      {
        "base": "淡水河系統",
        "suffix": "資訊有限公司",
        "en": "Tamsui Info Systems",
        "domain": "tamsui-sys.com.tw"
      },
      {
        "base": "八卦山茶業",
        "suffix": "股份有限公司",
        "en": "Bagua Tea Company",
        "domain": "bagua-tea.com.tw"
      },
      {
        "base": "合歡計測",
        "suffix": "儀器有限公司",
        "en": "Hehuan Instruments",
        "domain": "hehuan-inst.com.tw"
      },
      {
        "base": "大甲機械",
        "suffix": "製造股份有限公司",
        "en": "Dajia Machinery Mfg.",
        "domain": "dajia-mach.com.tw"
      },
      {
        "base": "北港食品",
        "suffix": "工業有限公司",
        "en": "Beigang Food Ind.",
        "domain": "beigang-fd.com.tw"
      },
      {
        "base": "安平港貿易",
        "suffix": "股份有限公司",
        "en": "Anping Trading Corp.",
        "domain": "anping-trd.com.tw"
      },
      {
        "base": "旗津造船",
        "suffix": "重工股份有限公司",
        "en": "Qijin Shipyards Co.",
        "domain": "qijin-ship.com.tw"
      },
      {
        "base": "美濃紙業",
        "suffix": "股份有限公司",
        "en": "Meinong Paper Mills",
        "domain": "meinong-pap.com.tw"
      },
      {
        "base": "鶯歌陶瓷",
        "suffix": "科技有限公司",
        "en": "Yingge Ceramics Tech",
        "domain": "yingge-cer.com.tw"
      }
    ],
    "deptModifiers": [
      "研發設計",
      "採購管理",
      "業務推廣",
      "公關事務",
      "營運管理",
      "工業設計",
      "策略企劃",
      "製程工程",
      "網路維運",
      "資訊安全",
      "測試驗證",
      "教育訓練"
    ],
    "deptHeads": [
      "事業群",
      "營業處",
      "營運中心",
      "服務中心",
      "分公司",
      "廠區",
      "園區"
    ],
    "titleModifiers": [
      "高級",
      "特任",
      "常務",
      "代理",
      "見習",
      "總",
      "統籌",
      "聯席"
    ],
    "titleHeads": [
      "架構師",
      "規劃師",
      "副總經理",
      "總經理",
      "執行長",
      "合夥人",
      "開發員",
      "稽核師",
      "會計師"
    ],
    "bilingualTitles": [
      "Senior Process Engineer",
      "Quality Assurance Head",
      "Corporate Planning Advisor",
      "Supply Chain Supervisor",
      "Principal Research Analyst",
      "Regional Operations Lead",
      "Intellectual Property Lead",
      "Manufacturing Systems Head",
      "Financial Reporting Officer"
    ],
    "slogans": [
      "精益求精永續經營",
      "以品質鑄就長遠信賴",
      "創新科技引領產業",
      "專業服務連結世界",
      "誠信穩健共創未來",
      "智慧製造深耕台灣"
    ],
    "addresses": [
      {
        "line1": "台北市內湖區瑞光路358巷30號",
        "line2": "內湖科技園區 6樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 955 "
      },
      {
        "line1": "台北市松山區民生東路四段133號",
        "line2": "科技服務大樓 11樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 988 "
      },
      {
        "line1": "新北市汐止區新台五路一段99號",
        "line2": "遠雄科學園區 10樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 928 "
      },
      {
        "line1": "新北市新店區北新路三段207號",
        "line2": "台北矽谷二期 8樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 933 "
      },
      {
        "line1": "新竹市東區科學園區力行二路1號",
        "line2": "竹科研發中心 5樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 955 "
      },
      {
        "line1": "新竹縣竹北市光明六路東一段2號",
        "line2": "竹北生醫大樓 7樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 988 "
      },
      {
        "line1": "桃園市中壢區高鐵站前西路一段",
        "line2": "青埔商貿大樓 9樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 912 "
      },
      {
        "line1": "桃園市龜山區文化一路86號",
        "line2": "華亞科技廣場 6樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 928 "
      },
      {
        "line1": "台中市西屯區台灣大道三段660號",
        "line2": "七期經貿大樓 15樓",
        "telPre": "+886 4 ",
        "mobPre": "+886 933 "
      }
    ]
  }
} /*P53J_VOCAB_END*/;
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
const URL_LABELS = ["", "URL: ", "Web: ", "HP: "];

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
  const text = lang === "en" ? `${mod} ${head}` : `${mod}${head}`;
  return { text, mod, head };
}

function pickEnTitleClass(rng, weights) {
  const r = rng();
  if (r < weights.func) return "func";
  if (r < weights.func + weights.level) return "level";
  return "none";
}

function buildSingleTitle(rng, lang, excludeText) {
  const v = S53_VOCAB[lang];
  if (lang === "en") {
    for (let tries = 0; tries < 20; tries++) {
      const modClass = pickEnTitleClass(rng, v.titleModWeights);
      const mod = modClass === "none" ? "" : pickFrom(rng, v.titleModClasses[modClass]);
      const head = pickFrom(rng, v.titleHeads);
      const text = mod ? `${mod} ${head}` : head;
      if (text !== excludeText) {
        return { text, mod, head, modClass };
      }
    }
    for (const modClass of ["func", "level", "none"]) {
      const mods = modClass === "none" ? [""] : v.titleModClasses[modClass];
      for (const mod of mods) {
        for (const head of v.titleHeads) {
          const text = mod ? `${mod} ${head}` : head;
          if (text !== excludeText) {
            return { text, mod, head, modClass };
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

  // 第一步：保证每个适用特征达到下限（每语言每个适用特征 >= 14）
  const order = shuffleWithRng(rng, applicable);
  for (const feat of order) {
    let assigned = 0;
    const indices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
    // 优先填尚未满 2 个特征的卡，避免某张卡提前塞满
    indices.sort((a, b) => featureSets[a].length - featureSets[b].length);
    for (const idx of indices) {
      if (assigned >= minCount) break;
      if (featureSets[idx].length >= 3) continue;
      if (!isFeatureCompatible(featureSets[idx], feat)) continue;
      featureSets[idx].push(feat);
      assigned++;
    }
    if (assigned < minCount) {
      throw new Error(`特征下限无法满足: i/${lang}/${feat}`);
    }
  }

  // 第二步：保证每张卡至少 1 个、至多 3 个特征，并随机补全 1-3 个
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

function buildSplitCases(setName, seed, usedPairs) {
  const rng = createRng(seed);
  const splitList = [];

  for (const lang of S53_LANGS) {
    const count = S53_SET_QUOTAS[setName];
    const templates = assignBucketTemplates(rng, lang, count);
    const featAssignments = assignBucketFeatures(rng, lang, count);
    const v = S53_VOCAB[lang];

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

      const ti1 = buildSingleTitle(rng, lang, "");
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text);
      }
      const titleExpected = ti2 ? `${ti1.text}\n${ti2.text}` : ti1.text;
      const multiTitleInline = ti2 && (rng() < 0.45);
      const multiTitleSep = lang === "ja" || lang === "zh-CN" || lang === "zh-TW"
        ? pickFrom(rng, ["・", " / ", "、"])
        : pickFrom(rng, [" / ", " | ", ", "]);
      const deptTitleSep = pickFrom(rng, DEPT_TITLE_SEPS);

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
        origin: "s53i",
        expected,
        render,
        _meta: {
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head],
          titleModClass: ti2 ? [ti1.modClass || "", ti2.modClass || ""] : [ti1.modClass || ""]
        }
      });
    }
  }
  return splitList;
}

function build600Cases() {
  const usedPairs = new Set();
  const iCases = buildSplitCases("i", S53_SEEDS.i, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, iCases);

  return shuffled.map((item, idx) => {
    const id = "s53i_" + String(idx + 1).padStart(4, "0");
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53i 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { i: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { i: 0, total: 0 };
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
